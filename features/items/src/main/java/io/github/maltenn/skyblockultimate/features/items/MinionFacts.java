package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What minions really make, what a compactor turns it into, what unlocks them and what speeds them up. One source per
 * row in {@code data/items/minion_facts.tsv}, built by {@code tools/recipes/build_minion_facts.py}: NotEnoughUpdates-REPO
 * (MIT), Hypixel, Minecraft's own rules and single facts of the Fandom wiki.
 */
final class MinionFacts {
    /** How sure a drop is. */
    enum Mark { SURE, DIFFER, SINGLE, LOW }

    /** @param amount items in one harvest while nobody is on the island */
    record Drop(String item, double amount, Mark mark) {}
    /** @param count this many of {@code from} make one */
    record Form(String item, String from, long count) {}
    /** @param slayer a boss instead of a collection, whose {@code tier} is its level */
    record Unlock(boolean slayer, String name, String category, int tier, long amount) {}
    /** @param hours one lasts, 0 for ever */
    record Fuel(String item, int speed, int combat, int times, int hours) {
        int speed(boolean fights) { return fights ? combat : speed; }
    }
    /** An upgrade that turns the drop into something else before anything is compacted. */
    record Tool(String upgrade, String from, String into) {}

    /** An upgrade of one minion that brings an item of its own. */
    record Adds(String upgrade, String item, double amount) {}

    private static final Map<String, List<Drop>> DROPS = new HashMap<>();
    private static final Set<String> UNKNOWN = new HashSet<>();
    /** By what goes in and by what comes out. */
    private static final Map<String, Form> UP = new HashMap<>(), MADE = new HashMap<>();
    private static final Map<String, Unlock> UNLOCKS = new HashMap<>();
    private static final Map<String, Fuel> FUELS = new LinkedHashMap<>();
    private static final Map<String, Integer> SPEEDS = new HashMap<>();
    private static final Map<String, Tool> TOOLS = new HashMap<>();
    private static final Map<String, Adds> ADDS = new HashMap<>();
    private static final Set<String> SOIL = new HashSet<>();

    static {
        var stream = MinionFacts.class.getResourceAsStream("/data/items/minion_facts.tsv");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                switch (f[0]) {
                    case "drop" -> DROPS.computeIfAbsent(f[1], id -> new ArrayList<>()).add(new Drop(f[2],
                            Double.parseDouble(f[3]), switch (f[4]) {
                                case "" -> Mark.SURE;
                                case "differ" -> Mark.DIFFER;
                                case "single" -> Mark.SINGLE;
                                default -> Mark.LOW;
                            }));
                    case "unknown" -> UNKNOWN.add(f[1]);
                    case "form" -> {
                        var form = new Form(f[1], f[2], Long.parseLong(f[3]));
                        UP.put(form.from, form);
                        MADE.put(form.item, form);
                    }
                    case "collection" -> UNLOCKS.put(f[1],
                            new Unlock(false, f[2], f[3], Integer.parseInt(f[4]), Long.parseLong(f[5])));
                    case "slayer" -> UNLOCKS.put(f[1], new Unlock(true, f[2], "", Integer.parseInt(f[3]), 0));
                    case "fuel" -> FUELS.put(f[1], new Fuel(f[1], Integer.parseInt(f[2]), Integer.parseInt(f[3]),
                            Integer.parseInt(f[4]), Integer.parseInt(f[5])));
                    case "speed" -> SPEEDS.put(f[1], Integer.parseInt(f[2]));
                    case "tool" -> TOOLS.put(f[1], new Tool(f[2], f[3], f[4]));
                    case "adds" -> ADDS.put(f[1], new Adds(f[2], f[3], Double.parseDouble(f[4])));
                    case "soil" -> SOIL.add(f[1]);
                    default -> throw new IOException("Unknown row " + f[0]);
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private MinionFacts() {}

    /** The main drop first. Empty for a minion nobody tells about. */
    static List<Drop> drops(String minion) { return DROPS.getOrDefault(minion, List.of()); }

    /** Whether no usable source says what it makes. */
    static boolean unknown(String minion) { return UNKNOWN.contains(minion); }

    /** What a compactor makes of an item, one step up. */
    static Optional<Form> up(String item) { return Optional.ofNullable(UP.get(item)); }

    static Optional<Unlock> unlock(String minion) { return Optional.ofNullable(UNLOCKS.get(minion)); }
    static java.util.Collection<Fuel> fuels() { return FUELS.values(); }
    static Optional<Fuel> fuel(String item) { return Optional.ofNullable(FUELS.get(item)); }
    static int speed(String upgrade) { return SPEEDS.getOrDefault(upgrade, 0); }
    static Optional<Tool> tool(String minion) { return Optional.ofNullable(TOOLS.get(minion)); }

    static Optional<Adds> adds(String minion) { return Optional.ofNullable(ADDS.get(minion)); }

    /** Whether Corrupt Soil works in it, which it does in everything that fights. */
    static boolean soil(String minion) { return SOIL.contains(minion); }

    /** How many raw items are in one of this. */
    static double units(String item) {
        double units = 1;
        for (var form = MADE.get(item); form != null; form = MADE.get(form.from)) units *= form.count;
        return units;
    }

    static String raw(String item) {
        for (var form = MADE.get(item); form != null; form = MADE.get(form.from)) item = form.from;
        return item;
    }
}
