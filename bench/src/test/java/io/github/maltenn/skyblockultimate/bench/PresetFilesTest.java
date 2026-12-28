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
import java.util.TreeMap;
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
     * where the code has them off as well.
     */
    private static final Set<String> ANSWERED_OFF = Set.of("everyday.event_timers.remind", "combat.slayer_level.alert",
            "fishing.rare_highlight.others_sound", "world.diana_lobby.sound");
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
    }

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
                    if (!cards.contains(id)) wrong.add(where + "no such card");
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
                assertTrue(cards.contains(id), id + " is of a feature that is off");
                assertFalse(game.hud().defaultLayout(id).hidden(), id + " is hidden");
            });
        }
        assertEquals(List.of(), game.errors());
    }

    /** Where the cards of an island may meet, the player on the preset Everything and nothing moved. */
    private static final Map<String, String> ISLANDS = new TreeMap<>(Map.ofEntries(Map.entry("hub", "always"),
            Map.entry("garden", "farming"), Map.entry("foraging_1", "foraging"), Map.entry("foraging_2", "foraging"),
            Map.entry("mining_3", "mining"), Map.entry("crystal_hollows", "mining"), Map.entry("mineshaft", "mining"),
            Map.entry("fishing_1", "fishing"), Map.entry("crimson_isle", "combat"), Map.entry("combat_1", "combat"),
            Map.entry("combat_3", "combat"), Map.entry("kuudra", "kuudra"), Map.entry("dungeon", "dungeons"), Map.entry("rift", "rift")));

    /**
     * Every card of an island at once, each with its preview, which is about as full as it gets: more than ever shows
     * together. At GUI scale 3 on 1920 x 1080 and in the smallest window none covers another, except where they do so
     * without the preset as well.
     */
    @Test
    void theCardsOfAnIslandFitTogether(@TempDir Path folder) {
        List<String> report = new ArrayList<>();
        Map<String, Set<String>> pairs = new TreeMap<>();
        for (String level : List.of(Presets.BALANCED, Presets.EVERYTHING)) {
            for (int[] size : new int[][] {{640, 360, 3}, {427, 240, 2}}) {
                ISLANDS.forEach((island, activity) -> {
                    String where = size[0] + "x" + size[1] + " " + island;
                    ReplayHarness game = Bench.preset(ReplayHarness.withServices(folder.resolve(level + size[0] + island),
                            () -> Instant.parse("2026-12-14T18:00:00Z"), Bench.modules().toArray(ModuleDescriptor[]::new)), level);
                    game.warp("mini1", island, "Papaya", "00000000-0000-0000-0000-000000000000");
                    game.ticks(2);
                    game.hud().setCardLook(CardLook.BADGE);
                    HudEditor editor = new HudEditor(game.hud().layout(), game.hud(), id -> { });
                    Rect board = new Rect(size[0] - 123, size[1] / 2f - 50, 123, 90);
                    editor.setScreen(size[0], size[1], size[2], Map.of(VanillaElement.SIDEBAR, board,
                            VanillaElement.BOSS_BAR, new Rect(size[0] / 2f - 91, 3, 182, 14)));
                    editor.setKeepClear(Set.of(VanillaElement.BOSS_BAR));
                    editor.setReserved(List.of(VanillaLayout.bottomZone(size[0], size[1]), board));
                    editor.setActivity(activity);
                    editor.rects();
                    Set<String> met = new java.util.TreeSet<>();
                    editor.overlaps().forEach(pair -> met.add(pair.toString()));
                    pairs.put(where + " " + level, met);
                    long shown = editor.widgets().stream().filter(editor::onCanvas).count();
                    if (level.equals(Presets.EVERYTHING)) {
                        met.removeAll(pairs.get(where + " " + Presets.BALANCED));
                        System.out.println("PRESET FIT " + where + ": " + shown + " cards, new overlaps " + met);
                        if (!met.isEmpty()) report.add(where + ", " + shown + " cards: " + met);
                    }
                });
            }
        }
        assertEquals(List.of(), report);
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

    private static List<Id> shown(ReplayHarness game) {
        return game.hud().widgets().stream().filter(id -> !game.hud().defaultLayout(id).hidden()).sorted(
                java.util.Comparator.comparing(Id::value)).toList();
    }
}
