package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.pack.PackPolicy;
import io.github.maltenn.skyblockultimate.core.preset.PresetCatalog;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.core.setting.LookPreset;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The preset files (core, {@code skyblockultimate/presets}) against every feature, setting and card there is
 * (docs/settings-presets.md). Who renames one of them, or changes a default to what a preset says, fails here.
 */
class PresetFilesTest {
    private static final List<String> LEVELS = List.of(Presets.MINIMAL, Presets.EVERYTHING);
    /**
     * Marc's own answers of 2026-12-28: off for a new player whatever a preset says. Written down in Everything even
     * where the code has them off as well. Event reminders and the Skill XP card are off or hidden in the code itself (#1577): the
     * switch over all reminders has to stay on, or a single one picked in the settings would do nothing.
     */
    private static final Set<String> ANSWERED_OFF = Set.of("combat.slayer_level.alert", "fishing.rare_highlight.others_sound", "world.diana_lobby.sound");
    /** Never a preset's business: it hides things from the player, sends or goes online, or is the look of the game. */
    private static final String FORBIDDEN = "(performance|appearance|social|online|sbu|preset)\\..*|everyday\\.(streamer_mode|alias|radial)\\..*"
            + "|.*\\.(key|keys|command|share_channel)";

    private final PresetCatalog catalog = PresetCatalog.builtIn(problem -> {
        throw new AssertionError(problem);
    });

    private record Known(Setting<?> setting, FeatureDescriptor feature) {
    }

    private static Map<Id, Known> settings() {
        Map<Id, Known> out = new HashMap<>();
        for (ModuleDescriptor module : Bench.modules()) {
            for (FeatureDescriptor feature : module.features()) {
                var toggle = Setting.toggle(feature.id().value() + ".enabled", feature.enabledByDefault());
                out.put(toggle.id(), new Known(toggle, feature));
                feature.settings().get().forEach(s -> out.put(s.id(), new Known(s, feature)));
            }
        }
        return out;
    }

    /** A game with every feature running, so that every card is known. */
    private static ReplayHarness everywhere(Path folder) {
        ReplayHarness game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-14T18:00:00Z"), f -> true,
                Bench.modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000");
        game.kernel().features().setEverywhere(true);
        game.ticks(2);
        return game;
    }

