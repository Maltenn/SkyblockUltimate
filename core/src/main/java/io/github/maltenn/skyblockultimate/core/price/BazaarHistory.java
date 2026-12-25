package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Single writer on the Bazaar feed worker. Published slots are immutable and shared across revisions. */
final class BazaarHistory {
    private static final int VERSION = 2;
    private static final int FINE = 72, COARSE = 168, DAILY = 30;
    /** Instant buy, instant sell, units bought and units sold in the seven days before the sample. */
    private static final int STRIDE = 4;
    private static final int MAX_PRODUCTS = 16384;
    private static final int SAVE_SECONDS = 1800;
    private final Path file;
    private final Clock clock;
    private volatile Snapshot current = new Snapshot(Map.of(), new Slot[FINE], new Slot[COARSE], new Slot[DAILY]);
    private Instant nextSave = Instant.MIN;

    BazaarHistory(Path file, Clock clock) {
        this.file = file;
        this.clock = clock;
    }

    private record Snapshot(Map<String, Integer> ids, Slot[] fine, Slot[] coarse, Slot[] daily) {}

    private record Slot(long time, float[] values) {
        float get(int index) {
            return index < values.length ? values[index] : Float.NaN;
        }
    }

    private static float[] blank(int size) {
        float[] values = new float[STRIDE * size];
        Arrays.fill(values, Float.NaN);
        return values;
    }

    void sample(Map<String, double[]> prices, Map<String, PackedBook> books, Instant fetched) {
        long tick = Math.floorDiv(fetched.getEpochSecond(), 300);
        long hour = Math.floorDiv(tick, 12);
        Snapshot old = current;
        Slot[] fine = old.fine.clone();
        Slot[] coarse = old.coarse.clone();
        Slot[] daily = old.daily.clone();
        long day = Math.floorDiv(hour, 24);
        close(fine, coarse, 12, hour);
        close(coarse, daily, 24, day);
        expire(fine, tick + 1);
        expire(coarse, hour);
        expire(daily, day);
        Map<String, Integer> ids = new HashMap<>(old.ids);
        if (!prices.keySet().containsAll(ids.keySet())) {
            ids.entrySet().removeIf(entry -> !prices.containsKey(entry.getKey())
                    && !present(fine, entry.getValue()) && !present(coarse, entry.getValue())
                    && !present(daily, entry.getValue()));
            if (ids.size() != old.ids.size()) compact(ids, List.of(fine, coarse, daily));
        }
        for (String id : prices.keySet()) {
            if (ids.size() < MAX_PRODUCTS) ids.putIfAbsent(id, ids.size());
        }
        float[] values = blank(ids.size());
        prices.forEach((id, pair) -> {
            Integer index = ids.get(id);
            if (index == null) return;
            put(values, STRIDE * index, pair[0]);
            put(values, STRIDE * index + 1, pair[1]);
            PackedBook book = books.get(id);
            if (book == null) return;
            put(values, STRIDE * index + 2, book.buys());
            put(values, STRIDE * index + 3, book.sells());
        });
        fine[Math.floorMod(tick, FINE)] = new Slot(tick, values);
        current = new Snapshot(Map.copyOf(ids), fine, coarse, daily);
        // A closed hour goes into the first eligible save, including after a gap.
        // Further off than one wait: the PC's clock was set back meanwhile.
        if (!fetched.isBefore(nextSave) || nextSave.isAfter(fetched.plusSeconds(SAVE_SECONDS))) save(fetched);
    }

    private static void put(float[] values, int at, double value) {
        float stored = (float) value;
        if (stored > 0 && Float.isFinite(stored)) values[at] = stored;
    }

    private static boolean present(Slot[] slots, int index) {
        for (Slot slot : slots) {
            if (slot != null && (!Float.isNaN(slot.get(STRIDE * index)) || !Float.isNaN(slot.get(STRIDE * index + 1))))
                return true;
        }
        return false;
    }

    /** Only needed when a retired product's final sample rolls off. Never mutate published columns. */
    private static void compact(Map<String, Integer> ids, List<Slot[]> rings) {
        int[] previous = new int[ids.size()];
        int next = 0;
        for (var entry : ids.entrySet()) {
            previous[next] = entry.getValue();
            entry.setValue(next++);
        }
        for (Slot[] slots : rings) {
            for (int i = 0; i < slots.length; i++) {
                Slot slot = slots[i];
                if (slot == null) continue;
                float[] values = new float[STRIDE * previous.length];
                for (int j = 0; j < values.length; j++)
                    values[j] = slot.get(STRIDE * previous[j / STRIDE] + j % STRIDE);
                slots[i] = new Slot(slot.time, values);
            }
        }
    }

    private static void expire(Slot[] slots, long end) {
        for (int i = 0; i < slots.length; i++) {
            Slot slot = slots[i];
            if (slot != null && (slot.time < end - slots.length || slot.time >= end)) slots[i] = null;
        }
    }

