package com.example.wowflipper.snapshot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SnapshotImportIntegrationTests {
  private static final Path EXPORT_FILE = Path.of(System.getProperty("java.io.tmpdir"),
      "wowflipper-export-integration.lua");

  @Container
  @ServiceConnection
  static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

  @LocalServerPort
  int port;

  @Autowired
  JdbcTemplate jdbc;

  private final HttpClient http = HttpClient.newHttpClient();

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("wowflipper.export.path", EXPORT_FILE::toString);
    registry.add("wowflipper.market.stale-after", () -> "PT87600H");
  }

  @BeforeAll
  static void createExport() throws IOException {
    try (var stream = SnapshotImportIntegrationTests.class.getResourceAsStream("/fixtures/WoWFlipper.lua")) {
      assertNotNull(stream, "fixture should be on the test classpath");
      Files.write(EXPORT_FILE, stream.readAllBytes());
    }
  }

  @AfterAll
  static void removeExport() throws IOException {
    Files.deleteIfExists(EXPORT_FILE);
  }

  @Test
  void importsOnceAndKeepsLastGoodSnapshotOnInvalidFile() throws IOException {
    HttpResponse<String> first = sync();
    assertEquals(200, first.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(first.body().contains("\"status\":\"imported\""));

    HttpResponse<String> duplicate = sync();
    assertEquals(200, duplicate.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(duplicate.body().contains("\"status\":\"unchanged\""));

    HttpResponse<String> latest = get("/api/snapshots/latest");
    org.junit.jupiter.api.Assertions.assertTrue(latest.body().contains("\"status\":\"ready\""));
    org.junit.jupiter.api.Assertions.assertTrue(latest.body().contains("FixtureRealm:16001:1796515200:1"));
    org.junit.jupiter.api.Assertions.assertTrue(latest.body().contains("\"insufficientHistoryItemCount\":"));

    HttpResponse<String> market = get("/api/items?size=20");
    assertEquals(200, market.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(market.body().contains("\"total\":6"));
    org.junit.jupiter.api.Assertions.assertTrue(market.body().contains("Copper Ore"));
    org.junit.jupiter.api.Assertions.assertTrue(market.body().contains("Thunderfury"));

    // given: a substring that occurs inside the item name
    // when: the market search is filtered by that substring
    HttpResponse<String> substringSearch = get("/api/items?q=opper");
    // then: the matching item is returned and unrelated items are excluded
    assertEquals(200, substringSearch.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(substringSearch.body().contains("\"total\":1"));
    org.junit.jupiter.api.Assertions.assertTrue(substringSearch.body().contains("Copper Ore"));
    org.junit.jupiter.api.Assertions.assertFalse(substringSearch.body().contains("Thunderfury"));

    HttpResponse<String> history = get("/api/items/2770/history");
    assertEquals(200, history.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(history.body().contains("2026-12-05"));

    HttpResponse<String> flips = get("/api/flips?size=25");
    assertEquals(200, flips.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(flips.body().contains("\"itemKey\":\"2770\""));
    org.junit.jupiter.api.Assertions.assertTrue(flips.body().contains("\"total\":1"));
    org.junit.jupiter.api.Assertions.assertTrue(flips.body().contains("\"totalExpectedProfitCopper\":1310"));

    // given: the imported snapshot contains Buyout quantities grouped by unit price
    // when: a budget plan is requested for one gold
    HttpResponse<String> budgetPlan = get("/api/flips/budget-plan?budgetCopper=10000");
    // then: it recommends one affordable unit and reports the observed price-level quantity
    assertEquals(200, budgetPlan.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(budgetPlan.body().contains("\"investedCopper\":8000"));
    org.junit.jupiter.api.Assertions.assertTrue(budgetPlan.body().contains("\"remainingCopper\":2000"));
    org.junit.jupiter.api.Assertions.assertTrue(budgetPlan.body().contains("\"expectedProfitCopper\":1310"));
    org.junit.jupiter.api.Assertions.assertTrue(budgetPlan.body().contains("\"quantityAtPrice\":20"));
    org.junit.jupiter.api.Assertions.assertEquals(2,
        jdbc.queryForObject("select count(*) from snapshot_buyout_price_level", Integer.class));

    HttpResponse<String> professions = get("/api/crafting/professions");
    assertEquals(200, professions.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(professions.body().contains("Blacksmithing"));
    HttpResponse<String> crafting = get("/api/crafting/flips?professionIds=164&size=25");
    assertEquals(200, crafting.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(crafting.body().contains("Sample Blade"));

    // given: a second variant is stored beside the existing item in the same snapshot
    String snapshotId = "FixtureRealm:16001:1796515200:1";
    jdbc.update("""
        insert into snapshot_item (snapshot_id, item_key, item_id, item_name, class_id, class_name,
          subclass_id, subclass_name, quality, unit_price_copper, available_quantity, buyout_price_copper)
        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """, snapshotId, "g:19019:45", 19019, "Thunderfury variant 45", 2, "Weapon",
        7, "One-Handed Swords", 5, 980_000_000L, 2, 980_000_000L);

    // when: the market is requested in grouped mode
    HttpResponse<String> groupedMarket = get("/api/item-groups?size=20");
    // then: pagination counts base items while the group keeps both full variant keys
    assertEquals(200, groupedMarket.statusCode());
    org.junit.jupiter.api.Assertions.assertTrue(groupedMarket.body().contains("\"total\":6"));
    org.junit.jupiter.api.Assertions.assertTrue(groupedMarket.body().contains("\"itemId\":19019"));
    org.junit.jupiter.api.Assertions.assertTrue(groupedMarket.body().contains("\"itemKey\":\"g:19019:45\""));
    org.junit.jupiter.api.Assertions.assertTrue(groupedMarket.body().contains("\"itemKey\":\"i:19019:0:0:0:0:0:0:0:0:0:0\""));

    Files.writeString(EXPORT_FILE, "WOWFLIPPER_EXPORT = os.execute('invalid')");
    HttpResponse<String> invalid = sync();
    assertEquals(422, invalid.statusCode());

    HttpResponse<String> stillLatest = get("/api/snapshots/latest");
    org.junit.jupiter.api.Assertions.assertTrue(stillLatest.body().contains("FixtureRealm:16001:1796515200:1"));
  }

  private HttpResponse<String> sync() throws IOException {
    return send(HttpRequest.newBuilder(URI.create(url("/api/snapshots/sync")))
        .POST(HttpRequest.BodyPublishers.noBody()).build());
  }

  private HttpResponse<String> get(String path) throws IOException {
    return send(HttpRequest.newBuilder(URI.create(url(path))).GET().build());
  }

  private HttpResponse<String> send(HttpRequest request) throws IOException {
    try {
      return http.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IOException("HTTP test request interrupted", exception);
    }
  }

  private String url(String path) {
    return "http://127.0.0.1:" + port + path;
  }
}
