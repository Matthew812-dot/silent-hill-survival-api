package app.service;

import app.model.EnergyDrink;
import app.model.Item;
import app.model.Medkit;
import app.model.Survivor;
import app.repository.SurvivalRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class SurvivalService {
    private final SurvivalRepository repository;

    public SurvivalService(SurvivalRepository repository) {
        this.repository = repository;
    }

    public synchronized int createItem(Item item) {
        return repository.addItem(item);
    }

    public synchronized int createSurvivor(String name) {
        return repository.addSurvivor(new Survivor(name));
    }

    public synchronized boolean useInventoryItem(int survivorId, int itemId) {
        Survivor survivor = repository.findSurvivor(survivorId);
        Item item = repository.findItem(itemId);
        if (survivor == null || item == null || !repository.inventoryContains(survivorId, itemId)) {
            return false;
        }
        item.use(survivor);
        repository.removeFromInventory(survivorId, itemId);
        repository.removeItem(itemId);
        return true;
    }

    public synchronized boolean addItemToInventory(int survivorId, int itemId) {
        if (repository.findSurvivor(survivorId) == null || repository.findItem(itemId) == null
                || repository.isItemAssigned(itemId)) {
            return false;
        }
        repository.addToInventory(survivorId, itemId);
        return true;
    }

    public synchronized Item getItem(int id) {
        return repository.findItem(id);
    }

    public synchronized boolean deleteItem(int id) {
        repository.removeFromInventories(id);
        return repository.removeItem(id);
    }

    public synchronized boolean deleteSurvivor(int id) {
        if (repository.findSurvivor(id) == null) {
            return false;
        }
        for (int itemId : repository.inventoryItemIds(id)) {
            repository.removeItem(itemId);
        }
        repository.removeSurvivor(id);
        return true;
    }

    public enum SprintResult {
        SUCCESS,
        SURVIVOR_NOT_FOUND,
        CANNOT_SPRINT
    }

    public synchronized SprintResult sprintSurvivor(int id) {
        Survivor survivor = repository.findSurvivor(id);
        if (survivor == null) {
            return SprintResult.SURVIVOR_NOT_FOUND;
        }
        return survivor.sprint() ? SprintResult.SUCCESS : SprintResult.CANNOT_SPRINT;
    }

    public synchronized boolean damageSurvivor(int id, int amount) {
        Survivor survivor = repository.findSurvivor(id);
        if (survivor == null) {
            return false;
        }
        survivor.takeDamage(amount);
        return true;
    }

    public synchronized boolean updateSurvivor(int id, String name) {
        Survivor survivor = repository.findSurvivor(id);
        if (survivor == null || name == null || name.isBlank()) {
            return false;
        }
        survivor.setName(name);
        return true;
    }

    public synchronized boolean updateItem(int id, Item item) {
        if (repository.findItem(id) == null || item == null) {
            return false;
        }
        repository.replaceItem(id, item);
        return true;
    }

    public synchronized SurvivorSnapshot getSurvivorSnapshot(int id) {
        Survivor survivor = repository.findSurvivor(id);
        return survivor == null ? null : SurvivorSnapshot.from(id, survivor);
    }

    public synchronized List<SurvivorSnapshot> listSurvivors(String name, Boolean alive) {
        List<SurvivorSnapshot> result = new ArrayList<>();
        String search = name == null ? null : name.toLowerCase(Locale.ROOT);
        for (var entry : repository.survivors().entrySet()) {
            Survivor survivor = entry.getValue();
            boolean isAlive = survivor.getHealth() > 0;
            boolean matchesAlive = alive == null || isAlive == alive;
            boolean matchesName = search == null
                    || survivor.getName().toLowerCase(Locale.ROOT).contains(search);
            if (matchesAlive && matchesName) {
                result.add(SurvivorSnapshot.from(entry.getKey(), survivor));
            }
        }
        return List.copyOf(result);
    }

    public synchronized Map<Integer, Item> getAllItemsWithIds() {
        return repository.items();
    }

    public synchronized Map<Integer, Item> getItemsByTypeWithIds(String type) {
        Map<Integer, Item> result = new LinkedHashMap<>();
        for (var entry : repository.items().entrySet()) {
            Item item = entry.getValue();
            if ((type.equalsIgnoreCase("medkit") && item instanceof Medkit)
                    || (type.equalsIgnoreCase("energyDrink") && item instanceof EnergyDrink)) {
                result.put(entry.getKey(), item);
            }
        }
        return result;
    }
}
