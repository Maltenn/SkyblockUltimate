package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The look of the HUD, chosen by the player and applied live: theme, accent blue, how see-through
 * HUD cards are, and reduced motion (docs/design-system.md, "Appearance settings"). Listed in
 * {@code /sbu settings} as the module "Appearance"; switching the feature off returns to the
 * built-in {@code modern} look.
 */
public final class Appearance {
    private Appearance() {
    }

    public static final Setting<String> THEME = Setting.choice("appearance.style.theme", "modern", "modern", "vanilla");
    /** {@code bright} is {@code #69ADFF} (the default), {@code soft} the earlier {@code #7AA2F7}, {@code deep} {@code #4C8DFF}. */
    public static final Setting<String> ACCENT = Setting.choice("appearance.style.accent", "bright", "bright", "soft",
            "deep");
    /** HUD card background opacity in percent; 85 is the default, the old panels were 56. */
    public static final Setting<Long> CARD_OPACITY = Setting.wholeNumber("appearance.style.card_opacity", 85, 30, 100);
    public static final Setting<Boolean> REDUCE_MOTION = Setting.toggle("appearance.style.reduce_motion", false);

    static final Id FEATURE = Id.of("appearance.style");
    private static final List<Setting<?>> SETTINGS = List.of(THEME, ACCENT, CARD_OPACITY, REDUCE_MOTION);

    /** The built-in module that carries the appearance settings; the feature applies them to {@code host}. */
    public static ModuleDescriptor module(java.util.function.Supplier<HudHost> host) {
        Feature feature = context -> {
            HudHost hud = host.get();
            Settings settings = context.service(Settings.class);
            Runnable apply = () -> {
                hud.runtime().setTheme(theme(settings.get(THEME), settings.get(ACCENT), settings.get(CARD_OPACITY)));
                hud.clock().setReducedMotion(settings.get(REDUCE_MOTION));
            };
            apply.run();
            for (Setting<?> setting : SETTINGS) {
                context.own(settings.onChange(setting, value -> apply.run()));
            }
            context.own(() -> {
                hud.runtime().setTheme(Themes.MODERN);
                hud.clock().setReducedMotion(false);
            });
        };
        return new ModuleDescriptor(Id.of("appearance"), Set.of(), List.of(new FeatureDescriptor(FEATURE,
                Scope.always(), RulesRating.SAFE, true, () -> feature, () -> SETTINGS)));
    }

    /** The theme for these choices; the defaults give {@link Themes#MODERN} itself. */
    static Theme theme(String base, String accent, long opacityPercent) {
        Theme parent = "vanilla".equals(base) ? Themes.VANILLA : Themes.MODERN;
        int accentColor = switch (accent) {
            case "soft" -> 0xFF7AA2F7;
            case "deep" -> 0xFF4C8DFF;
            default -> 0xFF69ADFF;
        };
        if (parent == Themes.MODERN && accentColor == 0xFF69ADFF && opacityPercent == 85) {
            return Themes.MODERN;
        }
        int background = parent.color(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.HUD_BACKGROUND);
        int alpha = (int) Math.round(Math.clamp(opacityPercent, 0, 100) * 255 / 100.0);
        Map<Id, Integer> colors = parent == Themes.MODERN
                ? Map.of(Id.of("accent"), accentColor, Id.of("hud_background"), (alpha << 24) | (background & 0xFFFFFF))
                : Map.of(Id.of("hud_background"), (alpha << 24) | (background & 0xFFFFFF));
        return parent.derive(Id.of("custom_" + parent.id().value()), colors, Map.of());
    }
}
