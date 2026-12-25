package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@RegisterFeature(id = "performance.held_item", enabledByDefault = false)
public final class HeldItem implements Feature {
    private static final String ID = "performance.held_item";
    public static final Setting<Long> SIZE = Setting.wholeNumber(ID + ".size", 80, 60, 120);
    public static final Setting<Long> SIDEWAYS = Setting.wholeNumber(ID + ".sideways", 0, -20, 8);
    public static final Setting<Long> HEIGHT = Setting.wholeNumber(ID + ".height", 0, -5, 20);
    public static final Setting<Long> DEPTH = Setting.wholeNumber(ID + ".depth", 0, -20, 5);
    public static final Setting<Long> TIP = Setting.wholeNumber(ID + ".tip", 0, -90, 90).more();
    public static final Setting<Long> SWING = Setting.wholeNumber(ID + ".swing", 0, -90, 90).more();
    public static final Setting<Long> ROLL = Setting.wholeNumber(ID + ".roll", 0, -90, 90).more();
    public static final Setting<String> ITEMS = Setting.text(ID + ".items", "").more();
    public static final Setting<Long> SPEED = Setting.wholeNumber(ID + ".speed", 100, 50, 200);
    public static final Setting<Boolean> ABILITY = Setting.toggle(ID + ".ability", false);
    public static final Setting<Boolean> STEADY = Setting.toggle(ID + ".steady", false);
    private static final Pattern ITEM = Pattern.compile("(.*?[^\\s:=])[ :=]+(\\d{1,3})\\s*%?");
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of(ID + "_available", Boolean.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var items = context.service(HeldItems.class);
        var handle = context.own(items.show(view(settings)));
        for (Setting<?> key : List.of(SIZE, SIDEWAYS, HEIGHT, DEPTH, TIP, SWING, ROLL, ITEMS, SPEED, ABILITY, STEADY)) {
            context.own(settings.onChange(key, ignored -> handle.set(view(settings))));
        }
        var status = context.own(context.service(Values.class).publish(AVAILABLE));
        status.set(items.available());
        context.scheduler().every(20, () -> status.set(items.available()));
    }

    private static HeldItems.View view(Settings settings) {
        return new HeldItems.View(settings.get(SIZE), settings.get(SIDEWAYS), settings.get(HEIGHT),
                settings.get(DEPTH), settings.get(SPEED), settings.get(ABILITY), settings.get(STEADY),
                new HeldItems.Turn(settings.get(TIP), settings.get(SWING), settings.get(ROLL)), items(settings.get(ITEMS)));
    }

    /** "hyperion 60, terminator 110%": parts without a name or a number are left out. */
    static List<HeldItems.ItemSize> items(String text) {
        var items = new ArrayList<HeldItems.ItemSize>();
        for (String part : text.toLowerCase(Locale.ROOT).split(",")) {
            var match = ITEM.matcher(part.strip());
            if (match.matches()) items.add(new HeldItems.ItemSize(match.group(1), Integer.parseInt(match.group(2))));
        }
        return items;
    }
}
