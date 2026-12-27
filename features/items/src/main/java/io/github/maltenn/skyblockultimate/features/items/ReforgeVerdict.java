package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.ReforgeAdvice.Option;
import io.github.maltenn.skyblockultimate.features.items.ReforgeJobs.Pick;
import io.github.maltenn.skyblockultimate.features.items.ReforgeJobs.Row;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;
import java.util.stream.Stream;

/**
 * Whether the reforge on a piece is fine, and what is better. This is the one place in the module to ask:
 * {@link #of(SkyblockItem, Prices, OptionalLong, OptionalInt)}. It says {@link State#UNSURE} whenever the piece, its job
 * or a stat it cannot count leaves a doubt, because wrong advice costs the player coins.
 *
 * @param job what the piece is for, as in {@code damage} or {@code farming}; empty when unsure
 * @param better what to get instead, best first; only with {@link State#BETTER}
 * @param listed what is worth a look on this piece, for the card; empty when unsure
 * @param roll the basic reforge to roll for, never while a stone is applied
 * @param locked with nothing in reach yet, the one that needs a higher Mining level
 */
record ReforgeVerdict(State state, String job, Optional<Reforge> current, List<Option> better, List<Option> listed,
                      Optional<Reforge> roll, Optional<Option> locked) {
    enum State { FITS, BETTER, UNSURE }

    /** A stone has to win by this much in the stat the player picked before it replaces another stone. */
    private static final double CLEAR = 1.25;
    private static final Set<String> FIGHT = Set.of("damage", "mage", "tank");

    /**
     * Judges a piece by what it is for.
     *
     * @param mining the player's Mining level; unknown rules nothing out
     * @param cata the player's Catacombs level; unknown keeps advice that needs it away
     */
    static ReforgeVerdict of(SkyblockItem item, Prices prices, OptionalLong mining, OptionalInt cata) {
        var current = ReforgeAdvice.current(item);
        var row = ReforgeJobs.row(item);
        var options = new LinkedHashMap<Reforge, Option>();
        for (var option : ReforgeAdvice.rank(item, "auto", prices, mining, cata)) options.put(option.reforge(), option);
        if (options.size() == 1) {
            var only = options.values().iterator().next();
            if (current.isPresent()) return new ReforgeVerdict(State.FITS, "", current, List.of(), List.of(), Optional.empty(), Optional.empty());
            return only.allowed() ? new ReforgeVerdict(State.BETTER, "", current, List.of(only), List.of(only),
                    Optional.empty(), Optional.empty()) : unsure(current, Optional.of(only));
        }
        if (current.flatMap(Reforge::stone).isPresent()) return stone(item, current.get(), row, options, cata);
        if (row.isEmpty()) return unsure(current, Optional.empty());

        var picks = row.get();
        var stones = stones(item, picks, options, cata);
        var rolls = usable(picks.rolls().stream(), options, cata);
        var roll = rolls.stream().map(Option::reforge).findFirst();
        boolean good = current.filter(picks::good).isPresent();
        boolean replace = picks.stoneFirst() && !stones.isEmpty()
                && current.flatMap(picks::pick).isPresent();
        var listed = listed(item, picks, options, cata, stones, rolls);
        if (good && !replace) {
            return new ReforgeVerdict(State.FITS, picks.job(), current, List.of(), listed, current, Optional.empty());
        }
        // Somebody may have rolled this one for another job, as a tank does with Titanic.
        if (current.isPresent() && !good && FIGHT.contains(picks.job()) && ReforgeJobs.rows(item).stream()
                .anyMatch(r -> FIGHT.contains(r.job()) && r.good(current.get()))) {
            return new ReforgeVerdict(State.UNSURE, picks.job(), current, List.of(), listed, roll, Optional.empty());
        }
        var better = new ArrayList<Option>(picks.stoneFirst() ? stones : rolls);
        if (!good) better.addAll(picks.stoneFirst() ? rolls : stones);
        if (better.isEmpty()) {
            var rarity = ReforgeTable.tier(item.rarity().orElseThrow());
            return unsure(current, Stream.concat(worthStones(item) ? picks.stones().stream() : Stream.empty(),
                    picks.rolls().stream()).map(p -> options.get(p.reforge()))
                    .filter(o -> o != null && !o.allowed() && o.reforge().stats().containsKey(rarity))
                    .min(Comparator.comparingInt(o -> o.reforge().mining())));
        }
        return new ReforgeVerdict(State.BETTER, picks.job(), current, List.copyOf(better), listed,
                good ? current : roll, Optional.empty());
    }

    /** Judges by one stat the player picked. */
    static ReforgeVerdict by(String stat, SkyblockItem item, Prices prices, OptionalLong mining, OptionalInt cata) {
        if (stat.equals("auto")) return of(item, prices, mining, cata);
        var current = ReforgeAdvice.current(item);
        var options = ReforgeAdvice.rank(item, stat, prices, mining, cata);
        var now = options.stream().filter(o -> current.filter(o.reforge()::equals).isPresent()).findFirst();
        var usable = options.stream().filter(Option::allowed).toList();
        if (usable.isEmpty()) return unsure(current, options.stream().findFirst());
        boolean applied = current.flatMap(Reforge::stone).isPresent();
        double score = now.map(Option::score).orElse(0.0);
        var better = usable.stream().filter(o -> applied
                // What this stone does besides may be the reason it is there.
                ? o.reforge().stone().isPresent() && ReforgeJobs.bonus(current.get()).isEmpty()
                        && o.score() > 0 && o.score() >= score * CLEAR && o.score() > score
                : o.score() > score).toList();
        var roll = applied ? Optional.<Reforge>empty() : usable.stream().filter(o -> o.reforge().stone().isEmpty()
                && o.score() > 0).map(Option::reforge).findFirst();
        String title = ReforgeCard.title(stat);
        if (!better.isEmpty()) {
            return new ReforgeVerdict(State.BETTER, title, current, better, options, roll, Optional.empty());
        }
        boolean best = now.isPresent() && score > 0 && usable.getFirst().score() <= score;
        return new ReforgeVerdict(best ? State.FITS : State.UNSURE, title, current, List.of(), options,
                best ? current : roll, Optional.empty());
    }

    private static ReforgeVerdict stone(SkyblockItem item, Reforge current, Optional<Row> own,
                                        Map<Reforge, Option> options, OptionalInt cata) {
        var rows = new ArrayList<>(ReforgeJobs.rows(item));
        own.ifPresent(row -> {
            rows.remove(row);
            rows.addFirst(row);
        });
        for (var row : rows) {
            boolean step = row.pick(current).filter(Pick::step).isPresent();
            if (!step && !row.good(current)) continue;
            var next = step && ReforgeJobs.job(item).equals(row.job()) ? stones(item, row, options, cata).stream()
                    .filter(o -> row.good(o.reforge())).toList() : List.<Option>of();
            return new ReforgeVerdict(next.isEmpty() ? State.FITS : State.BETTER, row.job(), Optional.of(current),
                    next, listed(item, row, options, cata, stones(item, row, options, cata), List.of()), Optional.empty(), Optional.empty());
        }
        return unsure(Optional.of(current), Optional.empty());
    }

    private static ReforgeVerdict unsure(Optional<Reforge> current, Optional<Option> locked) {
        return new ReforgeVerdict(State.UNSURE, "", current, List.of(), List.of(), Optional.empty(), locked);
    }

    /** Stones cost far more than a low piece is worth, and some items have a stone of their own. */
    private static boolean worthStones(SkyblockItem item) {
        String id = item.id().replaceFirst("^STARRED_", "");
        return item.rarity().orElseThrow().compareTo(Rarity.EPIC) >= 0
                && ReforgeTable.all().stream().noneMatch(r -> r.ids().contains(id));
    }

    private static List<Option> stones(SkyblockItem item, Row row, Map<Reforge, Option> options, OptionalInt cata) {
        if (!worthStones(item)) return List.of();
        var last = usable(row.stones().stream().filter(p -> !p.step()), options, cata);
        return last.isEmpty() ? usable(row.stones().stream(), options, cata) : last;
    }

    private static List<Option> usable(Stream<Pick> picks, Map<Reforge, Option> options, OptionalInt cata) {
        return picks.filter(p -> cata.orElse(0) >= p.cata()).map(p -> options.get(p.reforge()))
                .filter(o -> o != null && o.allowed()).toList();
    }

    private static List<Option> listed(SkyblockItem item, Row row, Map<Reforge, Option> options, OptionalInt cata,
                                       List<Option> stones, List<Option> rolls) {
        var listed = new LinkedHashSet<Option>(stones);
        listed.addAll(rolls);
        // What a higher Mining level opens.
        if (worthStones(item)) row.stones().stream().filter(p -> !p.step() && cata.orElse(0) >= p.cata())
                .map(p -> options.get(p.reforge())).filter(o -> o != null && !o.allowed() && o.reforge().stats()
                        .containsKey(ReforgeTable.tier(item.rarity().orElseThrow()))).forEach(listed::add);
        options.values().stream().filter(o -> o.allowed() && row.others().contains(o.reforge().name())).forEach(listed::add);
        return List.copyOf(listed);
    }
}
