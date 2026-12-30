package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.hud.PartSizes;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * How large each part of the screen is (Marc, 2026-12-30: "almost everything should have a scale bar"), in percent of its
 * normal size. The setup tour offers them; they belong to the player and are in no look and no style code.
 *
 * <p>What the HUD editor can size too has one size, kept in the HUD layout ({@link PartSizes}): its setting here follows
 * the layout, and a change of the setting goes into the layout. Client thread only.
 */
public final class Sizes {
    static final Id FEATURE = Id.of("appearance.size");
    /** The feature that can move and size the game's own parts. */
    public static final Setting<Boolean> PARTS = Setting.toggle("everyday.vanilla_hud.enabled", true);
    /** The numbers on the health, mana and experience bars. */
    public static final Setting<Long> NUMBERS = size("numbers");
    public static final Setting<Long> TAB_LIST = size("tab_list").onlyIf(VanillaStyle.TAB_LIST);
    public static final Setting<Long> BOSS_BARS = size("boss_bars");
    public static final Setting<Long> NEW_LEVEL = size("new_level");
    public static final Setting<Long> BEST_HIT = size("best_hit");
    public static final Setting<Long> NPC_DIALOGUE = size("npc_dialogue").onlyIf(Appearance.SURFACE_NPC_DIALOGUE);
    public static final Setting<Long> GUIDE_LINE = size("guide_line");
    public static final Setting<Long> SCOREBOARD = size("scoreboard").onlyIf(PARTS);
    public static final Setting<Long> HOTBAR = size("hotbar").onlyIf(PARTS);
    public static final Setting<Long> XP_BAR = size("xp_bar").onlyIf(PARTS);
    public static final Setting<Long> STAT_BARS = size("stat_bars").onlyIf(PARTS);
    public static final Setting<Long> INVENTORY = size("inventory").onlyIf(Looks.INVENTORY);
    public static final Setting<Long> NOTICES = size("notices").onlyIf(AlertCenter.CARDS);
    public static final Setting<Long> NEW_DROP = size("new_drop");
    /** The size of menus and tooltips is a feature of its own; these are its settings. */
    public static final Setting<Double> MENUS = Setting.number("items.gui_scale.menu", 1, 0.5, 2);
    public static final Setting<Double> TOOLTIPS = Setting.number("items.gui_scale.tooltip", 1, 0.5, 2);

    /** The settings whose size the HUD layout keeps, with the row it is in. */
    private static final Map<Setting<Long>, Id> PLACED = new LinkedHashMap<>();

    static {
        PLACED.put(SCOREBOARD, Id.of("everyday.vanilla_hud.scoreboard"));
        PLACED.put(HOTBAR, Id.of("everyday.vanilla_hud.hotbar"));
        PLACED.put(XP_BAR, Id.of("everyday.vanilla_hud.xp"));
        PLACED.put(STAT_BARS, Id.of("everyday.vanilla_hud.stats"));
        PLACED.put(INVENTORY, Id.of("everyday.inventory_hud"));
        PLACED.put(NOTICES, Id.of("sbu.alert.toast"));
        PLACED.put(NEW_DROP, Id.of("everyday.collection_banner"));
    }

    private static final List<Setting<?>> SETTINGS = List.of(NUMBERS, STAT_BARS, XP_BAR, HOTBAR, SCOREBOARD, TAB_LIST, INVENTORY,
            BOSS_BARS, NOTICES, NEW_LEVEL, NEW_DROP, BEST_HIT, NPC_DIALOGUE, GUIDE_LINE);
    /** All that the setup tour sizes and no look touches. */
    static final List<Setting<?>> TOUR = List.of(NUMBERS, STAT_BARS, XP_BAR, HOTBAR, SCOREBOARD, TAB_LIST, INVENTORY, BOSS_BARS,
            NOTICES, NEW_LEVEL, NEW_DROP, BEST_HIT, NPC_DIALOGUE, GUIDE_LINE, MENUS, TOOLTIPS, Appearance.CARD_SIZE, PARTS);

    private static Settings settings;
    private static int seen = -1;
    /** The layout is being read into the settings: they must not write it back. */
    private static boolean reading;

    private Sizes() {
    }

    private static Setting<Long> size(String id) {
        return Setting.wholeNumber("appearance.size." + id, 100, 50, 200);
    }

    /** How many times its normal size a part is; 1 while the feature is off. */
    public static float of(Setting<Long> size) {
        return settings == null ? 1 : settings.get(size) / 100f;
    }

    static FeatureDescriptor feature(Supplier<HudHost> host) {
        Feature feature = context -> {
            settings = context.service(Settings.class);
            seen = -1;
            PLACED.forEach((setting, row) -> context.own(settings.onChange(setting, value -> write(host.get(), row, value))));
            context.own(() -> settings = null);
        };
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true, () -> feature, () -> SETTINGS);
    }

    private static void write(HudHost host, Id row, long percent) {
        if (!reading && host != null && PartSizes.set(host.layout(), row, percent / 100f)) {
            host.save();
        }
    }

    /** Once per tick: what the HUD editor, undo or a pack did to the layout goes into the settings. */
    static void tick(HudHost host) {
        if (settings == null || host.layout().revision() == seen) {
            return;
        }
        seen = host.layout().revision();
        reading = true;
        try {
            PLACED.forEach((setting, row) -> {
                long percent = Math.clamp(Math.round(PartSizes.of(host.layout(), row) * 100.0), 50, 200);
                if (settings.get(setting) != percent) {
                    settings.set(setting, percent);
                }
            });
        } finally {
            reading = false;
        }
    }
}
