package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Drawing only, for shulker mobs on the client thread. Changing the vanilla texture
 * cannot make an invisible mob visible or draw it through walls. Boxes are unaffected.
 */
@Experimental
public interface ShulkerLooks {
    /** Vanilla dye names in palette order. */
    List<String> DYES = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime",
            "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    /** Draw each source dye as its target. The newest open handle wins per source. */
    Handle show(Map<String, String> dyes);

    /** Whether the renderer hook is available. */
    default boolean available() { return false; }

    /** Owned drawing rules, withdrawn on close. */
    @Experimental
    interface Handle extends Subscription {
        /** Replace this handle's rules without changing its priority. */
        void set(Map<String, String> dyes);
    }

    /** Strip and lowercase vanilla names, reject unknown dyes and omit unchanged colours. */
    static Map<String, String> normalize(Map<String, String> dyes) {
        Map<String, String> result = new HashMap<>();
        dyes.forEach((from, to) -> {
            String source = dye(from);
            String target = dye(to);
            if (!source.equals(target)) result.put(source, target);
        });
        return Map.copyOf(result);
    }

    private static String dye(String name) {
        String value = name.strip().toLowerCase(Locale.ROOT);
        if (!DYES.contains(value)) throw new IllegalArgumentException("Unknown dye " + name);
        return value;
    }
}
