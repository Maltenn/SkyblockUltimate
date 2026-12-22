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
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Single writer on the Bazaar feed worker. Published slots are immutable and shared across revisions. */
final class BazaarHistory {
    private static final int VERSION = 1;
    private static final int FINE = 72, COARSE = 168;
    private static final int MAX_PRODUCTS = 16384;
    private final Path file;
    private final Clock clock;
    private volatile Snapshot current = new Snapshot(Map.of(), new Slot[FINE], new Slot[COARSE]);
    private Instant nextSave = Instant.MIN;

    BazaarHistory(Path file, Clock clock) {
        this.file = file;
        this.clock = clock;
    }

    private record Snapshot(Map<String, Integer> ids, Slot[] fine, Slot[] coarse) {}

    private record Slot(long time, float[] values) {
        float get(int index) {
            return index < values.length ? values[index] : Float.NaN;
        }
    }

    private static float[] blank(int size) {
        float[] values = new float[2 * size];
        Arrays.fill(values, Float.NaN);
        return values;
    }

    void sample(Map<String, double[]> prices, Instant fetched) {
        long tick = Math.floorDiv(fetched.getEpochSecond(), 300);
        long hour = Math.floorDiv(tick, 12);
        Snapshot old = current;
        Slot[] fine = old.fine.clone();
        Slot[] coarse = old.coarse.clone();
        closeHour(old, coarse, hour);
        expire(fine, tick + 1);
        expire(coarse, hour);
        Map<String, Integer> ids = new HashMap<>(old.ids);
        if (!prices.keySet().containsAll(ids.keySet())) {
            ids.entrySet().removeIf(entry -> !prices.containsKey(entry.getKey())
                    && !present(fine, entry.getValue()) && !present(coarse, entry.getValue()));
            if (ids.size() != old.ids.size()) compact(ids, fine, coarse);
        }
        for (String id : prices.keySet()) {
            if (ids.size() < MAX_PRODUCTS) ids.putIfAbsent(id, ids.size());
        }
        float[] values = blank(ids.size());
        prices.forEach((id, pair) -> {
            Integer index = ids.get(id);
            if (index == null) return;
            for (int side = 0; side < 2; side++) {
                float price = (float) pair[side];
                if (price > 0 && Float.isFinite(price)) values[2 * index + side] = price;
            }
        });
        fine[Math.floorMod(tick, FINE)] = new Slot(tick, values);
        current = new Snapshot(Map.copyOf(ids), fine, coarse);
        // A closed hour goes into the first eligible save, including after a gap.
        if (!fetched.isBefore(nextSave)) save(fetched);
    }

    private static boolean present(Slot[] slots, int index) {
        for (Slot slot : slots) {
            if (slot != null && (!Float.isNaN(slot.get(2 * index)) || !Float.isNaN(slot.get(2 * index + 1))))
                return true;
        }
        return false;
    }

