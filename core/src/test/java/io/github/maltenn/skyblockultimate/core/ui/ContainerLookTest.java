package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The container panel, slot wells, hover well and rarity floor (design-language.md 9.4, 9.5, 6.2). */
class ContainerLookTest {
    private static class Calls implements Painter {
        final List<String> calls = new ArrayList<>();
        int clipDepth;

        @Override
        public void fillRect(float x, float y, float w, float h, float radius, int argb) {
            calls.add("fill " + Integer.toHexString(argb));
        }

        @Override
        public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
            calls.add("stroke " + Integer.toHexString(argb) + " " + w);
        }

        @Override
        public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
        }

        @Override
        public void item(String itemId, float x, float y, float size) {
        }

        @Override
        public void pushClip(float x, float y, float w, float h) {
            clipDepth++;
            calls.add("clip");
        }

        @Override
        public void popClip() {
            clipDepth--;
        }

        @Override
        public void pushTransform(float tx, float ty, float scale) {
        }

        @Override
        public void popTransform() {
        }

        @Override
        public void fillGradient(float x, float y, float w, float h, float r, int top, int mid, float stop, int bottom) {
            calls.add("gradient " + Integer.toHexString(top) + " " + Integer.toHexString(bottom) + " y" + y);
        }

        @Override
        public void grain(float x, float y, float w, float h, float r, float peak) {
            calls.add("grain " + peak);
        }

        @Override
        public void shadow(float x, float y, float w, float h, float r, float spread, float dy, int argb) {
            calls.add("shadow " + Integer.toHexString(argb));
        }

        @Override
        public void radialLight(float cx, float cy, float rx, float ry, int argb) {
            assertTrue(clipDepth > 0, "a light is always clipped to its panel");
            calls.add("light " + Integer.toHexString(argb));
        }
    }

    @Test
    void theFrontmostPanelIsLitByTheKeyLightAndTheSupportingOneIsQuieter() {
        Theme theme = Themes.MODERN;
        Calls front = new Calls();
        ContainerLook.panel(front, theme, 0, 0, 176, 80, true);
        Calls support = new Calls();
        ContainerLook.panel(support, theme, 0, 0, 176, 90, false);

        assertTrue(front.calls.contains("light " + Integer.toHexString(theme.color(ThemeTokens.KEY_LIGHT))));
        assertFalse(support.calls.contains("light " + Integer.toHexString(theme.color(ThemeTokens.KEY_LIGHT))));
        assertTrue(support.calls.contains("light " + Integer.toHexString(theme.color(ThemeTokens.SHEEN))));
        // Lighter shadows under the supporting panel: 26 % and 36 % against 30 % and 50 %.
        assertTrue(front.calls.contains("shadow 4d000000") && front.calls.contains("shadow 80030410"));
        assertTrue(support.calls.contains("shadow 42000000") && support.calls.contains("shadow 5c030410"));
        // One surface step darker: the supporting panel ends in the sunken colour.
        int menu = theme.color(ThemeTokens.MENU_BACKGROUND);
        String sunkenFoot = Integer.toHexString(Colors.rgbWithAlphaOf(theme.color(ThemeTokens.SURFACE_SUNKEN), menu));
        assertTrue(support.calls.stream().anyMatch(c -> c.startsWith("gradient ") && c.contains(" " + sunkenFoot + " ")));
        assertEquals(0, front.clipDepth);
        assertEquals(0, support.clipDepth);
    }

    @Test
    void onlyThePixelLookGivesPanelsTheirPixelGrain() {
        Calls lite = new Calls();
        ContainerLook.panel(lite, Themes.LITE, 0, 0, 176, 80, true);
        long specks = lite.calls.stream().filter(c -> c.equals("fill affffff") || c.equals("fill 1c000000")).count();
        // A sparse speckle: about one pixel in ten of the 172 x 76 inside, never a wash.
        assertTrue(specks > 500 && specks < 2500, "pixel grain specks: " + specks);
        Calls again = new Calls();
        ContainerLook.panel(again, Themes.LITE, 0, 0, 176, 80, true);
        assertEquals(lite.calls, again.calls, "the grain is fixed, so it never shimmers");
        Calls modern = new Calls();
        ContainerLook.panel(modern, Themes.MODERN, 0, 0, 176, 80, true);
        assertFalse(modern.calls.contains("fill affffff"));
    }

    @Test
    void wellsFollowTheSlotState() {
        Theme theme = Themes.MODERN;
        Calls none = new Calls();
        ContainerLook.well(none, theme, ContainerLook.Well.NONE, 7, 17);
        assertTrue(none.calls.isEmpty());

        Calls empty = new Calls();
        ContainerLook.well(empty, theme, ContainerLook.Well.EMPTY, 7, 17);
        // Round 8, blocky: the gradient, then the pressed-in bevel (dark top and left, light foot and right).
        assertEquals(5, empty.calls.size(), empty.calls.toString());
        assertEquals(2, empty.calls.stream().filter(("fill " + Integer.toHexString(theme.color(ThemeTokens.BEVEL_DARK)))::equals).count());
        assertEquals(2, empty.calls.stream().filter(("fill " + Integer.toHexString(theme.color(ThemeTokens.BEVEL_LIGHT)))::equals).count());
        assertTrue(empty.calls.getFirst().startsWith("gradient 99"), "slot_empty keeps its 60 % alpha");

        Calls filled = new Calls();
        ContainerLook.well(filled, theme, ContainerLook.Well.FILLED, 7, 17);
        assertTrue(filled.calls.stream().anyMatch(c -> c.startsWith("grain")));
        assertTrue(filled.calls.size() >= 4, "gradient, grain, inner shadow and lip: " + filled.calls);

        Calls hover = new Calls();
        ContainerLook.hoverWell(hover, theme, 7, 17);
        assertTrue(hover.calls.contains("stroke " + Integer.toHexString(theme.color(ThemeTokens.SLOT_HOVER_EDGE)) + " 17.0"));
    }

    @Test
    void thePixelLookHasNoHalfPixelsAndNoFades() {
        Theme lite = Themes.LITE;
        for (ContainerLook.Well kind : ContainerLook.Well.values()) {
            whole(out -> ContainerLook.well(out, lite, kind, 7, 17));
        }
        whole(out -> ContainerLook.hoverWell(out, lite, 7, 17));
        whole(out -> ContainerLook.rarityFloor(out, lite, 7, 17, 0xFFB547));
    }

    /** Every rectangle on whole pixels inside the cell at 7, 17, and every gradient one flat color. */
    private static void whole(java.util.function.Consumer<Painter> drawing) {
        drawing.accept(new Calls() {
            @Override
            public void fillRect(float x, float y, float w, float h, float radius, int argb) {
                for (float v : new float[] {x, y, w, h}) {
                    assertEquals(Math.round(v), v);
                }
                assertTrue(x >= 7 && y >= 17 && x + w <= 25 && y + h <= 35, x + " " + y + " " + w + " " + h);
            }

            @Override
            public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
                fillRect(x, y, w, h, radius, argb);
            }

            @Override
            public void fillGradient(float x, float y, float w, float h, float r, int top, int mid, float stop, int bottom) {
                fillRect(x, y, w, h, r, top);
                assertTrue(top == mid && mid == bottom, "a gradient in the pixel look");
            }

            @Override
            public void fillHorizontalGradient(float x, float y, float w, float h, float r, int left, int mid, float stop,
                    int right) {
                fillGradient(x, y, w, h, r, left, mid, stop, right);
            }
        });
    }

    @Test
    void theRarityFloorRisesFromNothingToSixteenPercent() {
        Calls floor = new Calls();
        ContainerLook.rarityFloor(floor, Themes.MODERN, 0, 0, 0xFFB547);
        String gradient = floor.calls.getFirst();
        assertTrue(gradient.startsWith("gradient ffb547 29ffb547"), gradient);
        assertTrue(floor.calls.contains("fill 73ffb547"), "the floor line at 45 %: " + floor.calls);

        Calls vanilla = new Calls();
        ContainerLook.rarityFloor(vanilla, Themes.VANILLA, 0, 0, 0xFFB547);
        assertTrue(vanilla.calls.isEmpty());
    }
}
