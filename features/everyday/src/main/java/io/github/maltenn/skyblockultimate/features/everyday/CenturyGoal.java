package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.CenturyPatterns;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.PlayerTag;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Which players the item in the hand still needs. */
sealed interface CenturyGoal {
    /** What this player is good for ("Yellow"), read from the name plate; empty when not needed. */
    Optional<String> match(PlayerTag tag);

    static Optional<CenturyGoal> of(SkyblockItem item, boolean party, boolean cake) {
        if (item.id().equals("CENTURY_PARTY_INVITATION")) {
            return party ? Party.read(item.lore()) : Optional.empty();
        }
        return cake ? Optional.ofNullable(Cake.SLICES.get(item.id())) : Optional.empty();
    }

    /** A level colour of the invitation, both ends included. */
    record Levels(String name, int from, int to) {}

    /** Matched by level, not by the colour of the number: the lore names the levels itself. */
    record Party(List<Levels> missing) implements CenturyGoal {
        static Optional<CenturyGoal> read(List<String> lore) {
            var missing = new ArrayList<Levels>();
            boolean list = false;
            for (String raw : lore) {
                String line = raw.strip();
                if (!list) {
                    list = CenturyPatterns.MISSING.compiled().matcher(line).matches();
                    continue;
                }
                var color = CenturyPatterns.COLOR.compiled().matcher(line);
                // A line between or below the colours is no colour; the rest of the list still counts.
                if (!color.matches()) continue;
                String to = color.group("to");
                missing.add(new Levels(color.group("color"), Integer.parseInt(color.group("from")),
                        to == null ? Integer.MAX_VALUE : Integer.parseInt(to)));
            }
            return missing.isEmpty() ? Optional.empty() : Optional.of(new Party(List.copyOf(missing)));
        }

        @Override
        public Optional<String> match(PlayerTag tag) {
            var player = CenturyPatterns.PLAYER.compiled().matcher(tag.plain());
            if (!player.matches()) return Optional.empty();
            int level = Integer.parseInt(player.group("level"));
            return missing.stream().filter(l -> level >= l.from && level <= l.to).map(Levels::name).findFirst();
        }
    }

    /**
     * One raffle team. The Extreme Banker emblem is the same symbol in gold, beside or without a
     * team's, so only the team's own colour counts.
     */
    record Cake(String team, int rgb) implements CenturyGoal {
        static final Map<String, CenturyGoal> SLICES = Map.of(
                "SLICE_OF_STRAWBERRY_SHORTCAKE", new Cake("Pink", 0xFF55FF),
                "SLICE_OF_BLUEBERRY_CAKE", new Cake("Blue", 0x5555FF),
                "SLICE_OF_CHEESECAKE", new Cake("Yellow", 0xFFFF55),
                "SLICE_OF_GREEN_VELVET_CAKE", new Cake("Green", 0x55FF55),
                "SLICE_OF_RED_VELVET_CAKE", new Cake("Red", 0xFF5555));

        @Override
        public Optional<String> match(PlayerTag tag) {
            return tag.spans().stream().anyMatch(s -> s.rgb() == rgb
                    && CenturyPatterns.TEAM.compiled().matcher(s.text()).matches()) ? Optional.of(team) : Optional.empty();
        }
    }
}
