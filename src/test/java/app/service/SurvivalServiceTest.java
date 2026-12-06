package app.service;

import app.model.EnergyDrink;
import app.model.Medkit;
import app.repository.MemoryRepository;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static app.service.SurvivalService.SprintResult.*;
import static org.junit.jupiter.api.Assertions.*;

class SurvivalServiceTest {
    private SurvivalService service;

    @BeforeEach
    void setUp() {
        service = new SurvivalService(new MemoryRepository());
    }

    @Test
    void createsSurvivorsWithDistinctIdsAndFullStats() {
        int first = service.createSurvivor("James");
        int second = service.createSurvivor("Heather");

        assertNotEquals(first, second);
        assertEquals("James", service.getSurvivorSnapshot(first).name());
        assertEquals(100, service.getSurvivorSnapshot(first).health());
        assertEquals(100, service.getSurvivorSnapshot(first).stamina());
        assertEquals(2, service.listSurvivors(null, null).size());
    }

    @Test
    void renamesSurvivorAndRejectsBlankName() {
        int id = service.createSurvivor("James");

        assertTrue(service.updateSurvivor(id, "James Mason"));
        assertFalse(service.updateSurvivor(id, " "));
        assertFalse(service.updateSurvivor(999, "Missing"));
        assertEquals("James Mason", service.getSurvivorSnapshot(id).name());
    }

    @Test
    void damageStopsAtZeroAndMissingSurvivorIsRejected() {
        int id = service.createSurvivor("Heather");

        assertFalse(service.damageSurvivor(999, 10));
        assertTrue(service.damageSurvivor(id, 55));
        assertEquals(45, service.getSurvivorSnapshot(id).health());
        assertTrue(service.damageSurvivor(id, Integer.MAX_VALUE));
        assertEquals(0, service.getSurvivorSnapshot(id).health());
    }

    @Test
    void combinesNameAndAliveFiltersAndKeepsIds() {
        int james = service.createSurvivor("James");
        int heather = service.createSurvivor("Heather");
        service.createSurvivor("Harry");
        service.damageSurvivor(heather, 100);

        assertEquals(2, service.listSurvivors(null, true).size());
        assertEquals(1, service.listSurvivors("HEATH", null).size());
        assertEquals(List.of(heather), service.listSurvivors("HEATH", false).stream().map(SurvivorSnapshot::id).toList());
        assertTrue(service.listSurvivors("heath", true).isEmpty());
        assertTrue(service.listSurvivors(null, true).stream().anyMatch(survivor -> survivor.id() == james));
    }

    @Test
    void snapshotsKeepTheStateAtTheTimeOfFiltering() {
        int id = service.createSurvivor("James");
        SurvivorSnapshot fromList = service.listSurvivors(null, true).getFirst();
        SurvivorSnapshot fromDetail = service.getSurvivorSnapshot(id);

        service.sprintSurvivor(id);
        service.damageSurvivor(id, 100);
        service.updateSurvivor(id, "James Mason");

        assertEquals(new SurvivorSnapshot(id, "James", 100, 100), fromList);
        assertEquals(fromList, fromDetail);
        assertTrue(service.listSurvivors(null, true).isEmpty());
        assertEquals(new SurvivorSnapshot(id, "James Mason", 0, 60), service.listSurvivors(null, false).getFirst());
    }

    @Test
    void sprintSpendsFortyAndInsufficientStaminaLeavesStateIntact() {
        int id = service.createSurvivor("James");

        assertEquals(SUCCESS, service.sprintSurvivor(id));
        assertEquals(60, service.getSurvivorSnapshot(id).stamina());
        assertEquals(SUCCESS, service.sprintSurvivor(id));
        assertEquals(CANNOT_SPRINT, service.sprintSurvivor(id));
        assertEquals(20, service.getSurvivorSnapshot(id).stamina());
    }

    @Test
    void sprintAllowsExactlyFortyAndRejectsDeadOrMissingSurvivor() {
        int id = service.createSurvivor("James");
        assertEquals(SUCCESS, service.sprintSurvivor(id));
        assertEquals(SUCCESS, service.sprintSurvivor(id));
        useEnergyDrink(id);
        assertEquals(SUCCESS, service.sprintSurvivor(id));
        useEnergyDrink(id);

        assertEquals(40, service.getSurvivorSnapshot(id).stamina());
        assertEquals(SUCCESS, service.sprintSurvivor(id));
        assertEquals(0, service.getSurvivorSnapshot(id).stamina());

        int dead = service.createSurvivor("Heather");
        service.damageSurvivor(dead, 100);
        assertEquals(CANNOT_SPRINT, service.sprintSurvivor(dead));
        assertEquals(100, service.getSurvivorSnapshot(dead).stamina());
        assertEquals(SURVIVOR_NOT_FOUND, service.sprintSurvivor(999));
    }

