package io.github.maltenn.skyblockultimate.features.world.fairy;

import static io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulDataTest.DATA;
import static io.github.maltenn.skyblockultimate.features.world.fairy.FairySouls.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.world.GeneratedModule;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Positions here and in the fixture are made up, but for the tests that name the bundled list. */
class FairySoulsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = new Vec3(.5, 70.5, .5);
    private long now;
    private final List<Map<String, Object>> finds = new ArrayList<>();
    private final List<Map<String, Object>> completed = new ArrayList<>();

    private void boot(CompletableFuture<FairySoulData> load) {
        var feature = new GeneratedModule().modules().stream().flatMap(module -> module.features().stream())
                .filter(f -> f.id().equals(Id.of("world.fairy_souls"))).findFirst().orElseThrow();
        var fixture = new FeatureDescriptor(feature.id(), feature.scope(), feature.rating(), feature.enabledByDefault(),
                () -> new FairySouls(load), feature.settings());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(Id.of("world"), Set.of(), List.of(fixture)));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(FairySouls.MARK, "both");
        values = game.kernel().services().get(Values.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(FIND, finds::add);
        triggers.listen(COMPLETE, completed::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("hub");
        profile(1);
    }

    @AfterEach void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }
    private void warp(String mode) { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null)); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void profile(int n) {
        chat("You are playing on profile: " + (n == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + n);
    }
    private void guide(int found) { guide(Map.of("Hub", found + "/3")); }
    private void guide(Map<String, String> counts) {
        var items = new ArrayList<SlotItem>();
        counts.forEach((name, count) -> items.add(new SlotItem(items.size() + 1, "minecraft:player_head", null,
                1, GameText.of(name), List.of(GameText.of("Fairy Souls: " + count)))));
        game.accept(new Facts.MenuOpened(1, GameText.of("Fairy Souls Guide"), 54));
        game.accept(new Facts.MenuContents(1, List.copyOf(items)));
        game.accept(new Facts.MenuClosed(1));
    }
    /** Another island as the live server does it: every feature restarts. */
    private void realWarp(String mode) { game.warp("mini2B", mode, "Apple", "00000000-0000-0000-0000-000000000001"); }
    private void always() { game.kernel().settings().set(HUNTING_ONLY, false); }
    private FairySoulCard card() { return values.get(FairySoulCard.CARD).orElseThrow(); }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test void quietArrivalThenFindAndSwitch() {
        boot(CompletableFuture.completedFuture(DATA));
        game.ticks(100);
        assertTrue(shapes().isEmpty(), "a first Hub visit draws nothing");
        assertTrue(values.get(NEXT).isEmpty(), "and measures nothing");
        assertTrue(game.services().waypoints().on("hub").isEmpty());
        always();
        assertEquals(7, shapes().size());
        assertTrue(shapes().contains(new Shape.Line(feet, DATA.on("hub").getFirst().center(), 0xFFE08CFF, false)));
        assertTrue(values.get(FairySoulCard.CARD).isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertEquals(3, values.get(LEFT).orElseThrow().split(" ").length);
        chat("SOUL! You found a Fairy Soul!");
        assertEquals(2, values.get(LEFT).orElseThrow().split(" ").length);
        assertTrue(values.get(LEFT).orElseThrow().contains("4,70,0"));
        assertEquals("1/3", values.get(FairySoulCard.CARD).orElseThrow().progress());
        assertEquals(1, finds.size());
        assertEquals(true, finds.getFirst().get("new"));
        assertEquals("4, 70, 0", values.get(NEXT).orElseThrow());
        chat("You have already found that Fairy Soul!");
        assertEquals(1, finds.size());
        profile(2);
        assertEquals(0L, values.get(FOUND).orElseThrow());
        assertTrue(values.get(FairySoulCard.CARD).isEmpty());
        profile(1);
        assertEquals(1L, values.get(FOUND).orElseThrow());
    }

    /** Warp suggestions read targets under the live name and follow the newest one. */
    @Test void targetsServeWarpSuggestions() {
        boot(FairySoulData.bundled());
        FairySoulData.bundled().join();
        always();
        warp("farming_1");
        feet = new Vec3(143.5, 90, -240);
        game.ticks(40);
        var targets = game.services().waypoints().on("farming_1");
        assertEquals(3, targets.size());
        assertEquals(143, targets.getLast().x());
        assertEquals(-243, targets.getLast().z());
    }

    @Test void guideAndTabAreSilentBaselines() {
        boot(CompletableFuture.completedFuture(DATA));
        guide(1);
        assertEquals(7, shapes().size());
        assertTrue(card().details().contains("1 found, place unknown"));
        warp("winter");
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        warp("hub");
        guide(1);
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                List.of(GameText.of("Info"), GameText.of("Area: Hub"), GameText.of(" Fairy Souls: 4/5"))));
        assertEquals(4L, values.get(OVERALL).orElseThrow());
        guide(3);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(FairySoulCard.CARD).isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertTrue(finds.isEmpty() && completed.isEmpty());
    }

    @Test void liveCompletionAndActions() {
        boot(CompletableFuture.completedFuture(DATA));
        game.kernel().settings().set(FIND_LINE, true);
        chat("You have already found that Fairy Soul!");
        assertEquals(false, finds.getFirst().get("new"));
        assertTrue(game.alerts().isEmpty());
        chat("SOUL! You found a Fairy Soul!");
        feet = new Vec3(60, 70, 0);
        chat("SOUL! You found a Fairy Soul!");
        assertEquals(1, completed.size());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        game.kernel().settings().set(RESET, true);
        assertEquals(0L, values.get(FOUND).orElseThrow());
        game.kernel().settings().set(FOUND_HERE, true);
        assertTrue(shapes().isEmpty());
        assertEquals(1, completed.size());
    }

    @Test void rerouteAndGate() {
        boot(CompletableFuture.completedFuture(DATA));
        always();
        game.kernel().settings().set(MAX_MARKERS, 1L);
        assertEquals(3, shapes().size());
        feet = new Vec3(60, 70, 0);
        game.ticks(20);
        assertEquals("60, 70, 0", values.get(NEXT).orElseThrow());
        for (String mode : List.of("dungeon", "kuudra", "garden")) {
            warp(mode);
            assertTrue(shapes().isEmpty());
            assertTrue(game.services().waypoints().on("hub").isEmpty());
            chat("SOUL! You found a Fairy Soul!");
            assertTrue(finds.isEmpty());
        }
    }

    @Test void deferredClickUsesOriginalFeet() {
        var load = new CompletableFuture<FairySoulData>();
        boot(load);
        chat("SOUL! You found a Fairy Soul!");
        feet = new Vec3(60, 70, 0);
        now = 4999;
        load.complete(DATA);
        game.ticks(1);
        assertEquals(1, finds.size());
        assertEquals("60, 70, 0", values.get(NEXT).orElseThrow());
    }

    @Test void missingBundle() {
        boot(CompletableFuture.completedFuture(FairySoulData.EMPTY));
        assertEquals("No soul data", values.get(STATUS).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(FOUND).isEmpty());
    }

    @Test void pastedProfileAndVisibility() {
        boot(CompletableFuture.completedFuture(DATA));
        var settings = game.kernel().settings();
        settings.set(IMPORT, """
                {"00000000-0000-0000-0000-000000000001":{"hub":["1,70,0"]}}
                """);
        assertEquals("", settings.get(IMPORT));
        assertEquals(1L, values.get(FOUND).orElseThrow());
        assertTrue(finds.isEmpty());
        settings.set(SHOW_FOUND, true);
        settings.set(ROUTE, false);
        assertEquals(6, shapes().size());
        assertEquals(2, shapes().stream().filter(s -> s instanceof Shape.Label l && l.throughWalls()).count());
        settings.set(THROUGH_WALLS_RANGE, 0L);
        assertFalse(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.throughWalls()));
        warp("rift");
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertEquals(0L, values.get(FOUND).orElseThrow());
    }

    @Test void loadingExpiresAndWarpCancels() {
        var load = new CompletableFuture<FairySoulData>();
        boot(load);
        chat("SOUL! You found a Fairy Soul!");
        now = 5001;
        load.complete(DATA);
        game.ticks(1);
        assertTrue(finds.isEmpty());
        warp("garden");
        warp("hub");
        assertTrue(shapes().isEmpty() && finds.isEmpty());
    }

    @Test void oneFindDrawsNothingAndTheHuntSurvivesWarps() {
        boot(CompletableFuture.completedFuture(DATA));
        chat("SOUL! You found a Fairy Soul!");
        assertEquals("1/3", card().progress());
        assertNull(card().distance());
        assertTrue(shapes().isEmpty());
        assertEquals(List.of(), game.said());
        feet = new Vec3(4.5, 70.5, .5);
        chat("SOUL! You found a Fairy Soul!");
        assertEquals(3, shapes().size());
        realWarp("winter");
        assertEquals("0/1", card().progress());
        assertEquals(3, shapes().size());
        realWarp("hub");
        assertEquals("2/3", card().progress());
        assertEquals(2, finds.size());
        now = SoulHunt.LASTS;
        game.ticks(20);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(FairySoulCard.CARD).isEmpty());
        assertEquals(List.of(), game.said());
    }

    @Test void huntBelongsToOneProfile() {
        boot(CompletableFuture.completedFuture(DATA));
        guide(1);
        assertFalse(shapes().isEmpty());
        profile(2);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(FairySoulCard.CARD).isEmpty());
    }

    /** Hypixel counts more souls than the list holds: two here, and a whole island the list does not know. */
    @Test void incompleteListSaysSo() {
        boot(CompletableFuture.completedFuture(DATA));
        warp("garden");
        guide(Map.of("Hub", "1/5", "Galatea", "0/2"));
        assertTrue(values.get(FairySoulCard.CARD).isEmpty(), "silent where the list has nothing");
        warp("hub");
        assertEquals("1/5", card().progress());
        assertEquals(2, card().unlisted());
        assertTrue(card().details().contains("Moonglade Marsh 0/2, 2 in places we do not know"), card().details().toString());
        game.kernel().settings().set(FOUND_HERE, true);
        assertEquals("3/5", card().progress());
        assertEquals(2, card().unlisted());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        guide(Map.of("Hub", "5/5"));
        assertTrue(values.get(FairySoulCard.CARD).isEmpty());
    }

    /** A soul far from the list raises the count only where the guide counts more souls than the list holds. */
    @Test void aSoulThatIsNotOnTheList() {
        boot(CompletableFuture.completedFuture(DATA));
        feet = new Vec3(300, 70, 300);
        chat("SOUL! You found a Fairy Soul!");
        assertEquals(0L, values.get(FOUND).orElseThrow(), "no guide count yet");
        guide(Map.of("Hub", "1/3"));
        chat("SOUL! You found a Fairy Soul!");
        assertEquals(1L, values.get(FOUND).orElseThrow(), "the list has all of this island: this one came from elsewhere");
        guide(Map.of("Hub", "1/5"));
        chat("You have already found that Fairy Soul!");
        assertEquals("1/5", card().progress());
        chat("SOUL! You found a Fairy Soul!");
        assertEquals("2/5", card().progress());
        assertEquals(7, shapes().size(), "all three places stay marked");
        assertTrue(finds.isEmpty());
        realWarp("winter");
        realWarp("hub");
        assertEquals("2/5", card().progress());
        guide(Map.of("Hub", "2/5"));
        assertEquals("2/5", card().progress());
    }

    @Test void aPlaceWithoutASoulDoesNotHoldTheLine() {
        boot(CompletableFuture.completedFuture(DATA));
        guide(0);
        feet = new Vec3(1.5, 70.5, 2);
        game.ticks(20);
        assertEquals("1, 70, 0", values.get(NEXT).orElseThrow());
        feet = new Vec3(1.5, 70.5, 17);
        game.ticks(20);
        assertEquals("4, 70, 0", values.get(NEXT).orElseThrow());
        assertEquals(7, shapes().size(), "it stays marked");
        feet = new Vec3(4.5, 70.5, 2);
        game.ticks(20);
        feet = new Vec3(4.5, 70.5, 17);
        game.ticks(20);
        assertEquals("60, 70, 0", values.get(NEXT).orElseThrow());
        feet = new Vec3(60.5, 70.5, 2);
        game.ticks(20);
        feet = new Vec3(60.5, 70.5, 17);
        game.ticks(20);
        assertEquals("60, 70, 0", values.get(NEXT).orElseThrow(), "all seen: from the start again");
    }

    /**
     * The tab line counts the island the player is on: 80/81 in the Hub and 29/29 on the Crimson Isle in the live
     * recordings of 2026-12-14 and -17. It was taken for the count of all of SkyBlock, so the Hub stood at 0/81.
     */
    @Test void theTabLineCountsThisIsland() {
        boot(FairySoulData.bundled());
        game.ticks(100);
        tab("Hub", "80/81");
        assertEquals(List.of(80L, 81L, 80L), counts());
        realWarp("crimson_isle");
        game.ticks(20);
        assertEquals(List.of(0L, 29L, 80L), counts(), "the Hub's list is still up: it says nothing about this island");
        tab("Crimson Isle", "29/29");
        assertEquals(List.of(29L, 29L, 109L), counts(), "the Hub's count is kept");
        realWarp("hub");
        tab("Hub", "80/81");
        assertEquals(List.of(80L, 81L, 109L), counts());
        assertTrue(values.get(FairySoulCard.CARD).isEmpty(), "nobody hunts: no card");
        assertTrue(game.alerts().isEmpty() && finds.isEmpty() && completed.isEmpty());
    }

    /** Recording 2026-12-14: the guide's items came in two parts, a tick apart. Only the first was read. */
    @Test void theGuideArrivesInTwoParts() {
        boot(FairySoulData.bundled());
        game.ticks(100);
        var first = new SlotItem(10, "minecraft:player_head", null, 1, GameText.of("The End"),
                List.of(GameText.of("Fairy Souls: 12/12")));
        var second = new SlotItem(31, "minecraft:player_head", null, 1, GameText.of("Hub"),
                List.of(GameText.of("Fairy Souls: 80/81")));
        game.accept(new Facts.MenuOpened(1, GameText.of("Fairy Souls Guide"), 54));
        game.accept(new Facts.MenuContents(1, List.of(first)));
        game.ticks(1);
        game.accept(new Facts.MenuContents(1, List.of(first, second)));
        game.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(80L, 81L, 92L), counts());
    }

    private List<Long> counts() {
        return List.of(values.get(FOUND).orElseThrow(), values.get(TOTAL).orElseThrow(), values.get(OVERALL).orElseThrow());
    }

    private void tab(String area, String souls) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), List.of(GameText.of("               Info"),
                GameText.of("Area: " + area), GameText.of(" Server: mini1A"), GameText.of(" Gems: 1"),
                GameText.of(" Fairy Souls: " + souls))));
    }

    /** The bundled list with live modes, and with a restart of every feature between them as on Hypixel. */
    @Test void bundledListAcrossWarps() {
        boot(FairySoulData.bundled());
        game.ticks(100);
        assertTrue(shapes().isEmpty() && game.said().isEmpty());
        assertTrue(values.get(FairySoulCard.CARD).isEmpty(), "a new player sees nothing");
        guide(Map.of("Hub", "12/81", "The Park", "0/12", "The End", "12/12"));
        assertEquals("12/81", card().progress());
        assertEquals(0, card().unlisted());
        assertEquals(17, card().unlistedOverall());
        assertEquals("24/295", card().overall());
        assertEquals(List.of("12 found, place unknown", "Crimson Isle 0/29", "Deep Caverns 0/22",
                "The Farming Islands 0/20", "Spider's Den 0/19", "+11 more islands"), card().details());
        assertEquals(7, shapes().size());
        realWarp("foraging_1");
        assertEquals("0/12", card().progress());
        assertEquals(7, shapes().size());
        realWarp("combat_3");
        assertTrue(shapes().isEmpty(), "the guide says The End is done");
        assertTrue(values.get(FairySoulCard.CARD).isEmpty());
        realWarp("mining_3");
        assertEquals(15L, values.get(TOTAL).orElseThrow());
        var soul = FairySoulData.bundled().join().on("dwarven_mines").getFirst();
        feet = soul.center();
        chat("SOUL! You found a Fairy Soul!");
        assertEquals("1/15", card().progress());
        assertEquals(List.of(), game.said());
    }

    private void hideyho(io.github.maltenn.skyblockultimate.api.value.ValuePublisher<Boolean> search, boolean on) {
        search.set(on);
        assertEquals(on, shapes().isEmpty(), "at once, not a second later");
        game.ticks(20);
        assertEquals(on, shapes().isEmpty());
    }

    /** The search is of the foraging module, so its value is played here. {@code SafariWaysTest} has the other half. */
    @Test void theHuntWaitsForAHideyhoSearch() {
        boot(FairySoulData.bundled());
        guide(Map.of("Critter Safari", "0/4"));
        feet = new Vec3(-49.5, 68, 22.5);
        realWarp("safari");
        game.ticks(20);
        var alone = shapes();
        var next = values.get(NEXT);
        assertFalse(alone.isEmpty());
        // The hunt first, then the search, and the other way round.
        try (var search = values.publish(HIDEYHO)) {
            hideyho(search, false);
            hideyho(search, true);
            assertEquals("0/4", card().progress());
            assertNull(card().distance(), "no metres to a place nothing leads to");
            assertTrue(values.get(DISTANCE).isPresent(), "the hunt goes on, so Floor Drops keep waiting");
            for (int i = 0; i < 60; i++) {
                feet = feet.add(i < 30 ? .5 : -.5, 0, 0);
                game.ticks(10);
                assertTrue(shapes().isEmpty(), "never both");
            }
            hideyho(search, false);
            assertEquals(alone, shapes(), "as before the search");
            assertEquals(next, values.get(NEXT));
            now = SoulHunt.LASTS;
            game.ticks(20);
            assertTrue(shapes().isEmpty());
            search.set(true);
            guide(Map.of("Critter Safari", "0/4"));
            game.ticks(20);
            assertTrue(shapes().isEmpty(), "a hunt that starts during a search");
            hideyho(search, false);
            hideyho(search, true);
        }
        // A search ends with its island, and its value goes too.
        assertFalse(shapes().isEmpty());
        realWarp("hub");
        realWarp("safari");
        game.ticks(20);
        assertEquals(alone, shapes());
        try (var search = values.publish(HIDEYHO)) {
            always();
            hideyho(search, true);
            now += SoulHunt.LASTS;
            game.ticks(20);
            assertTrue(shapes().isEmpty(), "also with marks that never rest");
            hideyho(search, false);
        }
        assertEquals(List.of(), game.said());
    }

    /** The limit of docs/own-cost.md, with 120 made-up places and a player who never stands still. */
    @Test void walkingStaysCheap() {
        var places = new ArrayList<FairySoulData.Pos>();
        for (int i = 0; i < 120; i++) places.add(new FairySoulData.Pos(i * 37 % 200, 70, i * 53 % 200));
        boot(CompletableFuture.completedFuture(new FairySoulData("made up", "fixture", 120, Map.of("hub", places), 0)));
        guide(Map.of("Hub", "0/120"));
        var thread = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long before = 0;
        for (int second = 0; second < 80; second++) {
            if (second == 20) before = thread.getCurrentThreadAllocatedBytes();
            feet = new Vec3(second * 4.3, 70, 5);
            game.ticks(20);
        }
        long each = (thread.getCurrentThreadAllocatedBytes() - before) / 60;
        assertTrue(each < 30_000, each + " bytes a second");
        System.out.println("Fairy Souls, walking past 120 places: " + each + " bytes a second");
    }

    /** The task's lore as recorded on 2026-12-14, with other numbers. */
    private void task(int xp) {
        var icon = new SlotItem(38, "minecraft:player_head", null, 1, GameText.of("Fairy Souls"), java.util.stream.Stream.of(
                "XP Task", "", "Gain XP by finding and exchanging", "Fairy Souls!", "Per 5 Fairy Souls: +10 XP", "",
                "Total Progress: 91.5%", "                          " + xp + "/590 XP", "",
                "This task is worth 1.4% of your Total", "SkyBlock XP!", "", "Visit Tia the Fairy in the Hub to",
                "exchange Fairy Souls.").map(GameText::of).toList());
        game.accept(new Facts.MenuOpened(3, GameText.of("Ways to Level Up"), 54));
        game.accept(new Facts.MenuContents(3, List.of(icon)));
    }

    private List<String> lines(String icon) {
        var menu = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class)
                .menu().orElseThrow();
        var item = menu.items().stream().filter(i -> i.name().equals(icon)).findFirst().orElseThrow();
        return game.services().tooltips().menuLines(menu, item).stream().map(line -> line.line().text()).toList();
    }

    @Test void soulsWaitingForTia() {
        boot(CompletableFuture.completedFuture(DATA));
        task(100);
        assertEquals(List.of(), lines("Fairy Souls"), "the guide was not read yet");
        assertTrue(values.get(FairySoulCard.CARD).isEmpty(), "the task is no soul hunt");
        game.accept(new Facts.MenuClosed(3));
        guide(Map.of("Hub", "3/3", "The Park", "47/60", "Miscellaneous", "9/17"));
        assertEquals(new Tia(9, 50), card().tia(), "also on an island without a soul left");
        assertEquals("59/" + DATA.max(), card().overall());
        task(100);
        assertEquals(List.of("9 souls ready for Tia: +10 SkyBlock XP \u00b7 next backpack slot at 65"), lines("Fairy Souls"));
        game.accept(new Facts.MenuClosed(3));
        realWarp("winter");
        realWarp("hub");
        assertEquals(new Tia(9, 50), card().tia());
        game.accept(new Facts.Chat(GameText.of("+10 SkyBlock XP (Fairy Souls) (45/100)"), true));
        assertTrue(values.get(FairySoulCard.CARD).isEmpty(), "she took five, four stay");
        assertEquals(List.of(), game.said());
        profile(2);
        guide(Map.of("Hub", "3/3", "The Park", "47/60", "Miscellaneous", "9/17"));
        assertTrue(values.get(FairySoulCard.CARD).isEmpty(), "nothing is known of the other profile");
    }

    @Test void guideMarksWhatIsMissing() {
        boot(CompletableFuture.completedFuture(DATA));
        game.accept(new Facts.MenuOpened(1, GameText.of("Fairy Souls Guide"), 54));
        game.accept(new Facts.MenuContents(1, List.of(icon(1, "Hub", "Fairy Souls: 12/13"),
                icon(2, "Galatea", "Fairy Souls: 5/5"), icon(3, "Miscellaneous", "Fairy Souls: 10/17"),
                icon(4, "Close", "Close"))));
        assertEquals(List.of("1", "", "7", ""), marks());
        game.accept(new Facts.MenuClosed(1));
        game.kernel().settings().set(GUIDE_MARKS, false);
        game.accept(new Facts.MenuOpened(2, GameText.of("Fairy Souls Guide"), 54));
        game.accept(new Facts.MenuContents(2, List.of(icon(1, "Hub", "Fairy Souls: 12/13"))));
        assertEquals(List.of(""), marks());
    }

    private static SlotItem icon(int slot, String name, String line) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name), List.of(GameText.of(line)));
    }

    private List<String> marks() {
        var menu = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class)
                .menu().orElseThrow();
        return menu.items().stream().map(item -> game.services().slotOverlays().menuSlotDecoration(item, menu)
                .flatMap(mark -> mark.text()).orElse("")).toList();
    }
}
