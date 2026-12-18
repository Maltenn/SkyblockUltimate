package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReading.*;

import java.io.*;
import java.util.*;

final class PowerStoneBook {
    record Sample(Power power, long mp) {}

    final Map<String, Sample> powers = new TreeMap<>();
    final Map<String, GuideEntry> guide = new TreeMap<>();

    List<String> apply(Reading page, long mpNow) {
        long mp = page.readMp().orElse(mpNow);
        for (Power power : page.powers()) powers.put(key(power.name()), new Sample(power, mp));
        var changes = new ArrayList<String>();
        for (GuideEntry entry : page.entries()) {
            var old = guide.put(key(entry.power()), entry);
            if (entry.learned() && old != null && !old.learned()) changes.add(entry.power());
        }
        return changes;
    }

    Set<String> learned() {
        Set<String> result = new HashSet<>();
        guide.forEach((name, entry) -> {
            if (entry.learned()) result.add(name);
        });
        return result;
    }

    // Length-prefixed UTF keeps names and icons independent of punctuation and delimiters.
    String encode() {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(1);
            out.writeInt(powers.size());
            for (Sample sample : powers.values()) {
                var p = sample.power();
                out.writeLong(sample.mp());
                out.writeUTF(p.name());
                out.writeUTF(p.tier().orElse(""));
                out.writeBoolean(p.selectable());
                out.writeBoolean(p.locked());
                out.writeInt(p.slot());
                writeStats(out, p.stats());
                writeStats(out, p.unique());
            }
            out.writeInt(guide.size());
            for (var entry : guide.values()) {
                out.writeUTF(entry.power());
                out.writeUTF(entry.stone().orElse(""));
                out.writeBoolean(entry.learned());
                out.writeUTF(entry.combat().orElse(""));
                out.writeInt(entry.slot());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    private static void writeStats(DataOutputStream out, Map<String, Stat> stats) throws IOException {
        out.writeInt(stats.size());
        for (var stat : stats.values()) {
            out.writeUTF(stat.name());
            out.writeUTF(stat.icon());
            out.writeDouble(stat.amount());
        }
    }

    private static int count(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > in.available()) throw new IOException("Invalid count");
        return n;
    }

    private static Optional<String> optional(DataInputStream in) throws IOException {
        return Optional.of(in.readUTF()).filter(s -> !s.isEmpty());
    }

    private static Map<String, Stat> readStats(DataInputStream in) throws IOException {
        Map<String, Stat> stats = new TreeMap<>();
        for (int n = count(in); n > 0; n--) {
            String name = in.readUTF();
            String key = TuningReading.key(name);
            var stat = new Stat(key, name, in.readUTF(), in.readDouble());
            if (!Double.isFinite(stat.amount())) throw new IOException("Invalid stat");
            stats.put(key, stat);
        }
        return stats;
    }

    static PowerStoneBook decode(String text) {
        var book = new PowerStoneBook();
        if (text == null || text.isEmpty()) return book;
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(text)))) {
            if (in.readUnsignedByte() != 1) return book;
            for (int n = count(in); n > 0; n--) {
                long mp = in.readLong();
                String name = in.readUTF();
                var tier = optional(in);
                boolean selectable = in.readBoolean();
                boolean locked = in.readBoolean();
                int slot = in.readInt();
                var power = new Power(name, tier, readStats(in), readStats(in), selectable, locked, slot);
                book.powers.put(key(name), new Sample(power, mp));
            }
            for (int n = count(in); n > 0; n--) {
                var entry = new GuideEntry(in.readUTF(), optional(in), in.readBoolean(), optional(in), in.readInt());
                book.guide.put(key(entry.power()), entry);
            }
            if (in.available() != 0) return new PowerStoneBook();
            return book;
        } catch (IOException | IllegalArgumentException ignored) {
            return new PowerStoneBook();
        }
    }
}
