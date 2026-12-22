package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Drawing only. The platform accepts wool carpet to wool carpet pairs only and ignores
 * every other pair, so other blocks cannot be revealed or disguised. Client thread only.
 */
@Experimental
public interface BlockLooks {
    /** Draw source ids as target ids until closed. The newest open handle wins per source. */
    Handle show(Map<String, String> looks);

    /** Whether the model hook is working. */
    default boolean available() { return false; }

    /** An owned set of drawing rules. */
    @Experimental
    interface Handle extends Subscription {
        /** Replace the rules without changing this handle's priority. */
        void set(Map<String, String> looks);
    }

    /** Snapshot with lowercase, qualified ids and no self replacements. Blank ids are rejected. */
    static Map<String, String> normalize(Map<String, String> looks) {
        var result = new HashMap<String, String>();
        looks.forEach((from, to) -> {
            String source = id(from);
            String target = id(to);
            if (!source.equals(target)) result.put(source, target);
        });
        return Map.copyOf(result);
    }

    private static String id(String block) {
        if (block == null || block.isBlank()) throw new IllegalArgumentException("Missing block id");
        String id = block.strip().toLowerCase(Locale.ROOT);
        return id.contains(":") ? id : "minecraft:" + id;
    }
}
