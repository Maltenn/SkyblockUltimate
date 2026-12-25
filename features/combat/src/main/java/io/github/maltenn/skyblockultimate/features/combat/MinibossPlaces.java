package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Where area minibosses come back and how long each place takes, from what the player saw. Every place
 * has its own clock, started when the miniboss that belongs to it dies.
 */
final class MinibossPlaces {
    /** Two first sightings this close are the same place; pairs in the Crypts stand 6 blocks apart. */
    static final double SAME = 8;
    /** Only a return watched from this close teaches the time: farther mobs appear when you walk up. */
    static final double WATCHED = 32;
    static final double SHOWN = 48;
    static final int MAX_LABELS = 5;
    private static final int MAX_PLACES = 12;
    private static final int SAMPLES = 8;
    private static final int ENOUGH = 3;
    private static final long LONGEST = 20_000;
    /** Until three returns are seen. In the recordings of 2026-12-17 a Golden Ghoul took 4 to 9 seconds. */
    private static final long GUESS = 7_000;
    private static final long GUESS_LATEST = 11_000;
    /** After the latest time it was ever seen to take, the place may just not have it any more. */
    private static final long GRACE = 10_000;
    private static final Pattern ENTRY = Pattern.compile(
            "(?<kind>[a-z_]+)(?:@(?<x>-?\\d{1,5}),(?<y>-?\\d{1,3}),(?<z>-?\\d{1,5})|~(?<times>\\d{4,5}(?:,\\d{4,5}){0,7}))");

    record Seen(int id, AreaMiniboss kind, Vec3 position) {}
    /** @param left milliseconds, 0 once it can be there any moment */
    record Due(AreaMiniboss kind, Vec3 place, long left, boolean learned) {}

    private static final class Death {
        final long at;
        boolean watched = true;

        Death(long at) {
            this.at = at;
        }
    }

    private static final class Place {
        final AreaMiniboss kind;
        Vec3 at;
        /** Two different minibosses started here, so it is no spot where one was led to. */
        boolean proven;
        boolean up;
        final ArrayDeque<Death> deaths = new ArrayDeque<>();

        Place(AreaMiniboss kind, Vec3 at, boolean proven) {
            this.kind = kind;
            this.at = at;
            this.proven = proven;
        }
    }

    private final List<Place> places = new ArrayList<>();
    private final Map<AreaMiniboss, ArrayDeque<Long>> times = new EnumMap<>(AreaMiniboss.class);
    private final Map<Integer, Place> homes = new HashMap<>();

    MinibossPlaces(String saved) {
        for (var kind : AreaMiniboss.values()) times.put(kind, new ArrayDeque<>());
        for (String part : saved.split(";")) {
            var match = ENTRY.matcher(part.strip());
            if (!match.matches()) continue;
            for (var kind : AreaMiniboss.values()) {
                if (!kind.id().equals(match.group("kind"))) continue;
                if (match.group("times") == null) {
                    if (count(kind) < MAX_PLACES) {
                        places.add(new Place(kind, new Vec3(Integer.parseInt(match.group("x")),
                                Integer.parseInt(match.group("y")), Integer.parseInt(match.group("z"))), true));
                    }
                } else {
                    for (String time : match.group("times").split(",")) {
                        long millis = Long.parseLong(time);
                        if (millis <= LONGEST) times.get(kind).add(millis);
                    }
                }
            }
        }
    }

    /** What is worth keeping: proven places and the times seen. */
    String save() {
        var parts = new ArrayList<String>();
        for (var place : places) {
            if (place.proven) {
                parts.add(place.kind.id() + "@" + Math.round(place.at.x()) + "," + Math.round(place.at.y())
                        + "," + Math.round(place.at.z()));
            }
        }
        times.forEach((kind, seen) -> {
            if (!seen.isEmpty()) {
                parts.add(kind.id() + "~" + String.join(",", seen.stream().map(String::valueOf).toList()));
            }
        });
        return String.join(";", parts);
    }

