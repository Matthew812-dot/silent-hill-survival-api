package app;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "ADMIN_PASSWORD=test-admin-987")
class AccessIT {
    private static final PostgreSQLContainer database = new PostgreSQLContainer("postgres:18");
    private static final HttpClient client = HttpClient.newHttpClient();
    private static final String ADMIN = "admin:test-admin-987";
    private final JsonMapper json = JsonMapper.builder().build();

    @LocalServerPort
    int port;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        database.start();
        registry.add("spring.datasource.url", database::getJdbcUrl);
        registry.add("spring.datasource.username", database::getUsername);
        registry.add("spring.datasource.password", database::getPassword);
    }

    @AfterAll
    static void stop() {
        client.close();
        database.stop();
    }

    private HttpRequest request(String credentials, String method, String path, String body) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json");
        if (credentials != null) {
            String basic = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + basic);
        }
        return builder.method(method, HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private String check(int expected, String credentials, String method, String path, String body) throws Exception {
        var response = client.send(request(credentials, method, path, body), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), method + " " + path + " " + response.body());
        return response.body();
    }

    private String register(String login) throws Exception {
        String body = """
                {"login":"%s","password":"testing-123456"}
                """.formatted(login);
        check(201, null, "POST", "/register", body);
        return login + ":testing-123456";
    }

    private int create(String credentials, String path, String body) throws Exception {
        return json.readTree(check(201, credentials, "POST", path, body)).get("id").asInt();
    }

    @Test
    void rejectsAnonymousRequestsRoleInjectionAndUnauthorizedModeration() throws Exception {
        check(401, null, "GET", "/survivors", "");
        check(401, null, "DELETE", "/admin/items/1", "");
        check(400, null, "POST", "/register",
                "{\"login\":\"mod\",\"password\":\"testing-123456\",\"role\":\"ADMIN\"}");
        String user = register("mod");
        check(401, "mod:wrong-password", "GET", "/items", "");
        check(403, user, "GET", "/admin/accounts", "");
        String accounts = check(200, ADMIN, "GET", "/admin/accounts", "");
        assertTrue(accounts.contains("\"mod\""));
        assertFalse(accounts.contains("password"));
        int item = create(user, "/items", "{\"type\":\"medkit\"}");
        String path = "/items/" + item;
        String before = check(200, user, "GET", path, "");
        check(403, user, "DELETE", "/admin" + path, "");
        assertEquals(before, check(200, user, "GET", path, ""));
        check(204, ADMIN, "DELETE", "/admin" + path, "");
        check(404, user, "GET", path, "");
    }

    @Test
    void foreignResourcesCannotBeReadChangedOrLinked() throws Exception {
        String alice = register("Alice");
        String bob = register("bob");
        int survivor = create(alice, "/survivors", "{\"name\":\"James\"}");
        int other = create(bob, "/survivors", "{\"name\":\"Harry\"}");
        int item = create(alice, "/items", "{\"type\":\"medkit\"}");
        String path = "/survivors/" + survivor;
        String itemPath = "/items/" + item;
        String link = "{\"itemId\":" + item + "}";
        check(409, bob, "POST", "/survivors/" + other + "/inventory", link);
        check(204, alice, "POST", path + "/inventory", link);
        String before = check(200, alice, "GET", path, "");
        String inventory = check(200, alice, "GET", "/items/with-owners", "");
        for (String list : List.of("/survivors?name=jam", "/items", "/items?type=medkit", "/items/with-owners")) {
            assertEquals("[]", check(200, bob, "GET", list, ""));
        }
        check(404, bob, "GET", path, "");
        check(404, bob, "GET", itemPath, "");
        check(404, bob, "PUT", itemPath, "{\"type\":\"energyDrink\"}");
        check(404, bob, "PUT", path, "{\"name\":\"Other\"}");
        check(404, bob, "POST", path + "/damage", "{\"amount\":30}");
        check(404, bob, "POST", path + "/sprint", "");
        check(409, bob, "DELETE", path + "/inventory/" + item, "");
        check(409, bob, "POST", path + "/inventory/" + item + "/use", "");
        check(404, bob, "DELETE", path, "");
        check(404, bob, "DELETE", itemPath, "");
        assertEquals(before, check(200, alice, "GET", path, ""));
        assertEquals(inventory, check(200, alice, "GET", "/items/with-owners", ""));
    }

    private CompletableFuture<Integer> send(HttpRequest request) {
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenApply(HttpResponse::statusCode);
    }

    @Test
    void simultaneousRegistrationsAndInventoryRequestsAreIsolated() throws Exception {
        var registrations = List.of("player", "PLAYER").stream()
                .map(login -> send(request(null, "POST", "/register",
                        "{\"login\":\"" + login + "\",\"password\":\"testing-123456\"}"))).toList();
        assertEquals(List.of(201, 409), registrations.stream().map(CompletableFuture::join).sorted().toList());
        String player = "player:testing-123456";
        String guest = register("guest");
        int survivor = create(player, "/survivors", "{\"name\":\"Heather\"}");
        int item = create(player, "/items", "{\"type\":\"medkit\"}");
        String path = "/survivors/" + survivor;
        check(204, player, "POST", path + "/damage", "{\"amount\":90}");
        check(204, player, "POST", path + "/inventory", "{\"itemId\":" + item + "}");
        String use = path + "/inventory/" + item + "/use";
        var first = send(request(player, "POST", use, ""));
        var foreign = send(request(guest, "POST", use, ""));
        var second = send(request(player, "POST", use, ""));
        assertEquals(409, foreign.join());
        assertEquals(List.of(204, 409), List.of(first.join(), second.join()).stream().sorted().toList());
        assertEquals(50, json.readTree(check(200, player, "GET", path, "")).get("health").asInt());
        check(404, player, "GET", "/items/" + item, "");
    }
}
