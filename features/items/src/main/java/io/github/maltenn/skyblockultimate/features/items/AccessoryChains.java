package io.github.maltenn.skyblockultimate.features.items;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class AccessoryChains {
    record Step(String kind, long coins, Map<String, Integer> inputs) {}
    private final Map<String, Map<String, Step>> up = new LinkedHashMap<>();
    private final Map<String, Set<String>> down = new HashMap<>();
    private static final class Holder {
        static final AccessoryChains DATA = load();
    }

    static AccessoryChains bundled() { return Holder.DATA; }

    private static AccessoryChains load() {
        try (var in = AccessoryChains.class.getResourceAsStream("/skyblockultimate/accessory-upgrades.json")) {
            if (in == null) return new AccessoryChains();
            var data = new AccessoryChains();
            var root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            var extras = root.getAsJsonObject("extraCopies");
            for (var entry : root.getAsJsonArray("edges")) {
                var row = entry.getAsJsonArray();
                var inputs = new HashMap<String, Integer>();
                for (var input : row.get(4).getAsJsonArray()) {
                    var pair = input.getAsJsonArray();
                    inputs.merge(pair.get(0).getAsString(), pair.get(1).getAsInt(), Math::addExact);
                }
                String from = row.get(0).getAsString(), to = row.get(1).getAsString();
                if (extras != null && extras.has(from + ">" + to)) {
                    inputs.put(from, extras.get(from + ">" + to).getAsInt());
                }
                var step = new Step(row.get(2).getAsString(), row.get(3).getAsLong(), Map.copyOf(inputs));
                data.up.computeIfAbsent(from, k -> new LinkedHashMap<>()).put(to, step);
                data.down.computeIfAbsent(to, k -> new LinkedHashSet<>()).add(from);
            }
            return data;
        } catch (IOException | RuntimeException malformed) {
            return new AccessoryChains();
        }
    }

    int size() { return up.values().stream().mapToInt(Map::size).sum(); }
    Set<String> next(String id) { return up.getOrDefault(id, Map.of()).keySet(); }
    Set<String> previous(String id) { return down.getOrDefault(id, Set.of()); }
    Step step(String from, String to) { return up.getOrDefault(from, Map.of()).get(to); }

    Set<String> family(String id) { return reachable(id, true); }
    Set<String> higher(String id) {
        var result = reachable(id, false);
        result.remove(id);
        return result;
    }

    private Set<String> reachable(String id, boolean both) {
        var seen = new LinkedHashSet<String>();
        var todo = new ArrayDeque<String>();
        todo.add(id);
        while (!todo.isEmpty()) {
            String current = todo.remove();
            if (!seen.add(current)) continue;
            todo.addAll(next(current));
            if (both) todo.addAll(previous(current));
        }
        return seen;
    }
}
