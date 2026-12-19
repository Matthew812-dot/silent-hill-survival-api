package app.repository;

import java.util.List;

import app.model.Item;
import app.model.Survivor;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Repository;

@Repository
public class DatabaseSurvivalRepository implements SurvivalRepository {
    private final SurvivorJpaRepository survivors;
    private final ItemJpaRepository items;

    public DatabaseSurvivalRepository(SurvivorJpaRepository survivors, ItemJpaRepository items) {
        this.survivors = survivors;
        this.items = items;
    }

    private String currentLogin() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AuthenticationCredentialsNotFoundException("Authentication required");
        }
        return authentication.getName();
    }

    public int addSurvivor(Survivor survivor) {
        survivor.assignAccount(currentLogin());
        return survivors.save(survivor).getId();
    }

    public int addItem(Item item) {
        return items.save(new StoredItem(item, currentLogin())).id();
    }

    public Survivor findSurvivor(int id) {
        return survivors.findByIdAndAccountLogin(id, currentLogin());
    }

    public Item findItem(int id) {
        StoredItem stored = items.findByIdAndAccountLogin(id, currentLogin());
        return stored == null ? null : stored.item();
    }

    public Survivor lockSurvivor(int id) {
        return survivors.lock(id, currentLogin());
    }

    public Item lockItem(int id) {
        StoredItem stored = items.lock(id, currentLogin());
        return stored == null ? null : stored.item();
    }

    public Map<Integer, Survivor> survivors(String name, Boolean alive) {
        Map<Integer, Survivor> result = new LinkedHashMap<>();
        if (name != null && name.indexOf(0) >= 0) {
            return result;
        }
        int minHealth = Boolean.TRUE.equals(alive) ? 1 : 0;
        int maxHealth = Boolean.FALSE.equals(alive) ? 0 : 100;
        survivors.search(currentLogin(), name == null ? "" : name, minHealth, maxHealth)
                .forEach(s -> result.put(s.getId(), s));
        return result;
    }

    public Map<Integer, Item> items(String type) {
        Map<Integer, Item> result = new LinkedHashMap<>();
        if (type != null && type.indexOf(0) >= 0) {
            return result;
        }
        var matches = type == null
                ? items.findByAccountLoginOrderById(currentLogin())
                : items.findByAccountLoginAndKindIgnoreCaseOrderById(currentLogin(), type);
        matches.forEach(i -> result.put(i.id(), i.item()));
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

    public void unassignItem(int itemId) {
        items.getReferenceById(itemId).assign(null);
    }

    public List<ItemOwnerView> listWithOwners() {
        return items.listWithOwners(currentLogin());
    }

    public void replaceItem(int id, Item item) {
        items.getReferenceById(id).setItem(item);
    }

    public boolean deleteForModeration(int id) {
        return items.deleteForModeration(id) == 1;
    }

    public void removeLockedItem(int id) {
        items.delete(items.getReferenceById(id));
    }

    public void removeSurvivor(int id) {
        survivors.deleteById(id);
    }
}
