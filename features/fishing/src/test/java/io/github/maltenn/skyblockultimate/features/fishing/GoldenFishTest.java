package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GoldenFishTest {
    private static final String SPAWN = "You spot a Golden Fish surface from beneath the lava!";
    private static final String HOOK = "The Golden Fish escapes your hook but looks weakened.";
    private static final String WEAK = "The Golden Fish is weak!";
    private static final String GONE = "The Golden Fish swims back beneath the lava...";
    private static final String CATCH = "TROPHY FISH! You caught a Golden Fish BRONZE.";
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private final List<String> lines = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<String> liquid;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crimson_isle");
        values = game.kernel().services().get(Values.class);
        liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(text -> lines.add(text.toString())));
        for (String name : List.of("window", "spawned", "weak", "ended", "lost")) {
            events.put(name, new ArrayList<>());
            game.services().triggers().listen(Id.of("fishing.golden_" + name), events.get(name)::add);
        }
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, name, null));
    }

    private void chat(String message) {
        game.accept(new Facts.Chat(GameText.of(message), false));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void cast(String medium) {
        liquid.clear();
        liquid.set(medium);
    }

    private Object get(String key) {
        return values.get(Id.of("fishing.golden_" + key)).orElseThrow();
    }

    @Test
    void beforeTheFirstCastItSaysWhatToDo() {
        game.kernel().settings().set(GoldenFish.HUD, "always");
        game.ticks(20);
        String card = GoldenFish.content(values).toString();
        assertTrue(card.contains("Not started") && card.contains("Cast into lava to start"), card);
    }

    private boolean happening() {
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return game.hud().happening(Id.of("fishing.golden_fish"));
    }

    @Test
    void fullCycle() {
        cast("lava");
        assertEquals("waiting", get("state"));
        assertEquals(true, get("eligible"));
        assertNotEquals(Element.EMPTY, GoldenFish.content(values));
        assertFalse(happening(), "a clock that runs is no reason");
        for (int i = 0; i < 4; i++) {
            advance(120);
            cast("lava");
        }
        advance(1);
        assertEquals("window", get("state"));
        assertEquals(List.of(Map.of("earliest", 480L)), events.get("window"));
        chat(SPAWN);
        assertEquals("spawned", get("state"));
        assertTrue(happening());
        assertTrue(game.alerts().containsAll(List.of("title Golden Fish!", "sound MOB")));
        assertEquals(List.of(Map.of("wait", 481L)), events.get("spawned"));
        advance(40);
        chat(HOOK);
        assertEquals(1L, get("hooks"));
        assertEquals(60L, get("despawn_in"));
        chat(WEAK);
        assertEquals("weak", get("state"));
        assertTrue(game.alerts().containsAll(List.of("title Reel it in!", "sound PING")));
        assertEquals(List.of(Map.of("hooks", 1L)), events.get("weak"));
        chat(CATCH);
        assertEquals(Map.of("reason", "caught", "hooks", 1L, "wait", 481L), events.get("ended").getFirst());
        assertEquals(1L, get("caught"));
        assertEquals(481L, get("last_wait"));
        assertEquals(0L, get("seconds"));
        assertEquals("waiting", get("state"));
        advance(119);
        chat(SPAWN);
        chat(GONE);
        assertEquals(Map.of("reason", "escaped", "hooks", 0L, "wait", 119L), events.get("ended").getLast());
        assertEquals(1L, get("caught"));
        assertEquals(300L, get("average_wait"));
        assertEquals(180L, get("cast_left"));
    }

    @Test
    void waterNeverRefreshesAndHubIgnoresAllEvents() {
        cast("water");
        assertEquals("water", get("problem"));
        assertEquals("idle", get("state"));
        cast("lava");
        advance(90);
        cast("water");
        assertEquals("water", get("problem"));
        assertEquals(90L, get("cast_left"));
        island("hub");
        assertTrue(lines.contains("Golden Fish clock reset: not on the Crimson Isle"));
        cast("lava");
        for (String line : List.of(SPAWN, HOOK, WEAK, GONE, CATCH)) chat(line);
        assertTrue(events.values().stream().allMatch(List::isEmpty));
        assertEquals("off_island", get("problem"));
        assertEquals(false, get("eligible"));
        assertEquals(Element.EMPTY, GoldenFish.content(values));
        island("crimson_isle");
        assertEquals("no_cast", get("problem"));
    }

    @Test
    void recastAndLossOnlyOnce() {
        game.kernel().settings().set(GoldenFish.RECAST_WARN_SECONDS, 20L);
        cast("lava");
        advance(160);
        assertEquals("recast", get("problem"));
        advance(1);
        assertEquals(1, lines.stream().filter("Cast into lava: 20s left"::equals).count());
        assertTrue(game.alerts().contains("sound WARNING"));
        advance(20);
        advance(1);
        assertEquals(List.of(Map.of("elapsed", 181L)), events.get("lost"));
        assertTrue(lines.contains("Golden Fish clock reset: no lava cast for 3m"));
        assertEquals("idle", get("state"));
        assertTrue(values.get(GoldenFish.SECONDS).isEmpty());
        assertEquals(Element.EMPTY, GoldenFish.content(values));
    }

    @Test
    void cardTurnsYellowBeforeTheClockIsLostWithoutTheWarningLine() {
        cast("lava");
        advance(159);
        assertTrue(GoldenFish.content(values).toString().contains(Ui.row("Cast within", "21s", Tone.NEUTRAL).toString()));
        advance(1);
        assertTrue(GoldenFish.content(values).toString().contains(Ui.row("Cast within", "20s", Tone.WARNING).toString()));
        assertEquals(List.of(), lines);
    }

    @Test
    void lateLandingCannotRescueExpiredClock() {
        cast("lava");
        now = now.plusSeconds(181);
        cast("lava");
        assertEquals(0L, get("seconds"));
        assertEquals(List.of(Map.of("elapsed", 181L)), events.get("lost"));
        game.kernel().settings().set(GoldenFish.EARLIEST_MINUTES, 1L);
        game.kernel().settings().set(GoldenFish.WINDOW_ALERT, true);
        advance(60);
        advance(1);
        assertEquals(1, lines.stream().filter("Golden Fish can spawn now"::equals).count());
        assertEquals(List.of(Map.of("earliest", 60L)), events.get("window"));
    }

    @Test
    void unknownStartAndLinesOnly() {
        game.kernel().settings().set(GoldenFish.TITLE, false);
        game.kernel().settings().set(GoldenFish.SOUND, false);
        chat(SPAWN);
        assertEquals(List.of(Map.of("wait", -1L)), events.get("spawned"));
        assertTrue(values.get(GoldenFish.AVERAGE_WAIT).isEmpty());
        assertTrue(values.get(GoldenFish.SECONDS).isEmpty());
        advance(50);
        chat(HOOK);
        advance(50);
        chat(WEAK);
        assertTrue(lines.containsAll(List.of("Golden Fish!", "Reel it in!")));
        assertEquals(1, lines.stream().filter("Golden Fish leaves in 10s"::equals).count());
        assertTrue(game.alerts().stream().noneMatch(List.of("title Golden Fish!", "title Reel it in!",
                "sound MOB", "sound PING")::contains));
        chat(GONE);
        assertEquals(-1L, events.get("ended").getFirst().get("wait"));
    }

    @Test
    void strandedSettingsAndServerChanges() {
        island("private_island");
        values.publish(SkyblockValues.PROFILE_MODE).set("Stranded");
        var server = values.publish(SkyblockValues.SERVER);
        server.set("mini1");
        cast("lava");
        game.kernel().settings().set(GoldenFish.GOLD_BAIT_LEVEL, 2L);
        assertEquals(420L, get("earliest_in"));
        assertEquals(660L, get("latest_in"));
        game.kernel().settings().set(GoldenFish.HUD, "off");
        assertEquals(Element.EMPTY, GoldenFish.content(values));
        server.set("mini2");
        assertEquals("idle", get("state"));
        game.kernel().settings().set(GoldenFish.KEEP_ON_SERVER, true);
        cast("lava");
        advance(5);
        server.set("mini3");
        assertEquals(5L, get("seconds"));
        game.kernel().settings().set(GoldenFish.STRANDED, false);
        assertEquals("off_island", get("problem"));
        assertEquals("idle", get("state"));
    }

    @Test
    void profileAndDisableWithdrawEverything() {
        chat("Profile ID: 00000000-1234-1234-1234-123456789abc");
        cast("lava");
        chat(SPAWN);
        chat(CATCH);
        var keys = values.published().stream().filter(id -> id.value().startsWith("fishing.golden_")).toList();
        assertEquals(14, keys.size());
        chat("Profile ID: 12345678-1234-1234-1234-123456789abc");
        for (Id key : keys) assertTrue(values.get(key).isEmpty(), key.toString());
        cast("lava");
        assertEquals(0L, get("caught"));
        assertTrue(values.get(GoldenFish.LAST_WAIT).isEmpty());
        game.kernel().settings().set(Setting.toggle("fishing.golden_fish.enabled", true), false);
        game.kernel().features().refresh();
        for (Id key : keys) assertTrue(values.get(key).isEmpty(), key.toString());
        assertEquals(Element.EMPTY, GoldenFish.content(values));
    }
}
