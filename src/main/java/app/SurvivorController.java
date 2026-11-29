package app;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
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
    List<SurvivorResponse> list(HttpServletRequest request) {
        SurvivorFilters filters = readFilters(request.getQueryString());
        return service.filterSurvivorsWithIds(filters.name(), filters.alive()).entrySet().stream()
                .map(entry -> SurvivorResponse.from(entry.getKey(), entry.getValue()))
                .toList();
    }

    @GetMapping("/{id}")
    SurvivorResponse get(@PathVariable String id) {
        int survivorId = RequestParameters.parseId(id);
        Survivor survivor = service.getSurvivor(survivorId);
        requireSurvivor(survivor != null);
        return SurvivorResponse.from(survivorId, survivor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Integer> create(InputStream input) throws IOException {
        return Map.of("id", service.createSurvivor(readName(input)));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable String id, InputStream input) throws IOException {
        requireSurvivor(service.updateSurvivor(RequestParameters.parseId(id), readName(input)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id) {
        requireSurvivor(service.deleteSurvivor(RequestParameters.parseId(id)));
    }

    @PostMapping("/{id}/sprint")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sprint(@PathVariable String id) {
        switch (service.sprintSurvivor(RequestParameters.parseId(id))) {
            case SUCCESS -> {}
            case SURVIVOR_NOT_FOUND -> requireSurvivor(false);
            case CANNOT_SPRINT -> throw new ResponseStatusException(HttpStatus.CONFLICT, "Survivor cannot sprint");
        }
    }

    @PostMapping("/{id}/damage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void damage(@PathVariable String id, InputStream input) throws IOException {
        int survivorId = RequestParameters.parseId(id);
        int amount = readInteger(input, "amount", "Invalid damage amount");
        if (amount <= 0) {
            throw new BadRequestException("Invalid damage amount");
        }
        requireSurvivor(service.damageSurvivor(survivorId, amount));
    }

    @PostMapping("/{id}/inventory")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addItem(@PathVariable String id, InputStream input) throws IOException {
        int survivorId = RequestParameters.parseId(id);
        int itemId = readInteger(input, "itemId", "Invalid itemId");
        if (!service.addItemToInventory(survivorId, itemId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot add item");
        }
    }

    @PostMapping("/{id}/inventory/{itemId}/use")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void useItem(@PathVariable String id, @PathVariable String itemId) {
        if (!service.useInventoryItem(RequestParameters.parseId(id), RequestParameters.parseId(itemId))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot use item");
        }
    }

    private String readName(InputStream input) throws IOException {
        JsonNode json = RequestBody.readJson(input, mapper);
        JsonNode name = json == null ? null : json.get("name");
        if (name == null || !name.isString() || name.asString().isBlank()) {
            throw new BadRequestException("Invalid name");
        }
        return name.asString();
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

    private SurvivorFilters readFilters(String rawQuery) {
        String name = null;
        Boolean alive = null;
        if (rawQuery == null) {
            return new SurvivorFilters(name, alive);
        }

        for (String parameter : rawQuery.split("&")) {
            String[] parts = parameter.split("=", 2);
            String key = decodeFilter(parts[0]);
            if (!key.equals("name") && !key.equals("alive")) {
                continue;
            }
            if (parts.length != 2) {
                throw new BadRequestException("Expected a value for " + key);
            }

            String value = decodeFilter(parts[1]);
            if (key.equals("name")) {
                if (name != null) {
                    throw new BadRequestException("Expected a single name filter");
                }
                name = value;
            } else {
                if (alive != null) {
                    throw new BadRequestException("Expected a single alive filter");
                }
                alive = switch (value) {
                    case "true" -> true;
                    case "false" -> false;
                    default -> throw new BadRequestException("alive must be true or false");
                };
            }
        }

        return new SurvivorFilters(name, alive);
    }

    private String decodeFilter(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid survivor filter", e);
        }
    }

    private record SurvivorFilters(String name, Boolean alive) {}

    private record SurvivorResponse(int id, String name, int health, int stamina) {
        static SurvivorResponse from(int id, Survivor survivor) {
            return new SurvivorResponse(id, survivor.getName(), survivor.getHealth(), survivor.getStamina());
        }
    }
}
