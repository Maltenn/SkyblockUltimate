package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Inventory belongs to this visit. Only what was handed in survives a return to this lobby. */
final class NucleusBring {
    private static final Map<String, String> EGGS = Map.of(
            "GOBLIN_EGG", "Goblin Egg", "GOBLIN_EGG_GREEN", "Green Goblin Egg",
            "GOBLIN_EGG_YELLOW", "Yellow Goblin Egg", "GOBLIN_EGG_RED", "Red Goblin Egg",
            "GOBLIN_EGG_BLUE", "Blue Goblin Egg");
    private enum Stock { READY, EMPTY, UNKNOWN }

    static final class HandIns {
        boolean key, egg, robot;
        final Set<String> parts = new HashSet<>();

        void professor(TextMatch line) {
            String name = line.group("part");
            if (name != null && NucleusCosts.PARTS.contains(name)) parts.add(name);
            robot |= line.group("all") != null || line.group("wait") != null;
        }

        void clear() {
            key = egg = robot = false;
            parts.clear();
        }
    }

    record Need(String bring, String detail) {
        private static Need item(String name, Stock stock) {
            return switch (stock) {
                case READY -> new Need("", name + " ready");
                case EMPTY -> new Need(name, "Need " + name);
                case UNKNOWN -> new Need("", name + " unknown");
            };
        }
    }

    private HandIns used;
    private Set<String> carried;
    private int keys;
    private SackStock sacks;

    NucleusBring(HandIns used) {
        this.used = used;
    }

    // The first inventory and Tab can arrive before the sidebar names the server.
    void identify(HandIns lobby) {
        lobby.key |= used.key;
        lobby.egg |= used.egg;
        lobby.robot |= used.robot;
        lobby.parts.addAll(used.parts);
        used = lobby;
    }

    boolean inventory(InventorySnapshot snapshot, String area) {
        var items = new HashSet<String>();
        int count = 0;
        for (var stack : snapshot.slots().values()) {
            String id = stack.id();
            if ("JUNGLE_KEY".equals(id)) count += stack.count();
            else if (EGGS.containsKey(id) || "PRECURSOR_APPARATUS".equals(id)) items.add(id);
            else {
                String part = RobotParts.partName(stack);
                if (part != null) items.add(RobotParts.IDS.get(part));
            }
        }
        if (keys == count && items.equals(carried)) return false;
        if (count < keys && Crystal.AMETHYST.structure.equalsIgnoreCase(area)) used.key = true;
        keys = count;
        carried = items;
        return true;
    }

    void sacks(SackStock stock) {
        sacks = stock;
    }

    private Stock stock(String id, String name) {
        if (carried != null && carried.contains(id)) return Stock.READY;
        if (sacks == null) return Stock.UNKNOWN;
        var entry = sacks.forItem(id).or(() -> sacks.forName(name)).orElse(null);
        if (entry == null) return Stock.UNKNOWN;
        if (entry.amount() > 0) return Stock.READY;
        return carried != null && entry.exact() ? Stock.EMPTY : Stock.UNKNOWN;
    }

    Need need(Crystal crystal) {
        return switch (crystal) {
            case AMETHYST -> {
                if (used.key) yield new Need("", "Jungle Key used");
                if (keys > 0) yield Need.item("Jungle Key", Stock.READY);
                Stock key = carried == null ? Stock.UNKNOWN : stock("JUNGLE_KEY", "Jungle Key");
                yield key == Stock.READY ? new Need("Jungle Key from sacks", "Jungle Key from sacks")
                        : Need.item("Jungle Key", key);
            }
            case AMBER -> egg();
            case SAPPHIRE -> sapphire();
            default -> new Need("", "");
        };
    }

    private Need egg() {
        if (used.egg) return new Need("", "Goblin Egg used");
        Stock result = Stock.EMPTY;
        for (var egg : EGGS.entrySet()) {
            Stock amount = stock(egg.getKey(), egg.getValue());
            if (amount == Stock.READY) return Need.item("Goblin Egg", amount);
            if (amount == Stock.UNKNOWN) result = amount;
        }
        return Need.item("Goblin Egg", result);
    }

    private Need sapphire() {
        if (used.robot) return new Need("", "Professor Robot ready");
        Stock apparatus = stock("PRECURSOR_APPARATUS", "Precursor Apparatus");
        if (apparatus == Stock.READY) return Need.item("Precursor Apparatus", apparatus);
        int have = 0;
        boolean unknown = apparatus == Stock.UNKNOWN;
        for (String part : NucleusCosts.PARTS) {
            Stock amount = used.parts.contains(part) ? Stock.READY : stock(RobotParts.IDS.get(part), part);
            if (amount == Stock.READY) have++;
            if (amount == Stock.UNKNOWN) unknown = true;
        }
        int left = NucleusCosts.PARTS.size() - have;
        if (left == 0) return Need.item("Robot parts", Stock.READY);
        if (unknown) return Need.item("Apparatus or parts", Stock.UNKNOWN);
        if (have == 0) return Need.item("Precursor Apparatus", Stock.EMPTY);
        return Need.item(left + (left == 1 ? " robot part" : " robot parts"), Stock.EMPTY);
    }
}
