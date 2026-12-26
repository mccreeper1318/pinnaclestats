package io.github.mccreeper1318.pinnaclestats;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class StatsCacheTest {
    @Test
    void singlePlayerRefreshRemovesObsoleteNameMappingAndPreservesOthers(@TempDir Path statsFolder) throws Exception {
        UUID renamedPlayer = UUID.randomUUID();
        UUID otherPlayer = UUID.randomUUID();
        Files.writeString(statsFolder.resolve(renamedPlayer + ".json"), "{\"stats\":{}}\n");
        Files.writeString(statsFolder.resolve(otherPlayer + ".json"), "{\"stats\":{}}\n");

        StatsCache cache = new StatsCache(null, settings(statsFolder, Map.of(
                renamedPlayer.toString(), "OldName",
                otherPlayer.toString(), "OtherPlayer"
        )));
        cache.refreshOne(renamedPlayer.toString());
        cache.refreshOne(otherPlayer.toString());

        assertEquals(2, cache.size());
        assertEquals(renamedPlayer, cache.findByName("OldName").orElseThrow().uuid());
        assertEquals(otherPlayer, cache.findByName("OtherPlayer").orElseThrow().uuid());

        cache.setSettings(settings(statsFolder, Map.of(
                renamedPlayer.toString(), "NewName",
                otherPlayer.toString(), "OtherPlayer"
        )));
        cache.refreshOne(renamedPlayer.toString());

        assertTrue(cache.findByName("OldName").isEmpty());
        assertEquals(renamedPlayer, cache.findByName("NewName").orElseThrow().uuid());
        assertEquals("NewName", cache.findByUuid(renamedPlayer).orElseThrow().name());
        assertEquals(otherPlayer, cache.findByName("OtherPlayer").orElseThrow().uuid());
        assertEquals(2, cache.size());
        assertEquals(2, cache.allProfiles().size());
        assertEquals(1, cache.allProfiles().stream()
                .filter(profile -> profile.uuid().equals(renamedPlayer))
                .count());
    }

    @Test
    void explicitRefreshSnapshotSurvivesReloadAndNextRefreshUsesNewSettings(@TempDir Path statsFolder) throws Exception {
        UUID player = UUID.randomUUID();
        Files.writeString(statsFolder.resolve(player + ".json"), "{\"stats\":{}}\n");

        PluginSettings operationSnapshot = settings(statsFolder, Map.of(player.toString(), "OperationName"));
        PluginSettings reloadedSettings = settings(statsFolder, Map.of(player.toString(), "ReloadedName"));
        StatsCache cache = new StatsCache(null, operationSnapshot);

        // Simulate /pstats reload publishing a new generation while an already-started operation
        // still owns its original immutable snapshot.
        cache.setSettings(reloadedSettings);
        cache.refreshOne(player.toString(), operationSnapshot);

        assertEquals("OperationName", cache.findByUuid(player).orElseThrow().name());
        assertEquals(player, cache.findByName("OperationName").orElseThrow().uuid());
        assertTrue(cache.findByName("ReloadedName").isEmpty());

        // Work that starts after reload uses the newly published settings generation.
        cache.refreshOne(player.toString());

        assertEquals("ReloadedName", cache.findByUuid(player).orElseThrow().name());
        assertEquals(player, cache.findByName("ReloadedName").orElseThrow().uuid());
        assertTrue(cache.findByName("OperationName").isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void parsesAllSupportedVanillaStatisticCategories(@TempDir Path statsFolder) throws Exception {
        UUID player = UUID.randomUUID();
        Files.writeString(statsFolder.resolve(player + ".json"), """
                {
                  "stats": {
                    "minecraft:custom": {
                      "minecraft:play_time": 72000,
                      "minecraft:deaths": 3,
                      "minecraft:mob_kills": 9,
                      "minecraft:player_kills": 2,
                      "minecraft:jump": 42
                    },
                    "minecraft:mined": {"minecraft:stone": 123},
                    "minecraft:killed": {"minecraft:zombie": 8},
                    "minecraft:used": {"minecraft:diamond_pickaxe": 7},
                    "minecraft:crafted": {"minecraft:torch": 64},
                    "minecraft:broken": {"minecraft:diamond_pickaxe": 1},
                    "minecraft:picked_up": {"minecraft:diamond": 5}
                  }
                }
                """);

        StatsCache cache = new StatsCache(null, settings(statsFolder, Map.of(player.toString(), "CategoryTester")));
        cache.refreshOne(player.toString());

        StatsProfile profile = cache.findByUuid(player).orElseThrow();
        Map<String, Object> summary = (Map<String, Object>) profile.data().get("summary");
        assertEquals(3600L, ((Number) summary.get("playtimeSeconds")).longValue());
        assertEquals(3L, ((Number) summary.get("deaths")).longValue());
        assertEquals(9L, ((Number) summary.get("mobKills")).longValue());
        assertEquals(2L, ((Number) summary.get("playerKills")).longValue());
        assertEquals(42L, ((Number) summary.get("jumps")).longValue());

        Map<String, Object> rawTop = (Map<String, Object>) profile.data().get("rawTop");
        assertTopEntry(rawTop, "mined", "minecraft:stone", 123L);
        assertTopEntry(rawTop, "killed", "minecraft:zombie", 8L);
        assertTopEntry(rawTop, "used", "minecraft:diamond_pickaxe", 7L);
        assertTopEntry(rawTop, "crafted", "minecraft:torch", 64L);
        assertTopEntry(rawTop, "broken", "minecraft:diamond_pickaxe", 1L);
        assertTopEntry(rawTop, "pickedUp", "minecraft:diamond", 5L);
    }

    @Test
    void refreshAfterQuitReadsSavedUuidEvenWhenAliasChanges(@TempDir Path statsFolder) throws Exception {
        UUID player = UUID.randomUUID();
        Path file = statsFolder.resolve(player + ".json");
        copyFixture("26.3-representative.json", file);
        StatsCache cache = new StatsCache(null, settings(statsFolder, Map.of(player.toString(), "PreviousAlias")));
        cache.refreshAll();
        assertEquals(3600L, summaryNumber(cache.findByUuid(player).orElseThrow(), "playtimeSeconds"));

        List<Runnable> scheduled = new ArrayList<>();
        List<String> identifiers = new ArrayList<>();
        DeferredQuitRefresh.schedule(player, scheduled::add, identifier -> {
            identifiers.add(identifier);
            cache.refreshOne(identifier);
        });
        // The refresh must not run inside the quit event, before the save.
        assertTrue(identifiers.isEmpty());
        assertEquals(1, scheduled.size());
        assertEquals(3600L, summaryNumber(cache.findByUuid(player).orElseThrow(), "playtimeSeconds"));

        // Simulate Paper completing the quit save and a settings reload before the next tick.
        copyFixture("26.4.1-representative.json", file);
        cache.setSettings(settings(statsFolder, Map.of(player.toString(), "WebsiteAlias")));
        scheduled.getFirst().run();

        assertEquals(List.of(player.toString()), identifiers);
        assertEquals(7200L, summaryNumber(cache.findByUuid(player).orElseThrow(), "playtimeSeconds"));
        assertEquals(player, cache.findByName("WebsiteAlias").orElseThrow().uuid());
        assertTrue(cache.findByName("PreviousAlias").isEmpty());
        assertEquals(1, cache.size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void representativeStatsFixturesRetainSchemaAndAcceptUnfamiliarRegistryKeys(@TempDir Path statsFolder) throws Exception {
        UUID player = UUID.randomUUID();
        Path file = statsFolder.resolve(player + ".json");
        StatsCache cache = new StatsCache(null, settings(statsFolder, Map.of(player.toString(), "CategoryTester")));

        // Synthetic, representative saved-file structures: no server or new API is needed to parse them.
        copyFixture("26.3-representative.json", file);
        cache.refreshOne(player.toString());
        StatsProfile original = cache.findByUuid(player).orElseThrow();
        assertEquals(3600L, summaryNumber(original, "playtimeSeconds"));
        assertEquals(501L, summaryNumber(original, "distanceTraveledBlocks"));
        assertEquals("57 blocks", cardValue(original, "Travel", "Flying / Elytra"));
        assertEquals("4", cardValue(original, "Community Life", "Animals Bred"));
        assertEquals("5", cardValue(original, "Community Life", "Fish Caught"));
        assertEquals("6", cardValue(original, "Community Life", "Villager Trades"));

        copyFixture("26.4.1-representative.json", file);
        cache.refreshOne(player.toString());
        StatsProfile upgraded = cache.findByUuid(player).orElseThrow();
        assertEquals(original.data().keySet(), upgraded.data().keySet());
        assertEquals(1, cache.size());
        assertEquals(7200L, summaryNumber(upgraded, "playtimeSeconds"));
        assertEquals(4L, summaryNumber(upgraded, "deaths"));
        assertEquals(13L, summaryNumber(upgraded, "mobKills"));
        assertEquals(2L, summaryNumber(upgraded, "playerKills"));
        assertEquals(100L, summaryNumber(upgraded, "jumps"));
        assertEquals(560L, summaryNumber(upgraded, "distanceTraveledBlocks"));
        assertEquals("150 blocks", cardValue(upgraded, "Travel", "Walked"));
        assertEquals("50 blocks", cardValue(upgraded, "Travel", "Sprinted"));
        assertEquals("70 blocks", cardValue(upgraded, "Travel", "Swam"));
        assertEquals("90 blocks", cardValue(upgraded, "Travel", "Boated"));
        assertEquals("140 blocks", cardValue(upgraded, "Travel", "Horse"));
        assertEquals("60 blocks", cardValue(upgraded, "Travel", "Flying / Elytra"));
        assertEquals("8", cardValue(upgraded, "Community Life", "Animals Bred"));
        assertEquals("9", cardValue(upgraded, "Community Life", "Fish Caught"));
        assertEquals("10", cardValue(upgraded, "Community Life", "Villager Trades"));
        assertEquals("CategoryTester", upgraded.name());

        Map<String, Object> rawTop = (Map<String, Object>) upgraded.data().get("rawTop");
        assertTopPair(rawTop, "mined", "fixture:future_block", 200L, "minecraft:stone", 150L);
        assertTopPair(rawTop, "killed", "fixture:future_mob", 12L, "minecraft:zombie", 8L);
        assertTopPair(rawTop, "used", "fixture:future_tool", 10L, "minecraft:diamond_pickaxe", 7L);
        assertTopPair(rawTop, "crafted", "fixture:future_item", 80L, "minecraft:torch", 64L);
        assertTopPair(rawTop, "broken", "fixture:future_tool", 2L, "minecraft:diamond_pickaxe", 1L);
        assertTopPair(rawTop, "pickedUp", "fixture:future_item", 20L, "minecraft:diamond", 5L);
        assertEquals(((Map<?, ?>) original.data().get("rawTop")).keySet(), rawTop.keySet());
    }

    private void copyFixture(String name, Path destination) throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/stats/" + name)) {
            assertNotNull(in, "Missing stats fixture " + name);
            Files.copy(in, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private long summaryNumber(StatsProfile profile, String key) {
        return ((Number) ((Map<?, ?>) profile.data().get("summary")).get(key)).longValue();
    }

    @SuppressWarnings("unchecked")
    private Object cardValue(StatsProfile profile, String title, String label) {
        List<Map<String, Object>> cards = (List<Map<String, Object>>) profile.data().get("cards");
        Map<String, Object> card = cards.stream().filter(c -> title.equals(c.get("title"))).findFirst().orElseThrow();
        List<Map<String, Object>> stats = (List<Map<String, Object>>) card.get("stats");
        return stats.stream().filter(stat -> label.equals(stat.get("label"))).findFirst().orElseThrow().get("value");
    }

    @SuppressWarnings("unchecked")
    private void assertTopPair(Map<String, Object> rawTop, String category, String firstKey, long firstValue,
                               String secondKey, long secondValue) {
        List<Map<String, Object>> entries = (List<Map<String, Object>>) rawTop.get(category);
        assertEquals(2, entries.size());
        assertEquals(firstKey, entries.get(0).get("key"));
        assertEquals(firstValue, ((Number) entries.get(0).get("value")).longValue());
        assertEquals(secondKey, entries.get(1).get("key"));
        assertEquals(secondValue, ((Number) entries.get(1).get("value")).longValue());
    }

    @SuppressWarnings("unchecked")
    private void assertTopEntry(Map<String, Object> rawTop, String category, String expectedKey, long expectedValue) {
        List<Map<String, Object>> entries = (List<Map<String, Object>>) rawTop.get(category);
        assertEquals(1, entries.size());
        assertEquals(expectedKey, entries.get(0).get("key"));
        assertEquals(expectedValue, ((Number) entries.get(0).get("value")).longValue());
    }

    private PluginSettings settings(Path statsFolder, Map<String, String> aliases) {
        return new PluginSettings(
                false,
                "127.0.0.1",
                1042,
                List.of(),
                60,
                "world",
                statsFolder.toString(),
                0,
                false,
                false,
                5,
                5,
                5,
                true,
                true,
                aliases,
                false,
                statsFolder.resolve("export").toString(),
                false,
                false,
                false,
                "",
                "",
                "main",
                "",
                "",
                "Update PinnacleStats player data",
                "PinnacleStats",
                "pinnaclestats@users.noreply.github.com"
        );
    }
}
