package app.repository;

import app.model.Item;
import app.model.Survivor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class SurvivalRepository {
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

    public Map<Integer, Survivor> survivors() {
        return new LinkedHashMap<>(survivors);
    }

    public Map<Integer, Item> items() {
        return new LinkedHashMap<>(items);
    }

    public boolean inventoryContains(int survivorId, int itemId) {
        return inventories.getOrDefault(survivorId, List.of()).contains(itemId);
    }

    public boolean isItemAssigned(int itemId) {
        return inventories.values().stream().anyMatch(inventory -> inventory.contains(itemId));
    }

    public void addToInventory(int survivorId, int itemId) {
        inventories.get(survivorId).add(itemId);
    }

    public void removeFromInventory(int survivorId, int itemId) {
        inventories.get(survivorId).remove(Integer.valueOf(itemId));
    }

    public void removeFromInventories(int itemId) {
        for (List<Integer> inventory : inventories.values()) {
            inventory.remove(Integer.valueOf(itemId));
        }
    }

    public List<Integer> inventoryItemIds(int survivorId) {
        return List.copyOf(inventories.get(survivorId));
    }

    public void replaceItem(int id, Item item) {
        items.put(id, item);
    }

    public boolean removeItem(int id) {
        return items.remove(id) != null;
    }

    public void removeSurvivor(int id) {
        survivors.remove(id);
        inventories.remove(id);
    }
}
