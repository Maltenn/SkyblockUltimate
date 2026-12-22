package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.world.DianaGearRead.Piece;
import java.io.*;
import java.util.*;
import java.util.zip.CRC32;

/** Per-profile observations only. Session baselines are deliberately absent from the saved data. */
final class DianaGearBook {
    private static final String LABEL = "gear1";
    private static final int LIMIT = 192;
    record Seen(Piece piece, long at) {}
    private final Map<String, Seen> parts = new LinkedHashMap<>();
    private final Set<String> baseline = new HashSet<>();
    /** What a slot held before only the name of its new piece was known. */
    private final Map<String, Piece> beforeName = new HashMap<>();

    Piece get(String key) {
        var seen = parts.get(key);
        return seen == null ? null : seen.piece();
    }

    Double source(String stat, String name) {
        var p = get("flat/" + stat + "/" + name);
        return p == null ? null : p.mf();
    }

    void forget(String key) {
        parts.remove(key);
        baseline.remove(key);
        beforeName.remove(key);
    }

    boolean retainCarried(Set<String> current) {
        return parts.keySet().removeIf(k -> k.startsWith("carried/") && !current.contains(k));
    }

    Piece worn(String slot) {
        Piece p = get(slot);
        if (p == null) return null;
        Double m = p.mf() == null ? source("Magic Find", p.name()) : p.mf();
        Double t = p.tracking() == null ? source("Tracking", p.name()) : p.tracking();
        return new Piece(p.id(), p.name(), m, t, p.tiers(), p.looting(), p.chain(), p.level(), p.held());
    }

    Collection<Seen> entries() { return Collections.unmodifiableCollection(parts.values()); }

    boolean owns(String id) {
        return parts.values().stream().anyMatch(e -> e.piece().id().equals(id) || e.piece().held().equals(id)
                || id.equals("ENCHANTMENT_LOOTING_7") && e.piece().blade() && e.piece().looting() >= 7
                || id.equals("CROWN_OF_GREED") && e.piece().id().equals("CROWN_OF_AVARICE"));
    }

    void resetSession() {
        baseline.clear();
        beforeName.clear();
    }

    /** Worn pieces, Griffin and blade. A chest, source or pet seen long ago need not be seen again. */
    long oldestInUse() {
        return parts.entrySet().stream().filter(e -> !e.getKey().contains("/"))
                .mapToLong(e -> e.getValue().at()).min().orElse(Long.MAX_VALUE);
    }

    boolean read(String key, Piece piece, long now) {
        if (key.length() > 180 || piece.name().length() > 180 || piece.id().length() > 100
                || piece.held().length() > 100) return false;
        Piece old = get(key);
        if (old == null && parts.size() >= LIMIT) {
            var expendable = parts.keySet().stream().filter(k -> k.startsWith("flat/")).findFirst();
            if (expendable.isEmpty()) return false;
            forget(expendable.get());
        }
        parts.put(key, new Seen(piece, now));
        if (key.contains("/") || baseline.add(key) || old == null || old.equals(piece)) return false;
        if (piece.id().equals("UNKNOWN")) {
            if (!old.id().equals("UNKNOWN")) beforeName.put(key, old);
            return false;
        }
        Piece before = beforeName.remove(key);
        if (old.id().equals("UNKNOWN") && before != null) old = before;
        if (old.id().equals("EMPTY")) return DianaGearRead.SLOTS.contains(key)
                && DianaGearTable.DATA.containsKey(piece.id());
        return switch (key) {
            case "weapon" -> old.id().equals("DAEDALUS_AXE") && piece.id().equals("STARRED_DAEDALUS_AXE")
                    || old.blade() && piece.blade() && old.looting() < 7 && piece.looting() >= 7;
            case "cloak" -> old.id().equals("MYTHOS_CLOAK") && piece.id().equals("GOLDEN_FLEECE");
            case "griffin" -> old.id().equals("GRIFFIN;4") && piece.id().equals("GRIFFIN;5");
            default -> false;
        };
    }

    Long mythos() {
        if (!parts.keySet().containsAll(DianaGearRead.SLOTS)
                || DianaGearRead.SLOTS.stream().anyMatch(slot -> get(slot).id().equals("UNKNOWN"))) return null;
        return DianaGearRead.SLOTS.stream().map(this::get).filter(Piece::mythos).count();
    }

    void save(Tracker tracker) { tracker.setLabel(LABEL, encode()); }

    static DianaGearBook load(Tracker tracker) {
        return tracker.label(LABEL).map(DianaGearBook::decode).orElseGet(DianaGearBook::new);
    }

    String encode() {
        var buffer = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buffer)) {
            out.writeInt(parts.size());
            for (var entry : parts.entrySet()) {
                Piece p = entry.getValue().piece();
                out.writeUTF(entry.getKey());
                out.writeLong(entry.getValue().at());
                out.writeUTF(p.id());
                out.writeUTF(p.name());
                out.writeDouble(p.mf() == null ? -1 : p.mf());
                out.writeDouble(p.tracking() == null ? -1 : p.tracking());
                out.writeInt(p.tiers());
                out.writeInt(p.looting());
                out.writeInt(p.chain());
                out.writeInt(p.level());
                out.writeUTF(p.held());
            }
            var crc = new CRC32();
            crc.update(buffer.toByteArray());
            out.writeLong(crc.getValue());
            return Base64.getEncoder().encodeToString(buffer.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static DianaGearBook decode(String label) {
        if (label.length() > 256000) return new DianaGearBook();
        try {
            byte[] data = Base64.getDecoder().decode(label);
            if (data.length < 12) return new DianaGearBook();
            var crc = new CRC32();
            crc.update(data, 0, data.length - 8);
            var in = new DataInputStream(new ByteArrayInputStream(data));
            var book = new DianaGearBook();
            int n = in.readInt();
            if (n < 0 || n > LIMIT) return new DianaGearBook();
            for (int i = 0; i < n; i++) {
                String key = in.readUTF();
                long at = in.readLong();
                var piece = new Piece(in.readUTF(), in.readUTF(), stat(in), stat(in),
                        in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readUTF());
                book.parts.put(key, new Seen(piece, at));
            }
            if (in.readLong() == crc.getValue() && in.available() == 0) return book;
        } catch (IOException | IllegalArgumentException ignored) {
            // A partial or corrupt save is unknown, never an empty slot.
        }
        return new DianaGearBook();
    }

    private static Double stat(DataInputStream in) throws IOException {
        double value = in.readDouble();
        return value < 0 ? null : value;
    }
}
