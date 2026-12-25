package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Powder (roadmap area 7, feature 2) from the tab list's {@code Powders} widget: how much Mithril,
 * Gemstone and Glacite Powder you hold, what you gained this session and per hour of mining. Only
 * gains count; spending powder in the Heart of the Mountain does not lower the rate, and the powder
 * a reset gives back is no gain. Kept per
 * profile in the {@code powder} tracker.
 *
 * <p>Publishes {@code mining.powder_<type>}, {@code mining.powder_<type>_session} and
 * {@code mining.powder_<type>_per_hour} for {@code mithril}, {@code gemstone} and {@code glacite}.
 * Source: SkyHanni HotmData.kt; OBSERVED ({@code Mithril: 99,918}).
 */
@RegisterFeature(id = "mining.powder", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT, "dwarven_mines", "glacite_mineshafts"})
public final class Powder implements Feature {
    public static final Id TRACKER = Id.of("powder");

    /** The three powders, in the order the panel shows them. */
    public enum Type {
        MITHRIL("Mithril", "minecraft:prismarine_crystals"),
        GEMSTONE("Gemstone", "minecraft:amethyst_shard"),
        GLACITE("Glacite", "minecraft:packed_ice");

        private final String label;
        private final String currency;
        private final String icon;
        private final ValueKey<Long> amount;
        private final ValueKey<Long> session;
        private final ValueKey<Long> perHour;
        private final ValueKey<PerkGoals.Goal> goal;

        Type(String label, String icon) {
            this.label = label;
            this.currency = label + " Powder";
            this.icon = icon;
            String id = "mining.powder_" + name().toLowerCase(Locale.ROOT);
            this.amount = ValueKey.of(id, Long.class);
            this.goal = ValueKey.of(id + "_goal", PerkGoals.Goal.class);
            this.session = ValueKey.of(id + "_session", Long.class);
            this.perHour = ValueKey.of(id + "_per_hour", Long.class);
        }

        public String label() {
            return label;
        }

        /** As a price names it: {@code Mithril Powder}. */
        String currency() {
            return currency;
        }

        public String icon() {
            return icon;
        }

        public ValueKey<Long> amount() {
            return amount;
        }

        public ValueKey<Long> session() {
            return session;
        }

        public ValueKey<Long> perHour() {
            return perHour;
        }

        ValueKey<PerkGoals.Goal> goal() {
            return goal;
        }

        String counter() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Map<Type, Long> last = new EnumMap<>(Type.class);
    private boolean identified;
    private long refundUntil;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        Map<Type, ValuePublisher<Long>> amount = new EnumMap<>(Type.class);
        Map<Type, ValuePublisher<Long>> session = new EnumMap<>(Type.class);
        Map<Type, ValuePublisher<Long>> perHour = new EnumMap<>(Type.class);
        for (Type type : Type.values()) {
            amount.put(type, context.own(values.publish(type.amount())));
            session.put(type, context.own(values.publish(type.session())));
            perHour.put(type, context.own(values.publish(type.perHour())));
        }
        InstantSource clock = context.service(InstantSource.class);
        refundUntil = 0;
        // The tab list shows the powder a reset gives back a moment after the chat line.
        context.own(context.service(ChatPatterns.class).on(context.featureId(), Hotm.RESET,
                ignored -> refundUntil = clock.millis() + 10_000));
        last.clear();
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified) {
                last.clear();
                amount.values().forEach(ValuePublisher::clear);
                session.values().forEach(ValuePublisher::clear);
                perHour.values().forEach(ValuePublisher::clear);
            }
            identified = id.isPresent();
        }));

        Runnable publishRates = () -> {
            for (Type type : last.keySet()) {
                session.get(type).set(Math.round(tracker.session(type.counter())));
                perHour.get(type).set(Math.round(tracker.perHour(type.counter())));
            }
        };
        context.own(tracker.onReset(publishRates));
        MiningTab.watch(context, "Powders", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            boolean refund = clock.millis() < refundUntil;
            read(widget.get()).forEach((type, gain) -> {
                if (gain > 0 && !refund) {
                    tracker.count(type.counter(), gain);
                }
            });
            last.forEach((type, n) -> amount.get(type).set(n));
            publishRates.run();
        });
        context.scheduler().every(200, publishRates);
    }

    /** Reads the widget; returns the gain of each powder since the last reading (0 for the first). */
    Map<Type, Long> read(TabWidget widget) {
        Map<Type, Long> gains = new EnumMap<>(Type.class);
        var powder = new LineMatcher(MiningPatterns.POWDER);
        for (String line : widget.lines()) {
            var match = powder.match(line);
            if (match == null) continue;
            Type type = Type.valueOf(match.group("type").toUpperCase(Locale.ROOT));
            MiningTab.number(match.group("amount")).ifPresent(n -> {
                Long old = last.put(type, n);
                gains.put(type, old == null ? 0 : n - old);
            });
        }
        return gains;
    }
}
