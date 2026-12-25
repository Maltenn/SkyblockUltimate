package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.FlipLedger.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.StringJoiner;

final class FlipCodec {
    private FlipCodec() {}

    static String encode(FlipLedger ledger) {
        var out = new StringJoiner("\n").add("flip1");
        // The first number was the tax rate, which BazaarTax remembers now.
        out.add("state\t0.0\t" + ledger.unsure + "\t" + ledger.unknownTotalTax);
        for (var o : ledger.orders) {
            out.add("open\t" + URLEncoder.encode(o.item(), UTF_8) + "\t" + o.amount() + "\t" + o.unit()
                    + "\t" + o.buy() + "\t" + o.done() + "\t" + o.expected() + "\t" + o.at());
        }
        for (var l : ledger.lots) {
            out.add("lot\t" + URLEncoder.encode(l.item(), UTF_8) + "\t" + l.amount() + "\t" + l.unit()
                    + "\t" + l.at() + "\t" + l.approx());
        }
        for (var r : ledger.totals.values()) {
            out.add("item\t" + URLEncoder.encode(r.item(), UTF_8) + "\t" + r.sold() + "\t" + r.cost()
                    + "\t" + r.revenue() + "\t" + r.tax());
        }
        return out.toString();
    }

    static FlipLedger decode(String text) {
        var ledger = new FlipLedger();
        if (text == null) return ledger;
        var lines = text.lines().iterator();
        if (!lines.hasNext() || !lines.next().equals("flip1")) return ledger;
        while (lines.hasNext()) {
            try {
                read(ledger, lines.next().split("\t"));
            } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
                // A truncated row must not discard unrelated trades.
            }
        }
        return ledger;
    }

    private static void read(FlipLedger ledger, String[] f) {
        if (f[0].equals("state")) {
            double rate = number(f[1]);
            boolean unsure = flag(f[2]);
            if (rate <= .1) {
                ledger.unsure = unsure;
                ledger.unknownTotalTax = f.length > 3 && Boolean.parseBoolean(f[3]);
            }
            return;
        }
        String item = URLDecoder.decode(f[1], UTF_8);
        long amount = integer(f[2]);
        double unit = number(f[3]);
        if (amount == 0 || item.isBlank()) return;
        switch (f[0]) {
            case "lot" -> {
                if (ledger.lots.size() < 200 && unit > 0) {
                    ledger.lots.add(new Lot(item, amount, unit, integer(f[4]), flag(f[5])));
                }
            }
            case "open" -> {
                boolean buy = flag(f[4]);
                long done = integer(f[5]);
                double expected = number(f[6]);
                if (ledger.orders.size() < 40 && done < amount && (unit > 0 || !buy && expected > 0)) {
                    ledger.orders.add(new Open(buy, item, amount, unit, done, expected, integer(f[7])));
                }
            }
            case "item" -> {
                if (ledger.totals.size() < 40 && unit > 0) {
                    ledger.totals.put(item, new ItemResult(item, amount, unit, number(f[4]), number(f[5])));
                }
            }
            default -> { }
        }
    }

    private static boolean flag(String text) {
        return switch (text) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        };
    }

    private static long integer(String text) {
        long n = Long.parseLong(text);
        if (n < 0) throw new IllegalArgumentException();
        return n;
    }

    private static double number(String text) {
        double n = Double.parseDouble(text);
        if (!(n >= 0 && n <= 1e100) || n > 0 && n < 1e-100) throw new IllegalArgumentException();
        return n;
    }
}
