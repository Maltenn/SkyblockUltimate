package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.PartyFinderPatterns.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    static Optional<PartyListing> parse(String name, List<String> lore) {
        var title = PARTY.compiled().matcher(name);
        if (!title.matches()) return Optional.empty();
        var dungeon = DUNGEON.compiled().matcher("");
        if (lore.stream().noneMatch(line -> dungeon.reset(line).matches())) return Optional.empty();
        boolean master = dungeon.group("master") != null;
        String floor = "";
        String blocked = "";
        String note = "";
        int role = 0;
        int cata = 0;
        var members = new ArrayList<PartyListing.Member>();
        var entry = MEMBER.compiled().matcher("");
        var requirement = REQUIREMENT.compiled().matcher("");
        var message = NOTE.compiled().matcher("");
        var stage = FLOOR.compiled().matcher("");
        var lock = BLOCKED.compiled().matcher("");
        for (String line : lore) {
            if (entry.reset(line).matches()) {
                members.add(new PartyListing.Member(entry.group("player"),
                        DungeonClass.of(entry.group("cls")).orElseThrow(), Integer.parseInt(entry.group("level"))));
            } else if (stage.reset(line).matches()) {
                String number = stage.group("floor");
                floor = number == null ? "E" : (master ? "M" : "F")
                        + (Character.isDigit(number.charAt(0)) ? number : Roman.parse(number).orElseThrow());
            } else if (message.reset(line).matches()) {
                note = (note + " " + message.group("note")).strip();
            } else if (lock.reset(line).matches()) {
                blocked = line;
            } else if (requirement.reset(line).matches()) {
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
