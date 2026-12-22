package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Optional;

@RegisterFeature(id = "combat.kuudra_perks", enabledByDefault = false, islands = {"kuudras_hollow", "kuudra"})
public final class KuudraPerks implements Feature {
    private static final String PREFIX = "combat.kuudra_perks.";
    public static final Setting<Boolean> SUPPLIES = Setting.toggle(PREFIX + "supplies", true);
    public static final Setting<Boolean> STUN = Setting.toggle(PREFIX + "stun", true);
    public static final Setting<Boolean> EXTRAS = Setting.toggle(PREFIX + "extras", true);
    public static final Setting<String> KEEP = Setting.text(PREFIX + "keep", "");
    public static final Setting<String> ALSO_DIM = Setting.text(PREFIX + "also_dim", "");
    public static final Setting<Long> STRENGTH = Setting.wholeNumber(PREFIX + "strength", 55, 20, 85);
    static final ValueKey<Long> DIMMED = ValueKey.of("combat.kuudra_perks_dimmed", Long.class);

    private final TextMemo<Boolean> titles = new TextMemo<>(title ->
            KuudraPerkPatterns.TITLE.compiled().matcher(title).matches());
    private TextMemo<Boolean> names;
    private Subscription marks;
    private ValuePublisher<Long> count;
    private Values values;
    private SkyblockState state;
    private Menu current;
    private Optional<SlotDecoration> tint;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        values = context.service(Values.class);
        state = context.service(SkyblockState.class);
        count = context.own(values.publish(DIMMED));
        context.on(MenuChanged.class, ignored -> refresh());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own((Subscription) () -> {
            if (marks != null) marks.close();
        });
        for (var setting : java.util.List.of(SUPPLIES, STUN, EXTRAS, KEEP, ALSO_DIM, STRENGTH)) {
            context.own(settings.onChange(setting, ignored -> configure(context, settings)));
        }
        configure(context, settings);
    }

    private void configure(FeatureContext context, Settings settings) {
        var picks = new PerkPicks(settings.get(SUPPLIES), settings.get(STUN), settings.get(EXTRAS),
                settings.get(KEEP), settings.get(ALSO_DIM));
        names = new TextMemo<>(picks::dim);
        int alpha = (int) ((settings.get(STRENGTH) * 255 + 50) / 100);
        tint = Optional.of(SlotDecoration.highlight(alpha << 24));
        refresh();
        if (marks != null) marks.close();
        marks = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), this::decorate);
    }

    private void refresh() {
        Menu menu = state.menu().orElse(null);
        titles.begin(KuudraPerkPatterns.TITLE.compiled());
        if (menu == null || !titles.get(menu.title())
                || !Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("kuudras_hollow")) {
            current = null;
            count.clear();
            return;
        }
        current = menu;
        names.begin(KuudraPerkPatterns.PERK.compiled());
        long total = 0;
        for (var item : menu.items()) {
            if (dim(item)) total++;
        }
        count.set(total);
    }

    private boolean dim(MenuItem item) {
        return !item.itemId().endsWith("_pane") && names.get(item.name());
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        return menu == current && dim(item) ? tint : Optional.empty();
    }
}
