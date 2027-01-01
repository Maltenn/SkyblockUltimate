package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Experimental
public record UpgradeTable(List<Row> rows, int skipped) {
    private static final Set<String> GROUPS = Set.of("mods", "scrolls", "power", "parts", "cosmetic", "accessory");
    private static final Set<String> READS = Set.of("count", "flag", "item_id", "item_ids",
            "map_item_ids", "rune", "template", "booster_tiers");

    @Experimental
    public record Row(String group, String label, List<String> fields, String read, String item, int max,
               List<String> applies) {
        public Object value(SkyblockItem gear) {
            if (!applies.isEmpty()) {
                boolean matches = false;
                for (String type : applies) {
                    if (gear.type().equals(type) || gear.type().endsWith(" " + type)) {
                        matches = true;
                        break;
                    }
                }
                if (!matches) return null;
            }
            for (String key : fields) {
                var value = gear.attribute(key);
                if (value.isPresent()) return value.get();
            }
            return null;
        }
    }

    private static class Holder {
        static final UpgradeTable TABLE = parse(resource("value_upgrades.tsv"));
    }

    public static UpgradeTable load() {
        return Holder.TABLE;
    }

    public static List<String> resource(String name) {
        try (var in = UpgradeTable.class.getResourceAsStream("/data/items/" + name)) {
            if (in == null) return List.of();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#")).toList();
        } catch (IOException unavailable) {
            return List.of();
        }
    }

    public static UpgradeTable parse(List<String> lines) {
        List<Row> rows = new ArrayList<>();
        int skipped = 0;
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] c = line.split("\t", -1);
            try {
                if (c.length < 6 || c.length > 7 || !GROUPS.contains(c[0]) || c[1].isBlank()
                        || !READS.contains(c[3]) || c[4].isBlank()
                        || (c[3].equals("template") && !c[4].contains("{value}"))) {
                    skipped++;
                    continue;
                }
                int max = Integer.parseInt(c[5]);
                List<String> fields = List.of(c[2].split("\\|", -1));
                List<String> types = c.length == 7 && !c[6].isBlank() ? List.of(c[6].split("\\|", -1)) : List.of();
                if (max < 0 || fields.stream().anyMatch(String::isBlank) || types.stream().anyMatch(String::isBlank)) {
                    skipped++;
                    continue;
                }
                rows.add(new Row(c[0], c[1], fields, c[3], c[4], max, types));
            } catch (NumberFormatException invalid) {
                skipped++;
            }
        }
        return new UpgradeTable(List.copyOf(rows), skipped);
    }
}
