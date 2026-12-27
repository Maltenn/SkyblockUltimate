package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the saved copy of the Hunting Box current while the Hunting Box feature is switched off: the attribute
 * levels, fusions and shard goals count from that copy. It shows nothing. While that feature runs it reads and saves
 * by itself and only hands its count of sent shards over.
 */
final class BoxKeeper implements Feature {
    static final SharedReading<BoxKeeper> SHARED = new SharedReading<>(BoxKeeper::new);
    static final Id TRACKER = Id.of("foraging.hunting_box");

    private final BoxReading reader = new BoxReading(TextPattern::compiled);
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource clock;
    private ValuePublisher<Long> pending;
    private Set<String> saved = Set.of();
    private BoxBook book = new BoxBook();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        pending = context.own(values.publish(HuntingBox.SENT_PENDING));
        Scheduler scheduler = context.scheduler();
        var state = context.service(SkyblockState.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            pending.clear();
            if (id.isEmpty()) return;
            load();
            // The feature takes the open menu itself, if it is on: by then it has.
            scheduler.after(1, () -> state.menu().ifPresent(this::menu));
        }));
        if (profile()) load();
        scheduler.after(1, () -> state.menu().ifPresent(this::menu));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), ShardLines.SENT,
                match -> ShardLines.read(ShardLines.Source.SENT, match).ifPresent(this::sent)));
    }

    /** What the feature counts as sent since its last look at the box. */
    void pending(long shards) { pending.set(shards); }

    private boolean profile() { return values.get(SkyblockValues.PROFILE_ID).isPresent(); }

    /** The feature knows its shards, also when there are none, as soon as it knows the profile. */
    private boolean needed() { return profile() && values.get(HuntingBox.SHARDS).isEmpty(); }

    private void load() {
        var keys = new HashSet<String>();
        book = BoxBook.decode(key -> {
            keys.add(key);
            return tracker.label(key);
        }, book);
        saved = keys;
        pending.set(book.pending());
    }

    private void menu(Menu menu) {
        if (menu.items().isEmpty() || !needed()) return;
        reader.read(menu).ifPresent(page -> {
            long now = clock.millis();
            load();
            book.merge(page, now);
            save();
            triggers.fire(HuntingBox.READ, Map.of("page", (long) page.page(), "pages", (long) page.pages(),
                    "complete", book.coverage(now).complete()));
        });
    }

    private void sent(ShardLines.Gain gain) {
        if (!needed()) return;
        load();
        book.sent(ShardIds.productId(gain.name()), gain.name(), gain.count(), clock.millis());
        save();
    }

    private void save() {
        saved = book.save(tracker, saved);
        pending.set(book.pending());
    }
}
