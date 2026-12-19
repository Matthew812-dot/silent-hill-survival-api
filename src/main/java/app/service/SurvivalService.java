package app.service;

import app.model.Item;
import app.model.Survivor;
import app.repository.SurvivalRepository;
import app.repository.ItemOwnerView;

import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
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
        repository.removeLockedItem(itemId);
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
        repository.unassignItem(itemId);
        return true;
    }

    @Transactional(readOnly = true)
    public List<ItemOwnerView> listItemsWithOwners() {
        return repository.listWithOwners();
    }

    public Item getItem(int id) {
        return repository.findItem(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public boolean deleteForModeration(int id) {
        return repository.deleteForModeration(id);
    }

    public boolean deleteItem(int id) {
        if (repository.lockItem(id) == null) {
            return false;
        }
        repository.removeLockedItem(id);
        return true;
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
        return repository.survivors(name, alive).entrySet().stream()
                .map(entry -> SurvivorSnapshot.from(entry.getKey(), entry.getValue()))
                .toList();
    }

    public Map<Integer, Item> getAllItemsWithIds() {
        return repository.items(null);
    }

    public Map<Integer, Item> getItemsByTypeWithIds(String type) {
        return repository.items(type);
    }
}
