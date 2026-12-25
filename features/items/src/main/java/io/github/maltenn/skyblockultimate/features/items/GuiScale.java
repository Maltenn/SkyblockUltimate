package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature.Where;
import io.github.maltenn.skyblockultimate.api.item.MenuScale;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.List;

@RegisterFeature(id = "items.gui_scale", where = Where.ALWAYS, enabledByDefault = true)
public final class GuiScale implements Feature {
    private static final String PREFIX = "items.gui_scale.";
    /** The feature switch, for the command. Not public: the settings screen already has that row. */
    static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    public static final Setting<Double> MENU = Setting.number(PREFIX + "menu", 1, 0.5, 2).main();
    public static final Setting<String> MENUS = Setting.text(PREFIX + "menus", "");
    public static final Setting<Double> TOOLTIP = Setting.number(PREFIX + "tooltip", 1, 0.5, 2).main();
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "tooltip_where", "menus", "menus", "everywhere");
    public static final Setting<Boolean> FIT = Setting.toggle(PREFIX + "fit", false);
    public static final Setting<Double> MIN = Setting.number(PREFIX + "fit_min", 0.6, 0.5, 1).onlyIf(FIT);
    public static final Setting<Boolean> PIXELS = Setting.toggle(PREFIX + "whole_pixels", false).more();
    private MenuScale.Config applied;

    private static MenuScale.Config config(Settings s) {
        return new MenuScale.Config(s.get(MENU), MenuScaleTable.parse(s.get(MENUS)), s.get(TOOLTIP),
                s.get(WHERE).equals("everywhere"), s.get(FIT), s.get(MIN), s.get(PIXELS));
    }

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        applied = config(settings);
        var handle = context.own(context.service(MenuScale.class).apply(applied));
        for (Setting<?> key : List.of(MENU, MENUS, TOOLTIP, WHERE, FIT, MIN, PIXELS)) {
            context.own(settings.onChange(key, ignored -> {
                var next = config(settings);
                if (!next.equals(applied)) {
                    handle.set(next);
                    applied = next;
                }
            }));
        }
    }

    public static String command(Settings settings, MenuScale scale, String args) {
        if (!settings.get(ENABLED)) return "Turn on Menu and tooltip size first: /sbu settings menu size";
        String[] parts = args.strip().split("\\s+");
        boolean tooltip = parts[0].equals("tooltip");
        boolean last = parts[0].equals("last");
        if (tooltip ? !scale.tooltipsAvailable() : !scale.menusAvailable()) {
            return (tooltip ? "Tooltip" : "Menu") + " size cannot be changed right now. See /sbu diagnostics";
        }
        if (args.isBlank()) {
            var c = config(settings);
            return "Menus " + MenuScaleTable.size(c.menu()) + "x, tooltips " + MenuScaleTable.size(c.tooltip())
                    + "x. Change it: /sbu guiscale 1.25 or /sbu guiscale tooltip 1.25";
        }
        String invalid = "Choose a size from 0.5 to 2, like /sbu guiscale 1.25";
        if (parts.length != (last || tooltip ? 2 : 1)) return invalid;
        String type = scale.lastMenuType().orElse("");
        if (last && type.isEmpty()) return "Open a menu and close it, then run this again.";
        if (last && parts[1].equals("reset")) {
            settings.set(MENUS, MenuScaleTable.format(MenuScaleTable.without(MenuScaleTable.parse(settings.get(MENUS)), type)));
            return "That menu has the normal menu size again.";
        }
        double f;
        try {
            f = Double.parseDouble(parts[parts.length - 1]);
        } catch (NumberFormatException ignored) {
            return invalid;
        }
        if (!(f >= 0.5 && f <= 2)) return invalid;
        f = MenuScale.Config.factor(f);
        String label = tooltip ? "Tooltips" : "Menus";
        if (last) {
            var next = MenuScaleTable.with(MenuScaleTable.parse(settings.get(MENUS)), type, f);
            if (!next.containsKey(type)) return "64 menus have their own size already. Open one of them, then /sbu guiscale last reset";
            settings.set(MENUS, MenuScaleTable.format(next));
            label = Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' ') + " menus";
        } else {
            settings.set(tooltip ? TOOLTIP : MENU, f);
        }
        return label + " now " + MenuScaleTable.size(f) + "x.";
    }
}
