package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.SprintKey;

/**
 * One press of the sprint key and W sprints until the next press, through Minecraft's own Toggle option, with a tiny
 * figure that runs or stands. The mod never presses the key: Hypixel does not allow auto-sprint.
 */
@RegisterFeature(id = "everyday.sprint", where = RegisterFeature.Where.ALWAYS)
public final class Sprint implements Feature {
    private static final String ID = "everyday.sprint", PREFIX = ID + ".";
    public static final Setting<String> KEY = Setting.choice(PREFIX + "key", "toggle", "toggle", "hold");
    public static final Setting<String> ICON = Setting.choice(PREFIX + "icon", "always", "always", "on");
    /** Empty: the accent color of the player's look. */
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "");

    private Settings settings;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        var key = context.service(SprintKey.class);
        var values = context.service(Values.class);
        var hud = context.service(Hud.class);
        var widget = HudWidget.builder(ID).name("Sprint icon").show(Show.ALWAYS)
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.BOTTOM_LEFT, 5, -5, 1))
                .content(this::icon).preview(SprintKey.ON, true).build();
        context.own(hud.add(widget));
        for (var look : java.util.List.of(ICON, COLOR)) {
            context.own(settings.onChange(look, ignored -> hud.invalidate(widget.id())));
        }
        key.toggles(toggles());
        context.own(settings.onChange(KEY, ignored -> key.toggles(toggles())));
        // Our own change always arrives here as what the setting says, so anything else was done in Controls.
        context.own(values.observe(SprintKey.TOGGLES, now -> now.filter(value -> value != toggles())
                .ifPresent(value -> settings.set(KEY, value ? "toggle" : "hold"))));
        context.own(() -> key.toggles(false));
    }

    private boolean toggles() {
        return "toggle".equals(settings.get(KEY));
    }

    private Element icon(ValueReader values) {
        var on = values.get(SprintKey.ON);
        if (on.isEmpty() || !on.get() && "on".equals(settings.get(ICON))) return Element.EMPTY;
        return on.get() ? SprintIcon.runs(color()) : SprintIcon.STANDS;
    }

    private ColorRef color() {
        String color = settings.get(COLOR);
        return color.isEmpty() ? ThemeTokens.ACCENT : ColorRef.argb(ColorCode.of(color, COLOR));
    }
}
