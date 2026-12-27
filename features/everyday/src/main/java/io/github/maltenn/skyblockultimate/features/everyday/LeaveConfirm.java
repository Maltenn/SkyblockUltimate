package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** Says what a disconnect would cut short, for the second click on Disconnect. Silent once the run is over. */
@RegisterFeature(id = "everyday.leave_confirm")
public final class LeaveConfirm implements Feature {
    /** {@code dungeon run}, {@code Kuudra run} or {@code slayer boss}. Absent when leaving costs nothing. */
    public static final ValueKey<String> STAKE = ValueKey.of("everyday.leave_stake", String.class);

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        ValuePublisher<String> stake = context.own(values.publish(STAKE));
        values.get(InFight.WHAT).ifPresent(stake::set);
        context.own(values.observe(InFight.WHAT, what -> what.ifPresentOrElse(stake::set, stake::clear)));
    }
}
