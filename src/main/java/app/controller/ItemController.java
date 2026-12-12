package app.controller;

import app.model.EnergyDrink;
import app.model.Item;
import app.model.Medkit;
import app.service.SurvivalService;
import app.repository.ItemOwnerView;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/items")
public class ItemController {
    private static final String ITEM_PATH = "/{id:(?!with-owners$).+}";
    private final SurvivalService service;
    private final JsonMapper mapper;

    public ItemController(SurvivalService service, JsonMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @GetMapping
    List<ItemResponse> list(@RequestParam MultiValueMap<String, String> parameters) {
        String type = RequestParameters.singleValue(parameters, "type");
        if (type != null && type.isBlank()) {
            throw new BadRequestException("Empty type value");
        }
        Map<Integer, Item> items = type == null
                ? service.getAllItemsWithIds()
                : service.getItemsByTypeWithIds(type);
        return items.entrySet().stream()
                .map(entry -> new ItemResponse(entry.getKey(), entry.getValue().getName()))
                .toList();
    }

    @GetMapping("/with-owners")
    List<ItemOwnerView> listWithOwners() {
        return service.listItemsWithOwners();
    }

    @GetMapping(ITEM_PATH)
    ItemResponse get(@PathVariable String id, HttpServletRequest request) {
        int itemId = RequestParameters.resourceId(id, request);
        Item item = service.getItem(itemId);
        requireItem(item != null);
        return new ItemResponse(itemId, item.getName());
    }

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Integer> create(InputStream input) throws IOException {
        return Map.of("id", service.createItem(readItem(input)));
    }

    @PutMapping(ITEM_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable String id, HttpServletRequest request, InputStream input) throws IOException {
        requireItem(service.updateItem(RequestParameters.resourceId(id, request), readItem(input)));
    }

    @DeleteMapping(ITEM_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, HttpServletRequest request) {
        requireItem(service.deleteItem(RequestParameters.resourceId(id, request)));
    }

    private Item readItem(InputStream input) throws IOException {
        var json = RequestBody.readJson(input, mapper);
        var type = json == null ? null : json.get("type");
        if (type == null || !type.isString()) {
            throw new BadRequestException("Invalid item type");
        }
        return switch (type.asString()) {
            case "medkit" -> new Medkit();
            case "energyDrink" -> new EnergyDrink();
            default -> throw new BadRequestException("Unknown item type");
        };
    }

    private void requireItem(boolean found) {
        if (!found) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found");
        }
    }

    private record ItemResponse(int id, String name) {}
}
