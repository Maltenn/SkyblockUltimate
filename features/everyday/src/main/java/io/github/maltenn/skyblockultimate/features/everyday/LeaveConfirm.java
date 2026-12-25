package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** Says what a disconnect would cut short, for the second click on Disconnect. Silent once the run is over. */
@RegisterFeature(id = "everyday.leave_confirm")
public final class LeaveConfirm implements Feature {
    /** {@code dungeon run}, {@code Kuudra run} or {@code slayer boss}. Absent when leaving costs nothing. */
    public static final ValueKey<String> STAKE = ValueKey.of("everyday.leave_stake", String.class);

    private Values values;
    private SkyblockState sky;
    private ValuePublisher<String> stake;
    /** The server whose run ended, so the next run counts again. */
    private String endedOn;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        sky = context.service(SkyblockState.class);
        stake = context.own(values.publish(STAKE));
        var triggers = context.service(Triggers.class);
        context.own(triggers.listen(Id.of("dungeon.run_finished"), fields -> end()));
        context.own(triggers.listen(Id.of("kuudra.run_done"), fields -> end()));
        context.scheduler().every(10, this::update);
        endedOn = null;
        update();
    }

    private void end() {
        endedOn = server();
        update();
    }

    private String server() {
        return values.get(SkyblockValues.SERVER).orElse("");
    }

    private void update() {
        boolean dungeon = InFight.dungeon(values);
        boolean kuudra = InFight.kuudra(values);
        boolean over = server().equals(endedOn);
        String now = (dungeon || kuudra) && over ? null : dungeon ? "dungeon run" : kuudra ? "Kuudra run"
                : InFight.slayer(sky) ? "slayer boss" : null;
        if (now == null) stake.clear();
        else stake.set(now);
    }
}
