package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Rewards the player wants whatever they sell for, by name or a part of it: "Aurora Staff, Fatal Tempo". */
record KuudraFavorites(List<String> names) {
    static final KuudraFavorites NONE = new KuudraFavorites(List.of());

    static KuudraFavorites parse(String text) {
        var names = new ArrayList<String>();
        for (String part : text.split(",")) {
            String name = part.strip();
            if (!name.isEmpty() && names.stream().noneMatch(name::equalsIgnoreCase)) names.add(name);
        }
        return names.isEmpty() ? NONE : new KuudraFavorites(List.copyOf(names));
    }

    boolean has(String drop) {
        if (names.isEmpty()) return false;
        String name = drop.toLowerCase(Locale.ROOT);
        return names.stream().anyMatch(wanted -> name.contains(wanted.toLowerCase(Locale.ROOT)));
    }

    /** Takes out every name that marks this reward, or adds it. */
    KuudraFavorites toggle(String drop) {
        var next = new ArrayList<>(names);
        String name = drop.toLowerCase(Locale.ROOT);
        if (!next.removeIf(wanted -> name.contains(wanted.toLowerCase(Locale.ROOT)))) next.add(drop);
        return new KuudraFavorites(List.copyOf(next));
    }

    String text() {
        return String.join(", ", names);
    }
}
