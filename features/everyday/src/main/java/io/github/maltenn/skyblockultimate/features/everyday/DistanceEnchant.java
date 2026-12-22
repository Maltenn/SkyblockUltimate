package io.github.maltenn.skyblockultimate.features.everyday;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Legion awaits a recording. Silver Hunter Leggings (2026-12-17) show Bobbin' Time III
 * granting 0.6% per bobber within 30 blocks, up to five.
 */
enum DistanceEnchant {
    LEGION("ultimate_legion", "Legion", "minecraft:player", 20, 0.07, false),
    BOBBIN("ultimate_bobbin_time", "Bobbin' Time", "minecraft:fishing_bobber", 5, 0.2, true);

    record Rate(int radius, int cap, double percent, boolean verified) {}

    private final String enchantId;
    private final String label;
    private final String bodyType;
    private final Rate fallback;
    private static final Map<DistanceEnchant, Rate> TABLE = load(resource());

    DistanceEnchant(String enchantId, String label, String bodyType, int cap, double percent, boolean verified) {
        this.enchantId = enchantId;
        this.label = label;
        this.bodyType = bodyType;
        fallback = new Rate(30, cap, percent, verified);
    }

    String enchantId() { return enchantId; }
    String label() { return label; }
    String bodyType() { return bodyType; }
    int radius() { return TABLE.get(this).radius(); }
    int cap() { return TABLE.get(this).cap(); }
    double rate() { return TABLE.get(this).percent(); }

    static String resource() {
        try (var in = DistanceEnchant.class.getResourceAsStream("/data/everyday/distance_enchants.csv")) {
            return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException ignored) {
            return "";
        }
    }

    static Map<DistanceEnchant, Rate> load(String csv) {
        try {
            return parse(csv);
        } catch (RuntimeException invalid) {
            System.getLogger(DistanceEnchant.class.getName()).log(System.Logger.Level.WARNING,
                    "Invalid distance_enchants.csv, using bundled defaults");
            return Map.of(LEGION, LEGION.fallback, BOBBIN, BOBBIN.fallback);
        }
    }

    static Map<DistanceEnchant, Rate> parse(String csv) {
        var lines = csv.lines().toList();
        if (!lines.getFirst().equals("id,enchant,radius,cap,percent_per_level,verified")) {
            throw new IllegalArgumentException("Unexpected header");
        }
        var table = new EnumMap<DistanceEnchant, Rate>(DistanceEnchant.class);
        for (String line : lines.subList(1, lines.size())) {
            String[] f = line.split(",", -1);
            var kind = valueOf(f[0].toUpperCase(Locale.ROOT));
            if (f.length != 6 || !kind.enchantId.equals(f[1]) || table.containsKey(kind)
                    || !(f[5].equals("yes") || f[5].equals("no"))) throw new IllegalArgumentException(line);
            var rate = new Rate(Integer.parseInt(f[2]), Integer.parseInt(f[3]),
                    Double.parseDouble(f[4]), f[5].equals("yes"));
            if (rate.radius < 1 || rate.radius > 48 || rate.cap < 1 || !Double.isFinite(rate.percent)
                    || rate.percent <= 0) throw new IllegalArgumentException(line);
            table.put(kind, rate);
        }
        if (table.size() != values().length) throw new IllegalArgumentException("Missing enchant");
        return Map.copyOf(table);
    }
}
