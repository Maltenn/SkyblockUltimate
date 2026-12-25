package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

/**
 * Pests (roadmap area 6, feature 2), from the tab list's {@code Pests} and {@code Pest Traps}
 * widgets: how many are alive and on which plots, spray, repellent and cooldown, and your traps. An
 * alert when the pest count reaches {@code garden.pests.alert_at}, and when a trap is full or has
 * no bait. Wording verified in the 2026-12-14 live recording.
 */
@RegisterFeature(id = "garden.pests", islands = {"garden"}, ownOnly = true)
public final class Pests implements Feature {
    public static final ValueKey<Long> ALIVE = ValueKey.of("garden.pests", Long.class);
    public static final ValueKey<String> PLOTS = ValueKey.of("garden.pest_plots", String.class);
    public static final ValueKey<String> COOLDOWN = ValueKey.of("garden.pest_cooldown", String.class);
    public static final ValueKey<String> SPRAY = ValueKey.of("garden.spray", String.class);
    public static final ValueKey<String> REPELLENT = ValueKey.of("garden.repellent", String.class);
    public static final ValueKey<String> TRAPS = ValueKey.of("garden.pest_traps", String.class);
    public static final Setting<Long> ALERT_AT = Setting.wholeNumber("garden.pests.alert_at", 4, 0, 8);
    public static final Setting<Boolean> TRAP_ALERTS = Setting.toggle("garden.pests.trap_alerts", true);

    private long lastAlive = -1;
    /** The trap lists already told, so coming back to the Garden does not repeat them. */
    private static final class Told {
        String full = "";
        String noBait = "";
    }

    private static final Kept<Told> KEPT = new Kept<>(Told::new);

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        ValuePublisher<Long> alive = context.own(values.publish(ALIVE));
        ValuePublisher<String> plots = context.own(values.publish(PLOTS));
        ValuePublisher<String> cooldown = context.own(values.publish(COOLDOWN));
        ValuePublisher<String> spray = context.own(values.publish(SPRAY));
        ValuePublisher<String> repellent = context.own(values.publish(REPELLENT));
        ValuePublisher<String> traps = context.own(values.publish(TRAPS));
        lastAlive = -1;
        KEPT.open(context);

        GardenTab.watch(context, "Pests", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            TabWidget w = widget.get();
            long count = w.value("Alive").map(GardenTab::number).filter(n -> n.isPresent())
                    .map(n -> n.getAsLong()).orElse(0L);
            alive.set(count);
            set(plots, w.value("Plots"));
            set(cooldown, w.value("Cooldown"));
            set(spray, w.value("Spray"));
            set(repellent, w.value("Repellent"));
            long threshold = settings.get(ALERT_AT);
            if (threshold > 0 && lastAlive >= 0 && lastAlive < threshold && count >= threshold) {
                alerts.notice("minecraft:rotten_flesh", count + " pests!", 2);
                alerts.sound(Alerts.Sound.BELL);
                triggers.fire(Id.of("garden.pests"), Map.of("alive", count, "plots", w.value("Plots").orElse("")));
            }
            lastAlive = count;
        });
        GardenTab.watch(context, "Pest Traps", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            TabWidget w = widget.get();
            traps.set(w.headerValue());
            String full = trapList(w.value("Full Traps").orElse(""));
            String noBait = trapList(w.value("No Bait").orElse(""));
            Told told = KEPT.of(values);
            if (settings.get(TRAP_ALERTS)) {
                if (news(full, told.full)) {
                    alerts.chat("Pest trap full: " + full);
                    alerts.sound(Alerts.Sound.PING);
                }
                if (news(noBait, told.noBait)) {
                    alerts.chat("Pest trap needs bait: " + noBait);
                }
            }
            told.full = full;
            told.noBait = noBait;
        });
    }

    /** Whether a trap is on the list that was not on the last one. Dealing with one of two is no news. */
    static boolean news(String list, String before) {
        return !list.isEmpty() && !Arrays.asList(before.split(", *")).containsAll(Arrays.asList(list.split(", *")));
    }

    static String trapList(String value) {
        var match = GardenPatterns.TRAPS.compiled().matcher(value);
        return match.matches() && match.group("list") != null ? match.group("list") : "";
    }

    private static void set(ValuePublisher<String> publisher, Optional<String> value) {
        value.ifPresentOrElse(publisher::set, publisher::clear);
    }
}
