package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.PartyFinderPatterns.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PartyFinderLore {
    static Optional<DungeonClass> selected(List<String> lore) {
        boolean selector = false;
        for (String line : lore) {
            if (SELECTOR.compiled().matcher(line).matches()) selector = true;
            var selected = SELECTED.compiled().matcher(line);
            if (selector && selected.matches()) return DungeonClass.of(selected.group("cls"));
        }
        return Optional.empty();
    }

    /** The expressions a listing depends on, to notice a remote correction. */
    static List<Pattern> expressions() {
        return List.of(PARTY.compiled(), DUNGEON.compiled(), MEMBER.compiled(), REQUIREMENT.compiled(), NOTE.compiled(),
                FLOOR.compiled(), BLOCKED.compiled(), CARRY.compiled(), PRICE.compiled(), NONPUG.compiled());
    }

    static Optional<PartyListing> parse(String name, List<String> lore) {
        return new Reader().parse(name, lore);
    }

    /** One matcher per expression for a whole page. Make a new one for each page. */
    static final class Reader {
        private final LineMatcher parties = new LineMatcher(PARTY);
        private final LineMatcher dungeons = new LineMatcher(DUNGEON);
        private final LineMatcher entries = new LineMatcher(MEMBER);
        private final LineMatcher requirements = new LineMatcher(REQUIREMENT);
        private final LineMatcher messages = new LineMatcher(NOTE);
        private final LineMatcher stages = new LineMatcher(FLOOR);
        private final LineMatcher locks = new LineMatcher(BLOCKED);

        Optional<PartyListing> parse(String name, List<String> lore) {
            var title = parties.of(name);
            if (title == null) return Optional.empty();
            Matcher dungeon = null;
            for (int i = 0; dungeon == null && i < lore.size(); i++) dungeon = dungeons.of(lore.get(i));
            if (dungeon == null) return Optional.empty();
            boolean master = dungeon.group("master") != null;
            String floor = "";
            String blocked = "";
            String note = "";
            int role = 0;
            int cata = 0;
            var members = new ArrayList<PartyListing.Member>();
            Matcher entry;
            Matcher stage;
            Matcher message;
            Matcher requirement;
            for (String line : lore) {
                if ((entry = entries.of(line)) != null) {
                    members.add(new PartyListing.Member(entry.group("player"),
                            DungeonClass.of(entry.group("cls")).orElseThrow(), Integer.parseInt(entry.group("level"))));
                } else if ((stage = stages.of(line)) != null) {
                    String number = stage.group("floor");
                    floor = number == null ? "E" : (master ? "M" : "F")
                            + (Character.isDigit(number.charAt(0)) ? number : Roman.parse(number).orElseThrow());
                } else if ((message = messages.of(line)) != null) {
                    note = (note + " " + message.group("note")).strip();
                } else if (locks.matches(line)) {
                    blocked = line;
                } else if ((requirement = requirements.of(line)) != null) {
                    int minimum = Integer.parseInt(requirement.group("level"));
                    if ("Class".equalsIgnoreCase(requirement.group("kind"))) role = minimum;
                    else cata = minimum;
                }
            }
            boolean paid = CARRY.compiled().matcher(note).matches() && PRICE.compiled().matcher(note).matches();
            return Optional.of(new PartyListing(title.group("leader"), master, floor, List.copyOf(members),
                    role, cata, note, blocked, paid, NONPUG.compiled().matcher(note).matches()));
        }
    }
}
