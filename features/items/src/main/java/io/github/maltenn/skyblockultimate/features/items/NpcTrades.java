package io.github.maltenn.skyblockultimate.features.items;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

/** The last trades at NPC shops of one profile, newest first. Trades of the same thing in a row are one line. */
final class NpcTrades {
    static final int LIMIT = 30;
    private static final long TOGETHER = 600;

    enum Kind { BOUGHT, SOLD, BACK }

    /**
     * @param at when the last one happened, in seconds
     * @param coins paid or received
     * @param parts what else was paid, name to count
     * @param known false when the cost of a purchase could not be read
     */
    record Trade(Kind kind, String item, long amount, long coins, Map<String, Long> parts, boolean known, long at) {
        Trade {
            parts = Map.copyOf(parts);
        }

        private Trade plus(Trade newer) {
            var all = new TreeMap<>(parts);
            newer.parts.forEach((name, count) -> all.merge(name, count, Long::sum));
            return new Trade(kind, item, amount + newer.amount, coins + newer.coins, all, known && newer.known, newer.at);
        }

        /** Such as {@code 1.2M} or {@code 80× Green Candy + 5k}. */
        String price() {
            var text = new StringJoiner(" + ");
            new TreeMap<>(parts).forEach((name, count) -> text.add(Essence.number(count) + "\u00D7 " + name));
            if (coins > 0) text.add(Format.coins(coins) + " coins");
            if (!known) text.add("cost not read");
            return text.length() == 0 ? "free" : text.toString();
        }

        String label() {
            return switch (kind) {
                case BOUGHT -> "Bought ";
                case SOLD -> "Sold ";
                case BACK -> "Bought back ";
            } + (amount == 1 ? "" : Essence.number(amount) + "\u00D7 ") + item;
        }
    }

    private final List<Trade> trades = new ArrayList<>();

    List<Trade> all() {
        return List.copyOf(trades);
    }

    boolean isEmpty() {
        return trades.isEmpty();
    }

    void add(Trade trade) {
        if (!trades.isEmpty()) {
            var last = trades.getFirst();
            long gap = trade.at - last.at;
            if (last.kind == trade.kind && last.item.equals(trade.item) && gap >= 0 && gap <= TOGETHER) {
                trades.set(0, last.plus(trade));
                return;
            }
        }
        trades.addFirst(trade);
        if (trades.size() > LIMIT) trades.removeLast();
    }

    String encode() {
        var out = new StringJoiner("\n");
        for (var trade : trades) {
            var row = new StringJoiner("\t").add(trade.kind.name()).add(text(trade.item)).add(Long.toString(trade.amount))
                    .add(Long.toString(trade.coins)).add(Boolean.toString(trade.known)).add(Long.toString(trade.at));
            new TreeMap<>(trade.parts).forEach((name, count) -> row.add(text(name)).add(Long.toString(count)));
            out.add(row.toString());
        }
        return out.toString();
    }

    private static String text(String name) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8);
    }

    static NpcTrades decode(String saved) {
        var result = new NpcTrades();
        for (String line : saved.split("\n")) {
            if (result.trades.size() == LIMIT) break;
            try {
                String[] f = line.split("\t");
                var parts = new TreeMap<String, Long>();
                for (int i = 6; i + 1 < f.length; i += 2) {
                    parts.put(URLDecoder.decode(f[i], StandardCharsets.UTF_8), whole(f[i + 1]));
                }
                result.trades.add(new Trade(Kind.valueOf(f[0]), URLDecoder.decode(f[1], StandardCharsets.UTF_8),
                        whole(f[2]), whole(f[3]), parts, Boolean.parseBoolean(f[4]), whole(f[5])));
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException damaged) {
                // One bad row does not take the others with it.
            }
        }
        return result;
    }

    private static long whole(String text) {
        long number = Long.parseLong(text);
        if (number < 0) throw new IllegalArgumentException(text);
        return number;
    }
}