    @Test
    void energyDrinkRestoresThirtyAndIsConsumed() {
        int id = service.createSurvivor("James");
        int drink = service.createItem(new EnergyDrink());
        service.sprintSurvivor(id);

        assertTrue(service.addItemToInventory(id, drink));
        assertTrue(service.useInventoryItem(id, drink));
        assertEquals(90, service.getSurvivorSnapshot(id).stamina());
        assertNull(service.getItem(drink));
        assertFalse(service.useInventoryItem(id, drink));
        assertEquals(90, service.getSurvivorSnapshot(id).stamina());
    }

    @Test
    void medkitRestoresHealthAndCapsItAtOneHundred() {
        int id = service.createSurvivor("Heather");
        int first = service.createItem(new Medkit());
        int second = service.createItem(new Medkit());
        service.damageSurvivor(id, 45);

        assertTrue(service.addItemToInventory(id, first));
        assertTrue(service.useInventoryItem(id, first));
        assertEquals(95, service.getSurvivorSnapshot(id).health());
        assertTrue(service.addItemToInventory(id, second));
        assertTrue(service.useInventoryItem(id, second));
        assertEquals(100, service.getSurvivorSnapshot(id).health());
        assertEquals(100, service.getSurvivorSnapshot(id).stamina());
    }

    @Test
    void energyDrinkCannotExceedMaximumStamina() {
        int id = service.createSurvivor("James");
        assertEquals(SUCCESS, service.sprintSurvivor(id));
        useEnergyDrink(id);
        assertEquals(90, service.getSurvivorSnapshot(id).stamina());

        useEnergyDrink(id);
        assertEquals(100, service.getSurvivorSnapshot(id).stamina());
    }

    @Test
    void droppedItemCanBeAssignedToAnotherSurvivor() {
        int first = service.createSurvivor("James");
        int second = service.createSurvivor("Heather");
        int item = service.createItem(new Medkit());
        assertTrue(service.addItemToInventory(first, item));
        assertFalse(service.dropItem(second, item));
        assertTrue(service.dropItem(first, item));
        assertNull(service.listItemsWithOwners().getFirst().ownerId());
        assertTrue(service.addItemToInventory(second, item));
        assertEquals("Heather", service.listItemsWithOwners().getFirst().ownerName());
    }

    private void useEnergyDrink(int survivorId) {
        int drink = service.createItem(new EnergyDrink());
        assertTrue(service.addItemToInventory(survivorId, drink));
        assertTrue(service.useInventoryItem(survivorId, drink));
    }

    @Test
    void inventoryRejectsInvalidIdsDuplicateAssignmentAndUseByAnotherSurvivor() {
        int owner = service.createSurvivor("James");
        int other = service.createSurvivor("Heather");
        int item = service.createItem(new Medkit());

        assertFalse(service.addItemToInventory(999, item));
        assertFalse(service.addItemToInventory(owner, 999));
        assertFalse(service.useInventoryItem(999, item));
        assertTrue(service.addItemToInventory(owner, item));
        assertFalse(service.addItemToInventory(owner, item));
        assertFalse(service.addItemToInventory(other, item));
        assertFalse(service.useInventoryItem(other, item));
        assertNotNull(service.getItem(item));
        assertTrue(service.useInventoryItem(owner, item));
    }

    @Test
    void itemUpdateKeepsIdAndChangesTypeFilter() {
        int id = service.createItem(new Medkit());

        assertTrue(service.getItemsByTypeWithIds("MEDKIT").containsKey(id));
        assertFalse(service.updateItem(999, new EnergyDrink()));
        assertFalse(service.updateItem(id, null));
        assertTrue(service.updateItem(id, new EnergyDrink()));
        assertInstanceOf(EnergyDrink.class, service.getItem(id));
        assertTrue(service.getItemsByTypeWithIds("medkit").isEmpty());
        assertTrue(service.getItemsByTypeWithIds("energyDrink").containsKey(id));
    }

    @Test
    void deletingItemStopsItFromBeingUsed() {
        int id = service.createSurvivor("James");
        int item = service.createItem(new Medkit());
        assertTrue(service.addItemToInventory(id, item));

        assertTrue(service.deleteItem(item));
        assertNull(service.getItem(item));
        assertFalse(service.useInventoryItem(id, item));
        assertFalse(service.deleteItem(item));
    }

    @Test
    void deletingSurvivorRemovesOnlyTheirInventory() {
        int owner = service.createSurvivor("James");
        int other = service.createSurvivor("Heather");
        int owned = service.createItem(new Medkit());
        int kept = service.createItem(new EnergyDrink());

        assertTrue(service.addItemToInventory(owner, owned));
        assertTrue(service.addItemToInventory(other, kept));
        assertTrue(service.deleteSurvivor(owner));
        assertFalse(service.deleteSurvivor(owner));
        assertNull(service.getSurvivorSnapshot(owner));
        assertNull(service.getItem(owned));
        assertNotNull(service.getItem(kept));
        assertTrue(service.useInventoryItem(other, kept));
    }
}
