package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.TuningReading.*;

import java.io.*;
import java.util.*;
import java.util.zip.CRC32;

final class TuningBook {
    final Map<String, Stat> stats = new TreeMap<>();
    final Set<String> approximate = new HashSet<>();
    final Map<Integer, Template> templates = new TreeMap<>();
    final Set<Integer> loads = new HashSet<>();
    int selectedSlot = -1;
    long readAt;
    boolean stale;
    OptionalLong unassigned = OptionalLong.empty();

    void invalidate() {
        stale = true;
        unassigned = OptionalLong.empty();
    }

    void apply(Reading reading, long now) {
        if (reading.unassigned().isPresent() || reading.statsMenu()) unassigned = reading.unassigned();
        if (!reading.statsMenu()) {
            if (replaced(reading.rounded())) {
                // Another template is loaded since: what was read before is not the split any more.
                stats.clear();
                approximate.clear();
                selectedSlot = -1;
            }
            if (!reading.rounded().isEmpty()) readAt = now;
            reading.rounded().forEach((key, stat) -> {
                Stat prior = stats.get(key);
                if (prior == null || stale || approximate.contains(key) || prior.bonus().isEmpty()) {
                    stats.put(key, prior == null ? stat :
                            new Stat(key, stat.name(), stat.icon(), prior.points(), stat.bonus()));
                    approximate.add(key);
                }
            });
            return;
        }
        if (!reading.stats().isEmpty()) {
            readAt = now;
            stats.clear();
            stats.putAll(reading.stats());
            approximate.clear();
            stale = false;
        }
        if (!reading.loads().isEmpty()) {
            loads.clear();
            loads.addAll(reading.loads());
            templates.clear();
            reading.templates().forEach(t -> templates.put(t.slot(), t));
            selectedSlot = -1;
        }
        for (Template template : reading.templates()) {
            if (template.selected()) selectedSlot = template.slot();
        }
    }

    /** Whether the menu lists other stats than the split read before. A rounded amount alone proves nothing. */
    private boolean replaced(Map<String, Stat> shown) {
        return !shown.isEmpty() && stats.values().stream().filter(stat -> stat.bonus().orElse(0) > 0)
                .anyMatch(stat -> !shown.containsKey(stat.key()));
    }

    OptionalLong assigned() {
        return stats.values().stream().flatMapToLong(s -> s.points().stream()).reduce(Long::sum);
    }

    OptionalDouble perPoint(String key) {
        Stat stat = stats.get(key);
        if (stat != null && !stale && !approximate.contains(key)
                && stat.points().orElse(0) > 0 && stat.bonus().orElse(0) > 0) {
            return OptionalDouble.of(stat.bonus().getAsDouble() / stat.points().getAsLong());
        }
        return switch (key) {
            case "health" -> OptionalDouble.of(5);
            case "defense" -> OptionalDouble.of(1);
            case "speed" -> OptionalDouble.of(1.5);
            default -> OptionalDouble.empty();
        };
    }

    record Change(String key, long now, long then) {}

    List<Change> diff(Template template) {
        List<Change> changes = new ArrayList<>();
        if (stale || template.lines().isEmpty()) return changes;
        Map<String, OptionalLong> target = new HashMap<>();
        for (var line : template.lines()) target.put(line.key(), line.points());
        boolean complete = target.values().stream().allMatch(OptionalLong::isPresent);
        for (Stat stat : stats.values()) {
            var next = target.getOrDefault(stat.key(), complete ? OptionalLong.of(0) : OptionalLong.empty());
            if (stat.points().isPresent() && next.isPresent() && !stat.points().equals(next)) {
                changes.add(new Change(stat.key(), stat.points().getAsLong(), next.getAsLong()));
            }
        }
        return changes;
    }

    // One versioned label. Length-prefixed strings keep icons and names independent of delimiters.
    String encode() {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(1);
            out.writeLong(readAt);
            out.writeBoolean(stale);
            out.writeLong(unassigned.orElse(-1));
            out.writeInt(selectedSlot);
            out.writeInt(stats.size());
            for (Stat stat : stats.values()) {
                out.writeUTF(stat.name());
                out.writeUTF(stat.icon());
                out.writeLong(stat.points().orElse(-1));
                out.writeDouble(stat.bonus().orElse(-1));
                out.writeBoolean(approximate.contains(stat.key()));
            }
            out.writeInt(templates.size());
            for (Template template : templates.values()) {
                out.writeInt(template.slot());
                out.writeBoolean(loads.contains(template.slot()));
                out.writeBoolean(template.selected());
                out.writeInt(template.lines().size());
                for (TemplateLine line : template.lines()) {
                    out.writeUTF(line.name());
                    out.writeLong(line.points().orElse(-1));
                }
            }
            CRC32 checksum = new CRC32();
            checksum.update(bytes.toByteArray());
            out.writeInt((int) checksum.getValue());
            return Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static OptionalLong count(DataInputStream in) throws IOException {
        long value = in.readLong();
        if (value < -1) throw new IOException("Invalid point count");
        return value == -1 ? OptionalLong.empty() : OptionalLong.of(value);
    }

    static TuningBook decode(String label) {
        if (label.isEmpty()) return new TuningBook();
        var book = new TuningBook();
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(label)))) {
            if (in.readUnsignedByte() != 1) return new TuningBook();
            book.readAt = in.readLong();
            book.stale = in.readBoolean();
            book.unassigned = count(in);
            book.selectedSlot = in.readInt();
            for (int n = in.readInt(); n > 0; n--) {
                String name = in.readUTF();
                String key = key(name);
                String icon = in.readUTF();
                var points = count(in);
                double bonus = in.readDouble();
                if (!Double.isFinite(bonus) || bonus < -1) return new TuningBook();
                book.stats.put(key, new Stat(key, name, icon, points,
                        bonus == -1 ? OptionalDouble.empty() : OptionalDouble.of(bonus)));
                if (in.readBoolean()) book.approximate.add(key);
            }
            for (int n = in.readInt(); n > 0; n--) {
                int slot = in.readInt();
                if (in.readBoolean()) book.loads.add(slot);
                boolean selected = in.readBoolean();
                List<TemplateLine> lines = new ArrayList<>();
                for (int j = in.readInt(); j > 0; j--) {
                    String name = in.readUTF();
                    lines.add(new TemplateLine(key(name), name, count(in)));
                }
                book.templates.put(slot, new Template(slot, selected, List.copyOf(lines)));
            }
            // Canonical comparison also checks the checksum, duplicate entries and trailing bytes.
            if (book.encode().equals(label)) return book;
        } catch (IOException | IllegalArgumentException ignored) {
            // Never retain part of a broken split.
        }
        return new TuningBook();
    }
}
