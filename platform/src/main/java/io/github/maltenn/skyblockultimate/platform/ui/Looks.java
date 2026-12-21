package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.setting.LookPreset;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The three looks, Overhaul, Lite and Vanilla (stored as {@code classic}; docs/themes.md): each is the Appearance preset in
 * {@code assets/skyblockultimate/presets/appearance.json}, applied over the existing appearance
 * settings as one change. A look decides how every surface is drawn, never which features run.
 * Client thread only.
 */
public final class Looks {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final String FILE = "/assets/skyblockultimate/presets/appearance.json";

    /** The looks, in the order the player meets them. */
    public static final List<String> LEVELS = List.of("overhaul", "lite", "classic");

    /** Set once the first-launch tour has opened, so it opens once. Not listed in the settings screen. */
    public static final Setting<Boolean> WELCOME_SEEN = Setting.toggle("appearance.welcome.seen", false);

    private static LookPreset preset;

    private Looks() {
    }

    /** The shown name of a look. */
    public static String name(String look) {
        return switch (look) {
            case "lite" -> "Lite";
            case "classic" -> "Vanilla";
            default -> "Overhaul";
        };
    }

    /** One line on what a look is, for the tour and the settings row. */
    public static String line(String look) {
        return switch (look) {
            case "lite" -> "Minecraft's own look, cleaned up.";
            case "classic" -> "SkyBlock as you know it, with every feature.";
            default -> "Every screen restyled.";
        };
    }

    /** The preset file, read once from the jar. */
    static synchronized LookPreset preset() {
        if (preset == null) {
            try (InputStream in = Looks.class.getResourceAsStream(FILE)) {
                if (in == null) {
                    throw new IOException(FILE + " is missing");
                }
                preset = LookPreset.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                List<String> problems = preset.check(known());
                if (!problems.isEmpty()) {
                    LOG.warn("Skyblock Ultimate: look preset problems (skipped): {}", problems);
                }
            } catch (IOException | IllegalArgumentException e) {
                LOG.error("Skyblock Ultimate could not read the look presets; looks keep the current settings", e);
                preset = LookPreset.parse("{\"area\":\"appearance\",\"levels\":{\"overhaul\":{}}}");
            }
        }
        return preset;
    }

    /** Every setting a look may change, by id. */
    public static Map<String, Setting<?>> known() {
        Map<String, Setting<?>> known = new LinkedHashMap<>();
        for (Setting<?> setting : List.of(Appearance.THEME, Appearance.FONT, Appearance.TEXT_EDGE,
                Appearance.AMBIENT_MOTION, Appearance.VANILLA_MENUS, Appearance.SURFACE_PAUSE, Appearance.MENU_LOOK,
                Appearance.MENU_SKIN, Appearance.FILLER_PANES, Appearance.RARITY_TINT, Appearance.CARD_LOOK,
                Appearance.CARD_OPACITY, Appearance.TEXT_ONLY, Appearance.SURFACE_CONTAINERS,
                Appearance.SURFACE_NPC_DIALOGUE, LevelPlate.DISPLAY, HudEditorScreen.ACTIVITIES, VanillaStyle.TOOLTIPS,
                VanillaStyle.TOOLTIP_SKIN, VanillaStyle.TOOLTIP_EFFECT, VanillaStyle.TOOLTIP_HEADER,
                VanillaStyle.TOOLTIP_ENCHANTS, VanillaStyle.CHAT, VanillaStyle.TAB_LIST, VanillaStyle.SCOREBOARD,
                VanillaStyle.SCOREBOARD_STYLE, VanillaStyle.SCOREBOARD_ICONS, VanillaStyle.BOSS_BAR,
                VanillaStyle.ORIGINAL_COLORS, ChatStyle.SMOOTH, ChatStyle.ROOMY, ChatStyle.TABS, ChatStyle.SIZE,
                ChatStyle.WIDTH, ChatStyle.LINES, ChatStyle.PANEL_OPACITY, ChatStyle.ACTION_BAR, ChatStyle.STAT_BARS,
                ChatStyle.BAR_NUMBERS)) {
            known.put(setting.id().value(), setting);
        }
        return known;
    }

    /** Applies a look's preset as one change (the HUD re-themes once). */
    static void apply(Settings settings, String look) {
        Appearance.batch(() -> {
            int changed = preset().apply(settings, known(), look);
            LOG.info("Skyblock Ultimate: look {} applied ({} setting(s) changed)", look, changed);
        });
    }

    /**
     * The look the player has now: the one the current settings match, else the chosen one (the
     * player changed a surface by hand). A player from before looks existed who picked the vanilla
     * theme is shown Classic.
     */
    public static String current(Settings settings) {
        return preset().current(settings, known()).orElseGet(() -> {
            if ("vanilla".equals(settings.get(Appearance.THEME))) {
                return "classic";
            }
            return settings.get(Appearance.LOOK);
        });
    }

    /** Chooses a look: stores it, which applies it (also when it is already the stored choice). */
    public static void choose(Settings settings, String look) {
        if (settings.get(Appearance.LOOK).equals(look)) {
            apply(settings, look);
        } else {
            settings.set(Appearance.LOOK, look);
        }
    }
}
