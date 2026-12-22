package io.github.maltenn.skyblockultimate.features.items;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

final class WornBook {
    record Change(WornKind kind, WornSlot before, WornSlot after) {}

    private final Map<String, Map<WornKind, WornSlot>> contexts = new TreeMap<>();

    private Map<WornKind, WornSlot> entries(String context) {
        return contexts.computeIfAbsent(context, ignored -> new EnumMap<>(WornKind.class));
    }

    WornSlot slot(String context, WornKind kind) {
        return contexts.getOrDefault(context, Map.of()).getOrDefault(kind, WornSlot.UNKNOWN);
    }

    List<Change> apply(String context, WornReading reading, long now) {
        var changes = new ArrayList<Change>();
        var slots = entries(context);
        for (var kind : WornKind.values()) {
            var piece = reading.slots().get(kind);
            if (piece == null) continue;
            var before = slots.getOrDefault(kind, WornSlot.UNKNOWN);
            var after = piece.at(now);
            slots.put(kind, after);
            if (!before.same(after)) changes.add(new Change(kind, before, after));
        }
        return changes;
    }

    void merge(WornBook pending) {
        pending.contexts.forEach((context, slots) -> entries(context).putAll(slots));
    }

    String save() {
        var rows = new StringJoiner(";", "v1;", "");
        contexts.forEach((context, slots) -> slots.forEach((kind, slot) -> rows.add(String.join(",",
                encode(context), kind.name(), slot.state().name(), encode(slot.skyblockId().orElse("")),
                encode(slot.name()), encode(slot.typeWord()), Long.toString(slot.seenMillis()),
                encode(String.join("\n", slot.tip()))))));
        return rows.toString();
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String decode(String text) {
        String decoded = URLDecoder.decode(text, StandardCharsets.UTF_8);
        if (!encode(decoded).equals(text)) throw new IllegalArgumentException("Invalid encoding");
        return decoded;
    }

    static WornBook load(String text) {
        var book = new WornBook();
        if (text == null || !text.startsWith("v1;")) return book;
        try {
            for (String row : text.substring(3).split(";", -1)) {
                String[] fields = row.split(",", -1);
                if (fields.length != 7 && fields.length != 8) return new WornBook(); // 7: saved before tooltips
                String context = decode(fields[0]);
                var kind = WornKind.valueOf(fields[1]);
                String id = decode(fields[3]);
                String name = decode(fields[4]);
                String word = decode(fields[5]);
                long millis = Long.parseLong(fields[6]);
                if (context.isBlank() || millis < 0) return new WornBook();
                WornSlot slot;
                if (fields[2].equals("EMPTY") && id.isEmpty() && name.isEmpty() && word.isEmpty()) {
                    slot = WornSlot.EMPTY;
                } else if (fields[2].equals("WORN") && !id.isBlank() && !name.isBlank()
                        && word.equals(WornKind.word(word)) && WornKind.ofType(word).orElse(null) == kind) {
                    String tip = fields.length == 8 ? decode(fields[7]) : "";
                    slot = WornSlot.worn(id, name, word).withTip(tip.isEmpty() ? List.of() : List.of(tip.split("\n", -1)));
                } else return new WornBook();
                if (book.entries(context).put(kind, slot.at(millis)) != null) return new WornBook();
            }
            return book;
        } catch (IllegalArgumentException invalid) {
            return new WornBook();
        }
    }
}
