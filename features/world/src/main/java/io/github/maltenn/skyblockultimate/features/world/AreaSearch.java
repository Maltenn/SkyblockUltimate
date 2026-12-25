package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Place;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What a typed name can mean: the player's own areas, then the areas, NPCs and other places that come with the mod. */
final class AreaSearch {
    /** @param own learned by the player. Then only their own points count. */
    record Goal(String island, Kind kind, String name, boolean own) {
        /** Whether the sidebar must show this name on arrival. */
        boolean named() { return own || kind == Kind.AREA; }

        /** Whether its points are visited one after the other. */
        boolean each() { return kind == Kind.ROUND; }

        boolean is(String area) {
            return kind.area() && same(area);
        }

        boolean same(String other) {
            return name.equals(other) || AreaAtlas.fold(name).equals(AreaAtlas.fold(other));
        }
    }

    /** A name with what the player put behind it: {@code Bank (hub)}, {@code Blacksmith (npc)}. */
    record Query(String text, String island, boolean npc) {
        static Query of(String typed) {
            int open = typed.lastIndexOf('(');
            if (open < 1 || !typed.endsWith(")")) return new Query(typed, "", false);
            String name = typed.substring(0, open).strip();
            String behind = AreaAtlas.fold(typed.substring(open + 1, typed.length() - 1).strip());
            return behind.equals("npc") ? new Query(name, "", true) : new Query(name, behind.replace(' ', '_'), false);
        }
    }

    private final AreaAtlas atlas;
    private final boolean bundled;

    /** @param bundled false on the Alpha network, whose map can be newer */
    AreaSearch(AreaAtlas atlas, boolean bundled) {
        this.atlas = atlas;
        this.bundled = bundled;
    }

    Set<String> islands() {
        var all = new LinkedHashSet<>(atlas.islands());
        if (bundled) all.addAll(AreaPlaces.islands());
        return all;
    }

    /** Everything on an island that can be led to, the player's own areas first. */
    List<Goal> on(String island) {
        var goals = new ArrayList<Goal>();
        var own = new HashSet<String>();
        for (String name : atlas.names(island)) {
            goals.add(new Goal(island, Kind.AREA, name, true));
            own.add(AreaAtlas.fold(name));
        }
        if (!bundled) return goals;
        for (Place place : AreaPlaces.on(island)) {
            if (place.kind().area() && (own.contains(place.folded()) || left(place).isEmpty())) continue;
            goals.add(new Goal(island, place.kind(), place.name(), false));
        }
        return goals;
    }

    List<Point> points(Goal goal) {
        if (goal.own()) return atlas.points(goal.island(), goal.name());
        for (Place place : AreaPlaces.on(goal.island()))
            if (place.kind() == goal.kind() && place.name().equals(goal.name())) return left(place);
        return IslandWays.points(goal.island(), goal.name());
    }

    private List<Point> left(Place place) {
        var aside = atlas.aside(place.island(), place.name());
        return aside.isEmpty() ? place.points() : place.points().stream().filter(p -> !aside.contains(p)).toList();
    }

    /** The best matches: exact, then prefix, then part of the name. Among equals own areas win, then areas, NPCs and places. */
    List<Goal> find(Collection<String> islands, String text, boolean npc) {
        String key = AreaAtlas.fold(text);
        var matches = new ArrayList<Goal>();
        int best = Integer.MAX_VALUE;
        for (String island : islands) {
            for (Goal goal : on(island)) {
                if (npc && goal.kind() != Kind.NPC) continue;
                String name = AreaAtlas.fold(goal.name());
                if (!name.contains(key)) continue;
                int group = goal.own() ? 0 : goal.kind().area() ? 1 : goal.kind() == Kind.NPC ? 2 : 3;
                int rank = (name.equals(key) ? 0 : name.startsWith(key) ? 4 : 8) + group;
                if (rank < best) matches.clear();
                if (rank <= best) {
                    matches.add(goal);
                    best = rank;
                }
            }
        }
        return matches;
    }

    /** Whether an NPC on the same island has the name of this area. */
    boolean twin(Goal goal) {
        return goal.kind().area() && on(goal.island()).stream()
                .anyMatch(other -> other.kind() == Kind.NPC && other.same(goal.name()));
    }

    /** Whether another island has a place of this name too. */
    boolean elsewhere(Goal goal) {
        return islands().stream().filter(id -> !id.equals(goal.island())).flatMap(id -> on(id).stream())
                .anyMatch(other -> other.same(goal.name()));
    }

    /** The bundled area with exactly this name, also when each of its entrances was set aside. */
    Place area(String island, String text) {
        String key = AreaAtlas.fold(text);
        if (bundled) for (Place place : AreaPlaces.on(island))
            if (place.kind().area() && place.folded().equals(key)) return place;
        return null;
    }
}
