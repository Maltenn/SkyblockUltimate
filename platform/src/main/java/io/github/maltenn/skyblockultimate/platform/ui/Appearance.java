package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The look of the HUD, chosen by the player and applied live: theme, accent colour, how see-through
 * HUD cards are (or no card at all), the font (Space Grotesk or the game font), ambient colour motion and
 * reduced motion (docs/design-system.md, "Appearance settings"; design-language.md sections 2.3,
 * 2.5, 3.2, 7 and 7.1). Listed in {@code /sbu settings} as the module "Appearance"; switching the
 * feature off returns to the built-in {@code modern} look.
 */
public final class Appearance {
    private Appearance() {
    }

    public static final Setting<String> THEME = Setting.choice("appearance.style.theme", "modern", "modern", "vanilla");
    /** {@code indigo} {@code #7C74FF} (the default), {@code blue} {@code #6E8BFF}, {@code violet} {@code #9472FF}. */
    public static final Setting<String> ACCENT = Setting.choice("appearance.style.accent", Themes.DEFAULT_ACCENT.name(),
            Themes.ACCENTS.stream().map(Themes.Accent::name).toArray(String[]::new));
    /**
     * HUD card background opacity in percent; 92 is the default. 80 is the floor the contrast test
     * measures at (hud_opacity_min), so a card never gets harder to read than that.
     */
    public static final Setting<Long> CARD_OPACITY = Setting.wholeNumber("appearance.style.card_opacity", 92, 80, 100);
    /** HUD text straight over the world with the game's shadow and no card. Hard to read over snow. */
    public static final Setting<Boolean> TEXT_ONLY = Setting.toggle("appearance.style.text_only", false);
    /** {@code smooth}: Space Grotesk at the exact screen size (the default); {@code game}: the game's pixel font. */
    public static final Setting<String> FONT = Setting.choice("appearance.style.font", "smooth", "smooth", "game");
    /** The slow colour loops of section 7.1 (the drifting signature gradient). Reduce motion stops them too. */
    public static final Setting<Boolean> AMBIENT_MOTION = Setting.toggle("appearance.style.ambient_motion", true);
    public static final Setting<Boolean> REDUCE_MOTION = Setting.toggle("appearance.style.reduce_motion", false);
    /**
     * Our look on the inventory, vanilla containers and SkyBlock chest menus (sections 9.4 and
     * 9.5). Off is "Use pack menus": the vanilla textures, or a resource pack's, come back.
     */
    public static final Setting<Boolean> MENU_LOOK = Setting.toggle("appearance.style.menu_look", true);
    /** Shows the filler panes that confirmed SkyBlock menus otherwise hide. */
    public static final Setting<Boolean> FILLER_PANES = Setting.toggle("appearance.style.filler_panes", false);
    /** The rarity tint at the bottom of a slot's well, for items with a known tier. */
    public static final Setting<Boolean> RARITY_TINT = Setting.toggle("appearance.style.rarity_tint", true);

    /**
     * Minecraft's own screens (title, pause, options) in our look (design-language.md 9.1 to 9.3).
     * Off: every vanilla screen keeps the game's look and layout.
     */
    public static final Setting<Boolean> VANILLA_MENUS = Setting.toggle("appearance.style.vanilla_menus", true);
    /** The title screen's splash text (hidden by default, section 9.1). */
    public static final Setting<Boolean> TITLE_SPLASH = Setting.toggle("appearance.style.title_splash", false);
    /** The title screen's Realms button (hidden by default, section 9.1). */
    public static final Setting<Boolean> TITLE_REALMS = Setting.toggle("appearance.style.title_realms", false);

    static final Id FEATURE = Id.of("appearance.style");
    private static final List<Setting<?>> SETTINGS = List.of(THEME, ACCENT, CARD_OPACITY, TEXT_ONLY, FONT,
            AMBIENT_MOTION, REDUCE_MOTION, MENU_LOOK, FILLER_PANES, RARITY_TINT, VANILLA_MENUS, TITLE_SPLASH,
            TITLE_REALMS);

    /** The built-in module that carries the appearance settings; the feature applies them to {@code host}. */
    public static ModuleDescriptor module(java.util.function.Supplier<HudHost> host, FeatureDescriptor dialogue) {
        Feature feature = context -> {
            HudHost hud = host.get();
            Settings settings = context.service(Settings.class);
            Runnable apply = () -> {
                UiFonts.setGameFont("game".equals(settings.get(FONT)));
                hud.clock().setReducedMotion(settings.get(REDUCE_MOTION));
                hud.ambient().setEnabled(settings.get(AMBIENT_MOTION));
                // Also re-measures every widget, so a font change takes effect at once.
                hud.runtime().setTheme(theme(settings.get(THEME), settings.get(ACCENT), settings.get(CARD_OPACITY),
                        settings.get(TEXT_ONLY)));
            };
            apply.run();
            for (Setting<?> setting : SETTINGS) {
                context.own(settings.onChange(setting, value -> apply.run()));
            }
            context.own(() -> {
                UiFonts.setGameFont(false);
                hud.clock().setReducedMotion(false);
                hud.ambient().setEnabled(true);
                hud.runtime().setTheme(Themes.MODERN);
            });
        };
        return new ModuleDescriptor(Id.of("appearance"), Set.of(), List.of(new FeatureDescriptor(FEATURE,
                Scope.always(), RulesRating.SAFE, true, () -> feature, () -> SETTINGS),
                io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle.feature(host),
                io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle.feature(), dialogue));
    }

    /**
     * The theme for these choices; the defaults give {@link Themes#MODERN} itself. The accent
     * applies to {@code modern} only ({@code vanilla} keeps the game's aqua).
     */
    static Theme theme(String base, String accent, long opacityPercent, boolean textOnly) {
        Theme parent = "vanilla".equals(base) ? Themes.VANILLA : Themes.MODERN;
        Themes.Accent choice = Themes.accent(accent);
        if (parent == Themes.MODERN && choice == Themes.DEFAULT_ACCENT && opacityPercent == 92 && !textOnly) {
            return Themes.MODERN;
        }
        Map<Id, Integer> colors = new HashMap<>();
        if (parent == Themes.MODERN) {
            colors.putAll(Themes.accentColors(choice));
        }
        int background = parent.color(ThemeTokens.HUD_BACKGROUND);
        if (textOnly) {
            colors.put(Id.of("hud_background"), 0);
            colors.put(Id.of("hud_border"), 0);
        } else {
            long floor = Math.round(parent.number(ThemeTokens.HUD_OPACITY_MIN, 0));
            long percent = Math.clamp(opacityPercent, floor, 100);
            int alpha = (int) Math.round(percent * 255 / 100.0);
            colors.put(Id.of("hud_background"), alpha << 24 | background & 0xFFFFFF);
        }
        return parent.derive(Id.of("custom_" + parent.id().value()), colors, Map.of());
    }
}
