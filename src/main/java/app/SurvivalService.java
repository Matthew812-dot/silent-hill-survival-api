package app;

import java.util.ArrayList;
import java.util.Collection;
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
        List<Integer> inventory = repository.inventory(survivorId);
        if (survivor == null || item == null || !inventory.contains(itemId)) {
            return false;
        }
        item.use(survivor);
        inventory.remove(Integer.valueOf(itemId));
        repository.removeItem(itemId);
        return true;
    }

    public synchronized boolean addItemToInventory(int survivorId, int itemId) {
        List<Integer> inventory = repository.inventory(survivorId);
        if (inventory == null || repository.findItem(itemId) == null) {
            return false;
        }
        for (List<Integer> existing : repository.inventories()) {
            if (existing.contains(itemId)) {
                return false;
            }
        }
        inventory.add(itemId);
        return true;
    }

    public synchronized Item getItem(int id) {
        return repository.findItem(id);
    }

    public synchronized Survivor getSurvivor(int id) {
        return repository.findSurvivor(id);
    }

    public synchronized int countAliveSurvivors() {
        return getAliveSurvivors().size();
    }

    public synchronized boolean deleteItem(int id) {
        for (List<Integer> inventory : repository.inventories()) {
            inventory.remove(Integer.valueOf(id));
        }
        return repository.removeItem(id);
    }

    public synchronized boolean deleteSurvivor(int id) {
        List<Integer> inventory = repository.inventory(id);
        if (inventory == null) {
            return false;
        }
        for (int itemId : inventory) {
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

    public synchronized boolean useItem(int survivorId, Item item) {
        Survivor survivor = repository.findSurvivor(survivorId);
        if (survivor == null || item == null) {
            return false;
        }
        item.use(survivor);
        return true;
    }

    public synchronized Collection<Survivor> getAllSurvivors() {
        return new ArrayList<>(repository.survivors().values());
    }

    public synchronized Collection<Survivor> findSurvivorsByName(String name) {
        return new ArrayList<>(filterSurvivorsWithIds(name, null).values());
    }

    public synchronized Collection<Survivor> getAliveSurvivors() {
        return new ArrayList<>(filterSurvivorsWithIds(null, true).values());
    }

    synchronized SurvivorSnapshot getSurvivorSnapshot(int id) {
        Survivor survivor = repository.findSurvivor(id);
        return survivor == null ? null : SurvivorSnapshot.from(id, survivor);
    }

    synchronized List<SurvivorSnapshot> listSurvivors(String name, Boolean alive) {
        return filterSurvivorsWithIds(name, alive).entrySet().stream()
                .map(entry -> SurvivorSnapshot.from(entry.getKey(), entry.getValue()))
                .toList();
    }

    private Map<Integer, Survivor> filterSurvivorsWithIds(String name, Boolean alive) {
        Map<Integer, Survivor> result = new LinkedHashMap<>();
        String search = name == null ? null : name.toLowerCase(Locale.ROOT);
        for (var entry : repository.survivors().entrySet()) {
            Survivor survivor = entry.getValue();
            boolean isAlive = survivor.getHealth() > 0;
            boolean matchesAlive = alive == null || isAlive == alive;
            boolean matchesName = search == null
                    || survivor.getName().toLowerCase(Locale.ROOT).contains(search);
            if (matchesAlive && matchesName) {
                result.put(entry.getKey(), survivor);
            }
        }
        return result;
    }

    public synchronized Collection<Item> getAllItems() {
        return new ArrayList<>(getAllItemsWithIds().values());
    }

    synchronized Map<Integer, Item> getAllItemsWithIds() {
        return repository.items();
    }

    public synchronized Collection<Item> getItemsByType(String type) {
        return new ArrayList<>(getItemsByTypeWithIds(type).values());
    }

    synchronized Map<Integer, Item> getItemsByTypeWithIds(String type) {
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
