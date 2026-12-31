package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

/** The islands that missing rabbits are tied to, the one with the most first, as a panel beside Hoppity's Collection. */
final class RabbitPlaces {
    private static final int ROWS = 6;
    private static final int NAMES = 12;

    /**
     * What an island still has.
     *
     * @param rabbits names, each once, however many ties it has to the island
     * @param eggs unique eggs found there, -1 when no rabbit asks for them
     */
    record Place(String name, List<String> rabbits, int residents, int hotspot, long eggs, long needed) {
        String details() {
            var text = new StringJoiner(" · ");
            if (residents > 0) text.add(residents + (residents == 1 ? " resident" : " residents"));
            if (hotspot > 0) text.add(hotspot + " hotspot");
            if (eggs >= 0) text.add(eggs + "/" + needed + " eggs");
            return text.toString();
        }
    }

    private static final class Sum {
        String name = "";
        final List<String> rabbits = new ArrayList<>();
        int residents, hotspot;
        long eggs = -1, needed;

        Place done() {
            return new Place(name, List.copyOf(rabbits), residents, hotspot, eggs, needed);
        }
    }

    private Map<Element, Place> rows = Map.of();
    private Element panel = Element.EMPTY;

    /** A hotspot counts only in the Hunt it was read in. */
    static List<Place> of(RabbitBook book, Instant now) {
        var islands = new HashMap<String, Sum>();
        book.rabbits.forEach((name, rabbit) -> {
            var tie = rabbit.tie();
            if (rabbit.found() || tie == null) return;
            if (tie.resident() != null) add(islands, tie.resident(), name).residents++;
            if (tie.hotspot() != null && HuntStats.active(now) && year(Instant.ofEpochMilli(rabbit.seenAt())) == year(now)) {
                add(islands, tie.hotspot(), name).hotspot++;
            }
            if (tie.eggs() != null && tie.found() < tie.needed()) {
                var sum = add(islands, tie.eggs(), name);
                // Of two rabbits that ask for eggs the later reading has more of them.
                sum.eggs = Math.max(sum.eggs, tie.found());
                sum.needed = Math.max(sum.needed, tie.needed());
            }
        });
        return islands.values().stream().map(Sum::done).sorted(Comparator.<Place>comparingInt(p -> -p.rabbits.size())
                .thenComparingLong(p -> p.eggs < 0 ? 0 : p.needed - p.eggs).thenComparing(Place::name)).toList();
    }

    private static int year(Instant at) {
        return SkyblockCalendar.at(at).year();
    }

    /** The egg line says "the Farming Islands" where the resident line says "The Farming Islands". */
    private static Sum add(Map<String, Sum> islands, String island, String rabbit) {
        String bare = island.regionMatches(true, 0, "The ", 0, 4) ? island.substring(4) : island;
        var sum = islands.computeIfAbsent(bare.toLowerCase(Locale.ROOT), ignored -> new Sum());
        if (island.length() > sum.name.length()) sum.name = island;
        if (!sum.rabbits.contains(rabbit)) sum.rabbits.add(rabbit);
        return sum;
    }

    void build(RabbitBook book, Instant now) {
        var places = of(book, now);
        int unread = book.unread();
        rows = new IdentityHashMap<>();
        panel = Element.EMPTY;
        if (places.isEmpty() && unread == 0) return;
        var lines = new ArrayList<Element>();
        for (var place : places.subList(0, Math.min(ROWS, places.size()))) {
            boolean best = lines.isEmpty();
            var row = best ? Ui.row(place.name, count(place), Tone.SUCCESS) : Ui.row(place.name, count(place));
            rows.put(row, place);
            lines.add(row);
            if (best) lines.add(Ui.hint(place.details()));
        }
        if (places.size() > ROWS) lines.add(Ui.hint("+" + (places.size() - ROWS) + " more islands"));
        if (unread > 0) lines.add(Ui.hint(unread + (unread == 1 ? " page" : " pages") + " not opened yet"));
        panel = Ui.card(Ui.header("Missing by island"), lines);
    }

    private static String count(Place place) {
        int count = place.rabbits.size();
        return count + (count == 1 ? " rabbit" : " rabbits");
    }

    Element panel() {
        return panel;
    }

    Optional<PanelPart> part(Element element) {
        return Optional.ofNullable(rows.get(element)).map(place -> PanelPart.card(shift -> card(place)));
    }

    static Element card(Place place) {
        var lines = new ArrayList<Element>();
        lines.add(Ui.hint(place.details()));
        int shown = Ui.shown(place.rabbits.size(), NAMES);
        for (String name : place.rabbits.subList(0, shown)) lines.add(Ui.line(name));
        if (place.rabbits.size() > shown) lines.add(Ui.hint("+" + (place.rabbits.size() - shown) + " more"));
        return Ui.card(Ui.header(place.name), lines);
    }
}
