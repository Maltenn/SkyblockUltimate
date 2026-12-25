package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Set;

/** Account-local literal replacements on final display copies only. */
@Experimental
public interface TextRewrites {
    int LIMIT = 100;

    @Experimental
    enum Place { CHAT, SIDEBAR, TAB, TOOLTIP, NAME_TAG }

    /** Replacement text takes the codes of {@link ColorCodes}. No raw formatting or obfuscation. */
    @Experimental
    record Rule(String find, String replace, boolean whole, boolean matchCase, Set<Place> places, boolean enabled) {
        public Rule {
            places = Set.copyOf(places);
            if (places.isEmpty() || invalid(find, 64) || invalid(replace, 128)
                    || replace.contains("&k") || replace.contains("&K")) {
                throw new IllegalArgumentException("Use 1–64 characters to find, 1–128 to replace and no obfuscation");
            }
        }

        private static boolean invalid(String text, int max) {
            return text.isBlank() || text.length() > max || text.indexOf('§') >= 0
                    || text.codePoints().anyMatch(c -> Character.isISOControl(c) || Character.getType(c) == Character.SURROGATE);
        }
    }

    /** Enable drawing until the owner stops. */
    Subscription activate();
    /** Immutable snapshot in player order. */
    List<Rule> rules();
    /** Persist a complete edit and invalidate display caches. */
    void save(List<Rule> rules);
    /** Preview on one surface without changing the source. */
    String preview(Place place, String text);
}
