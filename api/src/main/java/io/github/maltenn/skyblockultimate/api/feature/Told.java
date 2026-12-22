package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Keeps a warp from repeating news. A warp restarts every feature, which then finds the same state
 * again: the boss that is up, the raid that runs, the low quiver. Ask {@link News#again} before
 * announcing; it is true only for what was said shortly before the restart. Within one activation
 * the feature's own logic decides, as before.
 *
 * <p>Keep one in a static field. What belongs to a server or a profile needs that in its words.
 */
@Experimental
public final class Told {
    private final AcrossWarps<Map<String, Instant>> said = new AcrossWarps<>(HashMap::new);
    private final Duration within;

    /** @param within how long news stays old news: longer than a warp, shorter than until it can happen again */
    public Told(Duration within) {
        this.within = within;
    }

    /** Call on activation. Turning the feature off forgets everything. */
    public News open(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        var enabled = Setting.toggle(context.featureId() + ".enabled", true);
        context.own(() -> {
            if (!settings.get(enabled)) said.forget(values);
        });
        return new News(said.of(values), context.service(InstantSource.class));
    }

    /** The news of one activation. */
    public final class News {
        private final Map<String, Instant> said;
        private final Set<String> before;
        private final InstantSource clock;

        private News(Map<String, Instant> said, InstantSource clock) {
            this.said = said;
            this.clock = clock;
            Instant oldest = clock.instant().minus(within);
            said.values().removeIf(at -> at.isBefore(oldest));
            before = new HashSet<>(said.keySet());
        }

        /** Remembers the news, and returns whether it was already said shortly before this activation. */
        public boolean again(String what) {
            Instant now = clock.instant();
            Instant earlier = said.put(what, now);
            return before.remove(what) && earlier != null && !earlier.isBefore(now.minus(within));
        }

        /** It ended: the next time is news. */
        public void over(String what) {
            said.remove(what);
            before.remove(what);
        }
    }
}
