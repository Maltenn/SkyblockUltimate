package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.*;

@Internal
public final class DisplayMaskRegistry implements DisplayMasks {
    private final ClientThread thread;
    private final ErrorSink errors;
    private final Map<Object, Entry> owners = new LinkedHashMap<>();
    private final LinkedHashMap<Object, Blocks> switches = new LinkedHashMap<>();
    private final Set<Id> reported = new HashSet<>();
    private final EnumMap<Surface, LinkedHashMap<String, List<Mask>>> cache = new EnumMap<>(Surface.class);
    private final EnumMap<Surface, Long> counts = new EnumMap<>(Surface.class);
    private volatile boolean empty = true;
    private volatile Blocks blocks = Blocks.NONE;
    private Runnable refresh = () -> {};
    private long total;

    private record Entry(Id owner, Masker masker) {}

    public DisplayMaskRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
        for (Surface surface : Surface.values()) {
            cache.put(surface, new LinkedHashMap<>());
            counts.put(surface, 0L);
        }
    }

    public void onRefresh(Runnable action) {
        refresh = action;
    }

    @Override
    public Subscription add(Id owner, Masker masker) {
        thread.check("DisplayMasks.add");
        Object key = new Object();
        owners.put(key, new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(masker)));
        empty = false;
        invalidate();
        return () -> {
            if (owners.remove(key) != null) {
                empty = owners.isEmpty();
                invalidate();
            }
        };
    }

    @Override
    public Subscription block(Id owner, Blocks value) {
        thread.check("DisplayMasks.block");
        if (!switches.isEmpty() && !blocks.equals(value))
            report(owner, new IllegalArgumentException("Conflicting display switches"));
        Object key = new Object();
        switches.put(key, Objects.requireNonNull(value));
        blocks = value;
        return () -> {
            if (switches.remove(key) == null) return;
            blocks = switches.isEmpty() ? Blocks.NONE : switches.lastEntry().getValue();
        };
    }

    public Blocks blocks() { return blocks; }
    public boolean isEmpty() { return empty; }

    @Override
    public long masked() { return total; }

    @Override
    public void invalidate() {
        for (var map : cache.values()) map.clear();
        refresh.run();
    }

    private void report(Id owner, Throwable error) {
        if (reported.add(owner)) errors.report(owner, "display mask", error);
    }

    public List<Mask> masks(Surface surface, String line) {
        if (empty) return List.of();
        var lines = cache.get(surface);
        var hit = lines.get(line);
        if (hit != null) return hit;
        List<Mask> merged = new ArrayList<>();
        for (var entry : List.copyOf(owners.values())) {
            int before = merged.size();
            try {
                for (Mask mask : entry.masker().masks(surface, line)) {
                    if (merged.size() == 16) {
                        report(entry.owner(), new IllegalArgumentException("Too many masks"));
                        break;
                    }
                    boolean valid = mask.end() <= line.length();
                    for (Mask previous : merged)
                        if (mask.start() < previous.end() && previous.start() < mask.end()) valid = false;
                    if (valid) merged.add(mask);
                    else report(entry.owner(), new IllegalArgumentException("Invalid or overlapping mask"));
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                merged.subList(before, merged.size()).clear();
                report(entry.owner(), e);
            }
        }
        if (!merged.isEmpty()) {
            merged.sort(Comparator.comparingInt(Mask::start));
            counts.merge(surface, 1L, Long::sum);
            total++;
        }
        var result = List.copyOf(merged);
        if (lines.size() >= (surface == Surface.CHAT ? 16 : 64)) lines.pollFirstEntry();
        lines.put(line, result);
        return result;
    }

    public String status() {
        return owners.values().stream().map(Entry::owner).toList() + " " + counts;
    }
}
