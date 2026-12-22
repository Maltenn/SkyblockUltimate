package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;

/**
 * Skips work for armor stands that draw nothing. The only performance feature that is on by default,
 * because it hides nothing: the picture stays the same (docs/performance.md, "Smart skip").
 */
@RegisterFeature(id = "performance.smart_skip")
public final class SmartSkip implements Feature {
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.smart_skip_available", Boolean.class);
    static final ValueKey<Long> SKIPPED = ValueKey.of("performance.smart_skip_entities", Long.class);

    private long shown;
    private boolean hooked;

    @Override
    public void activate(FeatureContext context) {
        RenderLimits render = context.service(RenderLimits.class);
        Values values = context.service(Values.class);
        context.own(render.skipUnseenWork());
        ValuePublisher<Boolean> available = context.own(values.publish(AVAILABLE));
        ValuePublisher<Long> skipped = context.own(values.publish(SKIPPED));
        shown = render.unseenEntities();
        hooked = render.unseenWorkAvailable();
        available.set(hooked);
        skipped.set(shown);
        context.scheduler().every(20, () -> {
            if (hooked != render.unseenWorkAvailable()) available.set(hooked = !hooked);
            if (shown != render.unseenEntities()) skipped.set(shown = render.unseenEntities());
        });
    }
}
