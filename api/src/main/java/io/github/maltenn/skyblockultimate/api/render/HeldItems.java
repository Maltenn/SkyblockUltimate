package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** First-person drawing only. The latest open handle owns both hands. */
@Experimental
public interface HeldItems {
    Handle show(View view);
    boolean available();

    /**
     * While any subscription is open, a hand does not dip when the server only updates the item in it
     * (lore, name, counters). Changing to another item still animates. Drawing only.
     */
    Subscription keepStill();

    @Experimental
    interface Handle extends Subscription {
        void set(View view);
    }

    /** Percentages for size and speed, hundredths of a view unit for offsets. */
    @Experimental
    record View(float size, float sideways, float height, float depth, float speed,
                boolean ability, boolean steady) {
        public View {
            size = limit(size, 60, 120, 100);
            sideways = limit(sideways, -20, 8, 0);
            height = limit(height, -5, 20, 0);
            depth = limit(depth, -20, 5, 0);
            speed = limit(speed, 50, 200, 100);
        }

        private static float limit(float value, int min, int max, int fallback) {
            return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
        }

        public float progress(float elapsed, int duration) {
            if (!Float.isFinite(elapsed) || duration <= 0) return 0;
            return Math.clamp(elapsed * (speed / 100f) / duration, 0f, 1f);
        }
    }
}
