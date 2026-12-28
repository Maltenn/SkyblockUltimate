package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SeaCreatureSpeciesTest {
    private static final String SQUID = "A Squid appeared.";
    private static final String HYDRA = "The Water Hydra has come to test your strength.";
    private static final String THUNDER = "You hear a massive rumble as Thunder emerges.";
    private final List<Map<String, Object>> catches = new ArrayList<>();
    private final List<Map<String, Object>> firsts = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;
    private Tracker tracker;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
        values = replay.kernel().services().get(Values.class);
        tracker = replay.services().trackers().tracker(SeaCreatureSpecies.TRACKER);
        replay.services().triggers().listen(Id.of("fishing.species_caught"), catches::add);
        replay.services().triggers().listen(Id.of("fishing.species_first"), firsts::add);
    }

    private void chat(String text) {
        replay.accept(new Facts.Chat(GameText.of(text), false));
    }

    @Test
    void dispatcherRoutesEveryWordingOnceIncludingOverlapsWithLoot() {
        int lines = 0;
        for (var species : SeaCreatureCatalog.all()) {
            for (String line : species.messages()) {
                chat("Double Hook!");
                chat(line);
                assertEquals(++lines, catches.size(), line);
                assertEquals(species.key(), catches.getLast().get("species"), line);
                assertEquals(2, catches.getLast().get("count"), line);
            }
        }
        assertEquals(SeaCreatureCatalog.all().size(), firsts.size());
        assertEquals(values.get(SeaCreatureSpecies.KNOWN), values.get(SeaCreatureSpecies.SEEN));
        assertEquals(lines * 2L, values.get(FishingTracker.CAUGHT_SESSION).orElseThrow());
        assertEquals(lines * 2L, values.get(SeaCreatureSpecies.TOTAL).orElseThrow());
    }

    @Test
    void referenceWordingReachesBothCountersAndRareAlertsOnce() {
        chat("It's a Double Hook! Woot woot!");
        chat("Frozen Steve fell into the pond long ago, never to resurface...until now!");
        chat("Trouble's brewing, it's a Fireproof Witch!");
        chat("Double Hook! Woot woot!");
        chat("Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!");
        assertEquals(5L, values.get(FishingTracker.CAUGHT_SESSION).orElseThrow());
        assertEquals(5L, values.get(SeaCreatureSpecies.TOTAL).orElseThrow());
        assertEquals(1L, values.get(SeaCreatureAlerts.RARE_CATCHES).orElseThrow());
    }

    @Test
    void firstEverAndRepeatExposeCountsAndActiveRates() {
        replay.kernel().settings().set(SeaCreatureSpecies.FIRST_ALERT, true);
        chat(SQUID);
        now = now.plusSeconds(60);
        chat("Double Hook! " + SQUID);
        assertEquals(List.of("title New: Squid", "sound LEVEL_UP"), replay.alerts());
        assertEquals(List.of(Map.of("species", "squid", "name", "Squid", "category", "water")), firsts);
        assertEquals(Map.of("species", "squid", "name", "Squid", "category", "water", "rarity", "common",
                "first", true, "since", -1L, "count", 1), catches.getFirst());
        assertEquals(false, catches.getLast().get("first"));
        assertEquals(0L, catches.getLast().get("since"));
        assertEquals(2, catches.getLast().get("count"));
        assertEquals(3L, values.get(SeaCreatureSpecies.LAST_TOTAL).orElseThrow());
        assertEquals("Squid", values.get(SeaCreatureSpecies.LAST).orElseThrow());
        assertEquals("water", values.get(SeaCreatureSpecies.LAST_CATEGORY).orElseThrow());
        assertEquals(180L, values.get(SeaCreatureSpecies.PER_HOUR).orElseThrow());
        assertEquals(180L, values.get(SeaCreatureSpecies.LAST_PER_HOUR).orElseThrow());
        assertEquals(1L, values.get(SeaCreatureSpecies.DOUBLE_HOOKS).orElseThrow());
        assertTrue(values.get(SeaCreatureSpecies.DROUGHT).isEmpty());
    }

    @Test
    void mixedLinesAgreeWithFishingAndRankWithinLastArea() {
        chat("Double Hook! " + SQUID);
        chat("A Night Squid appeared.");
        chat("Double Hook! " + THUNDER);
        assertEquals("Thunder 2", values.get(SeaCreatureSpecies.TOP).orElseThrow());
        chat(HYDRA);
        chat(SQUID);
        assertEquals(4L, catches.getLast().get("since"));
        assertEquals(7L, values.get(SeaCreatureSpecies.TOTAL).orElseThrow());
        assertEquals(values.get(FishingTracker.CAUGHT_SESSION), values.get(SeaCreatureSpecies.TOTAL));
        assertEquals("Squid 3 · Night Squid 1", values.get(SeaCreatureSpecies.TOP).orElseThrow());
        replay.kernel().settings().set(SeaCreatureSpecies.ROWS, 3L);
        assertEquals("Squid 3 · Night Squid 1 · Water Hydra 1", values.get(SeaCreatureSpecies.TOP).orElseThrow());
        assertEquals(List.of(60L, 20L, 20L), values.get(SeaCreatureSpecies.SHARES).orElseThrow().rows().stream()
                .map(SeaCreatureSpecies.Share::percent).toList());
        assertTrue(SeaCreatureSpecies.content(values).toString().contains("Most caught"));
        var details = values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED);
        details.set(true);
        String card = io.github.maltenn.skyblockultimate.core.ui.ElementText.of(SeaCreatureSpecies.content(values));
        assertTrue(card.contains("Squid  3  60%") && !card.contains("Most caught"), card);
        details.clear();
        assertEquals("Water 5 · Crimson 2", values.get(SeaCreatureSpecies.CATEGORIES).orElseThrow());
        assertEquals(5, tracker.total("category.water"));
        assertEquals(3, tracker.session("species.squid"));
        replay.kernel().settings().set(SeaCreatureSpecies.ROWS, 1L);
        assertEquals("Squid 3", values.get(SeaCreatureSpecies.TOP).orElseThrow());
    }

    @Test
    void announcementUsesClockAndIsConsumedByInterveningCatches() {
        chat("It's a Double Hook! Nice!");
        chat("unrelated chat");
        now = now.plusMillis(750);
        chat("You caught a Sea Walker.");
        chat("Double Hook!");
        chat("You caught a Raw Fish!");
        chat(SQUID);
        chat("Double Hook!");
        chat("TROPHY FISH! You caught a Moldfin SILVER.");
        chat(SQUID);
        chat("Double Hook!");
        now = now.plusMillis(1500);
        chat(SQUID);
        replay.kernel().settings().set(SeaCreatureSpecies.COUNT_DOUBLE, false);
        chat("Double Hook! " + SQUID);
        assertEquals(List.of(2, 1, 1, 1, 1), catches.stream().map(c -> c.get("count")).toList());
        assertEquals(1L, values.get(SeaCreatureSpecies.DOUBLE_HOOKS).orElseThrow());
    }

    @Test
    void rareDroughtCountsAcrossCategoriesAndResetsOnAlternate() {
        chat(HYDRA);
        assertEquals(List.of("title Water Hydra!", "sound MOB"), replay.alerts());
        chat(THUNDER);
        chat("Double Hook! " + SQUID);
        assertEquals("Water Hydra 3", values.get(SeaCreatureSpecies.DROUGHT).orElseThrow());
        chat("The Water Hydra has come to test your Strength.");
        assertEquals(3L, catches.getLast().get("since"));
        assertEquals("Water Hydra 0", values.get(SeaCreatureSpecies.DROUGHT).orElseThrow());
        assertEquals(3, firsts.size());
    }

    @Test
    void sessionResetKeepsProfileCollectionAndHidesCard() {
        assertEquals(Element.EMPTY, SeaCreatureSpecies.content(values));
        chat("Double Hook! " + SQUID);
        assertNotEquals(Element.EMPTY, SeaCreatureSpecies.content(values));
        now = now.plusSeconds(200);
        replay.ticks(100);
        assertEquals(Element.EMPTY, SeaCreatureSpecies.content(values));
        tracker.resetSession();
        replay.ticks(20);
        assertEquals(0L, values.get(SeaCreatureSpecies.TOTAL).orElseThrow());
        assertEquals(0L, values.get(SeaCreatureSpecies.DOUBLE_HOOKS).orElseThrow());
        assertTrue(values.get(SeaCreatureSpecies.LAST).isEmpty());
        assertTrue(values.get(SeaCreatureSpecies.TOP).isEmpty());
        assertTrue(values.get(SeaCreatureSpecies.CATEGORIES).isEmpty());
        assertEquals(1L, values.get(SeaCreatureSpecies.SEEN).orElseThrow());
        assertEquals((long) SeaCreatureCatalog.all().size(), values.get(SeaCreatureSpecies.KNOWN).orElseThrow());
        chat(SQUID);
        assertEquals(1, firsts.size());
        assertEquals(3L, values.get(SeaCreatureSpecies.LAST_TOTAL).orElseThrow());
    }

    @Test
    void profileSwitchAndLavaFallback() {
        var liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        replay.kernel().settings().set(SeaCreatureSpecies.FIRST_ALERT, false);
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(first);
        chat(SQUID);
        assertTrue(replay.alerts().isEmpty());
        chat(THUNDER);
        chat(SQUID);
        chat("Double Hook!");
        chat("Profile ID: 891d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(0L, values.get(SeaCreatureSpecies.SEEN).orElseThrow());
        chat(SQUID);
        assertEquals(1, catches.getLast().get("count"));
        assertEquals(true, catches.getLast().get("first"));
        chat(first);
        assertEquals(2L, values.get(SeaCreatureSpecies.SEEN).orElseThrow());
        assertTrue(values.get(SeaCreatureSpecies.DROUGHT).isEmpty());
        liquid.set("lava");
        assertEquals("Thunder 1", values.get(SeaCreatureSpecies.DROUGHT).orElseThrow());
        chat(SQUID);
        assertEquals(false, catches.getLast().get("first"));
    }
}
