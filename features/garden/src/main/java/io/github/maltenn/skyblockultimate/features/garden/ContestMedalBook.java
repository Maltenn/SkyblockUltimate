package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket;
import io.github.maltenn.skyblockultimate.features.garden.ContestRead.Date;
import java.time.Instant;
import java.util.*;

final class ContestMedalBook {
    record Estimate(long score, int count, long safe, Date newest, boolean mixed) {}
    /** @param fortune the farming fortune for this crop while the pace was measured, 0 when unknown */
    record Pace(long rate, Instant when, long fortune) {}
    private record Row(Date date, Bracket placed, Map<Bracket, Long> scores, Map<Bracket, Integer> percents) {}
    private record Key(String crop, Optional<Boolean> goated, int history) {}
    private final Map<String, NavigableMap<Long, Row>> rows = new HashMap<>();
    private final Map<String, Pace> rates = new HashMap<>();
    private final Map<Key, Map<Bracket, Estimate>> cache = new HashMap<>();

    boolean read(MenuItem item) {
        var entry = ContestRead.read(item).orElse(null);
        if (entry == null || entry.thresholds().isEmpty()) return false;
        String crop = ContestPace.crop(entry.crop());
        return !crop.isEmpty() && put(crop, new Row(entry.date(), entry.bracket().orElse(null),
                entry.thresholds(), ContestRead.percents(item)));
    }

    private boolean put(String crop, Row row) {
        var contests = rows.computeIfAbsent(crop, ignored -> new TreeMap<>(Comparator.reverseOrder()));
        long day = row.date.index();
        if (contests.size() == 20 && day < contests.lastKey()) return false;
        if (row.equals(contests.put(day, row))) return false;
        if (contests.size() > 20) contests.pollLastEntry();
        cache.clear();
        return true;
    }

    void merge(ContestMedalBook pending) {
        pending.rows.forEach((crop, history) -> history.values().forEach(row -> put(crop, row)));
        pending.rates.forEach((crop, pace) -> savePace(crop, pace.rate, pace.fortune, pace.when));
    }

    boolean savePace(String crop, long rate, Instant now) {
        return savePace(crop, rate, 0, now);
    }

    boolean savePace(String crop, long rate, long fortune, Instant now) {
        if (rate <= 0 || !ContestPace.CROPS.contains(crop)) return false;
        Pace previous = rates.get(crop);
        if (previous != null && now.isBefore(previous.when.plusSeconds(60))) return false;
        rates.put(crop, new Pace(rate, now, Math.max(0, fortune)));
        return true;
    }

    List<String> newestFirst() {
        return rows.keySet().stream().sorted(Comparator.<String, Long>comparing(crop -> rows.get(crop).firstKey())
                .reversed().thenComparing(Comparator.naturalOrder())).toList();
    }

