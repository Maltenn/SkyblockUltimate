package io.github.maltenn.skyblockultimate.features.world;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class DianaGearTable {
    record Fact(String slot, String id, String stat, Double amount, String per, String source) {}
    static final Map<String, List<Fact>> DATA = load();

    private static Map<String, List<Fact>> load() {
        var data = new LinkedHashMap<String, List<Fact>>();
        try (var in = DianaGearTable.class.getResourceAsStream("/data/world/diana_gear.csv")) {
            var csv = new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8);
            for (String line : csv.lines().skip(1).toList()) {
                var f = line.split(",", -1);
                var fact = new Fact(f[0], f[1], f[2], f[3].isEmpty() ? null : Double.valueOf(f[3]), f[4], f[5]);
                data.computeIfAbsent(fact.id(), ignored -> new ArrayList<>()).add(fact);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        data.replaceAll((id, list) -> List.copyOf(list));
        return Collections.unmodifiableMap(data);
    }

    static Double amount(String id, String stat) {
        for (var fact : DATA.getOrDefault(id, List.of()))
            if (fact.stat().equals(stat)) return fact.amount();
        return null;
    }
}
