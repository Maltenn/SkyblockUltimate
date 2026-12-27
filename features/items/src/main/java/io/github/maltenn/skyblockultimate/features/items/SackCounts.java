package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedListener;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Counts what lies in the sacks, saves it per profile and publishes {@link SackStock#STOCK}. Some thirty features of
 * all areas ask that value what the player owns, so the counting does not end with {@link SackContents}: every
 * feature about sacks joins {@link #READING}. Sack contents shows and says what it means, as long as it is on.
 */
final class SackCounts implements Feature {
    static final SharedReading<SackCounts> READING = new SharedReading<>(SackCounts::new);
    static final SharedListener<Listener> CONTENTS = new SharedListener<>();
    static final Id FORGET = Id.of("items.sacks_forget");
    /** Named after the feature that first kept the counts. */
    static final Id TRACKER = Id.of("items.sack_contents");

    interface Listener {
        /** The profile is not known, or its counts were forgotten. */
        void reset();

        /** Called for a new profile and after every change. */
        void changed(SackCounts counts);

        /** An open sack was read. */
        void read(SackReading.Reading reading);

        /** These entries were not full before this summary. */
        void filled(Set<String> keys, long now);
    }

    /** What this session of the profile counted, across warps. */
    private static final class Kept {
        private SackBook book;
    }

    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private static final TitleMatch SACK_TITLE = new TitleMatch(SackContentPatterns.SACK);

    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Scheduler scheduler;
    private SkyblockState state;
    private Prices prices;
    private ValuePublisher<SackStock> stock;
    private SackStock previousStock;
    private TextMatch summary;
    private String profile;
    private SackBook book = new SackBook();
    private final List<SackMessage.Early> early = new ArrayList<>();
    /** A sack was open before the profile was known. */
    private boolean skipped;

    private SackCounts() {}

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        state = context.service(SkyblockState.class);
        prices = context.service(Prices.class);
        stock = context.own(values.publish(SackStock.STOCK));
        context.own(context.service(Triggers.class).listen(FORGET, ignored -> forget()));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::identify, this::reset)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SackPatterns.SUMMARY, m -> summary = m));
        context.on(ChatReceived.class, this::receive);
        context.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        state.menu().ifPresent(this::menu);
    }

    /** Null until it is known. */
    String profile() {
        return profile;
    }

    SackBook book() {
        return book;
    }

    private void tell(Consumer<Listener> news) {
        CONTENTS.of(values).ifPresent(news);
    }

    private void reset() {
        profile = null;
        summary = null;
        early.clear();
        stock.clear();
        previousStock = null;
        book = new SackBook();
        tell(Listener::reset);
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        var waiting = List.copyOf(early);
        reset();
        profile = id;
        var kept = KEPT.of(values, id);
        if (kept.book != null) book.unaccounted = kept.book.unaccounted;
        kept.book = book;
        SackCodec.decodeMeta(tracker.label("sacks").orElse(""), tracker.label("meta").orElse("0")).ifPresent(meta -> {
            book.lastUnaccountedMillis = meta.lastUnaccountedMillis();
            for (String slug : meta.slugs()) {
                tracker.label("sack." + slug).flatMap(text -> SackCodec.decode(slug, text))
                        .ifPresent(saved -> book.restore(slug, saved.sack(), saved.entries()));
            }
        });
        changed();
        if (waiting.isEmpty() && !skipped) return;
        // Pinned sacks and Sack watch start from the saved counts and add these themselves, so save a tick later.
        scheduler.after(1, () -> {
            if (!id.equals(profile)) return;
            for (var one : waiting) apply(one.summary(), one.hover(), one.millis());
            if (skipped) state.menu().ifPresent(this::menu);
        });
    }

    private void forget() {
        if (profile == null) return;
        for (String slug : tracker.label("sacks").orElse("").split(",")) tracker.removeLabel("sack." + slug);
        tracker.removeLabel("sacks");
        tracker.removeLabel("meta");
        String id = profile;
        KEPT.of(values, id).book = null;
        reset();
        identify(id);
    }

    private void save() {
        var index = book.index();
        var meta = SackCodec.encodeMeta(index.keySet(), book.lastUnaccountedMillis);
        for (String slug : tracker.label("sacks").orElse("").split(",")) {
            if (!slug.isEmpty() && !index.containsKey(slug)) tracker.removeLabel("sack." + slug);
        }
        var grouped = book.bySack();
        index.forEach((slug, sack) -> label("sack." + slug,
                SackCodec.encode(slug, sack, grouped.getOrDefault(slug, List.of()))));
        label("sacks", meta.index());
        label("meta", meta.timestamp());
        changed();
    }

    private void label(String key, String text) {
        if (tracker.label(key).filter(text::equals).isEmpty()) tracker.setLabel(key, text);
    }

    private void changed() {
        var index = book.index();
        var snapshot = new SackStock(book.entries("", "name", Map.of()).stream().map(e -> new SackStock.Entry(
                e.name(), e.id(), e.amount(), !e.approx() && !book.inDoubt(e)
                && e.certainty() != SackBook.Certainty.LOWER_BOUND, index.get(e.slug()).readMillis(), index.get(e.slug()).name()))
                .sorted(Comparator.comparing(SackStock.Entry::name)).toList());
        if (!snapshot.equals(previousStock)) {
            previousStock = snapshot;
            if (snapshot.entries().isEmpty()) stock.clear();
            else stock.set(snapshot);
        }
        tell(listener -> listener.changed(this));
    }

    private void menu(Menu menu) {
        boolean inside = menu != null && SACK_TITLE.test(menu.title());
        skipped = inside && profile == null;
        if (!inside || skipped) return;
        SackReading.read(menu, prices::idForName).ifPresent(reading -> {
            book.apply(reading, clock.millis());
            save();
            tell(listener -> listener.read(reading));
        });
    }

    private void receive(ChatReceived event) {
        TextMatch match = summary;
        summary = null;
        if (match == null || !match.text().equals(event.text())) return;
        if (profile == null) early.add(new SackMessage.Early(match, event.hover(), clock.millis()));
        else apply(match, event.hover(), clock.millis());
    }

    private void apply(TextMatch match, List<String> hover, long now) {
        var rows = SackMessage.readable(hover) ? hover : List.<String>of();
        var changes = book.apply(SackMessage.parse(match, rows, prices, "market"), now);
        save();
        if (!changes.crossed().isEmpty()) tell(listener -> listener.filled(changes.crossed(), now));
    }
}
