package app.controller;

import app.service.SurvivalService;
import app.service.SurvivorSnapshot;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/survivors")
public class SurvivorController {
    private final SurvivalService service;
    private final JsonMapper mapper;

    public SurvivorController(SurvivalService service, JsonMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @GetMapping
    List<SurvivorSnapshot> list(@RequestParam MultiValueMap<String, String> parameters,
                                HttpServletRequest request) {
        String name = RequestParameters.singleValue(parameters, "name");
        if ("".equals(name) && RequestParameters.hasValuelessParameter(request.getQueryString(), "name")) {
            throw new BadRequestException("Expected a value for name");
        }
        String alive = RequestParameters.singleValue(parameters, "alive");
        return service.listSurvivors(name, parseAlive(alive));
    }

    @GetMapping("/{id}")
    SurvivorSnapshot get(@PathVariable String id, HttpServletRequest request) {
        SurvivorSnapshot survivor = service.getSurvivorSnapshot(RequestParameters.resourceId(id, request));
        requireSurvivor(survivor != null);
        return survivor;
    }

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Integer> create(InputStream input) throws IOException {
        return Map.of("id", service.createSurvivor(readName(input)));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable String id, HttpServletRequest request, InputStream input) throws IOException {
        requireSurvivor(service.updateSurvivor(RequestParameters.resourceId(id, request), readName(input)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, HttpServletRequest request) {
        requireSurvivor(service.deleteSurvivor(RequestParameters.resourceId(id, request)));
    }

    @PostMapping("/{id}/sprint")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sprint(@PathVariable String id, HttpServletRequest request) {
        switch (service.sprintSurvivor(RequestParameters.resourceId(id, request))) {
            case SUCCESS -> {}
            case SURVIVOR_NOT_FOUND -> requireSurvivor(false);
            case CANNOT_SPRINT -> throw new ResponseStatusException(HttpStatus.CONFLICT, "Survivor cannot sprint");
        }
    }

    @PostMapping("/{id}/damage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void damage(@PathVariable String id, HttpServletRequest request, InputStream input) throws IOException {
        int survivorId = RequestParameters.resourceId(id, request);
        int amount = readInteger(input, "amount", "Invalid damage amount");
        if (amount <= 0) {
            throw new BadRequestException("Invalid damage amount");
        }
        requireSurvivor(service.damageSurvivor(survivorId, amount));
    }

    @PostMapping("/{id}/inventory")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addItem(@PathVariable String id, HttpServletRequest request, InputStream input) throws IOException {
        int survivorId = RequestParameters.resourceId(id, request);
        int itemId = RequestParameters.requirePositiveId(readInteger(input, "itemId", "Invalid itemId"));
        if (!service.addItemToInventory(survivorId, itemId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot add item");
        }
    }

    @DeleteMapping("/{id}/inventory/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dropItem(@PathVariable String id, @PathVariable String itemId, HttpServletRequest request) {
        int owner = RequestParameters.resourceId(id, request);
        int item = RequestParameters.inventoryItemId(itemId, request);
        if (!service.dropItem(owner, item)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item is not in this inventory");
        }
    }

    @PostMapping("/{id}/inventory/{itemId}/use")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void useItem(@PathVariable String id, @PathVariable String itemId, HttpServletRequest request) {
        if (!service.useInventoryItem(RequestParameters.resourceId(id, request), RequestParameters.inventoryItemId(itemId, request))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot use item");
        }
    }

    private String readName(InputStream input) throws IOException {
        JsonNode json = RequestBody.readJson(input, mapper);
        JsonNode name = json == null ? null : json.get("name");
        String value = name == null || !name.isString() ? null : name.asString();
        if (value == null || value.isBlank() || value.indexOf(0) >= 0
                || !StandardCharsets.UTF_8.newEncoder().canEncode(value)) {
            throw new BadRequestException("Invalid name");
        }
        return value;
    }

    private int readInteger(InputStream input, String field, String message) throws IOException {
        JsonNode json = RequestBody.readJson(input, mapper);
        JsonNode value = json == null ? null : json.get(field);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()) {
            throw new BadRequestException(message);
        }
        return value.asInt();
    }

    private void requireSurvivor(boolean found) {
        if (!found) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Survivor not found");
        }
    }

    private Boolean parseAlive(String value) {
        if (value == null) {
            return null;
        }
        return switch (value) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new BadRequestException("alive must be true or false");
        };
    }
}