    private long count(AreaMiniboss kind) {
        return places.stream().filter(place -> place.kind == kind).count();
    }

    private Place near(AreaMiniboss kind, Vec3 at) {
        return places.stream().filter(place -> place.kind == kind && place.at.distanceTo(at) <= SAME)
                .min(Comparator.comparingDouble(place -> place.at.distanceTo(at))).orElse(null);
    }

    void read(Collection<Seen> seen, Vec3 feet, long now) {
        for (var place : places) {
            place.up = false;
            if (feet.distanceTo(place.at) > WATCHED) unwatched(place);
        }
        for (var mob : seen) {
            Place place = homes.get(mob.id());
            if (place == null) {
                place = arrived(mob, now);
                if (place == null) continue;
                homes.put(mob.id(), place);
            }
            place.up = true;
        }
        expire(now);
        if (homes.size() > 200) {
            Set<Integer> here = new HashSet<>();
            seen.forEach(mob -> here.add(mob.id()));
            homes.keySet().retainAll(here);
        }
    }

    private Place arrived(Seen mob, long now) {
        Place place = near(mob.kind(), mob.position());
        if (place == null) {
            if (count(mob.kind()) >= MAX_PLACES) return null;
            place = new Place(mob.kind(), mob.position(), false);
            places.add(place);
            return place;
        }
        if (!place.proven) {
            place.proven = true;
            place.at = new Vec3((place.at.x() + mob.position().x()) / 2, (place.at.y() + mob.position().y()) / 2,
                    (place.at.z() + mob.position().z()) / 2);
        }
        Death death = place.deaths.poll();
        if (death == null || !death.watched) return place;
        long took = now - death.at;
        // Less than a second is one that was there all along and only now came into view.
        if (took >= 1_000 && took <= LONGEST) {
            var known = times.get(mob.kind());
            if (known.size() == SAMPLES) known.poll();
            known.add(took);
        }
        return place;
    }

    void died(int id, long now) {
        Place place = homes.remove(id);
        if (place != null) place.deaths.add(new Death(now));
    }

    /** Nobody looked for a while: what is timed now may already have come and gone. */
    void lookedAway() {
        places.forEach(MinibossPlaces::unwatched);
    }

    private static void unwatched(Place place) {
        place.deaths.forEach(death -> death.watched = false);
    }

    private void expire(long now) {
        places.removeIf(place -> {
            boolean waited = !place.deaths.isEmpty();
            place.deaths.removeIf(death -> now - death.at > latest(place.kind) + GRACE);
            return waited && place.deaths.isEmpty() && !place.proven && !place.up;
        });
    }

    private boolean learned(AreaMiniboss kind) {
        return times.get(kind).size() >= ENOUGH;
    }

    long usual(AreaMiniboss kind) {
        if (!learned(kind)) return GUESS;
        var sorted = times.get(kind).stream().sorted().toList();
        return sorted.get(sorted.size() / 2);
    }

    private long latest(AreaMiniboss kind) {
        return learned(kind) ? times.get(kind).stream().max(Long::compare).orElseThrow() : GUESS_LATEST;
    }

    /** Empty places around the player where one is on its way, the first to return first. */
    List<Due> due(Vec3 feet, long now) {
        var found = new ArrayList<Due>();
        for (var place : places) {
            if (place.up || place.deaths.isEmpty() || feet.distanceTo(place.at) > SHOWN) continue;
            found.add(new Due(place.kind, place.at,
                    Math.max(0, place.deaths.peek().at + usual(place.kind) - now), learned(place.kind)));
        }
        found.sort(Comparator.comparingLong(Due::left).thenComparingDouble(due -> feet.distanceTo(due.place())));
        return List.copyOf(found.subList(0, Math.min(MAX_LABELS, found.size())));
    }
}
