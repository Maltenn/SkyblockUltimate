package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;
import java.util.Set;

/** Mobs nobody wants to leave behind in a cocoon: the rare sea creatures of our own list and Diana's rare ones. */
final class CocoonRares {
    /** Lower case, without a leading "The". CocoonRareListTest compares them with the lists of fishing and Diana. */
    private static final Set<String> NAMES = Set.of("water hydra", "sea emperor", "great white shark", "phantom fisher",
            "grim reaper", "yeti", "reindrake", "thunder", "lord jawbus", "plhlegblast", "ragnarok", "abyssal miner",
            "fiery scuttler", "alligator", "titanoboa", "blue ringed octopus", "wiki tiki", "loch emperor", "nessie",
            "puddle jumper", "frog prince", "silkbreeze", "giant isopod", "hub guardian",
            "minos inquisitor", "sphinx", "manticore", "king minos");

    private CocoonRares() {}

    /** Diana's mobs carry up to two words of rank before their name. */
    static boolean contains(String mob) {
        String name = mob.strip().toLowerCase(Locale.ROOT);
        for (int words = 0; words < 3; words++) {
            if (NAMES.contains(name)) return true;
            int space = name.indexOf(' ');
            if (space < 0) return false;
            name = name.substring(space + 1);
        }
        return NAMES.contains(name);
    }
}
