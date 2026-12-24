package io.github.maltenn.skyblockultimate.features.mining;

import java.util.HashSet;
import java.util.Set;

/** The Pristine sizes the player listens for. A list replaces the lower bound; no readable size means the bound alone. */
record PristineSizes(Set<Long> sizes) {
    PristineSizes {
        sizes = Set.copyOf(sizes);
    }

    /** Reads "20, 24". Parts that are not a whole number above zero are skipped. */
    static PristineSizes parse(String text) {
        var sizes = new HashSet<Long>();
        for (String part : text.split("[,;\\s]+")) {
            if (part.matches("[0-9]{1,6}") && Long.parseLong(part) > 0) sizes.add(Long.parseLong(part));
        }
        return new PristineSizes(sizes);
    }

    boolean wants(long count, long atLeast) {
        return sizes.isEmpty() ? count >= atLeast : sizes.contains(count);
    }
}
