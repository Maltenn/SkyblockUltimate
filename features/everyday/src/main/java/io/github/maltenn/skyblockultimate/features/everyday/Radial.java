package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.RadialMenus;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;

/** SAFE. Only a deliberate physical selection can send one gated command. */
@RegisterFeature(id = "everyday.radial", enabledByDefault = true)
public final class Radial implements Feature, RadialMenus.Provider {
    public static final Setting<String> SLICES = Setting.text("everyday.radial.slices", "").main();
    public static final Setting<Boolean> CLICK = Setting.toggle("everyday.radial.click_select", true);
    public static final ValueKey<Long> COUNT = ValueKey.of("everyday.radial_count", Long.class);
    private List<MenuButton> shown = List.of();
    private RadialBook book;
    private ValuePublisher<Long> count;

    @Override public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var values = context.service(Values.class);
        var registry = context.service(RadialMenus.class);
        var triggers = context.service(Triggers.class);
        count = context.own(values.publish(COUNT));
        book = new RadialBook(settings.get(SLICES));
        Runnable rebuild = () -> {
            var next = book.slices(QuickNav.here(values));
            if (next.size() != shown.size()) count.set((long) next.size());
            shown = next;
            registry.invalidate();
        };
        shown = book.slices(QuickNav.here(values));
        count.set((long) shown.size());
        context.own(registry.add(context.featureId(), this));
        context.own(registry.onUsed(context.featureId(), slice -> triggers.fire(Id.of("everyday.radial_used"),
                Map.of("id", slice.id(), "command", slice.command()))));
        context.own(settings.onChange(SLICES, text -> {
            book = new RadialBook(text);
            rebuild.run();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> rebuild.run()));
        context.own(values.observe(SkyblockValues.GUEST, ignored -> rebuild.run()));
    }

    @Override public List<MenuButton> slices() { return shown; }
}
