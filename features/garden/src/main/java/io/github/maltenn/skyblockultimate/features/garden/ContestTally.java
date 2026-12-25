package io.github.maltenn.skyblockultimate.features.garden;

import java.time.*;
import java.util.*;
import java.util.function.ToLongFunction;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.*;
import static io.github.maltenn.skyblockultimate.features.garden.GardenHud.compact;

record ContestTally(long count, String brackets, Medals medals, long likely, List<Row> rows,
                    String last, String seen, long tickets, long claimedMedals, long bits, double goldRate) {
    record Row(String crop, ContestBook.Stats stats) {}
    record Medals(long gold, long silver, long bronze) {
        String text() {
            var parts = new StringJoiner(" · ");
            if (gold > 0) parts.add(gold + " Gold");
            if (silver > 0) parts.add(silver + " Silver");
            if (bronze > 0) parts.add(bronze + " Bronze");
            return parts.toString();
        }
    }

    /** docs/game/farming-garden.md (wiki, unverified). */
    private static final Map<Bracket, Medals> PAYOUT = Map.of(
            Bracket.DIAMOND, new Medals(1, 1, 0),
            Bracket.PLATINUM, new Medals(1, 0, 1),
            Bracket.GOLD, new Medals(1, 0, 0),
            Bracket.SILVER, new Medals(0, 1, 0),
            Bracket.BRONZE, new Medals(0, 0, 1));

    static ContestTally from(ContestBook book, boolean guess, Instant now, ToLongFunction<String> total) {
        var counts = new EnumMap<Bracket, Long>(Bracket.class);
        for (var w : book.waiting.values()) w.bracket().ifPresent(b -> counts.merge(b, 1L, Long::sum));
        var labels = new StringJoiner(", ");
        long gold = 0, silver = 0, bronze = 0, none = book.unclaimed();
        for (var pair : counts.entrySet()) {
            long n = pair.getValue();
            none -= n;
            labels.add(n + " " + pair.getKey().title());
            var payout = PAYOUT.get(pair.getKey());
            gold += n * payout.gold;
            silver += n * payout.silver;
            bronze += n * payout.bronze;
        }
        if (none > 0) labels.add(none + " without a medal");
        var latest = book.recent.firstEntry();
        var rows = new ArrayList<Row>();
        book.stats().forEach((crop, stats) -> rows.add(new Row(crop, stats)));
        rows.sort(Comparator.comparing((Row r) -> latest == null || !r.crop.equals(latest.getValue().crop()))
                .thenComparing(Comparator.comparingLong((Row r) -> r.stats.count()).reversed()));
        String last = "";
        if (latest != null) {
            var e = latest.getValue();
            last = e.crop() + " · " + e.bracket().map(Bracket::title).orElse("no medal")
                    + (e.score().isPresent() ? " · " + score(e.score().getAsLong()) + " crops" : "");
        }
        String seen = ageText(book.seenAt, now);
        return new ContestTally(book.unclaimed(), labels.toString(), new Medals(gold, silver, bronze),
                guess ? book.likely : 0, List.copyOf(rows), last, seen, total.applyAsLong("jacob_tickets"),
                total.applyAsLong("medals_gold") + total.applyAsLong("medals_silver")
                        + total.applyAsLong("medals_bronze"), total.applyAsLong("bits"), goldRate(book));
    }

    /** Medals per contest over the last ones, in Gold: Jacob trades 2 Bronze for a Silver and 4 Silver for a Gold. */
    static double goldRate(ContestBook book) {
        int contests = 0;
        double gold = 0;
        for (var entry : book.recent.values()) {
            if (++contests > 20) break;
            var payout = entry.bracket().map(PAYOUT::get).orElse(null);
            if (payout != null) gold += payout.gold + payout.silver / 4.0 + payout.bronze / 8.0;
        }
        // Two or three contests say little about the next ones.
        return contests < 5 ? 0 : gold / Math.min(contests, 20);
    }

    static String ageText(Instant seenAt, Instant now) {
        if (seenAt == null) return "";
        var age = Duration.between(seenAt, now);
        if (age.compareTo(Duration.ofHours(6)) <= 0) return "";
        return age.toDays() > 0 ? age.toDays() + "d ago" : age.toHours() + "h ago";
    }

    static String score(long amount) {
        if (amount < 1_000_000) return compact(amount);
        return java.math.BigDecimal.valueOf(amount, 6).setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString() + "M";
    }

    long history() { return rows.stream().mapToLong(row -> row.stats.count()).sum(); }

    record Card(String claim, String medals, String last, String seen, long tickets) {}

    Card card() {
        String claim = ContestCards.contests(count);
        if (likely > 0) claim = (count == 0 ? ContestCards.contests(likely) : claim + " · +" + likely) + " likely";
        return new Card(claim, medals.text(), last, seen, tickets);
    }
}
