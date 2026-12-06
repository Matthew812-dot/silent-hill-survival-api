package app.repository;

import java.util.List;

import app.model.Item;
import app.model.Survivor;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
public class DatabaseSurvivalRepository implements SurvivalRepository {
    private final SurvivorJpaRepository survivors;
    private final ItemJpaRepository items;

    public DatabaseSurvivalRepository(SurvivorJpaRepository survivors, ItemJpaRepository items) {
        this.survivors = survivors;
        this.items = items;
    }

    public int addSurvivor(Survivor survivor) {
        return survivors.save(survivor).getId();
    }

    public int addItem(Item item) {
        return items.save(new StoredItem(item)).id();
    }

    public Survivor findSurvivor(int id) {
        return survivors.findById(id).orElse(null);
    }

    public Item findItem(int id) {
        return items.findById(id).map(StoredItem::item).orElse(null);
    }

    public Survivor lockSurvivor(int id) {
        return survivors.lock(id);
    }

    public Item lockItem(int id) {
        StoredItem stored = items.lock(id);
        return stored == null ? null : stored.item();
    }

    public Map<Integer, Survivor> survivors() {
        Map<Integer, Survivor> result = new LinkedHashMap<>();
        survivors.findAll(Sort.by("id")).forEach(s -> result.put(s.getId(), s));
        return result;
    }

    public Map<Integer, Item> items() {
        Map<Integer, Item> result = new LinkedHashMap<>();
        items.findAll(Sort.by("id")).forEach(i -> result.put(i.id(), i.item()));
        return result;
    }

    public boolean inventoryContains(int survivorId, int itemId) {
        Survivor owner = items.getReferenceById(itemId).owner();
        return owner != null && owner.getId() == survivorId;
    }

    public boolean isItemAssigned(int itemId) {
        return items.getReferenceById(itemId).owner() != null;
    }

    public void addToInventory(int survivorId, int itemId) {
        items.getReferenceById(itemId).assign(survivors.getReferenceById(survivorId));
    }

    public void unassignItem(int survivorId, int itemId) {
        items.getReferenceById(itemId).assign(null);
    }

    public List<ItemOwnerView> listWithOwners() {
        return items.listWithOwners();
    }

    public void replaceItem(int id, Item item) {
        items.getReferenceById(id).setItem(item);
    }

    public boolean removeItem(int id) {
        StoredItem item = items.lock(id);
        if (item == null) {
            return false;
        }
        items.delete(item);
        return true;
    }

    public void removeSurvivor(int id) {
        survivors.deleteById(id);
    }
}
