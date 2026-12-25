package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/** Profile-local. Session counters live only for this run. */
final class FusionBook {
    private static final int LIMIT = 500;
    private static final int RECIPES = 300;
    private final Map<String, Long> learned = new TreeMap<>();
    private final Map<String, Long> changes = new TreeMap<>();
    private final Map<String, Recipe> recipes = new LinkedHashMap<>();
    private Log session = new Log();
    private final Log total = new Log();

    /**
     * A fusion the player confirmed once. The menu does not say how many shards come out, so that waits for chat.
     *
     * @param count shards made, or 0 before the first fusion
     */
    record Recipe(List<FusionRead.Input> inputs, String output, int count) {}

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
    /** Every fusion confirmed so far, the last one confirmed at the end. */
    Collection<Recipe> recipes() { return Collections.unmodifiableCollection(recipes.values()); }

    Optional<Recipe> recipe(List<FusionRead.Input> inputs, String output) {
        return Optional.ofNullable(recipes.get(key(inputs, output)));
    }

    /** The order the shards were picked in does not matter. There are one or two. */
    private static String key(List<FusionRead.Input> inputs, String output) {
        String a = inputs.getFirst().icon().id();
        String b = inputs.size() == 1 ? "" : inputs.getLast().icon().id();
        return a.compareTo(b) < 0 ? output + "=" + a + "+" + b : output + "=" + b + "+" + a;
    }

    private static boolean same(List<FusionRead.Input> known, List<FusionRead.Input> inputs) {
        if (known.size() != inputs.size()) return false;
        for (int i = 0; i < known.size(); i++) {
            var a = known.get(i);
            var b = inputs.get(i);
            if (a.required() != b.required() || !a.icon().name().equals(b.icon().name())) return false;
        }
        return true;
    }

    /** @param count what chat said this fusion gave, or 0 for a look at the menu */
    private boolean remember(List<FusionRead.Input> inputs, String output, int count) {
        String key = key(inputs, output);
        var before = recipes.remove(key);
        // Pure Reptile doubles a single fusion, so the smallest result seen is what the recipe makes.
        if (before != null && before.count > 0) count = count == 0 ? before.count : Math.min(before.count, count);
        boolean known = before != null && same(before.inputs, inputs);
        if (known && before.count == count) {
            recipes.put(key, before);
            return false;
        }
        var plain = known ? before.inputs : new ArrayList<FusionRead.Input>(2);
        if (!known) for (var input : inputs) {
            plain.add(new FusionRead.Input(new FusionRead.Icon(-1, input.icon().name(), OptionalLong.empty()), input.required()));
        }
        recipes.put(key, new Recipe(plain, output, count));
        if (recipes.size() > RECIPES) recipes.remove(recipes.keySet().iterator().next());
        return true;
    }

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
        if (plan.output().isPresent()) {
            changed |= remember(plan.inputs(), plan.output().get().name(), 0);
        }
        return changed;
    }

    void log(List<FusionRead.Input> inputs, String output, int count, FusionPlan.Value value) {
        for (var input : inputs) changes.merge(input.icon().id(), -input.required(), Long::sum);
        changes.merge(ShardIds.productId(output), (long) count, Long::sum);
        if (!inputs.isEmpty()) remember(inputs, output, count);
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
        var known = new StringBuilder();
        for (var recipe : recipes.values()) {
            if (!known.isEmpty()) known.append('\n');
            known.append(recipe.count).append('|').append(recipe.output);
            for (var input : recipe.inputs) known.append('|').append(input.required()).append('=').append(input.icon().name());
        }
        labels.put("recipes", known.toString());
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

    /** A damaged line is dropped: the menu teaches the fusion again. */
    private void recall(String line) {
        var parts = line.split("\\|");
        if (parts.length < 3 || parts.length > 4 || parts[1].isBlank()) return;
        try {
            int count = Integer.parseUnsignedInt(parts[0]);
            var inputs = new ArrayList<FusionRead.Input>();
            for (String part : Arrays.asList(parts).subList(2, parts.length)) {
                int at = part.indexOf('=');
                long required = Long.parseLong(part.substring(0, at));
                if (required <= 0 || at + 1 == part.length()) return;
                inputs.add(new FusionRead.Input(new FusionRead.Icon(-1, part.substring(at + 1), OptionalLong.empty()), required));
            }
            remember(inputs, parts[1], count);
        } catch (NumberFormatException | IndexOutOfBoundsException damaged) {
            // Dropped.
        }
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
            labels.apply("recipes").orElse("").lines().limit(RECIPES).forEach(book::recall);
            return book;
        } catch (RuntimeException invalid) {
            return new FusionBook();
        }
    }
}
