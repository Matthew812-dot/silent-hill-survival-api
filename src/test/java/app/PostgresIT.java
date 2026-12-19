package app;

import app.model.Medkit;
import app.service.SurvivalService;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"spring.jpa.properties.hibernate.generate_statistics=true",
        "ADMIN_PASSWORD=local-test-admin"})
class PostgresIT {
    static final PostgreSQLContainer database = new PostgreSQLContainer("postgres:18");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        database.start();
        registry.add("spring.datasource.url", database::getJdbcUrl);
        registry.add("spring.datasource.username", database::getUsername);
        registry.add("spring.datasource.password", database::getPassword);
    }

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, java.util.List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @AfterAll
    static void stopDatabase() {
        database.stop();
    }

    @Autowired SurvivalService service;
    @Autowired JdbcTemplate sql;
    @Autowired EntityManagerFactory factory;

    @Test
    void listsFortyOwnedItemsAndAnUnassignedItemWithOneStatement() {
        int first = service.createSurvivor("James");
        int lastItem = 0;
        for (int i = 0; i < 40; i++) {
            int owner = i == 0 ? first : service.createSurvivor("Owner " + i);
            lastItem = service.createItem(new Medkit());
            assertTrue(service.addItemToInventory(owner, lastItem));
        }
        int unassigned = service.createItem(new Medkit());
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var rows = service.listItemsWithOwners();
        assertEquals(1, stats.getPrepareStatementCount());
        int last = lastItem;
        assertTrue(rows.stream().anyMatch(i -> i.id() == last && "Owner 39".equals(i.ownerName())));
        assertTrue(rows.stream().anyMatch(i -> i.id() == unassigned && i.ownerId() == null));
        assertEquals(40, rows.stream().filter(i -> i.ownerId() != null && i.ownerId() >= first).count());
    }

    @Test
    void filtersAreAppliedBeforeEntitiesAreLoaded() {
        int wanted = service.createSurvivor("Audit_%");
        service.createSurvivor("AuditXY");
        service.damageSurvivor(wanted, 100);
        int drink = service.createItem(new app.model.EnergyDrink());
        service.createItem(new Medkit());
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var rows = service.listSurvivors("DIT_%", false);
        assertEquals(1, rows.size());
        assertEquals(wanted, rows.getFirst().id());
        assertEquals(1, stats.getEntityLoadCount());
        stats.clear();
        assertTrue(service.getItemsByTypeWithIds("ENERGYDRINK").containsKey(drink));
        assertEquals(1, stats.getEntityLoadCount());
    }

    @Test
    void databaseErrorWhileConsumingRollsBackHealingAndKeepsOwnership() {
        int owner = service.createSurvivor("Heather");
        int item = service.createItem(new Medkit());
        service.damageSurvivor(owner, 70);
        assertTrue(service.addItemToInventory(owner, item));
        sql.execute("create table retained_item (id integer primary key references inventory_item(id))");
        sql.update("insert into retained_item values (?)", item);
        try {
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                    () -> service.useInventoryItem(owner, item));
            assertEquals(30, service.getSurvivorSnapshot(owner).health());
            assertEquals(owner, sql.queryForObject("select owner_id from inventory_item where id = ?",
                    Integer.class, item));
        } finally {
            sql.execute("drop table retained_item");
        }
        assertTrue(service.useInventoryItem(owner, item));
        assertEquals(70, service.getSurvivorSnapshot(owner).health());
        assertNull(service.getItem(item));
    }

    @Test
    void upgradePreservesExistingResourcesAndEnforcesOwnership() {
        var config = Flyway.configure().dataSource(database.getJdbcUrl(), database.getUsername(),
                database.getPassword()).schemas("upgrade_test");
        config.target("1").load().migrate();
        int owner = sql.queryForObject("""
                insert into upgrade_test.survivor(name, health, stamina) values ('Harry', 31, 60)
                returning id
                """, Integer.class);
        int item = sql.queryForObject("""
                insert into upgrade_test.inventory_item(kind) values ('Medkit') returning id
                """, Integer.class);
        config.target("2").load().migrate();
        sql.update("update upgrade_test.inventory_item set owner_id = ? where id = ?", owner, item);
        config.target("latest").load().migrate();
        assertEquals("admin", sql.queryForObject("select account_login from upgrade_test.survivor where id = ?",
                String.class, owner));
        assertEquals("admin", sql.queryForObject("select account_login from upgrade_test.inventory_item where id = ?",
                String.class, item));
        assertEquals(31, sql.queryForObject("select health from upgrade_test.survivor where id = ?",
                Integer.class, owner));
        assertEquals(owner, sql.queryForObject("select owner_id from upgrade_test.inventory_item where id = ?",
                Integer.class, item));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () ->
                sql.update("update upgrade_test.inventory_item set owner_id = -1 where id = ?", item));
        sql.update("insert into upgrade_test.app_account values ('other', 'unused', 'USER')");
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () ->
                sql.update("update upgrade_test.inventory_item set account_login = 'other' where id = ?", item));
        sql.update("delete from upgrade_test.survivor where id = ?", owner);
        assertEquals(0, sql.queryForObject("select count(*) from upgrade_test.inventory_item where id = ?",
                Integer.class, item));
    }
}
