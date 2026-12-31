package io.github.maltenn.skyblockultimate.features.foraging;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;

/**
 * Fusions that come with the mod, for a player who never did them: the fixed recipes known to us and what a Chameleon
 * makes. Not complete, see docs/research/fusion-list.md: the fusions to "the next shard of the same kind" are left out,
 * and a recipe we do not know can take the place of one of these, because the machine offers at most three results.
 */
final class FusionList {
    private static final String CHAMELEON = "Chameleon";
    private static final String LETTERS = "CUREL";
    /** The machine offers no more results than this, the rarest first. */
    private static final int OFFERED = 3;
    /** More of the cheapest shards for one side are never needed: at most two of a pair are shut out by the result. */
    private static final int LOOKED_AT = 8;
    /**
     * A Chameleon never makes these (docs/game/guides/hunting.md). Flora and Paragon are newer than that line, so they
     * are not promised either.
     */
    private static final Set<String> NO_CHAMELEON = Set.of("Bitbug", "Doomspiral", "Macaw", "Shinyfish", "Galaxy Fish",
            "Molthorn", "Starborn", "Primordial", "Rainbug", "Timestalk Clone", "Wumpa", "Packmaster", "Flora", "Paragon");

    /**
     * @param need how many one fusion takes, 0 when that is not known
     * @param rank rarer first, then the higher number: the order the machine fills its places in
     */
    record Shard(ShardCatalog.Shard shard, String kind, Set<String> families, int need, int rank) {
        String name() { return shard.name(); }
        String id() { return shard.id(); }
        private int rarity() { return rank / 1000; }
        private int number() { return rank % 1000; }

        private static int rankOf(String code) {
            return LETTERS.indexOf(code.charAt(0)) * 1000 + Integer.parseInt(code.substring(1));
        }
    }

    /** @param makes shards that come out */
    record Fusion(Shard result, Shard first, Shard second, int makes) {}

    private record Rule(Shard result, Term first, Term second) {
        boolean fits(Shard a, Shard b) {
            return first.fits(a) && second.fits(b) || first.fits(b) && second.fits(a);
        }
    }

    /** One side of a recipe, such as "Shulker family, Rare or better". */
    private record Term(List<String> names, String family, String kind, int rarity, boolean better) {
        static Term parse(String text) {
            List<String> names = List.of();
            String family = "", kind = "";
            int rarity = 0;
            boolean better = true;
            for (String word : text.split("&")) {
                String value = word.substring(2);
                switch (word.substring(0, 2)) {
                    case "s:" -> names = List.of(value.split("/"));
                    case "f:" -> family = value;
                    case "c:" -> kind = value;
                    case "r:" -> {
                        better = value.endsWith("+");
                        rarity = LETTERS.indexOf(value.charAt(0));
                    }
                    default -> throw new IllegalArgumentException(text);
                }
            }
            return new Term(names, family, kind, rarity, better);
        }

        boolean fits(Shard shard) {
            return (names.isEmpty() || names.contains(shard.name()))
                    && (family.isEmpty() || shard.families().contains(family))
                    && (kind.isEmpty() || shard.kind().equals(kind))
                    && (better ? shard.rarity() >= rarity : shard.rarity() == rarity);
        }

        String words() {
            if (!names.isEmpty()) return String.join(" or ", names);
            var level = ShardLevels.Rarity.values()[rarity].name();
            String rare = rarity == 0 && better ? "" : level.charAt(0) + level.substring(1).toLowerCase(Locale.ROOT)
                    + (better && rarity < LETTERS.length() - 1 ? " or better" : "");
            String what = !family.isEmpty() ? family + " family" : kind;
            return what.isEmpty() ? rare.isEmpty() ? "any shard" : rare : rare.isEmpty() ? what : what + ", " + rare;
        }
    }

    static final FusionList BUNDLED = load();

    private final Map<String, Shard> byId = new LinkedHashMap<>();
    private final Map<String, Shard> byCode = new HashMap<>();
    private final Map<String, Rule> rules = new LinkedHashMap<>();
    private final Map<Shard, List<Shard>> next = new IdentityHashMap<>();

