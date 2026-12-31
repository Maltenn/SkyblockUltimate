package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Entry;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Each chest is encoded once. ASCII keeps the byte budget exact even for Unicode names. */
final class ChestBook {
    static final int LIMIT = 512 * 1024;
    private record Saved(Chest chest, String text) {}
    private final Map<Vec3, Saved> byCorner = new LinkedHashMap<>();
    private int bytes = 2;
    private boolean trimmed;

    /** Marks a chest whose entries carry a color each. One without any stays as every version wrote it. */
    private static final int COLORED = 4;

    static Chest snapshot(BlockUsed use, Menu menu, long now) { return snapshot(use, menu, now, List.of()); }

    /** The lower corner of a chest, whichever half was clicked. */
    static Vec3 corner(BlockUsed use) {
        Vec3 a = use.position(), b = use.otherHalf().orElse(a);
        return a.x() > b.x() || a.z() > b.z() ? b : a;
    }

    /** @param full the items of the open chest, the only ones that know their color */
    static Chest snapshot(BlockUsed use, Menu menu, long now, List<SkyblockItem> full) {
        Vec3 a = use.position(), b = use.otherHalf().orElse(a);
        boolean reverse = a.x() > b.x() || a.z() > b.z();
        record Item(String id, String name, int color) {}
        var left = new ArrayList<>(full);
        var totals = new LinkedHashMap<Item, Integer>();
        boolean[] taken = new boolean[menu.slots()];
        int free = menu.slots();
        for (var slot : menu.items()) {
            if (slot.slot() < 0 || slot.slot() >= taken.length || taken[slot.slot()]
                    || slot.count() < 1 || slot.count() > 1_000_000) return null;
            taken[slot.slot()] = true;
            free--;
            totals.merge(new Item(slot.skyblockId().orElse(slot.itemId()), slot.name(), color(slot, left)), slot.count(), Integer::sum);
        }
        var entries = new ArrayList<Entry>();
        totals.forEach((item, count) -> entries.add(new Entry(item.id(), item.name(), count, item.color())));
        return new Chest(reverse ? b : a, reverse ? a : b, free, now, entries);
    }

    /** Of the first item left that this slot can show. Both lists are in slot order, so equal ones find their own. */
    private static int color(MenuItem slot, List<SkyblockItem> left) {
        if (slot.skyblockId().isEmpty()) return PieceColor.NONE;
        for (int i = 0; i < left.size(); i++) {
            var item = left.get(i);
            if (item.id().equals(slot.skyblockId().get()) && item.name().equals(slot.name())) return PieceColor.of(left.remove(i));
        }
        return PieceColor.NONE;
    }

    List<Chest> chests() {
        return byCorner.values().stream().map(Saved::chest).toList();
    }

    boolean forget(Vec3 pos) {
        return byCorner.values().removeIf(saved -> {
            if (!saved.chest().includes(pos)) return false;
            bytes -= saved.text().length() + 1;
            return true;
        });
    }

    boolean put(Chest chest) {
        Saved old = byCorner.get(chest.min());
        if (old != null && old.chest().equals(chest)) return false;
        forget(chest.min());
        if (chest.size() == 54) forget(chest.max());
        String text = encode(chest);
        if (text.isEmpty() || text.length() + 3 > LIMIT) {
            trimmed = true;
            return true;
        }
        byCorner.put(chest.min(), new Saved(chest, text));
        bytes += text.length() + 1;
        while (bytes > LIMIT || byCorner.size() > 256) {
            var oldest = byCorner.values().stream().min(Comparator.comparingLong(s -> s.chest().seenMillis()));
            forget(oldest.orElseThrow().chest().min());
            trimmed = true;
        }
        return true;
    }

    boolean acknowledgeTrim() {
        boolean show = trimmed;
        trimmed = false;
        return show;
    }

    String label() {
        var out = new StringBuilder(bytes).append(trimmed ? "1!" : "1-");
        byCorner.values().forEach(saved -> out.append('.').append(saved.text()));
        return out.toString();
    }

    static ChestBook load(String text) {
        var book = new ChestBook();
        if (text.length() > LIMIT) return book;
        String[] parts = text.split("\\.", 258);
        if (parts.length > 257 || !(parts[0].equals("1-") || parts[0].equals("1!"))) return book;
        book.trimmed = parts[0].equals("1!");
        for (int i = 1; i < parts.length; i++) {
            try {
                Chest chest = decode(parts[i]);
                if (chest != null) book.put(chest);
            } catch (IOException | IllegalArgumentException ignored) {
                // One damaged record does not cost the other chests.
            }
        }
        return book;
    }

    private static String encode(Chest chest) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt((int) chest.min().x());
            out.writeInt((int) chest.min().y());
            out.writeInt((int) chest.min().z());
            boolean colored = chest.entries().stream().anyMatch(entry -> entry.color() != PieceColor.NONE);
            out.writeByte((chest.size() == 27 ? 0 : chest.min().x() == chest.max().x() ? 1 : 2) | (colored ? COLORED : 0));
            out.writeByte(chest.free());
            out.writeLong(chest.seenMillis());
            for (Entry entry : chest.entries()) {
                out.writeUTF(entry.id());
                out.writeUTF(entry.name());
                out.writeInt(entry.count());
                if (colored) out.writeInt(entry.color());
            }
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        } catch (IOException tooLong) {
            // A single modified UTF field exceeded 65535 bytes.
            return "";
        }
    }

    private static Chest decode(String text) throws IOException {
        var in = new DataInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(text)));
        var min = new Vec3(in.readInt(), in.readInt(), in.readInt());
        int side = in.readUnsignedByte(), free = in.readUnsignedByte();
        long seen = in.readLong();
        boolean colored = (side & COLORED) != 0;
        side &= ~COLORED;
        int used = (side == 0 ? 27 : 54) - free;
        if (side > 2 || used < 0 || seen < 0) return null;
        var entries = new ArrayList<Entry>();
        long total = 0;
        while (in.available() > 0) {
            if (entries.size() >= used) return null;
            var entry = new Entry(in.readUTF(), in.readUTF(), in.readInt(), colored ? in.readInt() : PieceColor.NONE);
            if (entry.id().isBlank() || entry.count() <= 0) return null;
            total += entry.count();
            entries.add(entry);
        }
        if (total < used || total > used * 1_000_000L) return null;
        return new Chest(min, min.add(side == 2 ? 1 : 0, 0, side == 1 ? 1 : 0), free, seen, entries);
    }
}
