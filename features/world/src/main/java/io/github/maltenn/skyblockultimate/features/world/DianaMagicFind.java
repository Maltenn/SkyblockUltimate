package io.github.maltenn.skyblockultimate.features.world;

import java.util.Arrays;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_magic_find", islands = {"hub"})
public final class DianaMagicFind implements Feature {
    private static final String PREFIX = "world.diana_magic_find.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> SCOPE = Setting.choice(PREFIX + "scope", "term", "term", "profile");
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 10).onlyIf(HUD);
    public static final Setting<Boolean> SHOW_MISSING = Setting.toggle(PREFIX + "show_missing", false).onlyIf(HUD);
    public static final Setting<Boolean> RECORD_LINE = Setting.toggle(PREFIX + "record_line", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    static final Setting<Boolean> RARE = Setting.toggle("everyday.chat_alerts.enabled", true);
    static final ValueKey<Long> LAST = ValueKey.of("diana.magic_find_last", Long.class);
    static final ValueKey<String> REWARD = ValueKey.of("diana.magic_find_last_reward", String.class);
    static final ValueKey<Long> BEST = ValueKey.of("diana.magic_find_best", Long.class);
    static final ValueKey<Double> AVERAGE = ValueKey.of("diana.magic_find_average", Double.class);
    static final ValueKey<DianaMagicCard> CARD = ValueKey.of("diana.magic_find_card", DianaMagicCard.class);
    /** True for a while after a drop; the rest of the time the card waits for the details key. */
    static final ValueKey<Boolean> RECENT = ValueKey.of("diana.magic_find_recent", Boolean.class);
    private static final long RECENT_MS = 600_000;
    static final Id DROP = Id.of("diana.magic_find_drop");

    private final Map<DianaMagicReward, DianaMagicBook> books = new EnumMap<>(DianaMagicReward.class);
    private final Map<DianaMagicReward, Long> highlights = new EnumMap<>(DianaMagicReward.class);
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource clock;
    private Subscription expiry;
    private int termYear;
    private Output<Long> last, best;
    private Output<String> reward;
    private Output<Double> average;
    private Output<DianaMagicCard> card;
    private Output<Boolean> recent;

    private record Output<T>(Values values, ValueKey<T> key, ValuePublisher<T> publisher) {
        void set(T value) {
            if (Objects.equals(values.get(key).orElse(null), value)) return;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private <T> Output<T> output(ValueKey<T> key) {
        return new Output<>(values, key, context.own(values.publish(key)));
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("diana_magic_find"));
        last = output(LAST);
        best = output(BEST);
        reward = output(REWARD);
        average = output(AVERAGE);
        card = output(CARD);
        recent = output(RECENT);
        context.own(context.service(Hud.class).add(HudWidget.builder("world.diana_magic_find").hiddenByDefault()
                .name("Diana Magic Find").placement(Placement.below(Id.of("world.diana_times"), 4))
                .happening(r -> r.get(RECENT).orElse(false))
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, DianaMagicCard.preview()).preview(RECENT, true).build()));
        context.own(triggers.listen(Id.of("drop.rare"), this::drop));
        for (var key : List.of(SkyblockValues.PROFILE, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(DianaCreatures.RITUAL, ignored -> refresh()));
        for (var setting : List.of(HUD, SCOPE, ROWS, SHOW_MISSING, RECORD_LINE, SOUND, RARE))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "magicfind", new Reset()));
        load();
    }

    /** Starts one reward over; the others keep their numbers. */
    private final class Reset implements ModCommands.Command {
        @Override
        public String run(String input) {
            var item = Arrays.stream(DianaMagicReward.values())
                    .filter(r -> ("reset " + r.key).equalsIgnoreCase(input.strip())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Use /sbu magicfind reset and a reward, like chimera"));
            books.remove(item);
            highlights.remove(item);
            tracker.removeLabel(item.key);
            refresh();
            return item.title + " starts over";
        }

        @Override
        public List<String> suggest(String typed) {
            return Arrays.stream(DianaMagicReward.values()).map(r -> "reset " + r.key).toList();
        }
    }

    private boolean active() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("hub"::equals).isPresent()
                && values.get(DianaCreatures.RITUAL).orElse(true);
    }

    private void load() {
        highlights.clear();
        books.clear();
        termYear = MythTerm.termYear(clock.instant());
        for (var item : DianaMagicReward.values()) {
            tracker.label(item.key).ifPresent(label -> {
                var book = DianaMagicBook.read(label, termYear);
                if (book.profile().order() > 0) {
                    termYear = Math.max(termYear, book.year());
                    books.put(item, book);
                    if (!label.equals(book.label())) tracker.setLabel(item.key, book.label());
                }
            });
        }
        refresh();
    }

    private void advance(Instant now) {
        termYear = Math.max(termYear, MythTerm.termYear(now));
        books.replaceAll((item, book) -> {
            var next = book.advance(termYear);
            if (next != book) tracker.setLabel(item.key, next.label());
            return next;
        });
    }

    private void drop(Map<String, Object> fields) {
        if (!active() || !settings.get(RARE) || !(fields.get("item") instanceof String name)) return;
        var item = DianaMagicReward.match(name).orElse(null);
        if (item == null) return;
        Instant now = clock.instant();
        advance(now);
        long sequence = books.values().stream().mapToLong(b -> b.profile().order()).max().orElse(0) + 1;
        var before = books.computeIfAbsent(item, ignored -> DianaMagicBook.read(null, termYear));
        boolean share = Boolean.TRUE.equals(fields.get("lootshare"));
        long count = fields.get("count") instanceof Number n ? n.longValue() : 1;
        long mf = fields.get("magic_find") instanceof Number n && n.doubleValue() == n.longValue()
                && n.longValue() > 0 && n.longValue() <= DianaMagicBook.LIMIT ? n.longValue() : -1;
        var next = before.add(now, sequence, count, mf, share);
        books.put(item, next);
        tracker.setLabel(item.key, next.label());
        tracker.setLabel("last_drop_at", Long.toString(now.toEpochMilli()));
        var old = before.profile();
        boolean record = !share && old.samples() > 0 && mf > old.best();
        var stats = next.scope(profile());
        if (record) highlights.put(item, now.toEpochMilli() + 10_000);
        publish(now.toEpochMilli());
        if (record && old.samples() >= 3 && settings.get(RECORD_LINE)) {
            var alerts = context.service(Alerts.class);
            alerts.asked(item.title + ": best Magic Find " + mf + ", was " + old.best(), 4);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
        triggers.fire(DROP, Map.of("reward", item.key, "name", item.title, "magic_find", mf,
                "best", stats.best(), "average", stats.average(), "drops", stats.drops(),
                "lootshare", share, "record", record));
    }

    private boolean profile() { return settings.get(SCOPE).equals("profile"); }

    private void refresh() {
        Instant now = clock.instant();
        advance(now);
        publish(now.toEpochMilli());
    }

    private void publish(long now) {
        if (expiry != null) expiry.close();
        expiry = null;
        highlights.values().removeIf(until -> until <= now);
        long shownUntil = tracker.label("last_drop_at").flatMap(SavedNumbers::whole).orElse(0L) + RECENT_MS;
        boolean fresh = now < shownUntil;
        if (!highlights.isEmpty() || fresh) {
            long delay = (highlights.isEmpty() ? shownUntil : Collections.min(highlights.values())) - now;
            expiry = context.scheduler().after(Math.clamp(Math.ceilDiv(delay, 50), 1, 200), this::refresh);
        }

        boolean lifetime = profile();
        var rows = new ArrayList<DianaMagicCard.Row>();
        long sum = 0, samples = 0, peak = -1, latest = 0, reading = -1;
        String key = null;
        for (var item : DianaMagicReward.values()) {
            var book = books.get(item);
            var stats = book == null ? DianaMagicBook.Stats.EMPTY : book.scope(lifetime);
            sum += stats.sum();
            samples += stats.samples();
            peak = Math.max(peak, stats.best());
            if (stats.sampleOrder() > latest) {
                latest = stats.sampleOrder();
                key = item.key;
                reading = stats.last();
            }
            if (stats.order() > 0 || settings.get(SHOW_MISSING))
                rows.add(new DianaMagicCard.Row(item, stats, highlights.containsKey(item)));
        }
        last.set(samples == 0 ? null : reading);
        reward.set(key);
        best.set(samples == 0 ? null : peak);
        average.set(samples == 0 ? null : DianaMagicBook.mean(sum, samples));
        rows.sort(Comparator.comparingLong((DianaMagicCard.Row r) -> r.stats().order()).reversed());
        boolean disabled = !settings.get(RARE);
        card.set(active() && settings.get(HUD) && (disabled || !rows.isEmpty())
                ? new DianaMagicCard(lifetime, disabled, rows.stream().limit(settings.get(ROWS)).toList()) : null);
        recent.set(fresh && active() && settings.get(HUD) ? true : null);
    }
}
