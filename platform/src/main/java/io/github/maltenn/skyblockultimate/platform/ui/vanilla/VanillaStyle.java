package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Our look on the game's own UI (design-language.md 9.6 to 9.10): tooltips, the chat backing, the
 * tab list, the scoreboard, the boss bar and the server colour table on chat and the action bar.
 * The feature {@code appearance.game_ui} (in the Appearance module) carries a switch for each
 * area; switching the feature off, or choosing the vanilla theme, leaves the game's UI untouched.
 *
 * <p>The hooks are optional mixins (the mixin config is not required and every injector has
 * {@code require = 0}); each area that throws switches itself off for the session and the vanilla
 * drawing runs instead, so a broken hook never breaks the game's UI. Client thread only.
 */
public final class VanillaStyle {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    public static final Setting<Boolean> TOOLTIPS = Setting.toggle("appearance.game_ui.tooltips", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("appearance.game_ui.chat", true);
    public static final Setting<Boolean> TAB_LIST = Setting.toggle("appearance.game_ui.tab_list", true);
    /** Hypixel's tab list header and footer (ads, store links): hidden by default (9.8). */
    public static final Setting<Boolean> TAB_HEADER = Setting.toggle("appearance.game_ui.tab_header", false);
    /** The scoreboard as a HUD card; off is "vanilla scoreboard" (9.9). */
    public static final Setting<Boolean> SCOREBOARD = Setting.toggle("appearance.game_ui.scoreboard", true);
    /** Hypixel's "SKYBLOCK" title over the scoreboard: hidden by default. */
    public static final Setting<Boolean> SCOREBOARD_TITLE = Setting.toggle("appearance.game_ui.scoreboard_title", false);
    /** The server's website line and the lobby id on the scoreboard: hidden by default. */
    public static final Setting<Boolean> SCOREBOARD_SERVER = Setting.toggle("appearance.game_ui.scoreboard_server", false);
    /**
     * How the scoreboard looks (round 6): {@code auto} picks the look's own (round 10: Overhaul frame,
     * Lite the game's own scoreboard); the others are the round 6 study's variants, kept as a choice.
     */
    public static final Setting<String> SCOREBOARD_STYLE = Setting.choice("appearance.game_ui.scoreboard_style", "auto",
            "auto", "frame", "glass", "fade", "compact", "minimal", "strip", "pixel", "card");
    public static final Setting<Boolean> BOSS_BAR = Setting.toggle("appearance.game_ui.boss_bar", true);
    /**
     * The potion effect icons on the HUD and the effect boxes beside the inventory (round 5, Marc:
     * "potion effects never displayed"): off by default in every look, Classic included.
     */
    public static final Setting<Boolean> POTION_EFFECTS = Setting.toggle("appearance.game_ui.potion_effects", false);
    /** Skips the server colour table everywhere (2.7). */
    public static final Setting<Boolean> ORIGINAL_COLORS = Setting.toggle("appearance.game_ui.original_colors", false);

    static final Id FEATURE = Id.of("appearance.game_ui");
    private static final List<Setting<?>> SETTINGS = List.of(TOOLTIPS, CHAT, TAB_LIST, TAB_HEADER, SCOREBOARD,
            SCOREBOARD_STYLE, SCOREBOARD_TITLE, SCOREBOARD_SERVER, BOSS_BAR, POTION_EFFECTS, ORIGINAL_COLORS);

    /** The areas, each switched by its setting and off for the session after a failure. */
    public enum Area {
        TOOLTIPS, CHAT, TAB_LIST, SCOREBOARD, BOSS_BAR, ACTION_BAR
    }

    private static HudHost host;
    private static Settings settings;
    private static boolean active;
    private static final boolean[] BROKEN = new boolean[Area.values().length];
    private static final MinecraftPainter PAINTER = new MinecraftPainter();

    private VanillaStyle() {
    }

    /** The feature that switches our look on the game's UI on and off. */
    public static FeatureDescriptor feature(Supplier<HudHost> hud) {
        Feature feature = context -> {
            host = hud.get();
            settings = context.service(Settings.class);
            PAINTER.setAmbient(host.ambient());
            active = true;
            context.own(() -> active = false);
        };
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true, () -> feature, () -> SETTINGS);
    }

