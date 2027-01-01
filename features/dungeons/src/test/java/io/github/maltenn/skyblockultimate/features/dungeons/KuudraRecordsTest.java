package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraCues.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraRecords.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraRecordsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 100000;
    private final List<Map<String, Object>> recorded = new ArrayList<>(), missed = new ArrayList<>(),
            paid = new ArrayList<>();

    private void open(boolean splits, boolean reverse) {
        var module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream().filter(f -> f.id().value().equals("dungeons.kuudra_records")
                || splits && f.id().value().equals("dungeons.kuudra_splits")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), reverse ? features.reversed() : features));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("kuudra.run_recorded"), recorded::add);
        game.services().triggers().listen(Id.of("kuudra.run_unfinished"), missed::add);
        game.services().triggers().listen(Id.of("kuudra.paid_chest"), paid::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        travel("m77CK", "kuudra");
        game.prices().name("REWARD", "Reward").lowestBin("REWARD", 500);
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void travel(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void cue(TextPattern pattern) { chat(pattern.examples().getFirst()); }

    private void profile(int n) {
        chat("You are playing on profile: " + (n == 1 ? "Banana" : "Apple"));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n);
    }

    private void tier(int n) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), n == 0 ? List.of()
                : List.of(GameText.of(" ⏣ Kuudra's Hollow (T" + n + ")"))));
        game.ticks(2);
    }

    private String command(String text) {
        return game.services().modCommands().run(text).text();
    }

    private void finish() {
        now += 151400;
        cue(DOWN);
        game.ticks(1);
    }

    private void chest(String title, String item) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(1, "Decoration"),
                slot(2, "Contents:", "Reward", item, "", "FREE"), slot(3, "Contents:", "Reward", "", "FREE"))));
        game.accept(new Facts.MenuClosed(1));
    }

    private static SlotItem slot(int i, String... lines) {
        return new SlotItem(i, "minecraft:player_head", null, 1, GameText.of("Run"),
                Arrays.stream(lines).map(GameText::of).toList());
    }

    @Test void pageUpdatesOffersAndFiltersTiers() {
        open(false, false);
        profile(1);
        tier(5);
        cue(START);
        finish();
        var pages = new ArrayList<io.github.maltenn.skyblockultimate.api.ui.RankedPage>();
        game.services().installRankedPages(pages::add);
        assertEquals("", command("kuudra 5"));
        var page = pages.getFirst();
        long seen = page.version();
        String id = page.rows(0).getFirst().id();
        assertFalse(page.details(id).toString().contains("Paid offer"));
        chest("Paid Chest", "Reward");
        assertNotEquals(seen, page.version());
        assertTrue(page.details(id).toString().contains("Paid offer 1k"));
        tier(2);
        finish();
        assertEquals(1, page.rows(0).size());
        page.options().getFirst().local().orElseThrow().run();
        assertEquals(2, page.rows(0).size());
        assertEquals("T2 won", page.rows(0).getFirst().name());
        page.options().getFirst().local().orElseThrow().run();
        assertEquals("T2", page.options().getFirst().label());
        assertEquals(1, page.rows(0).size());
        profile(2);
        assertTrue(page.rows(0).isEmpty());
        assertTrue(page.details(id).isEmpty());
    }

    @Test void firstOrder() { timed(false); }
    @Test void secondOrder() { timed(true); }

    private void timed(boolean reverse) {
        open(true, reverse);
        profile(1);
        tier(5);
        cue(START);
        now += 151400;
        cue(DOWN);
        assertTrue(recorded.isEmpty());
        game.ticks(1);
        assertEquals(151.4, values.get(LAST).orElseThrow());
        assertEquals(151.4, values.get(BEST).orElseThrow());
        assertEquals(151.4, recorded.getFirst().get("typical"));
        assertTrue(content(values).toString().contains("2m 31.4s"));
        chest("Paid Chest Chest", "Reward");
        assertEquals(1000L, paid.getFirst().get("coins"));
        assertEquals("T5: 1 run · best 2m 31.4s · typical 2m 31.4s · last 2m 31.4s (1k)", command("kuudra"));
        assertEquals("No T4 runs yet.", command("kuudra 4"));
        assertTrue(command("kuudra six").contains("Type a tier"));
        settings.set(CHEST, false);
        assertEquals(1000L, values.get(OFFER).orElseThrow());
        healthy();
        game.services().trackers().flush();
        open(false, false);
        profile(1);
        assertEquals(1L, values.get(RUNS).orElseThrow());
        assertEquals(151.4, values.get(TYPICAL).orElseThrow());
        assertEquals(1000L, values.get(OFFER).orElseThrow());
    }

    @Test
    void lateJoinAndVisibility() {
        open(false, false);
        profile(1);
        cue(DOWN);
        game.ticks(1);
        assertTrue(recorded.isEmpty());
        tier(4);
        chat("Party > Friend: KUUDRA DOWN!");
        game.ticks(1);
        assertTrue(recorded.isEmpty());
        finish();
        now += 9900;
        cue(DOWN);
        game.ticks(1);
        assertEquals(1, recorded.size());
        assertEquals(-1.0, recorded.getFirst().get("seconds"));
        assertEquals(-1.0, recorded.getFirst().get("typical"));
        assertTrue(values.get(LAST).isEmpty());
        assertTrue(content(values).toString().contains("–"));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        settings.set(HUD, true);
        assertNotSame(Element.EMPTY, content(values));
        settings.set(RESULT_SECONDS, 0L);
        assertSame(Element.EMPTY, content(values));
        travel("m78CK", "crimson_isle");
        assertSame(Element.EMPTY, content(values));
        settings.set(ON_ISLE, true);
        assertNotSame(Element.EMPTY, content(values));
        settings.set(Setting.toggle("dungeons.kuudra_records.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        assertSame(Element.EMPTY, content(values));
        assertTrue(values.get(RUNS).isEmpty());
    }

    @Test
    void lateTierAndTimingMustMatchTickAndTier() {
        open(false, false);
        cue(START);
        tier(3);
        tier(0);
        var done = Id.of("kuudra.run_done");
        game.services().triggers().fire(done, Map.of("tier", 3, "seconds", 2.0));
        game.ticks(1);
        finish();
        assertEquals(3L, values.get(TIER_NUMBER).orElseThrow());
        assertEquals(151.4, values.get(LAST).orElseThrow(), "its own time, not that stray one");
        tier(3);
        game.services().triggers().fire(done, Map.of("tier", 2, "seconds", 2.0));
        finish();
        assertTrue(values.get(LAST).isEmpty());
        assertEquals(151.4, values.get(BEST).orElseThrow());
        now += 30000;
        game.ticks(1);
        assertSame(Element.EMPTY, content(values));
    }

    private void server(String id) {
        travel(id, "kuudra");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + id), GameText.of(" ⏣ Kuudra's Hollow (T5)"))));
        game.ticks(2);
    }

    @Test
    void attemptBoundaries() {
        open(false, false);
        profile(1);
        server("m1A");
        cue(START);
        cue(START);
        assertEquals(1, missed.size());
        now += 1800000;
        game.ticks(2);
        assertEquals(2, missed.size());
        cue(START);
        game.kernel().events().post(new ConnectionSample(now, 1000, null, null, null, null,
                null, null, null, List.of(), null, 0, true));
        assertEquals(3, missed.size());
        cue(START);
        server("m2A");
        assertEquals(4L, missed.getLast().get("count"));
        server("m3A");
        tier(5);
        cue(START);
        profile(2);
        assertEquals(4, missed.size());
        assertTrue(values.get(UNFINISHED).isEmpty());
        profile(1);
        cue(START);
        assertEquals(4L, values.get(UNFINISHED).orElseThrow());
        travel("m77CK", "hub");
        assertEquals(5L, missed.getLast().get("count"));
    }

    @Test
    void bufferOnlyOnce() {
        open(false, false);
        tier(2);
        finish();
        chest("Paid Chest", "Reward");
        assertTrue(game.services().trackers().tracker(Id.of("dungeons.kuudra_records")).label("T2").isEmpty());
        profile(1);
        assertEquals(1L, values.get(RUNS).orElseThrow());
        profile(2);
        assertTrue(values.get(RUNS).isEmpty());
        tier(4);
        finish();
        finish();
        assertEquals(2L, values.get(RUNS).orElseThrow());
        profile(1);
        assertEquals(2L, values.get(TIER_NUMBER).orElseThrow());
        assertEquals(1L, values.get(TODAY).orElseThrow());
        assertEquals(1000L, values.get(OFFER).orElseThrow());
    }

    @Test
    void firstPaidScreenOnly() {
        open(false, false);
        profile(1);
        server("m1A");
        chest("Paid Chest", "Reward");
        finish();
        chest("Paid Chest", "Unknown");
        chest("Paid Chest", "Reward");
        assertTrue(values.get(OFFER).isEmpty());
        finish();
        server("m2A");
        chest("Paid Chest", "Reward");
        assertTrue(paid.isEmpty());
        tier(5);
        now += 20000;
        cue(DOWN);
        chest("Free Chest", "Reward");
        chest("Paid Chest", "Reward");
        game.ticks(1);
        chest("Paid Chest", "Reward x3");
        assertEquals(1, paid.size());
        assertEquals(1000L, values.get(OFFER).orElseThrow());
        settings.set(CHEST, false);
        finish();
        chest("Paid Chest", "Reward x3");
        assertEquals(1, paid.size());
        var card = (KuudraRecordCard) values.get(Id.of("kuudra.records_card")).orElseThrow();
        String expanded = card.render(true).toString();
        assertTrue(expanded.contains("Paid chest"));
        assertTrue(expanded.contains("– · 1k"));
        assertTrue(card.render(false).toString().contains("Typical"));
        assertFalse(card.render(false).toString().contains("Paid chest"));
    }

    @Test
    void keyCostOfferComesFromKuudraProfit() {
        open(false, false);
        profile(1);
        tier(5);
        finish();
        var value = Id.of("combat.kuudra_chest_value");
        var triggers = game.services().triggers();
        var offer = Map.<String, Object>of("tier", 5, "kind", "Paid", "complete", true, "profit", -250L);
        triggers.fire(value, offer);
        game.accept(new Facts.MenuOpened(1, GameText.of("Paid Chest"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(2, "Contents:", "Reward", "", "Cost",
                "Infernal Kuudra Key"))));
        triggers.fire(value, Map.of("tier", 4, "kind", "Paid", "complete", true, "profit", 1L));
        triggers.fire(value, Map.of("tier", 5, "kind", "Free", "complete", true, "profit", 2L));
        triggers.fire(value, Map.of("tier", 5, "kind", "Paid", "complete", false, "profit", 3L));
        assertTrue(paid.isEmpty());
        triggers.fire(value, offer);
        triggers.fire(value, Map.of("tier", 5, "kind", "Paid", "complete", true, "profit", 4L));
        assertEquals(-250L, values.get(OFFER).orElseThrow());
        assertEquals(1, paid.size());
    }

    @Test
    void timesRunsWithTheSplitsOff() {
        open(true, false);
        profile(1);
        settings.set(Setting.toggle("dungeons.kuudra_splits.enabled", true), false);
        game.kernel().features().refresh();
        var done = new ArrayList<Map<String, Object>>();
        var splits = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("kuudra.run_done"), done::add);
        game.services().triggers().listen(Id.of("kuudra.split"), splits::add);
        tier(5);
        cue(START);
        finish();
        assertEquals(151.4, values.get(BEST).orElseThrow());
        assertEquals(151.4, recorded.getFirst().get("seconds"));
        assertEquals(1, done.size());
        assertEquals(5, done.getFirst().get("tier"));
        assertEquals(151.4, done.getFirst().get("seconds"));
        assertEquals(false, done.getFirst().get("new_best"));
        now += 20_000;
        cue(START);
        now -= 10_000;
        finish();
        assertEquals(2, done.size());
        assertEquals(true, done.getLast().get("new_best"));
        assertEquals(-10.0, (double) done.getLast().get("delta"), 1e-9);
        // The splits themselves stay quiet, and keep no time of their own.
        assertTrue(splits.isEmpty());
        assertTrue(game.said().stream().noneMatch(said -> said.contains("Kuudra T5")), game.said()::toString);
        assertTrue(values.get(KuudraSplits.LAST).isEmpty());
        // One word per run, whoever says it.
        settings.set(Setting.toggle("dungeons.kuudra_splits.enabled", true), true);
        game.kernel().features().refresh();
        now += 20_000;
        cue(START);
        game.ticks(2);
        finish();
        assertEquals(3, done.size());
        assertEquals(3, recorded.size());
    }
}