    @Test
    void everyEntryNamesASettingAndChangesIt() {
        Map<Id, Known> known = settings();
        List<String> wrong = new ArrayList<>();
        for (String area : PresetCatalog.AREAS) {
            for (String level : LEVELS) {
                catalog.entries(area, level).settings().forEach((id, raw) -> {
                    String where = area + " " + level + " " + id + ": ";
                    Known one = known.get(id);
                    if (one == null) {
                        wrong.add(where + "no such setting");
                        return;
                    }
                    if (!id.value().startsWith(area + ".")) wrong.add(where + "belongs to another area");
                    if (one.feature().rating() != RulesRating.SAFE) wrong.add(where + "unclear in Hypixel's rules");
                    if (id.value().matches(FORBIDDEN)) wrong.add(where + "is no preset's business");
                    if (one.setting().kind() == Setting.Kind.TEXT) wrong.add(where + "is the player's own text");
                    var value = LookPreset.decode(one.setting(), raw);
                    if (value.isEmpty()) wrong.add(where + "cannot be " + raw);
                    else if (value.get().equals(one.setting().defaultValue()) && !ANSWERED_OFF.contains(id.value())) {
                        wrong.add(where + "is at that anyway");
                    }
                    if (!PackPolicy.travels(one.setting())) wrong.add(where + "is private or guards something");
                    if (raw.equals(new JsonPrimitive(false)) && one.setting().id().value().endsWith(".enabled")
                            && !PackPolicy.mayTurnOff(Setting.toggle(id.value(), true), one.feature().settings().get())) {
                        wrong.add(where + "would take a guard with it");
                    }
                });
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void whatMarcAnsweredIsOffForANewPlayer() {
        for (String id : ANSWERED_OFF) {
            String area = id.substring(0, id.indexOf('.'));
            assertEquals(new JsonPrimitive(false), catalog.entries(area, Presets.EVERYTHING).settings().get(Id.of(id)), id);
        }
        // Whatever comes to the files later: no preset turns a reminder on or brings the Skill XP card.
        var everyday = catalog.entries("everyday", Presets.EVERYTHING);
        assertTrue(everyday.settings().keySet().stream().noneMatch(id -> id.value().contains("remind")));
        assertFalse(everyday.cards().containsKey(Id.of("everyday.skill_tracker")));
    }

    /** These join the HUD only once they hold something, so no game here has them. Each belongs to the feature of its name. */
    private static final Set<String> LATER = Set.of("world.diana_info", "world.diana_mobs", "world.rift_motes", "world.warp_suggest");

    /** An entry for a card that is there (or not) anyway would undo itself in a shared layout (HudLayout.undoPreset). */
    @Test
    void everyCardIsThereAndChanges(@TempDir Path folder) {
        ReplayHarness game = everywhere(folder);
        Set<Id> cards = Set.copyOf(game.hud().widgets());
        List<String> wrong = new ArrayList<>();
        for (String area : PresetCatalog.AREAS) {
            for (String level : LEVELS) {
                catalog.entries(area, level).cards().forEach((id, shown) -> {
                    String where = area + " " + level + " " + id + ": ";
                    if (LATER.contains(id.value()) && !cards.contains(id)) {
                        if (!settings().containsKey(Id.of(id.value() + ".enabled"))) wrong.add(where + "no such feature");
                    } else if (!cards.contains(id)) wrong.add(where + "no such card");
                    else if (!id.value().startsWith(area + ".")) wrong.add(where + "belongs to another area");
                    else if (game.hud().defaultLayout(id).hidden() != shown) wrong.add(where + "is so anyway");
                });
            }
        }
        assertEquals(List.of(), wrong);
    }

    /** A card nobody can see because its feature is off would be a promise not kept. */
    @Test
    void theFeaturesOfTheCardsAreOn(@TempDir Path folder) {
        ReplayHarness game = Bench.preset(ReplayHarness.withServices(folder, Instant::now,
                Bench.modules().toArray(ModuleDescriptor[]::new)), Presets.EVERYTHING);
        game.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000");
        game.kernel().features().setEverywhere(true);
        game.ticks(2);
        Set<Id> cards = Set.copyOf(game.hud().widgets());
        for (String area : PresetCatalog.AREAS) {
            catalog.entries(area, Presets.EVERYTHING).cards().forEach((id, shown) -> {
                if (LATER.contains(id.value()) && !cards.contains(id)) return;
                assertTrue(cards.contains(id), id + " is of a feature that is off");
                assertFalse(game.hud().defaultLayout(id).hidden(), id + " is hidden");
            });
        }
        assertEquals(List.of(), game.errors());
    }

    private record Moment(String island, String activity, List<String> cards) {
        Moment(String island, String activity, String cards) {
            this(island, activity, List.of(cards.split(" ")));
        }
    }

    /** As full as each place gets for a player who added every card that helps there: all of these up at once. */
    private static final List<Moment> MOMENTS = List.of(
            new Moment("hub", "always", "everyday.event_timers everyday.pet everyday.cooldowns everyday.effects everyday.quiver "
                    + "everyday.pickup_log everyday.skyblock_xp"),
            new Moment("garden", "farming", "garden.hud garden.best_crop garden.rare_crops garden.tool_level garden.harvest_feast "
                    + "everyday.event_timers everyday.pet"),
            new Moment("garden", "farming", "garden.hud garden.pest_profit garden.vacuum everyday.event_timers everyday.pet"),
            new Moment("mining_3", "mining", "mining.hud mining.pickobulus mining.gem_profit mining.flowstate everyday.event_timers everyday.pet"),
            new Moment("crystal_hollows", "mining", "mining.hud mining.hollows_map mining.nucleus_profit mining.chest_loot "
                    + "everyday.pet"),
            new Moment("mineshaft", "mining", "mining.hud mining.corpse_profit everyday.event_timers everyday.pet"),
            new Moment("hub", "combat", "combat.slayer combat.slayer_profit combat.ability_areas combat.bestiary everyday.event_timers "
                    + "everyday.pet everyday.cooldowns"),
            new Moment("combat_1", "combat", "combat.slayer combat.slayer_profit combat.bestiary combat.stacks everyday.event_timers everyday.pet"),
            new Moment("combat_3", "combat", "combat.zealots combat.bestiary combat.stacks combat.area_bosses everyday.event_timers everyday.pet "
                    + "everyday.quiver"),
            new Moment("combat_3", "combat", "combat.dragon_profit combat.summons everyday.event_timers everyday.pet everyday.quiver"),
            new Moment("crimson_isle", "combat", "combat.slayer combat.slayer_profit combat.blaze_fire combat.bestiary everyday.event_timers "
                    + "everyday.pet"),
            new Moment("kuudra", "kuudra", "combat.kuudra_overview combat.kuudra_supplies dungeons.kuudra_splits "
                    + "everyday.pet everyday.quiver"),
            new Moment("dungeon", "dungeons", "dungeons.score dungeons.splits dungeons.map dungeons.puzzle_status dungeons.blessings "
                    + "dungeons.breaker everyday.pet"),
            new Moment("dungeon", "dungeons", "dungeons.score dungeons.splits dungeons.terminal_hud dungeons.term_times dungeons.blessings "
                    + "everyday.pet"),
            new Moment("fishing_1", "fishing", "fishing.tracker fishing.fights fishing.rare_highlight fishing.treasure everyday.event_timers "
                    + "everyday.pet"),
            new Moment("crimson_isle", "fishing", "fishing.tracker fishing.trophy_collection fishing.volcano fishing.fights everyday.event_timers "
                    + "everyday.pet"),
            new Moment("foraging_1", "foraging", "foraging.wood_rate foraging.sweep everyday.event_timers everyday.pet"),
            new Moment("foraging_2", "foraging", "foraging.wood_rate foraging.sweep foraging.tree_progress foraging.critters foraging.shards "
                    + "everyday.event_timers everyday.pet"));

    /** At GUI scale 3 on 1920 x 1080 and in the smallest window (854 x 480) no card covers another in any of them. */
    @Test
    void theBusiestMomentsFit(@TempDir Path folder) {
        List<String> report = new ArrayList<>();
        for (int i = 0; i < MOMENTS.size(); i++) {
            Moment moment = MOMENTS.get(i);
            ReplayHarness game = Bench.preset(ReplayHarness.withServices(folder.resolve("moment" + i),
                    () -> Instant.parse("2026-12-14T18:00:00Z"), Bench.modules().toArray(ModuleDescriptor[]::new)), Presets.EVERYTHING);
            game.warp("mini1", moment.island(), "Papaya", "00000000-0000-0000-0000-000000000000");
            game.ticks(2);
            game.showEveryCard(); // the player added all of these
            game.hud().setCardLook(CardLook.BADGE);
            Set<String> there = new java.util.HashSet<>();
            game.hud().widgets().forEach(id -> there.add(id.value()));
            List<String> missing = moment.cards().stream().filter(id -> !there.contains(id)
                    || game.hud().defaultLayout(Id.of(id)).hidden()).toList();
            if (!missing.isEmpty()) {
                report.add(moment.island() + " " + moment.activity() + " never shows " + missing);
                continue;
            }
            for (int[] size : new int[][] {{640, 360, 3}, {427, 240, 2}}) {
                Set<String> met = covered(game, moment.cards(), size, moment.activity());
                if (met.isEmpty()) continue;
                // Which of the preset's cards would have to go, for whoever has to decide.
                List<String> cure = moment.cards().stream().filter(one -> covered(game, moment.cards().stream()
                        .filter(id -> !id.equals(one)).toList(), size, moment.activity()).isEmpty()).toList();
                report.add(size[0] + "x" + size[1] + " " + moment.island() + " " + moment.activity() + ": " + met + ", none without one of " + cure);
            }
        }
        assertEquals(List.of(), report);
    }

    private static Set<String> covered(ReplayHarness game, List<String> cards, int[] size, String activity) {
        HudLayout layout = new HudLayout();
        layout.preset(game.hud().layout().whole().base().entrySet().stream().collect(
                java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> !e.getValue().hidden())));
        for (Id id : game.hud().widgets()) {
            if (!cards.contains(id.value())) layout.put(null, id, game.hud().defaultLayout(id).withHidden(true));
        }
        HudEditor editor = new HudEditor(layout, game.hud(), id -> { });
        Rect board = new Rect(size[0] - 123, size[1] / 2f - 50, 123, 90);
        editor.setScreen(size[0], size[1], size[2], Map.of(VanillaElement.SIDEBAR, board,
                VanillaElement.BOSS_BAR, new Rect(size[0] / 2f - 91, 3, 182, 14)));
        editor.setKeepClear(Set.of(VanillaElement.BOSS_BAR));
        editor.setReserved(List.of(VanillaLayout.bottomZone(size[0], size[1]), board));
        editor.setActivity(activity);
        // Picked cards are on the canvas whether or not they hold something right now.
        editor.select(cards.stream().map(Id::of).toArray(Id[]::new));
        Map<Id, Rect> rects = editor.rects();
        Set<String> met = new java.util.TreeSet<>();
        List<Id> shown = game.hud().widgets().stream().filter(id -> cards.contains(id.value()) && rects.containsKey(id)).toList();
        for (int i = 0; i < shown.size(); i++) {
            for (int j = i + 1; j < shown.size(); j++) {
                if (rects.get(shown.get(i)).intersects(rects.get(shown.get(j)))) met.add(shown.get(i) + "/" + shown.get(j));
            }
        }
        return met;
    }

    @Test
    void aPresetLeavesNoEntryInThePlayersLayout(@TempDir Path folder) {
        ReplayHarness game = Bench.preset(everywhere(folder), Presets.EVERYTHING);
        assertEquals(Map.<Id, WidgetLayout>of(), game.hud().layout().base());
        // Back and forth: exactly the cards of Balanced again.
        var before = shown(everywhere(folder.resolve("plain")));
        game.kernel().presets().pick(Presets.MINIMAL);
        game.kernel().presets().pick(Presets.BALANCED);
        assertEquals(before, shown(game));
    }

    /**
     * What a new player has on beside the defaults keeps to the limits of BudgetTest. Not in that class: it would warm up
     * the code differently there, and some limits are within a few bytes of what a feature takes.
     */
    @Test
    void everythingStaysWithinBudget(@TempDir Path folder) throws java.io.IOException {
        var recordings = Bench.recordings(Path.of(System.getProperty("sbu.recordings")));
        var shares = Bench.lookedAt(look -> Bench.shares(recordings, folder.resolve("look-" + look), 2,
                game -> Bench.preset(game, Presets.EVERYTHING)));
        assertEquals(List.of(), Budget.over(shares));
    }

    private static List<Id> shown(ReplayHarness game) {
        return game.hud().widgets().stream().filter(id -> !game.hud().defaultLayout(id).hidden()).sorted(
                java.util.Comparator.comparing(Id::value)).toList();
    }
}
