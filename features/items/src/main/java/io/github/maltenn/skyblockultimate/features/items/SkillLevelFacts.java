package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Levels, brews and rules behind {@code /sbu skill alchemy 50}, from {@code skill_levels.tsv} with a source per row. */
final class SkillLevelFacts {
    static final int LAST = 50;
    static final int BOTTLES = 3;

    /**
     * @param ingredient the first thing added, which alone decides the XP
     * @param water added to Water Bottles, so without Nether Wart
     * @param xp for each bottle
     * @param first the level it gives without Glowstone
     * @param coins an NPC pays for three bottles of that level and the next ones, NaN when nobody says
     * @param sure the levels whose price two sources give
     */
    record Brew(String potion, String ingredient, boolean water, int xp, int first, List<Double> coins, Set<Integer> sure) {}

    static final List<Brew> BREWS = new ArrayList<>();
    /** What raises the level, by how many levels. */
    static final Map<Integer, String> GLOW = new HashMap<>();
    private static final Map<String, Integer> RULES = new HashMap<>();
    private static final long[] XP = new long[LAST + 1], COINS = new long[LAST + 1];

    static {
        var stream = SkillLevelFacts.class.getResourceAsStream("/data/items/skill_levels.tsv");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                switch (f[0]) {
                    case "xp" -> {
                        int level = Integer.parseInt(f[1]);
                        XP[level] = XP[level - 1] + Long.parseLong(f[2]);
                        COINS[level] = COINS[level - 1] + Long.parseLong(f[3]);
                    }
                    case "brew" -> BREWS.add(new Brew(f[1], f[2], f[3].equals("Water Bottle"), Integer.parseInt(f[4]), Integer.parseInt(f[5]),
                            Arrays.stream(f[6].split(",")).map(n -> n.equals("-") ? Double.NaN : Double.parseDouble(n)).toList(),
                            f[7].equals("-") ? Set.of() : Arrays.stream(f[7].split(",")).map(Integer::parseInt).collect(Collectors.toSet())));
                    case "glow" -> GLOW.put(Integer.parseInt(f[1]), f[2]);
                    case "rule" -> RULES.put(f[1], Integer.parseInt(f[2]));
                    default -> throw new IOException("Unknown row " + f[0]);
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private SkillLevelFacts() {}

    /** All XP up to a level. */
    static long xp(int level) { return XP[level]; }

    /** What the levels after {@code from} up to {@code to} pay. */
    static long coins(int from, int to) { return COINS[to] - COINS[Math.min(from, to)]; }

    static int level(double xp) {
        int level = 0;
        while (level < LAST && xp >= XP[level + 1]) level++;
        return level;
    }

    static int rule(String name) { return RULES.get(name); }
}
