package app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static app.SurvivalService.SprintResult.*;
import static org.junit.jupiter.api.Assertions.*;

class SurvivalServiceTest {
    private SurvivalService service;

    @BeforeEach
    void setUp() {
        service = new SurvivalService(new SurvivalRepository());
    }

    @Test
    void createsSurvivorsWithDistinctIdsAndFullStats() {
        int first = service.createSurvivor("James");
        int second = service.createSurvivor("Heather");

        assertNotEquals(first, second);
        assertEquals("James", service.getSurvivor(first).getName());
        assertEquals(100, service.getSurvivor(first).getHealth());
        assertEquals(100, service.getSurvivor(first).getStamina());
        assertEquals(2, service.getAllSurvivors().size());
    }

    @Test
    void renamesSurvivorAndRejectsBlankName() {
        int id = service.createSurvivor("James");

        assertTrue(service.updateSurvivor(id, "James Mason"));
        assertFalse(service.updateSurvivor(id, " "));
        assertFalse(service.updateSurvivor(999, "Missing"));
        assertEquals("James Mason", service.getSurvivor(id).getName());
    }

    @Test
    void damageStopsAtZeroAndMissingSurvivorIsRejected() {
        int id = service.createSurvivor("Heather");

        assertFalse(service.damageSurvivor(999, 10));
        assertTrue(service.damageSurvivor(id, 55));
        assertEquals(45, service.getSurvivor(id).getHealth());
        assertTrue(service.damageSurvivor(id, Integer.MAX_VALUE));
        assertEquals(0, service.getSurvivor(id).getHealth());
    }

    @Test
    void combinesNameAndAliveFiltersAndKeepsIds() {
        int james = service.createSurvivor("James");
        int heather = service.createSurvivor("Heather");
        service.createSurvivor("Harry");
        service.damageSurvivor(heather, 100);

        assertEquals(2, service.countAliveSurvivors());
        assertEquals(1, service.findSurvivorsByName("HEATH").size());
        assertEquals(java.util.Set.of(heather), service.filterSurvivorsWithIds("HEATH", false).keySet());
        assertTrue(service.filterSurvivorsWithIds("heath", true).isEmpty());
        assertTrue(service.filterSurvivorsWithIds(null, true).containsKey(james));
    }

    @Test
    void sprintSpendsFortyAndInsufficientStaminaLeavesStateIntact() {
        int id = service.createSurvivor("James");

        assertEquals(SUCCESS, service.sprintSurvivor(id));
        assertEquals(60, service.getSurvivor(id).getStamina());
        assertEquals(SUCCESS, service.sprintSurvivor(id));
        assertEquals(CANNOT_SPRINT, service.sprintSurvivor(id));
        assertEquals(20, service.getSurvivor(id).getStamina());
    }

    @Test
    void sprintAllowsExactlyFortyAndRejectsDeadOrMissingSurvivor() {
        int id = service.createSurvivor("James");
        service.sprintSurvivor(id);
        service.sprintSurvivor(id);
        service.getSurvivor(id).restoreStamina(20);

        assertEquals(SUCCESS, service.sprintSurvivor(id));
        assertEquals(0, service.getSurvivor(id).getStamina());
        service.getSurvivor(id).restoreStamina(100);
        service.damageSurvivor(id, 100);
        assertEquals(CANNOT_SPRINT, service.sprintSurvivor(id));
        assertEquals(100, service.getSurvivor(id).getStamina());
        assertEquals(SURVIVOR_NOT_FOUND, service.sprintSurvivor(999));
    }

    @Test
    void energyDrinkRestoresThirtyAndIsConsumed() {
        int id = service.createSurvivor("James");
        int drink = service.createItem(new EnergyDrink());
        service.sprintSurvivor(id);

        assertTrue(service.addItemToInventory(id, drink));
        assertTrue(service.useInventoryItem(id, drink));
        assertEquals(90, service.getSurvivor(id).getStamina());
        assertNull(service.getItem(drink));
        assertFalse(service.useInventoryItem(id, drink));
        assertEquals(90, service.getSurvivor(id).getStamina());
    }

    @Test
    void medkitRestoresHealthAndCapsItAtOneHundred() {
        int id = service.createSurvivor("Heather");
        int first = service.createItem(new Medkit());
        int second = service.createItem(new Medkit());
        service.damageSurvivor(id, 45);

        assertTrue(service.addItemToInventory(id, first));
        assertTrue(service.useInventoryItem(id, first));
        assertEquals(95, service.getSurvivor(id).getHealth());
        assertTrue(service.addItemToInventory(id, second));
        assertTrue(service.useInventoryItem(id, second));
        assertEquals(100, service.getSurvivor(id).getHealth());
        assertEquals(100, service.getSurvivor(id).getStamina());
    }

    @Test
    void energyDrinkCannotExceedMaximumStamina() {
        int id = service.createSurvivor("James");
        service.sprintSurvivor(id);
        service.getSurvivor(id).restoreStamina(25);
        int drink = service.createItem(new EnergyDrink());

        assertTrue(service.addItemToInventory(id, drink));
        assertTrue(service.useInventoryItem(id, drink));
        assertEquals(100, service.getSurvivor(id).getStamina());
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
        assertTrue(service.getItemsByType("medkit").isEmpty());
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
        assertNull(service.getSurvivor(owner));
        assertNull(service.getItem(owned));
        assertNotNull(service.getItem(kept));
        assertTrue(service.useInventoryItem(other, kept));
    }
}
