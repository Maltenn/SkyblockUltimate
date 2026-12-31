package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.NarratorState;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Says once per start of the game that the narrator reads every line at volume 0. Idea from SkyHanni
 * MutedNarratorWarning.kt, no code.
 */
@RegisterFeature(id = "everyday.narrator_check", where = RegisterFeature.Where.HYPIXEL)
public final class NarratorCheck implements Feature {
    private static final AcrossWarps<AtomicBoolean> TOLD = new AcrossWarps<>(AtomicBoolean::new);

    @Override public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var told = TOLD.of(values);
        Consumer<Optional<String>> check = value -> value.ifPresent(hint -> {
            if (!told.getAndSet(true)) context.service(Alerts.class).chat(hint);
        });
        context.own(values.observe(NarratorState.MUTED, check));
        // Read on the title screen already, and then it does not change any more.
        check.accept(values.get(NarratorState.MUTED));
    }
}
