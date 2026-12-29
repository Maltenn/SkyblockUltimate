package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShardGoalsTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final Set<String> USED = Set.of("foraging.hunting_box", "foraging.shard_goals", "foraging.fusion",
            "foraging.attributes");
    private static final String CAUGHT = "You caught a Cinderbat Shard!";
    private static final String SENT = "You sent a Cinderbat Shard to your Hunting Box.";

    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private final List<Map<String, Object>> reached = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> USED.contains(f.id().toString())).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.services().triggers().listen(Id.of("foraging.goal_reached"), reached::add);
        game.prices().bazaar("SHARD_CINDER_BAT", 20, 10);
        game.warp("mini1", "hub", "Apple", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
        game.ticks(3);
    }

    private String shard(String input) {
        var reply = game.services().modCommands().run("shard " + input);
        game.ticks(2);
        return reply.text();
    }

    private void box(int owned, int more) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Hunting Box"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:player_head", null, 1,
                GameText.of("Cinderbat Shard"), List.of("Agility IX (Combat)", "Owned: " + owned + " Shards",
                "Syphon " + more + " more shards to level up!", "R2").stream().map(GameText::of).toList()))));
        game.ticks(3);
    }

    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var canvas = new TextCanvas(120, 80);
        game.services().menuPanels().update(new MenuContents(menu, List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        game.services().menuPanels().drawList().replay(canvas);
        return canvas.toString();
    }

    private GoalPlan.Row row() { return values.get(GoalCard.KEY).orElseThrow().plan().row("SHARD_CINDER_BAT"); }

    @Test void nothingShowsWithoutAGoal() {
        box(3, 5);
        chat(CAUGHT);
        assertTrue(values.get(GoalCard.KEY).isEmpty());
        assertTrue(values.get(ShardGoals.OPEN).isEmpty());
        assertFalse(panel().contains("Shard goals"));
        assertEquals(Element.EMPTY, GoalCard.render(values));
        assertNotEquals(Element.EMPTY, GoalCard.render(GoalCard.widget().previewReader()));
    }

    @Test void catchesCountAndTheBoxSettlesThem() {
        box(3, 5);
        assertEquals("Cinderbat: 3/5", shard("add cinderbat 5"));
        assertTrue(values.get(GoalCard.KEY).isEmpty(), "a card only for a goal that moved");
        assertTrue(panel().contains("Shard goals"));
        chat(CAUGHT);
        assertEquals(4, row().have());
        box(4, 4);
        assertEquals(4, row().have(), "the box holds it now: not twice");
        assertEquals(List.of(), reached);
        chat(CAUGHT);
        assertEquals(1, reached.size());
        assertEquals("Cinderbat", reached.getFirst().get("name"));
        now = now.plusSeconds(200);
        game.ticks(101);
        assertTrue(values.get(GoalCard.KEY).isEmpty(), "quiet again after a while");
        chat(CAUGHT);
        assertEquals(1, reached.size(), "told once");
    }

    @Test void theCardNamesTheGoalThatMovedAndGoesAfterAMinute() {
        box(3, 5);
        shard("add cinderbat 5");
        assertEquals("Hideonleaf: 0/40", shard("add hideonleaf 40"));
        chat(CAUGHT);
        String card = GoalCard.render(values).toString();
        assertTrue(card.contains("Cinderbat"), card);
        assertFalse(card.contains("Hideonleaf"), card);
        values.publish(HudWidget.EXPANDED).set(true);
        assertTrue(GoalCard.render(values).toString().contains("Hideonleaf"), "the details key shows the others");
        now = now.plusSeconds(61);
        game.ticks(101);
        assertTrue(values.get(GoalCard.KEY).isEmpty());
    }

    private void boxFeature(boolean on) {
        game.kernel().settings().set(Setting.toggle("foraging.hunting_box.enabled", true), on);
        game.kernel().features().refresh();
        game.ticks(2);
    }

    /** The Hunting Box is another feature: its pages and what is sent there still count for a goal. */
    @Test void theBoxCountsWithItsOwnFeatureOff() {
        boxFeature(false);
        box(3, 5);
        assertEquals("Cinderbat: 3/50", shard("add Cinderbat 50"));
        assertFalse(panel().contains("Hunting Box"), "nothing of the feature that is off: " + panel());
        chat(SENT);
        assertEquals(4, row().have());
        box(4, 4);
        assertEquals(4, row().have(), "the box holds it now: not twice");
        assertTrue(values.get(BoxCard.KEY).isEmpty());
        assertTrue(values.get(HuntingBox.SHARDS).isEmpty());
        assertEquals(List.of(), game.alerts());

        game.warp("mini2", "hub", "Apple", ONE);
        chat(SENT);
        assertEquals(5, row().have());
        boxFeature(true);
        assertEquals(5L, values.get(HuntingBox.SHARDS).orElseThrow(), "the feature goes on from there");
        chat(SENT);
        assertEquals(6, row().have(), "counted by one of them");
        assertEquals(6L, values.get(HuntingBox.SHARDS).orElseThrow());
    }

    @Test void sentShardsAreCountedByTheBoxOnce() {
        box(3, 5);
        shard("add Cinderbat 50");
        chat(SENT);
        assertEquals(4, row().have());
    }

    private void intoTheInventory(int count) {
        game.kernel().events().post(new ItemGained("ATTRIBUTE_SHARD", "ATTRIBUTE_SHARD", "Cinderbat Shard", count));
        game.ticks(2);
    }

    @Test void aCatchCarriedToTheBoxCountsOnceAlsoAfterAWarp() {
        box(3, 5);
        shard("add Cinderbat 50");
        chat(CAUGHT);
        intoTheInventory(1);
        assertEquals(4, row().have());
        game.warp("mini2", "foraging_3", "Apple", ONE);
        chat(SENT);
        assertEquals(4, row().have(), "the same shard, now in the box");
        now = now.plusSeconds(10);
        intoTheInventory(1);
        chat(CAUGHT);
        chat("You sent 3 Cinderbat Shards to your Hunting Box.");
        assertEquals(7, row().have(), "one was the catch, two were bought");
        box(7, 1);
        assertEquals("Cinderbat 7/50", shard("list"));
    }

    @Test void boughtShardsAddToCatchesThatWentStraightToTheBox() {
        box(3, 5);
        shard("add Cinderbat 50");
        chat(CAUGHT);
        now = now.plusSeconds(10);
        intoTheInventory(1);
        chat(SENT);
        assertEquals(5, row().have());
    }

    @Test void aWarpKeepsGoalsAndTellsNothingAgain() {
        box(3, 5);
        shard("add Cinderbat 4");
        chat(CAUGHT);
        assertEquals(1, reached.size());
        game.warp("mini2", "foraging_3", "Apple", ONE);
        game.ticks(5);
        assertEquals(1, reached.size());
        assertEquals("Cinderbat 4/4", shard("list"));
    }

    @Test void theMenuShowsAReachedGoalWithoutAnnouncingIt() {
        shard("add Cinderbat 4");
        box(9, 5);
        assertEquals(List.of(), reached);
        assertEquals("Cinderbat 9/4", shard("list"));
    }

    @Test void costOnlyWhereTheMarketCounts() {
        box(3, 5);
        shard("add Cinderbat 5");
        assertEquals(40L, values.get(ShardGoals.COST).orElseThrow());
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        game.ticks(2);
        assertTrue(values.get(ShardGoals.COST).isEmpty());
    }

    @Test void theKeyTurnsAShardIntoAGoalAndBack() {
        box(3, 5);
        press("Cinderbat Shard", "Hunting Box");
        assertTrue(shard("list").startsWith("Cinderbat 3/"));
        press("Cinderbat Shard", "Hunting Box");
        assertTrue(shard("list").startsWith("No shard goals"));
        press("Cod", "Chest");
        assertTrue(shard("list").startsWith("No shard goals"), "a fish is no shard");
        press("Cod Shard", "Chest");
        assertTrue(shard("list").startsWith("Cod 0/"));
    }

    @Test void onlyAShardTakesTheKeyFromTheOthersOnIt() {
        assertTrue(ShardGoals.shard(over("Cinderbat Shard", "Chest")).isPresent());
        assertTrue(ShardGoals.shard(over("Cinderbat", "(1/3) Hunting Box")).isPresent());
        assertTrue(ShardGoals.shard(over("Cod", "Chest")).isEmpty());
        assertTrue(ShardGoals.shard(over("Enchanted Cobblestone", "Hunting Box")).isEmpty());
        assertTrue(ShardGoals.shard(over("Prismarine Shard", "Chest")).isEmpty());
    }

    private static ItemKeyPressed over(String name, String title) {
        return new ItemKeyPressed(ShardGoals.KEY_ACTION, Optional.empty(), name, List.of(), Optional.of(title));
    }

    private void press(String name, String title) {
        game.kernel().events().post(over(name, title));
        game.ticks(2);
    }

    @Test void wrongInputIsExplained() {
        assertTrue(shard("add Nobody").contains("No shard is called Nobody"));
        assertTrue(shard("add Cinderbat 0").contains("Type max or a number"));
        assertTrue(shard("remove Cinderbat").contains("not one of your goals"));
        shard("add Cinderbat");
        assertTrue(shard("clear").contains("/sbu shard clear confirm"), "asks first");
        assertEquals("1 goal removed", shard("clear confirm"));
    }

    @Test void oneShardGetsOneLine() {
        var settings = game.kernel().settings();
        settings.set(HuntingBox.ALERT_READY, true);
        settings.set(HuntingBox.SOUND, true);
        List<String> lines = new ArrayList<>();
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        List<Map<String, Object>> ready = new ArrayList<>();
        game.services().triggers().listen(Id.of("foraging.box_level_ready"), ready::add);
        box(4, 5);
        shard("add Cinderbat 5");
        chat(SENT);
        assertEquals(1, ready.size(), "ready to level by the same shard");
        assertEquals(List.of("Cinderbat goal reached"), lines);
        assertEquals(List.of(), game.alerts(), "the sound goes with its line");
    }

    @Test void withoutAGoalTheBoxStillSpeaks() {
        game.kernel().settings().set(HuntingBox.ALERT_READY, true);
        List<String> lines = new ArrayList<>();
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        box(4, 5);
        chat(SENT);
        assertEquals(List.of("Cinderbat ready to level"), lines);
    }
}