    /** Only needed when a retired product's final sample rolls off. Never mutate published columns. */
    private static void compact(Map<String, Integer> ids, Slot[] fine, Slot[] coarse) {
        int[] previous = new int[ids.size()];
        int next = 0;
        for (var entry : ids.entrySet()) {
            previous[next] = entry.getValue();
            entry.setValue(next++);
        }
        for (Slot[] slots : List.of(fine, coarse)) {
            for (int i = 0; i < slots.length; i++) {
                Slot slot = slots[i];
                if (slot == null) continue;
                float[] values = new float[2 * previous.length];
                for (int j = 0; j < previous.length; j++) {
                    values[2 * j] = slot.get(2 * previous[j]);
                    values[2 * j + 1] = slot.get(2 * previous[j] + 1);
                }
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

    private static void closeHour(Snapshot old, Slot[] coarse, long hour) {
        long last = Long.MIN_VALUE;
        for (Slot slot : old.fine) {
            if (slot != null) last = Math.max(last, Math.floorDiv(slot.time, 12));
        }
        if (last >= hour || last < hour - COARSE) return;
        float[] medians = blank(old.ids.size());
        float[] work = new float[12];
        for (int i = 0; i < medians.length; i++) {
            int n = 0;
            for (long tick = last * 12; tick < last * 12 + 12; tick++) {
                Slot slot = old.fine[Math.floorMod(tick, FINE)];
                if (slot != null && slot.time == tick && !Float.isNaN(slot.get(i))) work[n++] = slot.get(i);
            }
            if (n == 0) continue;
            Arrays.sort(work, 0, n);
            medians[i] = (float) (((double) work[(n - 1) / 2] + work[n / 2]) / 2);
        }
        coarse[Math.floorMod(last, COARSE)] = new Slot(last, medians);
    }

    List<PricePoint> read(String id, Duration span) {
        Snapshot view = current;
        Integer index = view.ids.get(id);
        if (index == null || !span.isPositive()) return List.of();
        boolean fine = span.compareTo(Duration.ofHours(6)) <= 0;
        Slot[] slots = fine ? view.fine : view.coarse;
        int step = fine ? 300 : 3600;
        long end = Math.floorDiv(clock.instant().getEpochSecond(), step) + (fine ? 1 : 0);
        long count = Math.min(slots.length, Math.ceilDiv(span.getSeconds(), step));
        var result = new ArrayList<PricePoint>();
        for (long t = end - count; t < end; t++) {
            Slot slot = slots[Math.floorMod(t, slots.length)];
            if (slot == null || slot.time != t) continue;
            float buy = slot.get(index * 2);
            float sell = slot.get(index * 2 + 1);
            if (!Float.isNaN(buy) || !Float.isNaN(sell))
                result.add(new PricePoint(Instant.ofEpochSecond(t * step), buy, sell));
        }
        return List.copyOf(result);
    }

    String status() {
        Snapshot view = current;
        long hours = Arrays.stream(view.coarse).filter(s -> s != null).count();
        return "Bazaar history: " + view.ids.size() + " products, " + hours + " h sampled";
    }

    private void save(Instant fetched) {
        nextSave = fetched.plusSeconds(1800);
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
                for (Slot[] slots : List.of(view.fine, view.coarse)) {
                    for (Slot slot : slots) {
                        out.writeBoolean(slot != null);
                        if (slot == null) continue;
                        out.writeLong(slot.time);
                        for (int i = 0; i < names.length * 2; i++) out.writeFloat(slot.get(i));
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
            if (in.readInt() != VERSION) return;
            Instant saved = Instant.ofEpochSecond(in.readLong());
            int size = in.readInt();
            if (size < 0 || size > MAX_PRODUCTS || saved.isAfter(clock.instant())) return;
            Map<String, Integer> ids = new HashMap<>();
            for (int i = 0; i < size; i++) {
                String name = in.readUTF();
                if (name.length() > 512 || ids.put(name, i) != null) return;
            }
            Snapshot loaded = new Snapshot(Map.copyOf(ids), new Slot[FINE], new Slot[COARSE]);
            for (Slot[] slots : List.of(loaded.fine, loaded.coarse)) {
                for (int i = 0; i < slots.length; i++) {
                    if (!in.readBoolean()) continue;
                    long time = in.readLong();
                    if (Math.floorMod(time, slots.length) != i) return;
                    float[] values = blank(size);
                    for (int k = 0; k < values.length; k++) {
                        float value = in.readFloat();
                        if (!Float.isNaN(value) && (!Float.isFinite(value) || value <= 0)) return;
                        values[k] = value;
                    }
                    slots[i] = new Slot(time, values);
                }
            }
            if (in.read() != -1) return; // also verifies the gzip checksum
            long tick = Math.floorDiv(clock.instant().getEpochSecond(), 300);
            long hour = Math.floorDiv(tick, 12);
            closeHour(loaded, loaded.coarse, hour);
            expire(loaded.fine, tick + 1);
            expire(loaded.coarse, hour);
            current = loaded;
            nextSave = saved.plusSeconds(1800);
        } catch (IOException | RuntimeException ignored) {
            // Missing or unreadable local cache.
        }
    }
}
