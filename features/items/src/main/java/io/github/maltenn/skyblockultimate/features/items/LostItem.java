package io.github.maltenn.skyblockultimate.features.items;

import java.util.Optional;

/**
 * One item with an id of its own, where it was seen last and, when it is not there any more, what the game said about it.
 *
 * @param print one-way form of its own id
 * @param worth coins when it was seen last, 0 without a price
 * @param place where it was, as {@link LostPlace} writes it
 * @param at when the reason was given or the item was missed, epoch ms, 0 while it is where it was seen
 * @param coins what it was sold for, 0 when nobody said it
 */
record LostItem(String print, String id, String name, long worth, String place, long seen, Why why, long at, long coins) {
    enum Why {
        /** As far as anybody knows it still lies there. */
        THERE,
        /** Its place was looked at again without it, and it was seen nowhere else. */
        UNSEEN,
        SOLD, TRADED,
        /** In the Auction House when it was seen last: up for sale, or left in the menu that lists it. */
        LISTED,
        AUCTIONED, DONATED, SALVAGED
    }

    private static final int FIELDS = 9;
    private static final int MOST_NAME = 80;

    LostItem {
        if (name.length() > MOST_NAME) name = name.substring(0, MOST_NAME);
    }

    boolean there() { return why == Why.THERE; }

    LostItem gone(Why reason, long millis, long price) {
        return new LostItem(print, id, name, worth, place, seen, reason, millis, price);
    }

    /** The same item, seen somewhere. A new name, reforge or price comes along. */
    LostItem seenAt(String where, long millis) {
        return new LostItem(print, id, name, worth, where, millis, Why.THERE, 0, 0);
    }

    static String safe(String text) { return text.replaceAll("[\\t\\r\\n]", " "); }

    String encode() {
        return String.join("\t", print, safe(id), safe(name), Long.toString(worth), place, Long.toString(seen), why.name(),
                Long.toString(at), Long.toString(coins));
    }

    static Optional<LostItem> decode(String line) {
        String[] f = line.split("\t", -1);
        if (f.length != FIELDS || f[0].isBlank() || f[2].isBlank() || LostPlace.label(f[4]).isEmpty()) return Optional.empty();
        try {
            var item = new LostItem(f[0], f[1], f[2], Long.parseLong(f[3]), f[4], Long.parseLong(f[5]), Why.valueOf(f[6]),
                    Long.parseLong(f[7]), Long.parseLong(f[8]));
            return item.worth < 0 || item.seen <= 0 || item.at < 0 || item.coins < 0 || item.there() != (item.at == 0)
                    ? Optional.empty() : Optional.of(item);
        } catch (IllegalArgumentException damaged) {
            return Optional.empty();
        }
    }
}
