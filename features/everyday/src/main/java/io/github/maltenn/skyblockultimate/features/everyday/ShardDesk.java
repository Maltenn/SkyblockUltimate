package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Shards go straight into the Hunting Box, so only chat tells of them. Each line waits half a second: a shard that
 * reached the inventory as well is counted there already. A fusion makes a shard out of others and is no find.
 */
final class ShardDesk {
    private static final long WAIT_MS = 500, BESIDE_MS = 2500;

    /** @param sent moved from the inventory into the box, so it undoes a loss and is no gain */
    record Gain(String key, String name, long count, boolean sent) {}

    private record Due(long at, Gain gain) {}
    private record Held(long at, long count) {}

    private final InstantSource clock;
    private final List<Due> due = new ArrayList<>();
    private final Map<String, Held> held = new HashMap<>();

    ShardDesk(InstantSource clock) {
        this.clock = clock;
    }

    void listen(ChatPatterns chat, Id owner, Consumer<Subscription> own) {
        for (var source : ShardLines.Source.values()) {
            if (source == ShardLines.Source.FUSION) continue;
            own.accept(chat.on(owner, source.pattern(), match -> ShardLines.read(source, match).ifPresent(gain ->
                    due.add(new Due(clock.millis(), new Gain(ProductNames.shard(gain.name()), gain.name() + " Shard",
                            gain.count(), source == ShardLines.Source.SENT))))));
        }
    }

    /** An item that came into the inventory. */
    void inventory(String key, long count) {
        if (count <= 0 || !key.startsWith("SHARD_")) return;
        long now = clock.millis();
        held.values().removeIf(h -> now - h.at > BESIDE_MS);
        held.merge(key, new Held(now, count), (a, b) -> new Held(now, a.count + b.count));
    }

    /** What chat said a moment ago and the inventory did not show. */
    List<Gain> take() {
        if (due.isEmpty()) return List.of();
        long now = clock.millis();
        var out = new ArrayList<Gain>();
        while (!due.isEmpty() && now - due.getFirst().at >= WAIT_MS) {
            Due next = due.removeFirst();
            Gain gain = next.gain;
            Held beside = held.get(gain.key);
            if (!gain.sent && beside != null && Math.abs(beside.at - next.at) <= BESIDE_MS) {
                long twice = Math.min(gain.count, beside.count);
                if (twice == beside.count) held.remove(gain.key);
                else held.put(gain.key, new Held(beside.at, beside.count - twice));
                if (twice == gain.count) continue;
                gain = new Gain(gain.key, gain.name, gain.count - twice, false);
            }
            out.add(gain);
        }
        return out;
    }
}
