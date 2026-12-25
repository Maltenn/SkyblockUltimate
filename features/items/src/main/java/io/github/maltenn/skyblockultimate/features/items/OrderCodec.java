package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.OrderBook.Tracked;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** One versioned header and one independent tab-separated row per order. */
final class OrderCodec {
    private OrderCodec() {}

    static String encode(OrderBook book) {
        StringBuilder text = new StringBuilder("v1\t").append(book.lastSync).append('\t').append(book.unsure);
        for (Tracked o : book.orders) {
            text.append('\n').append(o.buy).append('\t').append(escape(o.product)).append('\t').append(escape(o.id))
                    .append('\t').append(escape(o.owner)).append('\t').append(o.amount).append('\t').append(o.price)
                    .append('\t').append(o.placedAt).append('\t').append(o.progressAt).append('\t').append(o.seenAt)
                    .append('\t').append(o.expiresAt).append('\t').append(o.estimated).append('\t').append(o.filled)
                    .append('\t').append(o.full).append('\t').append(o.claimable).append('\t').append(o.rank)
                    .append('\t').append(o.best).append('\t').append(o.beatenAlertAt).append('\t').append(o.alertedFilled)
                    .append('\t').append(o.alertedStale).append('\t').append(o.alertedExpiry).append('\t').append(o.source)
                    .append('\t').append(o.placed);
        }
        return text.toString();
    }

    static OrderBook decode(String text) {
        OrderBook book = new OrderBook();
        if (text == null) return book;
        var lines = text.lines().iterator();
        if (!lines.hasNext()) return book;
        String[] header = lines.next().split("\t", -1);
        if (header.length != 3 || !header[0].equals("v1")) return book;
        try {
            book.lastSync = Long.parseLong(header[1]);
            book.unsure = flag(header[2]);
        } catch (IllegalArgumentException invalid) {
            return new OrderBook();
        }
        while (lines.hasNext() && book.orders.size() < OrderBook.LIMIT) {
            String[] f = lines.next().split("\t", -1);
            if (f.length != 21 && f.length != 22) continue;
            try {
                Tracked o = new Tracked(flag(f[0]), unescape(f[1]), Long.parseLong(f[4]),
                        Double.parseDouble(f[5]), Long.parseLong(f[6]));
                String id = unescape(f[2]);
                if (OrderLore.exact(id)) o.id = id; // Older versions saved the id all books share.
                o.owner = unescape(f[3]);
                o.progressAt = Long.parseLong(f[7]);
                o.seenAt = Long.parseLong(f[8]);
                o.expiresAt = Long.parseLong(f[9]);
                o.estimated = flag(f[10]);
                o.filled = Long.parseLong(f[11]);
                o.full = flag(f[12]);
                o.claimable = Long.parseLong(f[13]);
                o.rank = OrderBook.Rank.valueOf(f[14]);
                o.best = Double.parseDouble(f[15]);
                o.beatenAlertAt = Long.parseLong(f[16]);
                o.alertedFilled = flag(f[17]);
                o.alertedStale = flag(f[18]);
                o.alertedExpiry = flag(f[19]);
                o.source = OrderBook.Source.valueOf(f[20]);
                o.placed = f.length > 21 && flag(f[21]);
                if (!o.product.isBlank() && o.amount > 0 && o.filled >= 0 && o.filled <= o.amount
                        && o.claimable >= 0 && !Double.isInfinite(o.price) && !(o.price <= 0)) book.orders.add(o);
            } catch (IllegalArgumentException invalid) {
                // A broken row must not discard the next order.
            }
        }
        return book;
    }

    private static boolean flag(String value) {
        return switch (value) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        };
    }

    private static String escape(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static String unescape(String value) { return URLDecoder.decode(value, StandardCharsets.UTF_8); }
}
