package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/** Profile-local. Session counters live only for this run. */
final class FusionBook {
    private static final int LIMIT = 500;
    private final Map<String, Long> learned = new TreeMap<>();
    private final Map<String, Long> changes = new TreeMap<>();
    private Log session = new Log();
    private final Log total = new Log();

    static final class Log {
        long fusions, shards, made, used, unpriced, unknownInputs, reptiles;

        void add(int count, boolean known, FusionPlan.Value value) {
            fusions++;
            shards += count;
            if (!known) unknownInputs++;
            if (value.profit().isEmpty()) unpriced++;
            else {
                made += value.made().orElseThrow();
                used += value.used().orElseThrow();
            }
        }
    }

    Log session() { return session; }
    void resume(Log previous) { session = previous; }
    Log total() { return total; }
    void reset() { session = new Log(); }
    /** Keep the changes of shards the box still shows as they were before (on a page not read now). */
    void boxRead(Predicate<String> old) { changes.keySet().removeIf(old.negate()); }
    long delta(String id) { return changes.getOrDefault(id, 0L); }
    long required(String id) { return learned.getOrDefault(id, 0L); }
    long size() { return learned.size(); }

    /** Whether anything new was learned. */
    boolean learn(FusionRead.Plan plan) {
        boolean changed = false;
        for (var input : plan.inputs()) {
            String id = input.icon().id();
            if (learned.size() < LIMIT || learned.containsKey(id)) {
                Long before = learned.put(id, input.required());
                changed |= before == null || before != input.required();
            }
        }
        return changed;
    }

    void log(List<FusionRead.Input> inputs, String output, int count, FusionPlan.Value value) {
        for (var input : inputs) changes.merge(input.icon().id(), -input.required(), Long::sum);
        changes.merge(ShardIds.productId(output), (long) count, Long::sum);
        session.add(count, !inputs.isEmpty(), value);
        total.add(count, !inputs.isEmpty(), value);
    }

    void doubleDrop() {
        session.reptiles++;
        total.reptiles++;
    }

    Map<String, String> encode() {
        var labels = new HashMap<String, String>();
        labels.put("log", String.join(" ", List.of(total.fusions, total.shards, total.made, total.used,
                total.unpriced, total.unknownInputs, total.reptiles).stream().map(Object::toString).toList()));
        labels.put("learned", serialize(learned));
        labels.put("delta", serialize(changes));
        return labels;
    }

    private static String serialize(Map<String, Long> data) {
        var lines = new StringJoiner("\n");
        data.forEach((id, count) -> lines.add(id + "=" + count));
        return lines.toString();
    }

    private static void restore(Map<String, Long> data, String text, boolean requirements) {
        text.lines().limit(requirements ? LIMIT : 2000).forEach(line -> {
            int at = line.indexOf('=');
            if (at <= 6 || at > 100 || !line.startsWith("SHARD_")) throw new IllegalArgumentException();
            long n = Long.parseLong(line.substring(at + 1));
            if (requirements && n <= 0) throw new IllegalArgumentException();
            data.put(line.substring(0, at), n);
        });
    }

    static FusionBook decode(Function<String, Optional<String>> labels) {
        try {
            var book = new FusionBook();
            var fields = new StringTokenizer(labels.apply("log").orElseThrow());
            var log = book.total;
            log.fusions = Long.parseUnsignedLong(fields.nextToken());
            log.shards = Long.parseUnsignedLong(fields.nextToken());
            log.made = Long.parseUnsignedLong(fields.nextToken());
            log.used = Long.parseUnsignedLong(fields.nextToken());
            log.unpriced = Long.parseUnsignedLong(fields.nextToken());
            log.unknownInputs = Long.parseUnsignedLong(fields.nextToken());
            log.reptiles = Long.parseUnsignedLong(fields.nextToken());
            restore(book.learned, labels.apply("learned").orElseThrow(), true);
            restore(book.changes, labels.apply("delta").orElseThrow(), false);
            return book;
        } catch (RuntimeException invalid) {
            return new FusionBook();
        }
    }
}
