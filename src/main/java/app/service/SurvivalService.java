package app.service;

import app.model.EnergyDrink;
import app.model.Item;
import app.model.Medkit;
import app.model.Survivor;
import app.repository.SurvivalRepository;
import app.repository.ItemOwnerView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SurvivalService {
    private final SurvivalRepository repository;

    public SurvivalService(SurvivalRepository repository) {
        this.repository = repository;
    }

    public int createItem(Item item) {
        return repository.addItem(item);
    }

    public int createSurvivor(String name) {
        return repository.addSurvivor(new Survivor(name));
    }

    public boolean useInventoryItem(int survivorId, int itemId) {
        Survivor survivor = repository.lockSurvivor(survivorId);
        Item item = repository.lockItem(itemId);
        if (survivor == null || item == null || !repository.inventoryContains(survivorId, itemId)) {
            return false;
        }
        item.use(survivor);
        repository.removeItem(itemId);
        return true;
    }

    public boolean addItemToInventory(int survivorId, int itemId) {
        if (repository.lockSurvivor(survivorId) == null || repository.lockItem(itemId) == null
                || repository.isItemAssigned(itemId)) {
            return false;
        }
        repository.addToInventory(survivorId, itemId);
        return true;
    }

    public boolean dropItem(int survivorId, int itemId) {
        if (repository.lockSurvivor(survivorId) == null || repository.lockItem(itemId) == null
                || !repository.inventoryContains(survivorId, itemId)) {
            return false;
        }
        repository.unassignItem(survivorId, itemId);
        return true;
    }

    @Transactional(readOnly = true)
    public List<ItemOwnerView> listItemsWithOwners() {
        return repository.listWithOwners();
    }

    public Item getItem(int id) {
        return repository.findItem(id);
    }

    public boolean deleteItem(int id) {
        return repository.removeItem(id);
    }

    public boolean deleteSurvivor(int id) {
        if (repository.lockSurvivor(id) == null) {
            return false;
        }
        repository.removeSurvivor(id);
        return true;
    }

    public enum SprintResult {
        SUCCESS,
        SURVIVOR_NOT_FOUND,
        CANNOT_SPRINT
    }

    public SprintResult sprintSurvivor(int id) {
        Survivor survivor = repository.lockSurvivor(id);
        if (survivor == null) {
            return SprintResult.SURVIVOR_NOT_FOUND;
        }
        return survivor.sprint() ? SprintResult.SUCCESS : SprintResult.CANNOT_SPRINT;
    }

    public boolean damageSurvivor(int id, int amount) {
        Survivor survivor = repository.lockSurvivor(id);
        if (survivor == null) {
            return false;
        }
        survivor.takeDamage(amount);
        return true;
    }

    public boolean updateSurvivor(int id, String name) {
        Survivor survivor = repository.lockSurvivor(id);
        if (survivor == null || name == null || name.isBlank()) {
            return false;
        }
        survivor.setName(name);
        return true;
    }

    public boolean updateItem(int id, Item item) {
        if (repository.lockItem(id) == null || item == null) {
            return false;
        }
        repository.replaceItem(id, item);
        return true;
    }

    public SurvivorSnapshot getSurvivorSnapshot(int id) {
        Survivor survivor = repository.findSurvivor(id);
        return survivor == null ? null : SurvivorSnapshot.from(id, survivor);
    }

    public List<SurvivorSnapshot> listSurvivors(String name, Boolean alive) {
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

    public Map<Integer, Item> getAllItemsWithIds() {
        return repository.items();
    }

    public Map<Integer, Item> getItemsByTypeWithIds(String type) {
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
