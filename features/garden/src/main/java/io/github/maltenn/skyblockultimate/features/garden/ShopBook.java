package io.github.maltenn.skyblockultimate.features.garden;

import java.io.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;

final class ShopBook {
    private final Map<String, Sheet> pages = new LinkedHashMap<>();
    record Entry(String key, String name, int count, Unit unit, long amount, double coins,
                 List<Material> materials, boolean readable) {
        static Entry of(Trade trade, String key) {
            return new Entry(key, trade.item().name(), trade.item().count(), trade.unit(), trade.amount(),
                    trade.coins(), trade.materials(), trade.readable());
        }
    }

    record Sheet(long seen, List<Entry> entries) {
        String encode() {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(1);
                out.writeLong(seen);
                out.writeInt(entries.size());
                for (var e : entries) {
                    out.writeUTF(e.key);
                    out.writeUTF(e.name);
                    out.writeInt(e.count);
                    out.writeUTF(e.unit.name());
                    out.writeLong(e.amount);
                    out.writeDouble(e.coins);
                    out.writeBoolean(e.readable);
                    out.writeInt(e.materials.size());
                    for (var m : e.materials) {
                        out.writeUTF(m.name());
                        out.writeUTF(m.id().orElse(""));
                        out.writeLong(m.amount());
                    }
                }
                return Base64.getEncoder().encodeToString(bytes.toByteArray());
            } catch (IOException invalidText) {
                return "";
            }
        }
    }

    static Optional<Sheet> decode(String text) {
        if (text == null || text.length() > 2_000_000 || text.length() % 4 != 0) return Optional.empty();
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(text)))) {
            if (in.readInt() != 1) return Optional.empty();
            long seen = in.readLong();
            int count = in.readInt();
            if (count < 1 || count > 60) return Optional.empty();
            var entries = new ArrayList<Entry>();
            for (int i = 0; i < count; i++) {
                String key = in.readUTF();
                String name = in.readUTF();
                int size = in.readInt();
                Unit unit = Unit.valueOf(in.readUTF());
                long amount = in.readLong();
                double coins = in.readDouble();
                boolean readable = in.readBoolean();
                int costs = in.readInt();
                if (costs < 0 || costs > 1024 || coins < 0 || !Double.isFinite(coins)
                        || (readable && amount <= 0)) return Optional.empty();
                var materials = new ArrayList<Material>();
                for (int j = 0; j < costs; j++) {
                    var material = new Material(in.readUTF(), Optional.of(in.readUTF()).filter(s -> !s.isEmpty()), in.readLong());
                    if (material.amount() < 0) return Optional.empty();
                    materials.add(material);
                }
                entries.add(new Entry(key, name, size, unit, amount, coins, List.copyOf(materials), readable));
            }
            return in.available() == 0 ? Optional.of(new Sheet(seen, List.copyOf(entries))) : Optional.empty();
        } catch (IOException | IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }

    static String label(Kind kind, String page) {
        if (kind != Kind.SKYMART) return kind.name().toLowerCase(Locale.ROOT);
        var slug = new StringBuilder("skymart.");
        boolean gap = false;
        for (char c : page.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                if (gap) slug.append('_');
                slug.append(c);
                gap = false;
            } else gap = slug.length() > 8;
        }
        return slug.toString();
    }

    void put(Kind kind, String page, List<Entry> trades, long now) {
        add(label(kind, page), new Sheet(now, trades.stream().limit(60).toList()));
    }

    void add(String label, Sheet sheet) {
        pages.remove(label);
        pages.put(label, sheet);
        if (pages.size() > 12) pages.remove(pages.keySet().iterator().next());
    }

    Map<String, Sheet> all() { return Collections.unmodifiableMap(pages); }
}