    /** Medians of every finished period that {@code to} does not hold yet: hours from samples, days from hours. */
    private static void close(Slot[] from, Slot[] to, int factor, long now) {
        var open = new TreeSet<Long>();
        for (Slot slot : from) {
            if (slot == null) continue;
            long period = Math.floorDiv(slot.time, factor);
            Slot known = to[Math.floorMod(period, to.length)];
            if (period < now && (known == null || known.time < period)) open.add(period);
        }
        float[] work = new float[factor];
        for (long period : open) {
            int size = 0;
            for (Slot slot : from)
                if (slot != null && Math.floorDiv(slot.time, factor) == period) size = Math.max(size, slot.values.length);
            float[] medians = new float[size];
            for (int i = 0; i < size; i++) {
                int n = 0;
                for (long t = period * factor; t < (period + 1) * factor; t++) {
                    Slot slot = from[Math.floorMod(t, from.length)];
                    if (slot != null && slot.time == t && !Float.isNaN(slot.get(i))) work[n++] = slot.get(i);
                }
                Arrays.sort(work, 0, n);
                medians[i] = n == 0 ? Float.NaN : (float) (((double) work[(n - 1) / 2] + work[n / 2]) / 2);
            }
            to[Math.floorMod(period, to.length)] = new Slot(period, medians);
        }
    }

    List<PricePoint> read(String id, Duration span) {
        Snapshot view = current;
        Integer index = view.ids.get(id);
        if (index == null || !span.isPositive()) return List.of();
        boolean fine = span.compareTo(Duration.ofHours(6)) <= 0;
        boolean hourly = !fine && span.compareTo(Duration.ofDays(7)) <= 0;
        Slot[] slots = fine ? view.fine : hourly ? view.coarse : view.daily;
        int step = fine ? 300 : hourly ? 3600 : 86400;
        long end = Math.floorDiv(clock.instant().getEpochSecond(), step) + (fine ? 1 : 0);
        long count = Math.min(slots.length, Math.ceilDiv(span.getSeconds(), step));
        var result = new ArrayList<PricePoint>();
        for (long t = end - count; t < end; t++) {
            Slot slot = slots[Math.floorMod(t, slots.length)];
            if (slot == null || slot.time != t) continue;
            float buy = slot.get(index * STRIDE);
            float sell = slot.get(index * STRIDE + 1);
            if (!Float.isNaN(buy) || !Float.isNaN(sell))
                result.add(new PricePoint(Instant.ofEpochSecond(t * step), buy, sell,
                        slot.get(index * STRIDE + 2), slot.get(index * STRIDE + 3)));
        }
        return List.copyOf(result);
    }

    String status() {
        Snapshot view = current;
        long hours = Arrays.stream(view.coarse).filter(s -> s != null).count();
        return "Bazaar history: " + view.ids.size() + " products, " + hours + " h sampled";
    }

    private void save(Instant fetched) {
        nextSave = fetched.plusSeconds(SAVE_SECONDS);
        Snapshot view = current;
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(new GZIPOutputStream(bytes))) {
                out.writeInt(VERSION);
                out.writeLong(fetched.getEpochSecond());
                String[] names = new String[view.ids.size()];
                view.ids.forEach((name, index) -> names[index] = name);
                out.writeInt(names.length);
                for (String name : names) out.writeUTF(name);
                for (Slot[] slots : List.of(view.fine, view.coarse, view.daily)) {
                    for (Slot slot : slots) {
                        out.writeBoolean(slot != null);
                        if (slot == null) continue;
                        out.writeLong(slot.time);
                        for (int i = 0; i < names.length * STRIDE; i++) out.writeFloat(slot.get(i));
                    }
                }
            }
            AtomicFiles.write(file, bytes.toByteArray());
        } catch (IOException ignored) {
            // History is expendable. Keep the live prices and the in-memory samples.
        }
    }

    void load() {
        try (var in = new DataInputStream(new GZIPInputStream(Files.newInputStream(file)))) {
            int version = in.readInt();
            if (version != 1 && version != VERSION) return;
            Instant saved = Instant.ofEpochSecond(in.readLong());
            int size = in.readInt();
            if (size < 0 || size > MAX_PRODUCTS || saved.isAfter(clock.instant())) return;
            Map<String, Integer> ids = new HashMap<>();
            for (int i = 0; i < size; i++) {
                String name = in.readUTF().intern(); // as PriceTables.key
                if (name.length() > 512 || ids.put(name, i) != null) return;
            }
            Snapshot loaded = new Snapshot(Map.copyOf(ids), new Slot[FINE], new Slot[COARSE], new Slot[DAILY]);
            // Version 1 held the two prices only, without days.
            int stored = version == 1 ? 2 : STRIDE;
            for (Slot[] slots : version == 1 ? List.of(loaded.fine, loaded.coarse)
                    : List.of(loaded.fine, loaded.coarse, loaded.daily)) {
                for (int i = 0; i < slots.length; i++) {
                    if (!in.readBoolean()) continue;
                    long time = in.readLong();
                    if (Math.floorMod(time, slots.length) != i) return;
                    float[] values = blank(size);
                    for (int k = 0; k < size * stored; k++) {
                        float value = in.readFloat();
                        if (!Float.isNaN(value) && (!Float.isFinite(value) || value <= 0)) return;
                        values[k / stored * STRIDE + k % stored] = value;
                    }
                    slots[i] = new Slot(time, values);
                }
            }
            if (in.read() != -1) return; // also verifies the gzip checksum
            long tick = Math.floorDiv(clock.instant().getEpochSecond(), 300);
            long hour = Math.floorDiv(tick, 12);
            long day = Math.floorDiv(hour, 24);
            close(loaded.fine, loaded.coarse, 12, hour);
            close(loaded.coarse, loaded.daily, 24, day);
            expire(loaded.fine, tick + 1);
            expire(loaded.coarse, hour);
            expire(loaded.daily, day);
            current = loaded;
            nextSave = saved.plusSeconds(SAVE_SECONDS);
        } catch (IOException | RuntimeException ignored) {
            // Missing or unreadable local cache.
        }
    }
}
