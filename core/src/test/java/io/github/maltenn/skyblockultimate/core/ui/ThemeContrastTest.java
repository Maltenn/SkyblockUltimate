package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The contrast test of design-language.md section 2.9: every built-in theme with every accent
 * choice must keep text readable. It fails the build.
 *
 * <p>A translucent screen surface is measured where it is hardest to read: over the theme's
 * opaque scrim over snow ({@code #FFFFFF}). HUD cards are measured at the lowest opacity a player
 * may pick ({@code hud_opacity_min}) over snow, sky, lava and a cave.
 *
 * <p>Round 2: surfaces are lit gradients (section 4.5.1), so every row is measured against the
 * flat colour and both lighting stops of the surface (the lighter top stop is the worst case for
 * light text, the lighter bottom stop of a sunken well and the top of the accent fill for dark ink).
 */
class ThemeContrastTest {
    private static final int SNOW = 0xFFFFFFFF;
    private static final int SKY = 0xFF78A7FF;
    private static final int LAVA = 0xFFFF8A00;
    private static final int CAVE = 0xFF101010;

    private static final List<ColorRef> SURFACES = List.of(ThemeTokens.SURFACE_SUNKEN, ThemeTokens.SURFACE,
            ThemeTokens.SURFACE_RAISED, ThemeTokens.SURFACE_HOVER, ThemeTokens.SURFACE_SELECTED,
            ThemeTokens.TOOLTIP_BACKGROUND, ThemeTokens.MENU_BACKGROUND);
    private static final List<ColorRef> SERVER = List.of(ThemeTokens.MC_DARK_BLUE, ThemeTokens.MC_DARK_GREEN,
            ThemeTokens.MC_DARK_AQUA, ThemeTokens.MC_YELLOW);
    private static final List<ColorRef> RARITIES = List.of(ThemeTokens.RARITY_COMMON, ThemeTokens.RARITY_UNCOMMON,
            ThemeTokens.RARITY_RARE, ThemeTokens.RARITY_EPIC, ThemeTokens.RARITY_LEGENDARY, ThemeTokens.RARITY_MYTHIC,
            ThemeTokens.RARITY_DIVINE, ThemeTokens.RARITY_SPECIAL, ThemeTokens.RARITY_VERY_SPECIAL,
            ThemeTokens.RARITY_ULTIMATE, ThemeTokens.RARITY_ADMIN, ThemeTokens.RARITY_UNKNOWN);
    private static final List<ColorRef[]> STATUS = List.of(
            new ColorRef[] {ThemeTokens.SUCCESS, ThemeTokens.SUCCESS_SOFT},
            new ColorRef[] {ThemeTokens.WARNING, ThemeTokens.WARNING_SOFT},
            new ColorRef[] {ThemeTokens.DANGER, ThemeTokens.DANGER_SOFT},
            new ColorRef[] {ThemeTokens.INFO, ThemeTokens.INFO_SOFT});

    @Test
    void everyThemeAndAccentPassesTheContrastTable() {
        List<String> failures = new ArrayList<>();
        for (Theme base : Themes.ALL) {
            for (Themes.Accent accent : Themes.ACCENTS) {
                Theme theme = base.derive(Id.of(base.id().value() + "_" + accent.name()),
                        Themes.colors(base, accent), Themes.worn(accent));
                String name = base.id().value() + "/" + accent.name();
                check(theme, name, failures);
                check(SafeColors.apply(theme, true), name + "/safe colours", failures);
                check(HighContrast.apply(theme, true), name + "/high contrast", failures);
                check(HighContrast.apply(SafeColors.apply(theme, true), true), name + "/both", failures);
            }
        }
        assertTrue(failures.isEmpty(), "contrast failures:\n" + String.join("\n", failures));
    }

    /** Lite's cards let more of the world through than the table's 80 %. */
    @Test
    void liteCardsReadOverSnow() {
        for (Themes.Accent accent : Themes.ACCENTS) {
            Theme lite = Themes.LITE.derive(Id.of("snow"), Themes.colors(Themes.LITE, accent), Themes.worn(accent));
            int behind = Contrast.over(lite.color(ThemeTokens.HUD_BACKGROUND), 0.73, SNOW);
            for (ColorRef text : List.of(ThemeTokens.TEXT, ThemeTokens.HUD_LABEL)) {
                double ratio = Contrast.ratio(lite.color(text), behind);
                assertTrue(ratio >= 4.5, accent.name() + ": " + text + " " + ratio);
            }
        }
    }

    /** What is on must not look like what is good, in any set, and least of all in the green one. */
    @Test
    void noAccentLooksLikeGood() {
        for (Theme base : List.of(Themes.MODERN, Themes.LITE)) {
            for (Themes.Accent accent : Themes.ACCENTS) {
                Theme theme = base.derive(Id.of("good"), Themes.colors(base, accent), Themes.worn(accent));
                for (ColorRef mark : List.of(ThemeTokens.ACCENT, ThemeTokens.ACCENT_TEXT)) {
                    double[] a = ColorSet.lab(theme.color(mark));
                    double[] b = ColorSet.lab(theme.color(ThemeTokens.SUCCESS));
                    double apart = 100 * Math.hypot(Math.hypot(a[0] - b[0], a[1] - b[1]), a[2] - b[2]);
                    assertTrue(apart >= 8, accent.name() + ": " + mark + " is " + apart + " from good");
                }
            }
        }
    }

    @Test
    void aSetTurnsThePanelsAndLeavesTheStatusColors() {
        assertEquals(List.of("indigo", "blue", "violet", "tide", "moss", "graphite"),
                Themes.ACCENTS.stream().map(Themes.Accent::name).toList(), "new ones go at the end");
        for (Themes.Accent accent : Themes.ACCENTS) {
            Theme theme = Themes.MODERN.derive(Id.of("set"), Themes.colors(Themes.MODERN, accent), Themes.worn(accent));
            boolean turned = accent.set() != null;
            for (ColorRef surface : List.of(ThemeTokens.SURFACE, ThemeTokens.BORDER, ThemeTokens.HUD_BACKGROUND)) {
                assertEquals(turned, theme.color(surface) != Themes.MODERN.color(surface), accent.name() + " " + surface);
                assertEquals(Themes.MODERN.color(surface) >>> 24, theme.color(surface) >>> 24, "alpha stays");
                assertEquals(Contrast.luminance(Themes.MODERN.color(surface)), Contrast.luminance(theme.color(surface)), 0.003);
            }
            assertEquals(turned, Themes.night(theme, 0xFF14162C) != 0xFF14162C);
            for (ColorRef same : List.of(ThemeTokens.SUCCESS, ThemeTokens.WARNING, ThemeTokens.DANGER,
                    ThemeTokens.RARITY_EPIC, ThemeTokens.MC_YELLOW, ThemeTokens.TEXT_ON_ACCENT)) {
                assertEquals(Themes.MODERN.color(same), theme.color(same));
            }
        }
    }

    @Test
    void highContrastIsOnlyThereWhenAskedFor() {
        for (Theme theme : Themes.ALL) {
            assertSame(theme, HighContrast.apply(theme, false));
            assertEquals(255, HighContrast.apply(theme, true).color(ThemeTokens.HUD_BACKGROUND) >>> 24);
            Theme noCards = theme.derive(Id.of("bare"), Map.of(Id.of("hud_background"), 0), Map.of());
            assertEquals(0, HighContrast.apply(noCards, true).color(ThemeTokens.HUD_BACKGROUND), "no card stays no card");
        }
    }

    @Test
    void contrastMathMatchesWcag() {
        assertEquals(21.0, Contrast.ratio(0xFF000000, 0xFFFFFFFF), 1e-9);
        assertEquals(1.0, Contrast.ratio(0xFF7C74FF, 0xFF7C74FF), 1e-9);
        // Figures quoted in design-language.md section 2.2.
        assertEquals(15.9, Contrast.ratio(0xFFEDEEFF, 0xFF111328), 0.1);
        assertEquals(5.4, Contrast.ratio(0xFF0B0A1E, 0xFF7C74FF), 0.1);
        assertEquals(0xFF808080, Contrast.over(0xFF000000, 0.5, 0xFFFFFFFF) & 0xFFFEFEFE);
    }

    @Test
    void theHudDefaultIsAtOrAboveTheOpacityFloor() {
        for (Theme theme : Themes.ALL) {
            float floor = theme.number(ThemeTokens.HUD_OPACITY_MIN, -1);
            assertTrue(floor >= 80, theme.id() + " floor " + floor);
            int alpha = theme.color(ThemeTokens.HUD_BACKGROUND) >>> 24;
            assertTrue(alpha * 100 / 255.0 >= floor - 0.5, theme.id() + " hud_background alpha " + alpha);
        }
    }

    private static void check(Theme t, String name, List<String> failures) {
        int backdrop = Contrast.over(t.color(ThemeTokens.SCRIM_OPAQUE), SNOW);
        java.util.function.Function<ColorRef, List<Integer>> bg = ref -> stops(t, ref).stream()
                .map(color -> Contrast.over(color, backdrop)).toList();
        Checker one = (fg, bgColor, min, what) -> {
            double ratio = Contrast.ratio(fg, bgColor);
            if (ratio < min) {
                failures.add(String.format("%s: %s is %.2f : 1, needs %.1f", name, what, ratio, min));
            }
        };
        StopChecker c = (fg, backgrounds, min, what) -> {
            String[] label = {"flat", "top stop", "bottom stop"};
            for (int i = 0; i < backgrounds.size(); i++) {
                one.check(fg, backgrounds.get(i), min, what + " (" + label[i] + ")");
            }
        };
        for (ColorRef s : List.of(ThemeTokens.SURFACE_SUNKEN, ThemeTokens.SURFACE, ThemeTokens.SURFACE_RAISED,
                ThemeTokens.SURFACE_HOVER, ThemeTokens.SURFACE_SELECTED, ThemeTokens.TOOLTIP_BACKGROUND)) {
            c.check(t.color(ThemeTokens.TEXT), bg.apply(s), 7, "text on " + s);
        }
        for (ColorRef s : SURFACES) {
            boolean strict = s.equals(ThemeTokens.SURFACE) || s.equals(ThemeTokens.SURFACE_RAISED);
            c.check(t.color(ThemeTokens.TEXT_SECONDARY), bg.apply(s), strict ? 7 : 4.5, "text_secondary on " + s);
            c.check(t.color(ThemeTokens.ACCENT_TEXT), bg.apply(s), 4.5, "accent_text on " + s);
        }
        for (ColorRef s : List.of(ThemeTokens.SURFACE, ThemeTokens.SURFACE_RAISED, ThemeTokens.SURFACE_HOVER,
                ThemeTokens.TOOLTIP_BACKGROUND)) {
            c.check(t.color(ThemeTokens.TEXT_MUTED), bg.apply(s), 4.5, "text_muted on " + s);
        }
        for (ColorRef s : List.of(ThemeTokens.SURFACE, ThemeTokens.SURFACE_RAISED)) {
            c.check(t.color(ThemeTokens.ACCENT), bg.apply(s), 3, "accent on " + s);
        }
        for (ColorRef s : List.of(ThemeTokens.ACCENT, ThemeTokens.ACCENT_HOVER, ThemeTokens.ACCENT_PRESSED)) {
            c.check(t.color(ThemeTokens.TEXT_ON_ACCENT), bg.apply(s), 4.5, "text_on_accent on " + s);
        }
        c.check(t.color(ThemeTokens.KNOB_ON), bg.apply(ThemeTokens.ACCENT), 3, "knob_on on accent");
        for (ColorRef s : List.of(ThemeTokens.SURFACE, ThemeTokens.TOOLTIP_BACKGROUND)) {
            for (ColorRef fg : SERVER) {
                c.check(t.color(fg), bg.apply(s), 4.5, fg + " on " + s);
            }
            for (ColorRef fg : RARITIES) {
                c.check(t.color(fg), bg.apply(s), 4.5, fg + " on " + s);
            }
        }
        one.check(t.color(ThemeTokens.TEXT_MUTED), Contrast.over(t.color(ThemeTokens.SCRIM_RAIL), SNOW), 4.5,
                "text_muted on scrim_rail over snow");
        for (ColorRef[] status : STATUS) {
            c.check(t.color(status[0]), bg.apply(ThemeTokens.SURFACE), 4.5, status[0] + " on surface");
            for (int surface : bg.apply(ThemeTokens.SURFACE)) {
                one.check(t.color(status[0]), Contrast.over(t.color(status[1]), surface), 4.5,
                        status[0] + " on " + status[1]);
            }
        }
        double floor = t.number(ThemeTokens.HUD_OPACITY_MIN, 0) / 100.0;
        // HUD cards use the surface lighting; measured at the card's lightest point too.
        for (int card : List.of(t.color(ThemeTokens.HUD_BACKGROUND), t.color(ThemeTokens.SURFACE_TOP))) {
            for (int world : List.of(SNOW, SKY, LAVA, CAVE)) {
                int behind = Contrast.over(card, floor, world);
                String where = String.format("card #%06X at %.0f %% over #%06X", card & 0xFFFFFF, floor * 100,
                        world & 0xFFFFFF);
                one.check(t.color(ThemeTokens.TEXT), behind, 4.5, "text on " + where);
                one.check(t.color(ThemeTokens.KEY_VALUE), behind, 4.5, "key_value on " + where);
                one.check(t.color(ThemeTokens.HUD_LABEL), behind, 4.5, "hud_label on " + where);
                one.check(t.color(ThemeTokens.TEXT_SECONDARY), behind, 4.5, "text_secondary on " + where);
            }
        }
    }

    /**
     * A surface's flat colour and its two lighting stops (section 4.5.1), each with the surface's
     * own alpha: only RGB moves in the gradient.
     */
    private static List<Integer> stops(Theme t, ColorRef surface) {
        int flat = t.color(surface);
        String base = switch (((ColorRef.Token) surface).token().value()) {
            case "surface", "menu_background", "hud_background" -> "surface";
            case "surface_raised", "tooltip_background" -> "surface_raised";
            case "accent_hover", "accent_pressed" -> null;
            default -> ((ColorRef.Token) surface).token().value();
        };
        if (base == null) {
            return List.of(flat);
        }
        int top = t.color(ColorRef.token(base + "_top"));
        int bottom = t.color(ColorRef.token(base + "_bottom"));
        return List.of(flat, Colors.rgbWithAlphaOf(top, flat), Colors.rgbWithAlphaOf(bottom, flat));
    }

    @Test
    void everySurfaceHasLightingStops() {
        for (Theme theme : Themes.ALL) {
            for (ColorRef s : SURFACES) {
                assertEquals(3, stops(theme, s).size(), theme.id() + " " + s);
            }
            for (String token : List.of("accent_top", "accent_bottom", "slot_hover_top", "slot_hover_bottom")) {
                assertTrue(theme.defines(Id.of(token)), theme.id() + " " + token);
            }
        }
    }

    @FunctionalInterface
    private interface Checker {
        void check(int foreground, int background, double minimum, String what);
    }

    @FunctionalInterface
    private interface StopChecker {
        void check(int foreground, List<Integer> backgrounds, double minimum, String what);
    }
}