    private static FusionList load() {
        try (var stream = FusionList.class.getResourceAsStream("/data/foraging/fusions.tsv")) {
            if (stream != null) return new FusionList(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The player's own fusions still count.
        }
        return new FusionList("");
    }

    FusionList(String tsv) {
        for (String line : tsv.lines().toList()) {
            String[] row = line.split("\t", -1);
            if (row[0].equals("K") && row.length == 5) {
                ShardCatalog.byName(row[1]).ifPresent(known -> {
                    var shard = new Shard(known, row[2], Set.copyOf(Arrays.asList(row[3].split(","))),
                            row[4].isEmpty() ? 0 : Integer.parseInt(row[4]), Shard.rankOf(known.code()));
                    byId.put(shard.id(), shard);
                    byCode.put(known.code(), shard);
                });
            } else if (row[0].equals("F") && row.length == 4) {
                ShardCatalog.byName(row[1]).map(known -> byId.get(known.id())).ifPresent(result ->
                        rules.put(result.id(), new Rule(result, Term.parse(row[2]), Term.parse(row[3]))));
            }
        }
    }

    int recipes() { return rules.size(); }
    Collection<Shard> shards() { return Collections.unmodifiableCollection(byId.values()); }
    Optional<Shard> shard(String id) { return Optional.ofNullable(byId.get(id)); }

    /** How many one fusion takes, 0 when nobody knows. What the player's own menu said fills the gaps of the list. */
    static long need(Shard shard, FusionBook book) {
        return shard.need() > 0 ? shard.need() : book.required(shard.id());
    }

    /** As the menu counts them: the same shard twice is one input. */
    static List<FusionRead.Input> inputs(Fusion way, FusionBook book) {
        var a = input(way.first(), book);
        if (way.first() == way.second()) return List.of(new FusionRead.Input(a.icon(), 2 * a.required()));
        return List.of(a, input(way.second(), book));
    }

    private static FusionRead.Input input(Shard shard, FusionBook book) {
        return new FusionRead.Input(new FusionRead.Icon(-1, shard.name(), OptionalLong.empty()), need(shard, book));
    }

    /** The recipe in words, such as "Shulker family + Cave Dweller family". */
    Optional<String> words(String result) {
        return Optional.ofNullable(rules.get(result)).map(rule -> rule.first.words() + " + " + rule.second.words());
    }

    /** What the machine offers for two shards, as far as we know. */
    List<Fusion> of(Shard a, Shard b) {
        if (a.name().equals(CHAMELEON) || b.name().equals(CHAMELEON)) {
            var other = a.name().equals(CHAMELEON) ? b : a;
            return next(other).stream().map(result -> new Fusion(result, a, b, 1)).toList();
        }
        return rules.values().stream().filter(rule -> rule.result != a && rule.result != b && rule.fits(a, b))
                .map(Rule::result).sorted(Comparator.comparingInt(Shard::rank).reversed()).limit(OFFERED)
                .map(result -> new Fusion(result, a, b, 2)).toList();
    }

    /** Whether this result is among those {@link #of} names, without making the list. */
    boolean offered(Shard result, Shard a, Shard b) {
        if (a.name().equals(CHAMELEON) || b.name().equals(CHAMELEON)) return next(a.name().equals(CHAMELEON) ? b : a).contains(result);
        int above = 0;
        boolean found = false;
        for (var rule : rules.values()) {
            if (rule.result == a || rule.result == b || rule.result != result && rule.result.rank() < result.rank()
                    || !rule.fits(a, b)) continue;
            if (rule.result == result) found = true;
            else if (++above == OFFERED) return false;
        }
        return found;
    }

    /** The three numbers after this one. Behind the last of a rarity the first ones of the next follow. */
    private List<Shard> next(Shard shard) {
        return next.computeIfAbsent(shard, this::following);
    }

    private List<Shard> following(Shard shard) {
        if (shard.name().equals(CHAMELEON)) return List.of();
        var found = new ArrayList<Shard>(OFFERED);
        int over = 0;
        for (int step = 1; step <= OFFERED; step++) {
            var next = byCode.get(shard.shard.code().substring(0, 1) + (shard.number() + step));
            if (next == null) {
                over++;
                int rarer = shard.rarity() + 1;
                next = rarer < LETTERS.length() ? byCode.get(LETTERS.substring(rarer, rarer + 1) + over) : null;
            }
            if (next != null && !next.name().equals(CHAMELEON) && !NO_CHAMELEON.contains(next.name())) found.add(next);
        }
        return found;
    }

    /**
     * The cheapest way to each result with the shards the player has, at most one for each.
     *
     * @param spare how many of a shard may be used
     * @param cost what one of a shard is worth. NaN leaves the shard out
     */
    List<Fusion> possible(ToLongFunction<Shard> spare, ToLongFunction<Shard> need, ToDoubleFunction<Shard> cost) {
        var owned = new ArrayList<Side>();
        for (var shard : byId.values()) {
            long takes = need.applyAsLong(shard), has = spare.applyAsLong(shard);
            double unit = takes > 0 && has >= takes ? cost.applyAsDouble(shard) : Double.NaN;
            if (!Double.isNaN(unit)) owned.add(new Side(shard, unit * takes, has >= 2 * takes));
        }
        if (owned.isEmpty()) return List.of();
        owned.sort(Comparator.comparingDouble(Side::cost).thenComparing(side -> side.shard.name()));
        var best = new LinkedHashMap<Shard, Pair>();
        for (var rule : rules.values()) {
            var first = side(owned, rule.first, rule.result);
            if (first.isEmpty()) continue;
            var second = side(owned, rule.second, rule.result);
            for (var a : first) for (var b : second) offer(best, rule.result, a, b, 2);
        }
        var chameleon = owned.stream().filter(side -> side.shard.name().equals(CHAMELEON)).findFirst().orElse(null);
        if (chameleon != null) {
            for (var side : owned) for (var result : next(side.shard)) offer(best, result, chameleon, side, 1);
        }
        return best.entrySet().stream().map(entry -> new Fusion(entry.getKey(), entry.getValue().a.shard,
                entry.getValue().b.shard, entry.getValue().makes)).toList();
    }

    private record Side(Shard shard, double cost, boolean twice) {}
    private record Pair(Side a, Side b, int makes) {
        double each() { return (a.cost + b.cost) / makes; }
    }

    private static List<Side> side(List<Side> owned, Term term, Shard result) {
        // Runs for every recipe with each repaint, and most need shards the player does not have.
        List<Side> found = List.of();
        for (var side : owned) {
            if (found.size() == LOOKED_AT) break;
            if (side.shard == result || side.shard.name().equals(CHAMELEON) || !term.fits(side.shard)) continue;
            if (found.isEmpty()) found = new ArrayList<>(LOOKED_AT);
            found.add(side);
        }
        return found;
    }

    private void offer(Map<Shard, Pair> best, Shard result, Side a, Side b, int makes) {
        if (a == b && !a.twice) return;
        var pair = new Pair(a, b, makes);
        var before = best.get(result);
        if (before != null && before.each() <= pair.each()) return;
        if (offered(result, a.shard, b.shard)) best.put(result, pair);
    }
}
