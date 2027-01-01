package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Entry;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Optional;
import java.util.zip.CRC32;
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
    private record Saved(Chest chest, String text, String facts) {
        int size() { return text.length() + 1 + (facts.isEmpty() ? 0 : facts.length() + 1); }
    }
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

    /** The color-only view used without a price service. */
    static Chest snapshot(BlockUsed use, Menu menu, long now, List<SkyblockItem> full) {
        return snapshot(use, menu, now, full, null, null);
    }

    static Chest snapshot(BlockUsed use, Menu menu, long now, List<SkyblockItem> full, Prices prices, ItemUpgrades costs) {
        Vec3 a = use.position(), b = use.otherHalf().orElse(a);
        boolean reverse = a.x() > b.x() || a.z() > b.z();
        record Item(String id, String name, int color, String key, Optional<String> print, boolean bound, UpgradeValue upgrades) {}
        // The full view omits empty slots and buttons. Reject transitional frames, including a missing twin.
        boolean aligned = prices != null && aligned(menu, full);
        int index = 0;
        var left = new ArrayList<>(full);
        var totals = new LinkedHashMap<Item, Integer>();
        boolean[] taken = new boolean[menu.slots()];
        int free = menu.slots();
        for (var slot : menu.items()) {
            if (slot.slot() < 0 || slot.slot() >= taken.length || taken[slot.slot()]
                    || slot.count() < 1 || slot.count() > 1_000_000) return null;
            taken[slot.slot()] = true;
            free--;
            String id = slot.skyblockId().orElse(slot.itemId());
            Item key;
            if (aligned && slot.skyblockId().isPresent()) {
                var item = full.get(index++);
                key = new Item(id, slot.name(), PieceColor.of(item), prices.priceKey(item),
                        item.uuid().filter(s -> !s.isBlank()).map(StorageStock::fingerprint),
                        item.attributes().containsKey("donated_museum") || MuseumTooltip.bound(item), ItemEstimate.resale(item, prices, costs));
            } else {
                key = new Item(id, slot.name(), color(slot, left), id, Optional.empty(), false, null);
            }
            totals.merge(key, slot.count(), Integer::sum);
        }
        var entries = new ArrayList<Entry>();
        totals.forEach((item, count) -> entries.add(new Entry(item.id(), item.name(), count, item.color(),
                item.key(), item.print(), item.bound(), item.upgrades())));
        return new Chest(reverse ? b : a, reverse ? a : b, free, now, entries);
    }

    private static boolean aligned(Menu menu, List<SkyblockItem> full) {
        int i = 0;
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty()) continue;
            if (i == full.size()) return false;
            var item = full.get(i++);
            if (item.id().isBlank()) return false;
            if (!slot.skyblockId().get().equals(item.id()) || !slot.name().equals(item.name())
                    || slot.count() != item.count()) return false;
        }
        return i == full.size();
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
            bytes -= saved.size();
            return true;
        });
    }

    boolean put(Chest chest) {
        Saved old = byCorner.get(chest.min());
        if (old != null && old.chest().equals(chest)) return false;
        forget(chest.min());
        if (chest.size() == 54) forget(chest.max());
        String text = encode(chest);
        var saved = new Saved(chest, text, facts(chest, text));
        if (text.isEmpty() || saved.size() + 2 > LIMIT) {
            trimmed = true;
            return true;
        }
        byCorner.put(chest.min(), saved);
        bytes += saved.size();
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

    // Keep the v1 label intact for older readers. Each supplement identifies the exact base
    // record (including corner, timestamp and slot order), even after an older client rewrites it.
    String details() {
        var out = new StringBuilder();
        for (var saved : byCorner.values()) if (!saved.facts().isEmpty()) out.append('.').append(saved.facts());
        return out.toString();
    }

    private static String reading(Chest chest) {
        var p = chest.min();
        return (int) p.x() + "," + (int) p.y() + "," + (int) p.z() + "," + chest.seenMillis();
    }

    private static long checksum(String text) {
        var crc = new CRC32();
        crc.update(text.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        return crc.getValue();
    }

    private static String facts(Chest chest, String text) {
        if (chest.entries().stream().noneMatch(e -> e.upgrades() != null)) return "";
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            for (var entry : chest.entries()) {
                out.writeBoolean(entry.upgrades() != null);
                if (entry.upgrades() == null) continue;
                out.writeUTF(entry.priceKey().equals(entry.id()) ? "" : entry.priceKey());
                out.writeUTF(entry.fingerprint().orElse(""));
                out.writeBoolean(entry.soulbound());
                out.writeDouble(entry.upgrades().coins());
                out.writeInt(entry.upgrades().missing());
            }
            String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
            return reading(chest) + ":" + checksum(text + payload) + ":" + payload;
        } catch (IOException tooLong) {
            return "";
        }
    }

    private static Chest enrich(Chest chest, String text, String details) {
        if (details == null) return chest;
        int split = details.indexOf(':');
        String payload = details.substring(split + 1);
        if (split < 0 || !Long.toString(checksum(text + payload)).equals(details.substring(0, split))) return chest;
        var entries = new ArrayList<Entry>();
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(payload)))) {
            for (var e : chest.entries()) {
                if (!in.readBoolean()) entries.add(e);
                else {
                    String key = in.readUTF();
                    String print = in.readUTF();
                    entries.add(new Entry(e.id(), e.name(), e.count(), e.color(), key.isEmpty() ? e.id() : key,
                            print.isEmpty() ? Optional.empty() : Optional.of(print), in.readBoolean(),
                            new UpgradeValue(in.readDouble(), in.readInt())));
                }
            }
            if (in.available() != 0) return chest;
            return new Chest(chest.min(), chest.max(), chest.free(), chest.seenMillis(), entries);
        } catch (IOException | IllegalArgumentException damaged) {
            return chest;
        }
    }

    static ChestBook load(String text) { return load(text, ""); }

    static ChestBook load(String text, String details) {
        var extra = new LinkedHashMap<String, String>();
        if (details.length() <= LIMIT) {
            for (String part : details.split("[.]", 258)) {
                int split = part.indexOf(':');
                if (split <= 0) continue;
                extra.put(part.substring(0, split), part.substring(split + 1));
            }
        }
        var book = new ChestBook();
        if (text.length() > LIMIT) return book;
        String[] parts = text.split("\\.", 258);
        if (parts.length > 257 || !(parts[0].equals("1-") || parts[0].equals("1!"))) return book;
        book.trimmed = parts[0].equals("1!");
        for (int i = 1; i < parts.length; i++) {
            try {
                Chest chest = decode(parts[i]);
                if (chest != null) book.put(enrich(chest, parts[i], extra.get(reading(chest))));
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
