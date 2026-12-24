package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Optional;
import static io.github.maltenn.skyblockultimate.features.items.FactoryPatterns.BARN;

/** Room for new rabbits: with a full barn a rabbit you find for the first time is crushed. */
record RabbitBarn(long rabbits, long max) {
    /** Few enough that one hunt day fills them. */
    static final int FEW = 3;

    /** Empty when the barn is not shown or cannot be upgraded any more. */
    static Optional<RabbitBarn> read(Menu menu, FactoryRead.Reading factory) {
        for (var u : factory.upgrades()) if (u.name().equals("Rabbit Barn") && u.maxed()) return Optional.empty();
        for (var item : menu.items()) {
            if (!item.name().contains("Rabbit Barn")) continue;
            for (String line : item.lore()) {
                var barn = BARN.compiled().matcher(line.strip());
                if (barn.matches()) return of(barn.group("rabbits"), barn.group("max"));
            }
        }
        return Optional.empty();
    }

    static Optional<RabbitBarn> decode(String saved) {
        String[] parts = saved.split("/", -1);
        return parts.length == 2 ? of(parts[0], parts[1]) : Optional.empty();
    }

    private static Optional<RabbitBarn> of(String rabbits, String max) {
        try {
            var barn = new RabbitBarn(Long.parseLong(rabbits.replace(",", "")), Long.parseLong(max.replace(",", "")));
            return barn.rabbits >= 0 && barn.max > 0 ? Optional.of(barn) : Optional.empty();
        } catch (NumberFormatException damaged) {
            return Optional.empty();
        }
    }

    String encode() {
        return rabbits + "/" + max;
    }

    RabbitBarn found() {
        return new RabbitBarn(rabbits + 1, max);
    }

    RabbitBarn full() {
        return new RabbitBarn(Math.max(rabbits, max), max);
    }

    long left() {
        return Math.max(0, max - rabbits);
    }

    boolean tight() {
        return left() <= FEW;
    }
}
