package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Level;
import io.github.maltenn.skyblockultimate.features.items.FillHistory.Reading;
import io.github.maltenn.skyblockultimate.features.items.FillModel.Status;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

final class FillCodec {
    private FillCodec() {}

    record State(FillHistory history, DepthBook depth) {
        State() { this(new FillHistory(), new DepthBook()); }
    }

    static String encode(State state) {
        var out = new StringBuilder("v1");
        for (var row : state.history.all()) {
            var e = row.getValue();
            out.append("\nh\t").append(escape(row.getKey()))
                    .append('\t').append(e.previous.filled()).append('\t').append(e.previous.at())
                    .append('\t').append(e.latest.filled()).append('\t').append(e.latest.at())
                    .append('\t').append(e.seenAt).append('\t').append(e.tiedSince)
                    .append('\t').append(e.status).append('\t').append(e.alerted);
        }
        for (Depth d : state.depth.all()) {
            out.append("\nd\t").append(escape(d.productId())).append('\t').append(d.buySide()).append('\t').append(d.at());
            for (Level l : d.levels())
                out.append('\t').append(l.price()).append('\t').append(l.amount()).append('\t').append(l.orders());
        }
        return out.toString();
    }

    static State decode(String text) {
        State state = new State();
        var lines = text.lines().iterator();
        if (!lines.hasNext() || !lines.next().equals("v1")) return state;
        while (lines.hasNext()) {
            String[] f = lines.next().split("\t", -1);
            if (f.length < 2) continue;
            try {
                String key = URLDecoder.decode(f[1], StandardCharsets.UTF_8);
                if (key.isBlank()) continue;
                if (f[0].equals("h") && f.length == 10) {
                    var previous = new Reading(Long.parseLong(f[2]), Long.parseLong(f[3]));
                    var latest = new Reading(Long.parseLong(f[4]), Long.parseLong(f[5]));
                    long seen = Long.parseLong(f[6]);
                    long tied = Long.parseLong(f[7]);
                    Status status = Status.valueOf(f[8]);
                    boolean alerted = flag(f[9]);
                    if (tied < 0 || seen < latest.at() || previous.at() > latest.at()) continue;
                    var e = state.history.entry(key);
                    e.previous = previous;
                    e.latest = latest;
                    e.seenAt = seen;
                    e.tiedSince = tied;
                    e.status = status;
                    e.alerted = alerted;
                } else if (f[0].equals("d") && f.length >= 7 && (f.length - 4) % 3 == 0) {
                    var levels = new ArrayList<Level>();
                    for (int i = 4; i < f.length; i += 3)
                        levels.add(new Level(Double.parseDouble(f[i]), Long.parseLong(f[i + 1]), Integer.parseInt(f[i + 2])));
                    state.depth.put(new Depth(key, flag(f[2]), levels, Long.parseLong(f[3])));
                }
            } catch (IllegalArgumentException ignored) {
                // Decode the entire row before changing either book.
            }
        }
        return state;
    }

    private static String escape(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static boolean flag(String s) {
        return switch (s) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException();
        };
    }
}
