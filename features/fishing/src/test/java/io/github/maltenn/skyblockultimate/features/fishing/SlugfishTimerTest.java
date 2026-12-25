package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlugfishTimerTest {
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<Long> bobber, countdown;
    private ValuePublisher<String> liquid;
    private ValuePublisher<Boolean> bite;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        values = game.kernel().services().get(Values.class);
        bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        countdown = values.publish(SkyblockValues.BITE_COUNTDOWN_TENTHS);
        liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        bite = values.publish(SkyblockValues.BITE);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("fishing.slugfish_ready"), ready::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void quest(String... rows) {
        var entries = new ArrayList<GameText>(List.of(GameText.of("Info"), GameText.of("Faction Quests:")));
        for (String row : rows) entries.add(GameText.of(row));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private String card() {
        return SlugfishTimer.content(values).toString();
    }

    private void cast(long tenths) {
        liquid.set("lava");
        bobber.set(tenths);
    }

    @Test
    void quietUntilASlugfishIsWanted() {
        cast(50);
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
        quest(" ✖ Rescue Mission", " ✖ Slugfish x1");
        assertTrue(card().contains("15s"), card());
        game.accept(new Facts.Chat(GameText.of("TROPHY FISH! You caught a Slugfish BRONZE."), false));
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
        quest("");
        quest(" ✖ Slugfish x1");
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
        // Tomorrow's quest is a new one.
        quest(" ✔ Slugfish x1");
        quest(" ✖ Slugfish x1");
        assertTrue(card().contains("15s"));
        liquid.set("water");
        bobber.set(51L);
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
    }

    /** The tab list comes first after a warp and does not repeat itself. */
    @Test
    void aQuestReadBeforeTheProfileIdCounts() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "crimson_isle", null));
        quest(" ✖ Slugfish x1");
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        cast(50);
        assertTrue(card().contains("15s"), card());
    }

    @Test
    void biteByBite() {
        quest(" ✖ Slugfish x1");
        cast(0);
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
        cast(100);
        countdown.set(20L);
        assertTrue(card().contains("10s · skip this bite"), card());
        assertTrue(lines.isEmpty());
        countdown.clear();
        bite.set(true);
        assertEquals(List.of("Too early for a Slugfish · 10s left"), lines);
        cast(101);
        assertEquals(1, lines.size());
        bite.set(false);
        assertTrue(card().contains("10s") && !card().contains("skip"));
        countdown.set(120L);
        assertFalse(card().contains("skip"));
        countdown.clear();
        assertTrue(ready.isEmpty());
        cast(200);
        assertTrue(card().contains("Next bite counts"));
        assertEquals(0L, values.get(SlugfishTimer.SECONDS).orElseThrow());
        bite.set(true);
        assertTrue(card().contains("Reel in"));
        cast(201);
        assertEquals(1, ready.size());
        assertEquals(1, lines.size());
        assertTrue(game.alerts().stream().noneMatch("sound BELL"::equals));
        bobber.clear();
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
    }

    @Test
    void aSlugPetShortensTheWait() {
        cast(60);
        game.kernel().events().post(PetReading.identity("Slug", 100, false));
        assertTrue(card().contains("4s"), card());
        game.kernel().events().post(PetReading.identity("Slug", 50, false));
        assertTrue(card().contains("9s"), card());
        game.kernel().events().post(PetReading.identity("Flying Fish", 100, false));
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
        game.kernel().settings().set(SlugfishTimer.WHEN, "always");
        assertTrue(card().contains("14s"), card());
    }

    @Test
    void oneOfTheLastKindsOfARank() {
        cast(50);
        var others = TrophyCatalog.all().stream().filter(f -> !f.key().equals("slugfish")).toList();
        for (var fish : others.subList(0, 11)) {
            game.accept(new Facts.Chat(GameText.of("TROPHY FISH! You caught a " + fish.name() + " BRONZE."), false));
        }
        assertEquals(Element.EMPTY, SlugfishTimer.content(values));
        game.accept(new Facts.Chat(GameText.of("TROPHY FISH! You caught a " + others.get(11).name() + " BRONZE."), false));
        cast(51);
        assertTrue(card().contains("15s"), card());
        assertTrue(SlugfishTimer.lacks("adept", 1));
        assertFalse(SlugfishTimer.lacks("adept", 2));
        assertFalse(SlugfishTimer.lacks("expert", 8));
        assertTrue(SlugfishTimer.lacks("master", 14));
    }
}
