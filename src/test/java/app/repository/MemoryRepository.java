package app.repository;

import app.model.Item;
import app.model.Survivor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


public class MemoryRepository implements SurvivalRepository {
    private final Map<Integer, Survivor> survivors = new LinkedHashMap<>();
    private final Map<Integer, Item> items = new LinkedHashMap<>();
    private final Map<Integer, List<Integer>> inventories = new LinkedHashMap<>();
    private int nextSurvivorId = 1;
    private int nextItemId = 1;

    public int addSurvivor(Survivor survivor) {
        int id = nextSurvivorId++;
        survivors.put(id, survivor);
        inventories.put(id, new ArrayList<>());
        return id;
    }

    public int addItem(Item item) {
        int id = nextItemId++;
        items.put(id, item);
        return id;
    }

    public Survivor findSurvivor(int id) {
        return survivors.get(id);
    }

    public Item findItem(int id) {
        return items.get(id);
    }

    public Map<Integer, Survivor> survivors(String name, Boolean alive) {
        Map<Integer, Survivor> result = new LinkedHashMap<>(survivors);
        result.values().removeIf(s -> (alive != null && alive != (s.getHealth() > 0))
                || (name != null && !s.getName().toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))));
        return result;
    }

    public Map<Integer, Item> items(String type) {
        Map<Integer, Item> result = new LinkedHashMap<>(items);
        result.values().removeIf(item -> type != null && !item.getName().equalsIgnoreCase(type));
        return result;
    }

    public Survivor lockSurvivor(int id) { return findSurvivor(id); }

    public Item lockItem(int id) { return findItem(id); }

    public boolean inventoryContains(int survivorId, int itemId) {
        return inventories.getOrDefault(survivorId, List.of()).contains(itemId);
    }

    public boolean isItemAssigned(int itemId) {
        return inventories.values().stream().anyMatch(inventory -> inventory.contains(itemId));
    }

    public void addToInventory(int survivorId, int itemId) {
        inventories.get(survivorId).add(itemId);
    }

    public void unassignItem(int itemId) {
        inventories.values().forEach(inventory -> inventory.remove(Integer.valueOf(itemId)));
    }

    public List<ItemOwnerView> listWithOwners() {
        return items.entrySet().stream().map(entry -> {
            Integer owner = inventories.entrySet().stream()
                    .filter(inventory -> inventory.getValue().contains(entry.getKey()))
                    .map(Map.Entry::getKey).findFirst().orElse(null);
            return new ItemOwnerView(entry.getKey(), entry.getValue().getName(), owner,
                    owner == null ? null : survivors.get(owner).getName());
        }).toList();
    }

    public void replaceItem(int id, Item item) {
        items.put(id, item);
    }

    public boolean deleteForModeration(int id) {
        if (!items.containsKey(id)) {
            return false;
        }
        removeLockedItem(id);
        return true;
    }

    public void removeLockedItem(int id) {
        unassignItem(id);
        items.remove(id);
    }

    public void removeSurvivor(int id) {
        survivors.remove(id);
        inventories.remove(id).forEach(items::remove);
    }
}
