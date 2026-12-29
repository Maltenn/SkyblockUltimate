package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.hud.*;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoomLayoutTest {
    private static final Id ROOMS = Id.of("dungeons.rooms");
    private static final Id BREAKER = Id.of("dungeons.breaker");

    @Test
    void roomsLeaveTheDungeonsTabInPlace(@TempDir Path folder) {
        assertOnlyCardAdded(dungeonHud(folder), ROOMS, 4);
    }

    @Test
    void breakerLeavesEveryOtherDungeonCardInPlace(@TempDir Path folder) {
        var hud = dungeonHud(folder);
        for (int scale = 2; scale <= 4; scale++) {
            assertOnlyCardAdded(hud, BREAKER, scale);
        }
    }

    /** Whatever stands in the middle goes around it, or it could end up over the crosshair. */
    @Test
    void theArrowToTheNextStepStaysBelowTheCrosshair(@TempDir Path folder) {
        var hud = dungeonHud(folder);
        for (int scale = 2; scale <= 4; scale++) {
            Rect arrow = layout(hud, Set.of(), scale).get(Id.of("dungeons.copilot_aim"));
            assertEquals(1080 / scale / 2f + 15, arrow.y(), "GUI scale " + scale);
            assertEquals(1920 / scale / 2f, arrow.x() + arrow.width() / 2, "GUI scale " + scale);
        }
    }

    private static HudRuntime dungeonHud(Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().getFirst());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dungeon", null));
        return game.hud();
    }

    private static void assertOnlyCardAdded(HudRuntime hud, Id card, int scale) {
        var before = layout(hud, Set.of(card), scale);
        var after = layout(hud, Set.of(), scale);
        assertNotNull(after.remove(card));
        assertEquals(before, after, "GUI scale " + scale);
    }

    private static Map<Id, Rect> layout(HudRuntime hud, Set<Id> excluded, int scale) {
        var added = new HudLayout();
        for (String card : List.of("dungeons.rooms", "dungeons.breaker")) {
            added.put(null, Id.of(card), hud.defaultLayout(Id.of(card)).withHidden(false));
        }
        var editor = new HudEditor(added, new Tab(hud, excluded), ignored -> {});
        var state = new VanillaLayout.State(1, 13, 86, 320, 180, 1, 0, 0, 1, false, 0, 0, 0);
        int width = 1920 / scale;
        int height = 1080 / scale;
        editor.setScreen(width, height, scale, VanillaLayout.compute(width, height, state));
        editor.setKeepClear(Set.of(VanillaElement.BOSS_BAR));
        editor.setActivity("dungeons");
        var rects = new LinkedHashMap<>(editor.rects());
        rects.keySet().removeIf(id -> !editor.onCanvas(id));
        assertEquals(List.of(), editor.overlaps(), "GUI scale " + scale);
        return rects;
    }

    // Approximate preview sizes from sbu-gametest-editor-activity-tabs and the #984 failure.
    // Include the two live top-left cards and Kuudra history from outside the dungeon island.
    // The harness's fixed-width font makes the score stack too wide even without Rooms at scale four.
    private record Tab(HudRuntime hud, Set<Id> excluded) implements WidgetCatalog {
        public List<Id> widgets() {
            var ids = new ArrayList<Id>();
            ids.add(Id.of("everyday.contest"));
            ids.add(Id.of("everyday.farming"));
            ids.add(Id.of("dungeons.kuudra_records"));
            hud.widgets().stream().filter(id -> id.value().startsWith("dungeons."))
                    .filter(id -> !excluded.contains(id)).forEach(ids::add);
            return ids;
        }

        public Placement defaultPlacement(Id id) {
            // Kuudra history follows the hidden combat.slayer stack in the full client.
            if (id.value().equals("dungeons.kuudra_records")) {
                return Placement.screen(Anchor.TOP_RIGHT, 0, 186);
            }
            if (id.value().equals("everyday.contest")) return Placement.screen(Anchor.TOP_LEFT, 8, 8);
            if (id.value().equals("everyday.farming")) return Placement.screen(Anchor.TOP_LEFT, 8, 34);
            return hud.defaultPlacement(id);
        }

        public Size previewSize(Id id) {
            return switch (id.value()) {
                case "everyday.contest" -> new Size(121, 23);
                case "everyday.farming" -> new Size(111, 23);
                case "dungeons.class_milestone" -> new Size(108, 36);
                case "dungeons.copilot" -> new Size(150, 40);
                case "dungeons.copilot_aim" -> new Size(40, 10);
                case "dungeons.guardians" -> new Size(196, 36);
                case "dungeons.invincibility" -> new Size(88, 41);
                case "dungeons.kuudra_records" -> new Size(94, 59);
                case "dungeons.m7_dragons" -> new Size(103, 41);
                case "dungeons.map" -> new Size(105, 102);
                case "dungeons.rooms" -> new Size(116, 23);
                case "dungeons.score" -> new Size(172, 70);
                case "dungeons.spring_boots" -> new Size(132, 41);
                case "dungeons.teammates" -> new Size(183, 36);
                case "dungeons.terminal_hud" -> new Size(105, 42);
                case "dungeons.terracotta" -> new Size(105, 34);
                case "dungeons.tick_timers" -> new Size(159, 41);
                default -> hud.previewSize(id);
            };
        }

        public WidgetLayout defaultLayout(Id id) {
            return hud.widgets().contains(id) ? hud.defaultLayout(id) : WidgetCatalog.super.defaultLayout(id);
        }

        public Id place(Id id) { return hud.widgets().contains(id) ? hud.place(id) : id; }
        public String name(Id id) { return id.value(); }
        public Id settingsLink(Id id) { return id; }
        public void paintPreview(Id id, DrawList out) {}
    }
}
