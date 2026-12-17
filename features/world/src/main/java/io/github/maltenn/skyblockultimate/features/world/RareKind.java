package io.github.maltenn.skyblockultimate.features.world;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

enum RareKind {
    INQUISITOR("Minos Inquisitor", "minos_inquisitor"),
    SPHINX("Sphinx", "sphinx"),
    MANTICORE("Manticore", "manticore"),
    KING("King Minos", "king_minos"),
    OTHER_RARE("Rare creature", "other_rare");

    final String word;
    final String value;

    RareKind(String word, String value) {
        this.word = word;
        this.value = value;
    }

    static Optional<RareKind> of(String kind) {
        for (RareKind k : values())
            if (k != OTHER_RARE && k.word.equalsIgnoreCase(kind)) return Optional.of(k);
        return Optional.empty();
    }

    static Set<String> extras(String csv) {
        return Arrays.stream(csv.toLowerCase(Locale.ROOT).split(",")).map(String::strip)
                .filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    static Optional<RareKind> match(String name, Set<String> extras) {
        var matcher = RarePatterns.MOB.compiled().matcher(name);
        if (matcher.matches()) return of(matcher.group("kind"));
        if (!extras.isEmpty()) {
            String plain = name.toLowerCase(Locale.ROOT);
            int space = name.indexOf(' ');
            if (extras.contains(plain) || (space > 0 && Character.isUpperCase(name.charAt(0))
                    && extras.contains(plain.substring(space + 1)))) return Optional.of(OTHER_RARE);
        }
        return Optional.empty();
    }
}
