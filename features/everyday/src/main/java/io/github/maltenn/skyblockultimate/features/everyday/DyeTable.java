package io.github.maltenn.skyblockultimate.features.everyday;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Every dye with where it comes from, from dyes.tsv and dye_sources.tsv (tools/dyes/build_dyes.py, docs/dyes.md). */
final class DyeTable {
    /** How a dye is got. */
    enum Way { PLAY, COINS, BUY, RAFFLE, SALE, BUNDLE }

    /** What raises the chance besides the dye's year and items for dyes. */
    enum Factor { MAGIC_FIND, OVERBLOOM, NONE }

    /** An RNG meter: the tracker it is kept in, the label of its floor or empty, and the XP a dye needs. */
    record Meter(String tracker, String label, long goal) {}

    /** What counts one source. */
    sealed interface Count {
        /** Counters another feature keeps for the profile. */
        record Total(String tracker, List<String> counters) implements Count {}

        /** A trigger whose field has one of the values. */
        record On(String trigger, String field, String value) implements Count {}

        /** The player's own kills of mobs with one of the names, in lower case. */
        record Kill(Set<String> names) implements Count {}
    }

    /**
     * @param oneIn the chance without any bonus is one in this many
     * @param per how many a player usually does in an hour of it, or for a mix its share in percent
     * @param xp what one adds to the RNG meter, 0 when it is not known
     * @param own {@code none} without Magic Find here, {@code coins:}, {@code item:} or {@code once:} for a cost, or empty
     */
    record Source(String key, String label, double oneIn, double per, int xp, String own, List<Count> counts) {
        boolean counted() { return !counts.isEmpty(); }
    }

    /**
     * @param mix its sources come together, so that the player's own mix decides; else the player picks one
     * @param extra Bucket of Dye, Four-leaf Clover and Miracle Chance count
     * @param lead an NPC for {@code /sbu area} or a command that begins with a slash, empty for none
     * @param cost what a bought one costs in {@code currency}
     */
    record Dye(String id, String name, int rgb, Way way, String unit, boolean mix, double perHour, Factor factor, boolean extra,
               Optional<Meter> meter, String from, String lead, long cost, String currency, String note, List<Source> sources) {
        String item() { return name + " Dye"; }
    }

    static final List<Dye> ALL = load();
    private static final Map<String, Dye> BY_ID = index();

    private DyeTable() {}

    static Optional<Dye> byId(String id) { return Optional.ofNullable(BY_ID.get(id)); }

    static Optional<Dye> byName(String item) {
        return ALL.stream().filter(dye -> dye.item().equalsIgnoreCase(item.strip())).findFirst();
    }

    private static Map<String, Dye> index() {
        var all = new HashMap<String, Dye>();
        for (Dye dye : ALL) all.put(dye.id(), dye);
        return Map.copyOf(all);
    }

    private static List<Dye> load() {
        var sources = new HashMap<String, List<Source>>();
        for (String[] f : rows("dye_sources.tsv")) {
            String key = (f[0] + "." + f[1]).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.]+", "_");
            sources.computeIfAbsent(f[0], id -> new ArrayList<>()).add(new Source(key, f[1], Double.parseDouble(f[2]),
                    Double.parseDouble(f[3]), Integer.parseInt(f[4]), f[5], counts(f[6])));
        }
        var all = new ArrayList<Dye>();
        for (String[] f : rows("dyes.tsv")) {
            String[] cost = f[12].split(" ", 2);
            String[] meter = f[9].split(",");
            all.add(new Dye(f[0], f[1], Integer.parseInt(f[2], 16), Way.valueOf(f[3].toUpperCase(Locale.ROOT)), f[4],
                    f[5].equals("mix"), Double.parseDouble(f[6]), switch (f[7]) {
                        case "mf" -> Factor.MAGIC_FIND;
                        case "bloom" -> Factor.OVERBLOOM;
                        default -> Factor.NONE;
                    }, f[8].equals("yes"), meter.length < 3 ? Optional.empty()
                            : Optional.of(new Meter(meter[0], meter[1].equals("-") ? "" : meter[1], Long.parseLong(meter[2]))),
                    f[10], f[11], cost.length < 2 ? 0 : Long.parseLong(cost[0]), cost.length < 2 ? "" : cost[1], f[13],
                    List.copyOf(sources.getOrDefault(f[0], List.of()))));
        }
        return List.copyOf(all);
    }

    private static List<Count> counts(String text) {
        if (text.equals("-")) return List.of();
        var all = new ArrayList<Count>();
        for (String part : text.split(" \\| ")) {
            String[] words = part.split(" ", 2);
            all.add(switch (words[0]) {
                case "total" -> {
                    String[] rest = words[1].split(" ", 2);
                    yield new Count.Total(rest[0], List.of(rest[1].split("\\+")));
                }
                case "on" -> {
                    String[] rest = words[1].split("[ =]", 3);
                    yield new Count.On(rest[0], rest[1], rest[2]);
                }
                case "kill" -> new Count.Kill(Set.of(words[1].toLowerCase(Locale.ROOT).split(";")));
                default -> throw new IllegalStateException("What counts it? " + text);
            });
        }
        return List.copyOf(all);
    }

    private static List<String[]> rows(String file) {
        try (var in = DyeTable.class.getResourceAsStream("/data/everyday/" + file)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("#"))
                    .map(line -> line.split("\t", -1)).toList();
        } catch (IOException e) {
            throw new IllegalStateException(file, e);
        }
    }
}
