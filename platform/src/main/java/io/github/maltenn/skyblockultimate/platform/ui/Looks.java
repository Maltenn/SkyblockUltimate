package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.setting.LookPreset;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPage;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog;
import io.github.maltenn.skyblockultimate.features.dungeons.DungeonCopilot;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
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

    /** Set with every look chosen since Lite draws the game's own screens too (core {@code SettingMoves}). Not listed. */
    static final Setting<Boolean> PIXELS = Setting.toggle("appearance.look.pixels", false);

    /** The chest buttons' own setting; their feature lives in a module this one cannot name. */
    public static final Setting<String> CHEST_BUTTONS = Setting.choice("everyday.quicknav.layout", "top", "top", "side");
    /** The inventory on screen; its feature is in the same module. No look touches it: whether it is there is not a matter of style. */
    public static final Setting<Boolean> INVENTORY = Setting.toggle("everyday.inventory_hud.enabled", false);
    public static final Setting<String> INVENTORY_SHAPE = Setting.choice("everyday.inventory_hud.shape", "wide", "wide", "tall");
    public static final Setting<Long> INVENTORY_BACKGROUND = Setting.wholeNumber("everyday.inventory_hud.background", 35, 0, 100);
    public static final Setting<Long> INVENTORY_ITEMS = Setting.wholeNumber("everyday.inventory_hud.items", 80, 10, 100);
    public static final Setting<Boolean> INVENTORY_HOTBAR = Setting.toggle("everyday.inventory_hud.hotbar", false);
    public static final Setting<Boolean> INVENTORY_RARITY = Setting.toggle("everyday.inventory_hud.rarity", false);
    static final List<Setting<?>> INVENTORY_SETTINGS = List.of(INVENTORY, INVENTORY_SHAPE, INVENTORY_BACKGROUND,
            INVENTORY_ITEMS, INVENTORY_HOTBAR, INVENTORY_RARITY);
    /** How a new level and a best hit are shown (round 17); their features live in other modules. */
    public static final Setting<String> LEVEL_MOMENT = Setting.choice("everyday.level_moment.look", "lift", "off", "lift", "band", "crest");
    public static final Setting<String> BEST_HIT = Setting.choice("combat.best_hit.look", "heavy", "off", "heavy");
    /** How a new drop is shown (round 18). */
    public static final Setting<String> NEW_DROP = Setting.choice("everyday.collection_log.banner_look", "door", "look", "slot", "card",
            "party", "door");
    static final String TOUR = "/assets/skyblockultimate/presets/style-builder.json";

    private static LookPreset preset;
    private static StyleCatalog catalog;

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
            case "lite" -> "Our screens in pixels, calm and flat.";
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
                VanillaStyle.XP_BAR, VanillaStyle.HOTBAR,
                VanillaStyle.ORIGINAL_COLORS, ChatStyle.SMOOTH, ChatStyle.ROOMY, ChatStyle.TABS, ChatStyle.SIZE,
                ChatStyle.WIDTH, ChatStyle.LINES, ChatStyle.PANEL_OPACITY, ChatStyle.ACTION_BAR, ChatStyle.STAT_BARS,
                ChatStyle.BAR_NUMBERS, LEVEL_MOMENT, BEST_HIT, NEW_DROP)) {
            known.put(setting.id().value(), setting);
        }
        return known;
    }

    /** The parts and options of the setup tour, read once from the jar. */
    static synchronized StyleCatalog catalog() {
        if (catalog == null) {
            try (InputStream in = Looks.class.getResourceAsStream(TOUR)) {
                if (in == null) {
                    throw new IOException(TOUR + " is missing");
                }
                catalog = StyleCatalog.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException | IllegalArgumentException e) {
                LOG.error("Skyblock Ultimate could not read the setup tour; only the three looks are offered", e);
                catalog = StyleCatalog.parse("{\"parts\":[]}");
            }
        }
        return catalog;
    }

    /** Every setting the setup tour may change: the looks' own, and a few that no look touches. */
    public static Map<String, Setting<?>> tourKnown() {
        Map<String, Setting<?>> known = known();
        for (Setting<?> setting : List.of(Appearance.ACCENT, Appearance.MOTION, Appearance.REDUCE_MOTION, Appearance.SAFE_COLORS,
                Appearance.TITLE_BUTTONS, SettingsPage.ROWS, VanillaStyle.TAB_DESIGN, VanillaStyle.BOSS_BAR_DESIGN,
                AlertCenter.CARDS, AlertCenter.DESIGN, Appearance.GUIDE_LINE, Appearance.SEASON, Appearance.HUD_RHYTHM, Appearance.DROP_SHADOW, VanillaStyle.SYMBOLS_ONLY, DungeonCopilot.STYLE,
                CHEST_BUTTONS, MenuSounds.MENUS, MenuSounds.ITEMS, MenuSounds.MOMENTS, MenuSounds.TYPING,
                MenuSounds.VOLUME)) {
            known.put(setting.id().value(), setting);
        }
        INVENTORY_SETTINGS.forEach(setting -> known.put(setting.id().value(), setting));
        Sizes.TOUR.forEach(setting -> known.put(setting.id().value(), setting));
        return known;
    }

    /**
     * Tells the store what each look says. Whoever chose Lite or Vanilla in an older version has nothing stored for the
     * settings looks got since; those read as the look has them. To be called before the settings are loaded.
     */
    public static void underlay(SettingsStore settings) {
        Map<String, Setting<?>> known = known();
        Map<String, Map<String, JsonElement>> named = new LinkedHashMap<>();
        for (String look : LEVELS) {
            Map<String, JsonElement> values = new LinkedHashMap<>(preset().level(look));
            values.keySet().retainAll(known.keySet());
            named.put(look, values);
        }
        settings.looks(Appearance.LOOK, named, Appearance::batch);
    }

    /** Every value of a look: the ones it names, and the default for the settings only other looks name. */
    static Map<String, JsonElement> values(String look) {
        Map<String, Setting<?>> known = known();
        Map<String, JsonElement> values = new LinkedHashMap<>();
        preset().ids().stream().filter(known::containsKey)
                .forEach(id -> values.put(id, json(known.get(id).defaultValue())));
        values.putAll(preset().level(look));
        return values;
    }

    /** Everything the tour can change, as it is when a player starts from this look. */
    static Map<String, JsonElement> start(String look) {
        Map<String, JsonElement> values = new LinkedHashMap<>();
        tourKnown().forEach((id, setting) -> values.put(id, json(setting.defaultValue())));
        values.putAll(values(look));
        return values;
    }

    static JsonElement json(Object value) {
        return switch (value) {
            case Boolean on -> new JsonPrimitive(on);
            case Number number -> new JsonPrimitive(number);
            default -> new JsonPrimitive(value.toString());
        };
    }

    /** Whether the player's settings are exactly one of the three looks. */
    static boolean untouched(Settings settings) {
        return preset().current(settings, known()).isPresent();
    }

    /** Applies a look's preset as one change (the HUD re-themes once). */
    static void apply(Settings settings, String look) {
        Appearance.batch(() -> {
            int changed = preset().apply(settings, known(), look);
            settings.set(PIXELS, true);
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
