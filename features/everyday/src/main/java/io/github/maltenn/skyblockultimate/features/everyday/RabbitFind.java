package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.time.Instant;
import java.util.Locale;

record RabbitFind(String name, Rarity rarity, Source source, Outcome outcome, long chocolate,
                  double multiplier, Instant at) {
    enum Outcome { NEW, DUPLICATE, CRUSHED, UNKNOWN }
    enum Source {
        BREAKFAST, LUNCH, DINNER, BRUNCH, DEJEUNER, SUPPER, HITMAN, FACTORY, VISITOR, BOUGHT, OTHER;

        static Source meal(String text) {
            return text.startsWith("Déjeun") ? DEJEUNER : valueOf(text.toUpperCase(Locale.ROOT));
        }
    }

    static String title(Enum<?> value) {
        if (value == Source.DEJEUNER) return "Déjeuner";
        return value.name().charAt(0) + value.name().substring(1).toLowerCase(Locale.ROOT);
    }

    String description() {
        return name + " · " + title(rarity) + " · " + outcome.name().toLowerCase(Locale.ROOT);
    }
}
