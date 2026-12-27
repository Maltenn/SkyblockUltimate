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
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.magical_power")
public final class MagicalPower implements Feature {
    public static final Setting<Boolean> UNASSIGNED_ALERT = Setting.toggle("everyday.magical_power.unassigned_alert", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("everyday.magical_power.tooltip", true);
    public static final Setting<Boolean> SLOTS = Setting.toggle("everyday.magical_power.slots", false);
    /** Where the number helps to choose. */
    private static final Set<String> MARKED = Set.of("accessory_bag", "auctions_browser", "manage_auctions");
    public static final Setting<Long> STALE_DAYS = Setting.wholeNumber("everyday.magical_power.stale_days", 7, 0, 60);

    public static final ValueKey<Long> MP = ValueKey.of("accessory.magical_power", Long.class);
    public static final ValueKey<String> POWER = ValueKey.of("accessory.power", String.class);
    public static final ValueKey<Double> MULTIPLIER = ValueKey.of("accessory.power_multiplier", Double.class);
    public static final ValueKey<Long> POINTS = ValueKey.of("accessory.tuning_points", Long.class);
    public static final ValueKey<Long> UNASSIGNED = ValueKey.of("accessory.tuning_unassigned", Long.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("accessory.tuning_exact", Boolean.class);
    public static final ValueKey<String> TUNING = ValueKey.of("accessory.tuning", String.class);
    public static final ValueKey<Boolean> STALE = ValueKey.of("accessory.tuning_stale", Boolean.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("accessory.mp_to_next_point", Long.class);
    public static final ValueKey<Double> AGE = ValueKey.of("accessory.read_age_hours", Double.class);
    private static final ValueKey<Long> DAYS = ValueKey.of("accessory.stale_days", Long.class);

    private Values values;
    private Settings settings;

    @Override
    public void activate(FeatureContext context) {
        Id owner = context.featureId();
        Alerts alerts = context.service(Alerts.class);
        settings = context.service(Settings.class);
        // Before the reading starts: what it read earlier may already have points to spend.
        context.own(context.service(Triggers.class).listen(AccessoryReading.UNASSIGNED_EVENT, fields -> {
            if (!settings.get(UNASSIGNED_ALERT)) return;
            long left = ((Number) fields.get("points")).longValue();
            alerts.notice("minecraft:ender_pearl", left + (left == 1 ? " tuning point" : " tuning points") + " to spend · extra stats at Maxwell", 3);
            alerts.sound(Alerts.Sound.BELL);
        }));
        AccessoryReading.READING.join(context);
        values = context.service(Values.class);
        ValuePublisher<Long> days = context.own(values.publish(DAYS));
        days.set(settings.get(STALE_DAYS));
        context.own(settings.onChange(STALE_DAYS, days::set));
        context.own(context.service(Tooltips.class).add(owner, this::tooltip));
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.add(owner, (item, menu) -> settings.get(SLOTS) && accessory(item)
                && menu.map(Menu::type).filter(MARKED::contains).isPresent()
                ? Optional.of(SlotDecoration.corner(Integer.toString(power(item)), 0xFFFFFF)) : Optional.empty()));
        context.own(settings.onChange(SLOTS, on -> overlays.refreshMarks()));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.magical_power").hiddenByDefault()
                .name("Accessory Power").placement(Placement.below(Id.of("everyday.quiver"), 4))
                .show(Show.WHEN_ACTIVE).rows(2).activity(MP, POWER, UNASSIGNED).content(MagicalPower::content)
                .preview(MP, 1263L).preview(POWER, "Bloody").preview(MULTIPLIER, 52.3)
                .preview(TUNING, "34 Strength, 20 Crit Damage, 7 Crit Chance")
                .preview(UNASSIGNED, 0L).preview(NEXT, 7L).build()));
    }

    /** Contacts on the Abiphone, or null while it was not opened. An Abicase gives half as much Accessory Power. */
    private Long contacts() {
        return AccessoryReading.READING.running(values).map(AccessoryReading::contacts).orElse(null);
    }

    /** An accessory that gives power: Special and Very Special ones do not. */
    private static boolean accessory(SkyblockItem item) {
        return item.rarity().filter(rarity -> PowerMath.mpFor(rarity, false) > 0).isPresent() && (item.type().contains("ACCESSORY") || item.type().contains("HATCESSORY"));
    }

    private static int factor(SkyblockItem item) {
        return item.id().equals("HEGEMONY_ARTIFACT") ? 2 : 1;
    }

    private int power(SkyblockItem item) {
        Long contacts = phoneCase(item) ? contacts() : null;
        int phone = contacts != null ? (int) (contacts / 2) : 0;
        return phone + factor(item) * PowerMath.mpFor(item.rarity().orElseThrow(), item.recombobulated());
    }

    private static boolean phoneCase(SkyblockItem item) {
        return item.id().equals("ABICASE") || item.id().startsWith("ABICASE_");
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP) || !accessory(item)) return List.of();
        int ap = power(item);
        int gain = item.recombobulated() ? 0 : factor(item) * PowerMath.gain(item.rarity().orElseThrow());
        return List.of(new TooltipLine("+" + ap + " Accessory Power" + (gain > 0 ? " · +" + gain + " if recombobulated" : "")
                + (phoneCase(item) && contacts() == null ? " · open your Abiphone to add contacts" : ""), TooltipLine.GRAY));
    }

    private static final Map<String, String> SHORT = Map.of(
            "Strength", "Str", "Crit Damage", "CD", "Crit Chance", "CC", "Intelligence", "Int",
            "Bonus Attack Speed", "AS", "Attack Speed", "AS", "Defense", "Def", "Health", "HP",
            "Walk Speed", "Spd", "Speed", "Spd");

    private static String compact(String summary) {
        return java.util.Arrays.stream(summary.split(", ")).limit(3).map(part -> {
            int i = part.indexOf(' ') + 1;
            String name = part.substring(i);
            return part.substring(0, i) + SHORT.getOrDefault(name, name);
        }).collect(Collectors.joining(" · "));
    }

    static Element content(ValueReader values) {
        Long mp = values.get(MP).orElse(null);
        if (mp == null) return Element.EMPTY;
        long days = values.get(DAYS).orElse(7L);
        boolean old = days > 0 && values.get(AGE).orElse(0.0) > days * 24;
        String number = (old ? "~" : "") + String.format(Locale.US, "%,d", mp);
        List<Element> rows = new ArrayList<>();
        long remaining = values.get(UNASSIGNED).orElse(0L);
        if (remaining > 0) {
            String prefix = values.get(EXACT).orElse(true) ? "" : "~";
            rows.add(Ui.row("Unassigned", prefix + remaining + (remaining == 1 ? " point" : " points"), Tone.WARNING));
        }
        rows.add(Ui.row("Power", values.get(POWER).orElse("None")
                + String.format(Locale.US, " · ×%.1f stats", values.get(MULTIPLIER).orElseGet(() -> PowerMath.multiplier(mp)))));
        if (values.get(STALE).orElse(false)) rows.add(Ui.hint("Open Stats Tuning to refresh"));
        else values.get(TUNING).filter(s -> !s.isEmpty()).ifPresent(s -> rows.add(Ui.row("Tuning", compact(s))));
        rows.add(old ? Ui.hint("Open Your Bags to refresh")
                : Ui.row("To next point", values.get(NEXT).orElse(PowerMath.toNextPoint(mp)) + " AP"));
        return Ui.card(Ui.header("Accessory Power", Ui.value(number)), rows);
    }
}