    /** Whether an area is drawn in our style now. */
    public static boolean on(Area area) {
        if (!active || host == null || settings == null || BROKEN[area.ordinal()]) {
            return false;
        }
        // Round 11 (Marc): item tooltips are cards in all three looks; the rest of Classic is the game's.
        if (classic() && area != Area.TOOLTIPS) {
            return false;
        }
        return switch (area) {
            case TOOLTIPS -> settings.get(TOOLTIPS);
            case CHAT -> settings.get(CHAT);
            case TAB_LIST -> settings.get(TAB_LIST);
            // Lite (round 7, Marc: "the right hand scoreboard should probably just be the Minecraft
            // Hypixel one"): the game's own scoreboard unless the player picked a style.
            case SCOREBOARD -> settings.get(SCOREBOARD)
                    && !(lite() && "auto".equals(settings.get(SCOREBOARD_STYLE)));
            case BOSS_BAR -> settings.get(BOSS_BAR);
            case ACTION_BAR -> true;
        };
    }

    /**
     * Whether the game's potion effect icons and boxes are hidden now: unless the player turned
     * Potion effects on. Independent of the look and the theme. Before the settings load, the game
     * draws them as always.
     */
    public static boolean effectsHidden() {
        return settings != null && !settings.get(POTION_EFFECTS);
    }

    /** Whether the server colour table applies (our look is on and Original server colours is off). */
    public static boolean remapColors() {
        return active && settings != null && !settings.get(ORIGINAL_COLORS)
                && !"vanilla".equals(settings.get(Appearance.THEME));
    }

    /**
     * Whether the Lite look is on (docs/themes.md: the theme {@code lite}): our surfaces take the
     * lighter recipe (the scoreboard keeps its label and value rows, no header or symbols).
     */
    static boolean lite() {
        return settings != null && "lite".equals(settings.get(Appearance.THEME));
    }

    /** Whether the Classic look is on (the theme {@code vanilla}): the game's UI, with our item cards. */
    static boolean classic() {
        return settings != null && "vanilla".equals(settings.get(Appearance.THEME));
    }

    /** The scoreboard style the player chose ({@code auto} before the settings load). */
    static String scoreboardStyle() {
        return settings == null ? "auto" : settings.get(SCOREBOARD_STYLE);
    }

    static boolean setting(Setting<Boolean> setting) {
        return settings != null && settings.get(setting);
    }

    /** The HUD's current theme (accent and opacity choices applied). */
    static Theme theme() {
        return host == null ? Themes.MODERN : host.runtime().theme();
    }

    static MinecraftPainter painter() {
        return PAINTER;
    }

    static HudHost host() {
        return host;
    }

    private static final long[] DRAWN = new long[Area.values().length];

    /** Counts a frame an area was drawn in our style (for {@code /sbu status} and the game test). */
    static void drawn(Area area) {
        DRAWN[area.ordinal()]++;
    }

    /** Frames an area was drawn in our style since the game started. */
    public static long frames(Area area) {
        return DRAWN[area.ordinal()];
    }

    /** Whether an area switched itself off after an error. */
    public static boolean broken(Area area) {
        return BROKEN[area.ordinal()];
    }

    /** Switches an area off for the session after it threw, so vanilla draws it from now on. */
    public static void fail(Area area, Throwable error) {
        if (!BROKEN[area.ordinal()]) {
            BROKEN[area.ordinal()] = true;
            LOG.error("Skyblock Ultimate could not restyle the {}; the game draws it from now on", area, error);
        }
    }

    /** The server colour for a named colour, or {@code rgb} unchanged when the table is off. */
    static int color(int rgb, ServerColors.Where where) {
        return remapColors() ? ServerColors.map(rgb, theme(), where) : rgb;
    }
}
