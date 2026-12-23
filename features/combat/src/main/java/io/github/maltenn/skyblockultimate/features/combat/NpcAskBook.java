package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

final class NpcAskBook {
    record Ask(NpcAsk npc, String itemName, Optional<String> itemId, long askedMillis) {
        boolean matches(String id, String name) {
            return itemId.isPresent() ? itemId.get().equals(id) : itemName.equalsIgnoreCase(name);
        }
    }

    record Status(Ask ask, long held, Optional<SackStock.Entry> sacks, Optional<Double> cost) {
        String phase() {
            if (held > 0) return "ready";
            return sacks.map(SackStock.Entry::amount).orElse(0L) > 0 ? "in_sacks" : "missing";
        }
    }

    // Insertion order breaks ties when two lines arrive in the same millisecond.
    private final LinkedHashMap<NpcAsk, Ask> open = new LinkedHashMap<>();
    private String faction = "";

    boolean faction(String reading) {
        if (reading.equals(faction)) return false;
        faction = reading;
        return true;
    }

    boolean empty() {
        return open.isEmpty();
    }

    boolean remove(NpcAsk npc) {
        return open.remove(npc) != null;
    }

    boolean accepts(NpcAsk npc, boolean isle) {
        return (isle || npc.heardEverywhere())
                && (faction.isEmpty() || npc.faction.isEmpty() || npc.faction.equals(faction));
    }

    boolean ask(NpcAsk npc, String flower, long now) {
        String name = npc == NpcAsk.PABLO ? flower.trim() : npc.item;
        Ask previous = open.get(npc);
        if (previous != null && previous.itemName().equalsIgnoreCase(name)) return false;
        open.putFirst(npc, new Ask(npc, name, Optional.of(npc.id).filter(id -> !id.isEmpty()), now));
        return true;
    }

    boolean resolve(Prices prices) {
        Ask flower = open.get(NpcAsk.PABLO);
        if (flower == null || flower.itemId().isPresent()) return false;
        var id = prices.idForName(flower.itemName());
        if (id.isEmpty()) return false;
        open.replace(flower.npc(), new Ask(flower.npc(), flower.itemName(), id, flower.askedMillis()));
        return true;
    }

    List<Ask> given(ItemLost loss) {
        var matches = open.values().stream().filter(a -> a.matches(loss.id(), loss.name())).toList();
        matches.forEach(a -> remove(a.npc()));
        return matches;
    }

    boolean expire(long now, long hours) {
        return open.values().removeIf(a -> now - a.askedMillis() > hours * 3_600_000L);
    }

    private static long held(Ask ask, InventorySnapshot inventory) {
        long held = 0;
        for (int slot = 0; slot < 36; slot++) {
            var item = inventory.slots().get(slot);
            if (item != null && ask.matches(item.id(), item.name())) held += item.count();
        }
        return held;
    }

    /** Whether these stacks hold another amount of anything asked for than {@code rows} say. */
    static boolean moved(List<Status> rows, InventorySnapshot inventory) {
        for (Status row : rows) {
            if (held(row.ask(), inventory) != row.held()) return true;
        }
        return false;
    }

    List<Status> status(InventorySnapshot inventory, Optional<SackStock> stock, Prices prices, boolean cost) {
        return open.values().stream().map(a -> {
            long held = held(a, inventory);
            var sacks = stock.flatMap(s -> a.itemId().flatMap(s::forItem).or(() -> s.forName(a.itemName())));
            Optional<Double> price = Optional.empty();
            if (cost && held == 0 && sacks.map(SackStock.Entry::amount).orElse(0L) == 0
                    && prices.valuation() == Valuation.MARKET && a.itemId().isPresent()) {
                String id = a.itemId().get();
                var quote = prices.bazaarBuy(id);
                if (quote.isEmpty()) quote = prices.lowestBin(id);
                if (quote.isPresent()) price = Optional.of(quote.getAsDouble());
            }
            return new Status(a, held, sacks, price);
        }).toList();
    }

    // Four lines per request. The dialogue grammar excludes line breaks.
    String encode() {
        var text = new StringBuilder(faction);
        for (Ask a : open.values()) {
            text.append('\n').append(a.npc()).append('\n').append(a.itemName())
                    .append('\n').append(a.itemId().orElse("")).append('\n').append(a.askedMillis());
        }
        return text.toString();
    }

    static NpcAskBook decode(String text) {
        var book = new NpcAskBook();
        if (text == null || text.isEmpty()) return book;
        var lines = text.lines().toList();
        if (lines.size() % 4 != 1 || lines.size() > 13
                || !List.of("", "mage", "barbarian").contains(lines.getFirst())) return book;
        book.faction = lines.getFirst();
        try {
            for (int i = 1; i < lines.size(); i += 4) {
                var npc = NpcAsk.valueOf(lines.get(i));
                String name = lines.get(i + 1);
                String id = lines.get(i + 2);
                long time = Long.parseLong(lines.get(i + 3));
                if (book.open.containsKey(npc) || name.isBlank() || time < 0
                        || (npc != NpcAsk.PABLO && (!name.equals(npc.item) || !id.equals(npc.id)))) {
                    return new NpcAskBook();
                }
                book.open.put(npc, new Ask(npc, name, Optional.of(id).filter(s -> !s.isEmpty()), time));
            }
            return book;
        } catch (IllegalArgumentException invalid) {
            return new NpcAskBook();
        }
    }
}
