package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;

/** How many commissions wait to be handed in, for every feature that needs it, whichever of them is on. */
final class CommissionTab implements Feature {
    static final SharedReading<CommissionTab> READING = new SharedReading<>(CommissionTab::new);

    @Override
    public void activate(FeatureContext context) {
        var done = context.own(context.service(Values.class).publish(Commissions.DONE));
        var clock = context.service(InstantSource.class);
        var commissions = new Commissions();
        MiningTab.watch(context, "Commissions", widget -> widget.ifPresent(w -> {
            commissions.read(w, clock.instant());
            done.set(commissions.finished());
        }));
    }
}
