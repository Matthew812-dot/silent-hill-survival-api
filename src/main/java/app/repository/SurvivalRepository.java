package app.repository;

import java.util.List;

import app.model.Item;
import app.model.Survivor;
import java.util.Map;

public interface SurvivalRepository {
    int addSurvivor(Survivor survivor);
    int addItem(Item item);
    Survivor findSurvivor(int id);
    Item findItem(int id);
    Map<Integer, Survivor> survivors(String name, Boolean alive);
    Map<Integer, Item> items(String type);
    Survivor lockSurvivor(int id);
    Item lockItem(int id);
    boolean inventoryContains(int survivorId, int itemId);
    boolean isItemAssigned(int itemId);
    void addToInventory(int survivorId, int itemId);
    void unassignItem(int itemId);
    List<ItemOwnerView> listWithOwners();
    void replaceItem(int id, Item item);
    boolean deleteForModeration(int id);
    void removeLockedItem(int id);
    void removeSurvivor(int id);
}
