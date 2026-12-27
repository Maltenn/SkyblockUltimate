package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@RegisterFeature(id = "everyday.quiver")
public final class Quiver implements Feature {
    static final long FULL = 2880;
    /** The last hotbar slot shows the arrows while a bow is held, as a stack of 64 at most. */
    private static final int ARROW_SLOT = 8;
    public static final Setting<Long> WARN = Setting.wholeNumber("everyday.quiver.warn_at", 200, 0, FULL);
    public static final Setting<Long> MINUTES = Setting.wholeNumber("everyday.quiver.warn_minutes", 5, 0, 120);
    public static final Setting<String> SHOW = Setting.choice("everyday.quiver.show", "bow_held",
            "always", "bow_in_inventory", "bow_held");
    public static final Setting<Boolean> SLOT = Setting.toggle("everyday.quiver.slot", true);
    public static final ValueKey<String> TYPE = ValueKey.of("quiver.arrow_type", String.class);
    public static final ValueKey<Long> ARROWS = ValueKey.of("quiver.arrows", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("quiver.percent", Double.class);
    public static final ValueKey<Double> RATE = ValueKey.of("quiver.arrows_per_minute", Double.class);
    public static final ValueKey<Double> ETA = ValueKey.of("quiver.minutes_left", Double.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("quiver.visible", Boolean.class);
    static final Id LOW = Id.of("quiver.low");

    /** The number for the arrow slot. That slot is drawn every frame, so it is made when the count changes. */
    private Optional<SlotDecoration> mark = Optional.empty();
    private Settings settings;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        QuiverReading.WARN.open(context, count -> {
            alerts.notice("minecraft:arrow", "Quiver low · " + count + " left", 2);
            alerts.sound(Alerts.Sound.BELL);
        });
        QuiverReading.READING.join(context);
        Triggers triggers = context.service(Triggers.class);
        for (String over : List.of("dungeon.run_finished", "kuudra.run_done")) {
            context.own(triggers.listen(Id.of(over), fields ->
                    QuiverReading.READING.running(values).ifPresent(reading -> reading.check(true))));
        }
        context.own(values.observe(ARROWS, count -> mark(count.orElse(null))));
        context.own(settings.onChange(SLOT, on -> mark(values.get(ARROWS).orElse(null))));
        context.own(settings.onChange(WARN, limit -> mark(values.get(ARROWS).orElse(null))));
        mark(values.get(ARROWS).orElse(null));
        context.own(context.service(SlotOverlays.class).addPlayerSlots(context.featureId(), (slot, item, surface) ->
                slot == ARROW_SLOT && item.isPresent() && item.get().attribute("quiver_arrow").isPresent() ? mark : Optional.empty()));
        widget(context, values);
    }

    private void widget(FeatureContext context, Values values) {
        InventoryQuery inventory = context.service(InventoryQuery.class);
        var visible = context.own(values.publish(VISIBLE));
        Runnable refresh = () -> visible.set(settings.get(SHOW).equals("always")
                || values.get(SkyblockValues.HELD_ITEM).filter(Quiver::bow).isPresent()
                || settings.get(SHOW).equals("bow_in_inventory") && inventory.contains(Quiver::bow));
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> refresh.run()));
        context.own(settings.onChange(SHOW, mode -> refresh.run()));
        context.scheduler().every(10, () -> {
            if (settings.get(SHOW).equals("bow_in_inventory")) refresh.run();
        });
        refresh.run();
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.quiver").hiddenByDefault()
                .name("Quiver").placement(Placement.below(Id.of("everyday.pet"), 4)).show(Show.ALWAYS).rows(1)
                .content(Quiver::content).preview(VISIBLE, true).preview(TYPE, "Flint Arrow")
                .preview(ARROWS, 1234L).preview(PERCENT, 42.85).preview(ETA, 6.0).build()));
    }

    private static boolean bow(SkyblockItem item) {
        if (item.id().equals("BOSS_SPIRIT_BOW") || item.id().equals("CRYPT_BOW")) return false;
        return item.type().equals("BOW") || item.type().endsWith(" BOW") || item.type().endsWith("SHORTBOW");
    }

    private void mark(Long count) {
        mark = count == null || !settings.get(SLOT) ? Optional.empty() : Optional.of(SlotDecoration.text(
                count < 1000 ? Long.toString(count) : String.format(Locale.US, "%.1fk", Math.floor(count / 100.0) / 10),
                count <= settings.get(WARN) ? 0xFF5555 : 0xFFFFFF));
    }

    static Element content(ValueReader reader) {
        if (!reader.get(VISIBLE).orElse(false) || reader.get(ARROWS).isEmpty()) return Element.EMPTY;
        String label = String.format(Locale.US, "%s ×%,d", reader.get(TYPE).orElse("Arrow"), reader.get(ARROWS).orElseThrow());
        String estimate = reader.get(ETA).map(n -> "~" + Math.round(n) + "m left").orElse("");
        return Ui.card(Ui.header(label, Ui.value(estimate)),
                List.of(Ui.meter((float) (reader.get(PERCENT).orElse(0.0) / 100))));
    }
}