    Bracket best(String crop) {
        return rows.get(crop).values().stream().map(Row::placed).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);
    }

    long pace(String crop) {
        return rates.containsKey(crop) ? rates.get(crop).rate : 0;
    }

    /** The fortune that the saved pace was measured with, 0 when unknown. */
    long fortune(String crop) {
        return rates.containsKey(crop) ? rates.get(crop).fortune : 0;
    }

    boolean goated(String crop, Optional<Boolean> perk) {
        if (perk.isPresent()) return perk.get();
        var history = rows.get(crop);
        return history != null && history.firstEntry().getValue().percents.getOrDefault(Bracket.GOLD, 0) == 20;
    }

    Optional<Estimate> estimate(String crop, Bracket bracket, Optional<Boolean> perk, int history) {
        return Optional.ofNullable(estimates(crop, perk, history).get(bracket));
    }

    Map<Bracket, Estimate> estimates(String crop, Optional<Boolean> perk, int history) {
        return cache.computeIfAbsent(new Key(crop, perk, history), this::calculate);
    }

    private Map<Bracket, Estimate> calculate(Key key) {
        if (!rows.containsKey(key.crop)) return Map.of();
        var all = rows.get(key.crop).values();
        int gold = goated(key.crop, key.goated) ? 20 : 10;
        var matching = all.stream().filter(r -> r.percents.getOrDefault(Bracket.GOLD, 0) == gold).toList();
        boolean mixed = matching.size() < 3;
        var result = new EnumMap<Bracket, Estimate>(Bracket.class);
        for (Bracket b : Bracket.values()) {
            var recent = (mixed ? all : matching).stream().filter(r -> r.scores.getOrDefault(b, 0L) > 0).toList();
            if (recent.isEmpty()) continue;
            long[] sample = recent.stream().limit(key.history).mapToLong(r -> r.scores.get(b)).toArray();
            long safe = recent.stream().limit(5).mapToLong(r -> r.scores.get(b)).max().orElseThrow();
            result.put(b, new Estimate(ContestPace.median(sample), sample.length, safe, recent.getFirst().date, mixed));
        }
        return Map.copyOf(result);
    }

    static String label(String crop) {
        return "medals." + ContestPace.CROPS.indexOf(crop);
    }

    // One self-contained versioned chunk per crop. Decode into a temporary book before installing.
    Map<String, String> encode() {
        var labels = new HashMap<String, String>();
        for (String crop : ContestPace.CROPS) {
            if (!rows.containsKey(crop) && !rates.containsKey(crop)) continue;
            var data = new StringJoiner("|");
            Pace pace = rates.getOrDefault(crop, new Pace(0, Instant.EPOCH, 0));
            data.add("1," + pace.rate + "," + pace.when.getEpochSecond()
                    + (pace.fortune > 0 ? "," + pace.fortune : ""));
            if (rows.containsKey(crop)) for (Row r : rows.get(crop).values()) {
                var line = new StringJoiner(",");
                line.add(Integer.toString(r.date.year())).add(r.date.season().name())
                        .add(Integer.toString(r.date.day())).add(r.placed == null ? "-" : r.placed.name());
                for (Bracket b : Bracket.values()) {
                    line.add(Long.toString(r.scores.getOrDefault(b, 0L))).add(Integer.toString(r.percents.getOrDefault(b, 0)));
                }
                data.add(line.toString());
            }
            labels.put(label(crop), data.toString());
        }
        return labels;
    }

    static ContestMedalBook decode(Map<String, String> labels) {
        var book = new ContestMedalBook();
        for (String crop : ContestPace.CROPS) {
            String data = labels.get(label(crop));
            if (data == null) continue;
            try {
                var part = new ContestMedalBook();
                part.restore(crop, data);
                book.merge(part);
            } catch (RuntimeException corrupt) {
                // Other crops are independent.
            }
        }
        return book;
    }

    private void restore(String crop, String data) {
        var lines = data.split("[|]", -1);
        var head = lines[0].split(",");
        if (head.length < 3 || head.length > 4 || !head[0].equals("1") || lines.length > 21) throw new IllegalArgumentException();
        savePace(crop, Long.parseLong(head[1]), head.length == 4 ? Long.parseLong(head[3]) : 0,
                Instant.ofEpochSecond(Long.parseLong(head[2])));
        for (int i = 1; i < lines.length; i++) {
            String[] fields = lines[i].split(",");
            if (fields.length != 14) throw new IllegalArgumentException();
            Date day = new Date(Integer.parseInt(fields[0]),
                    io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season.valueOf(fields[1]),
                    Integer.parseInt(fields[2]));
            var scores = new EnumMap<Bracket, Long>(Bracket.class);
            var percents = new EnumMap<Bracket, Integer>(Bracket.class);
            int index = 4;
            for (Bracket b : Bracket.values()) {
                long score = Long.parseLong(fields[index++]);
                int percent = Integer.parseInt(fields[index++]);
                if (score < 0 || percent < 0 || percent > 99) throw new IllegalArgumentException();
                if (score > 0) {
                    scores.put(b, score);
                    percents.put(b, percent);
                }
            }
            if (scores.isEmpty()) throw new IllegalArgumentException();
            put(crop, new Row(day, fields[3].equals("-") ? null : Bracket.valueOf(fields[3]), scores, percents));
        }
    }
}
