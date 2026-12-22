package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Client-thread requests for drawing only. The platform centres tall flowers only and
 * ignores other centering requests because other shifted blocks can move their hitboxes.
 */
@Experimental
public interface SteadyBlocks {
    /** Adds a rule until its handle closes. Open rules are combined. */
    Handle show(Rule rule);

    /** Whether the drawing hook is available. */
    default boolean available() { return false; }

    /** An owned drawing request. */
    @Experimental
    interface Handle extends Subscription {
        /** Replaces the request while open. */
        void set(Rule rule);
    }

    /**
     * @param centered block ids to draw without a positional offset
     * @param steady block ids to draw with a fixed model seed
     */
    @Experimental
    record Rule(Set<String> centered, Set<String> steady) {
        /** Leaves drawing unchanged. */
        public static final Rule NONE = new Rule(Set.of(), Set.of());

        /** Snapshots and normalizes both sets of ids. */
        public Rule {
            centered = normalize(centered);
            steady = normalize(steady);
        }

        private static Set<String> normalize(Set<String> ids) {
            Set<String> result = new HashSet<>();
            for (String raw : ids) {
                String id = raw.strip().toLowerCase(Locale.ROOT);
                if (id.isEmpty()) throw new IllegalArgumentException("Blank block id");
                result.add(id.contains(":") ? id : "minecraft:" + id);
            }
            return Set.copyOf(result);
        }

        /** Whether any change was requested. */
        public boolean active() {
            return !centered.isEmpty() || !steady.isEmpty();
        }
    }
}
