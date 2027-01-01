package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Optional;

/**
 * What the pest, visitor and contest features read from the tab list. Several others need the same
 * values, so they stay when the feature with the alerts is switched off.
 *
 * <p>{@link #PESTS} and {@link #VISITORS} belong to the Garden's owner: only an {@code ownOnly} feature may
 * join them, or a visit shows the owner's. Contest crops are the same for everybody.
 */
final class GardenReadings {
    static final SharedReading<PlotReading> PLOTS = new SharedReading<>(PlotReading::new);
    static final SharedReading<PestTab> PESTS = new SharedReading<>(PestTab::new);
    static final SharedReading<VisitorTab> VISITORS = new SharedReading<>(VisitorTab::new);
    static final SharedReading<ContestTab> CONTEST = new SharedReading<>(ContestTab::new);
    /** Only for features with {@code ownOnly}: it saves the milestones that the tab list shows. */
    static final SharedReading<Farming> FARMING = new SharedReading<>(Farming::new);

    private GardenReadings() {
    }

    static final class PestTab implements Feature {
        @Override
        public void activate(FeatureContext context) {
            Values values = context.service(Values.class);
            ValuePublisher<Long> alive = context.own(values.publish(Pests.ALIVE));
            ValuePublisher<String> plots = context.own(values.publish(Pests.PLOTS));
            ValuePublisher<String> cooldown = context.own(values.publish(Pests.COOLDOWN));
            ValuePublisher<String> spray = context.own(values.publish(Pests.SPRAY));
            ValuePublisher<String> repellent = context.own(values.publish(Pests.REPELLENT));
            GardenTab.watch(context, "Pests", widget -> widget.ifPresent(w -> {
                alive.set(Pests.alive(w));
                set(plots, w.value("Plots"));
                set(cooldown, w.value("Cooldown"));
                set(spray, w.value("Spray"));
                set(repellent, w.value("Repellent"));
            }));
        }
    }

    static final class VisitorTab implements Feature {
        @Override
        public void activate(FeatureContext context) {
            Values values = context.service(Values.class);
            ValuePublisher<Long> count = context.own(values.publish(Visitors.COUNT));
            ValuePublisher<String> names = context.own(values.publish(Visitors.NAMES));
            ValuePublisher<String> next = context.own(values.publish(Visitors.NEXT));
            ValuePublisher<Boolean> full = context.own(values.publish(Visitors.FULL));
            GardenTab.watch(context, "Visitors", widget -> widget.ifPresent(w -> {
                var waiting = Visitors.waiting(w);
                count.set(Visitors.count(w, waiting));
                names.set(String.join(", ", waiting));
                var coming = Visitors.next(w);
                set(next, coming);
                full.set(Visitors.full(coming));
            }));
        }
    }

    static final class Farming implements Feature {
        @Override
        public void activate(FeatureContext context) {
            new FarmingRate().read(context);
        }
    }

    static final class ContestTab implements Feature {
        @Override
        public void activate(FeatureContext context) {
            Values values = context.service(Values.class);
            ValuePublisher<String> crops = context.own(values.publish(ContestWatch.CROPS));
            ValuePublisher<Long> startsIn = context.own(values.publish(ContestWatch.STARTS_IN));
            GardenTab.watch(context, "Jacob's Contest", widget -> widget.ifPresent(w -> {
                var next = ContestWatch.read(w);
                crops.set(String.join(", ", next.crops()));
                if (next.seconds().isPresent()) startsIn.set(next.seconds().getAsLong());
                else startsIn.clear();
            }));
        }
    }

    private static void set(ValuePublisher<String> publisher, Optional<String> value) {
        value.ifPresentOrElse(publisher::set, publisher::clear);
    }
}
