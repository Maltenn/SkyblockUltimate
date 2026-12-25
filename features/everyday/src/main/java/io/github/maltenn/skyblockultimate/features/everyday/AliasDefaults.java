package io.github.maltenn.skyblockultimate.features.everyday;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class AliasDefaults {
    record Row(String command, Set<String> excluded) {}
    static final Map<String, Row> ROWS = load();

    private AliasDefaults() {}

    static String resource() {
        try (var in = AliasDefaults.class.getResourceAsStream("/data/everyday/warp_aliases.csv")) {
            return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static Map<String, Row> load() {
        var rows = new LinkedHashMap<String, Row>();
        for (String line : resource().lines().skip(1).toList()) {
            String[] fields = line.split(",", -1);
            if (fields.length != 4 || !AliasBook.allowed(fields[0]) || !fields[1].equals("warp " + fields[0])) continue;
            Set<String> excluded = fields[2].isBlank() ? Set.of() : Set.of(fields[2].split(" "));
            rows.putIfAbsent(fields[0], new Row(fields[1], excluded));
        }
        // "/backpack 3" is in the icon's own lore (recording 2026-12-14), "/enderchest 2" in Skyblocker's StorageOverlayScreen.
        rows.putIfAbsent(AliasBook.NUMBER, new Row("backpack " + AliasBook.NUMBER, Set.of()));
        rows.putIfAbsent("b", new Row("backpack " + AliasBook.NUMBER, Set.of()));
        rows.putIfAbsent("e", new Row("enderchest " + AliasBook.NUMBER, Set.of()));
        return java.util.Collections.unmodifiableMap(rows);
    }
}
