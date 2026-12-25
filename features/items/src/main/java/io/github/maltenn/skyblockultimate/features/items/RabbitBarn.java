package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;

/** How full the Rabbit Barn is: once it is, every new rabbit is crushed. */
record RabbitBarn(int rabbits, int most) {
    /** Source: SkyHanni HoppityEggsManager.kt rabbit.found.new; OBSERVED */
    static final TextPattern NEW_RABBIT = TextPattern.anchored("chat.items.barn_new_rabbit", "NEW RABBIT!",
            "^NEW RABBIT! (?:\\+.{1,80}Chocolate per second|Your Time Tower charge time is now [0-9]+h)!$",
            "NEW RABBIT! +2 Chocolate and +0.003x Chocolate per second!", "NEW RABBIT! +0.02x Chocolate per second!",
            "NEW RABBIT! Your Time Tower charge time is now 7h!");

    static Optional<RabbitBarn> read(Menu menu) {
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = FactoryPatterns.BARN.compiled().matcher(line.strip());
                if (match.matches()) return parse(match.group("rabbits"), match.group("room"));
            }
        }
        return Optional.empty();
    }

    private static Optional<RabbitBarn> parse(String rabbits, String most) {
        try {
            var barn = new RabbitBarn(Integer.parseInt(rabbits.replace(",", "")), Integer.parseInt(most.replace(",", "")));
            return barn.most > 0 && barn.rabbits >= 0 ? Optional.of(barn) : Optional.empty();
        } catch (NumberFormatException tooLong) {
            return Optional.empty();
        }
    }

    static Optional<RabbitBarn> decode(String text) {
        int slash = text.indexOf('/');
        return slash < 0 ? Optional.empty() : parse(text.substring(0, slash), text.substring(slash + 1));
    }

    int room() { return Math.max(0, most - rabbits); }

    RabbitBarn another() { return new RabbitBarn(Math.min(most, rabbits + 1), most); }

    /** "386/398", also how it is saved. */
    @Override public String toString() { return rabbits + "/" + most; }
}
