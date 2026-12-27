package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines.Gain;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines.Source;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Says that a shard was caught or sent while the shard tracker is switched off, for those who only need the
 * catch: the Safari checklist and visits, the critter counts. It counts and saves nothing. While the tracker
 * runs it is silent, because the tracker says the same with its counts.
 */
final class ShardCatches implements Feature {
    static final SharedReading<ShardCatches> SHARED = new SharedReading<>(ShardCatches::new);
    static final Id GAINED = Id.of("foraging.shard_gained");
    static final Id SENT = Id.of("foraging.shard_sent");

    /** Only here to drop the second line about one catch. */
    private final ShardBook book = new ShardBook();
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Prices prices;
    private Triggers triggers;
    private InstantSource clock;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_shards"));
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        var chat = context.service(ChatPatterns.class);
        for (Source source : Source.values()) {
            var enabled = ShardTracker.enabled(source);
            context.own(chat.on(context.featureId(), source.pattern(), match -> {
                // The tracker always knows its session while it runs, also one of zero shards.
                if (values.get(ShardTracker.SESSION).isEmpty() && settings.get(enabled)) {
                    ShardLines.read(source, match).ifPresent(this::accept);
                }
            }));
        }
    }

    private void accept(Gain gain) {
        if (ShardTracker.ignored(settings, gain) || !book.add(gain, clock.millis())) return;
        String id = ShardIds.productId(gain.name());
        if (gain.source() == Source.SENT) {
            triggers.fire(SENT, sent(gain, id));
            return;
        }
        long count = gain.count();
        long value = SellSource.shard(prices, id, SellSource.of(settings, ShardTracker.PRICE_SOURCE, prices))
                .stream().mapToLong(each -> Math.round(count * each)).findFirst().orElse(-1);
        boolean known = ("," + tracker.label("known").orElse("") + ",").contains("," + id + ",")
                || book.entries().stream().anyMatch(entry -> entry.id().equals(id) && entry.events() > 1);
        triggers.fire(GAINED, gained(gain, id, value, tracker, !known));
    }

    static Map<String, Object> sent(Gain gain, String id) {
        return Map.of("name", gain.name(), "id", id, "count", (long) gain.count());
    }

    static Map<String, Object> gained(Gain gain, String id, long value, Tracker tracker, boolean first) {
        String counter = "n_" + id.toLowerCase(Locale.ROOT);
        Map<String, Object> fields = new HashMap<>(Map.of("name", gain.name(), "id", id,
                "count", (long) gain.count(), "source", gain.source().id(), "value", value,
                "session_count", (long) tracker.session(counter),
                "total", (long) tracker.total(counter), "first_ever", first));
        if (!gain.by().isEmpty()) fields.put("by", gain.by());
        return fields;
    }
}
