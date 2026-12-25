package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryShifted;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.WatchBook.Gain;
import io.github.maltenn.skyblockultimate.features.items.WatchBook.Notice;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

@RegisterFeature(id = "items.sack_watch")
public final class SackWatch implements Feature {
    private static final String ID = "items.sack_watch";
    private static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", true);
    public static final Setting<String> ITEMS = Setting.text(ID + ".items", "");
    public static final Setting<String> ALERT = Setting.choice(ID + ".alert", "toast", "toast", "line", "chat", "off");
    public static final Setting<String> SOUND = Setting.choice(ID + ".sound", "ping", "ping", "off", "bell", "rare").onlyIfNot(ALERT, "off");
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(ID + ".cooldown_seconds", 60, 0, 900);
    public static final Setting<Long> MIN_GAIN = Setting.wholeNumber(ID + ".min_gain", 1, 1, 1_000_000);
    public static final Setting<Long> WINDOW = Setting.wholeNumber(ID + ".window_minutes", 10, 1, 60);

    static final ValueKey<String> LAST = ValueKey.of(ID + "_last", String.class);
    static final ValueKey<String> TEXT = ValueKey.of(ID + "_text", String.class);
    static final ValueKey<Long> SESSION = ValueKey.of(ID + "_session", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of(ID + "_count", Long.class);
    static final ValueKey<Long> ERRORS = ValueKey.of(ID + "_errors", Long.class);
    static final ValueKey<Long> UNSEEN = ValueKey.of(ID + "_unseen", Long.class);

    private ValuePublisher<String> last, text;
    private ValuePublisher<Long> session, count, errors, unseen;
    private Settings settings;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Scheduler scheduler;
    private Tracker saved;
    private SkyblockState state;
    private String profile, island;
    private TextMatch summary;
    private WatchList list;
    private WatchBook.Options options;
    private SackBook mirror = new SackBook();
    /** Session gains and alert cooldowns of one profile, across warps. */
    private static final class Kept {
        private final WatchBook watches = new WatchBook();
        private long missed, nextGain;
        private String island;
        /** The counts go on here while Sack contents is off and saves none. */
        private SackBook mirror;

        private void clear() {
            watches.reset();
            missed = nextGain = 0;
            mirror = null;
        }
    }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept = new Kept();
    private Values values;
    private final Map<String, Notice> pending = new LinkedHashMap<>();
    private boolean scheduled;
    private OneVoice voice;
    private final HandInserts hand = new HandInserts();
    /** Summaries that came while a sack was open: what the player put in is known once it closes. */
    private record Held(List<Gain> rows, boolean uncertain) {}
    private final List<Held> held = new ArrayList<>();
    private final List<SackMessage.Early> early = new ArrayList<>();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        voice = OneVoice.of(context);
        state = context.service(SkyblockState.class);
        saved = context.service(Trackers.class).tracker(Id.of("items.sack_contents"));
        values = context.service(Values.class);
        last = context.own(values.publish(LAST));
        text = context.own(values.publish(TEXT));
        session = context.own(values.publish(SESSION));
        count = context.own(values.publish(COUNT));
        errors = context.own(values.publish(ERRORS));
        unseen = context.own(values.publish(UNSEEN));

        configure();
        context.own(settings.onChange(ITEMS, ignored -> configure()));
        for (var setting : List.of(COOLDOWN, MIN_GAIN, WINDOW)) {
            context.own(settings.onChange(setting, ignored -> updateOptions()));
        }
        settings.get(ALERT);
        settings.get(SOUND);
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset(null);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::identify, () -> reset(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(values.observe(SkyblockValues.ISLAND, id -> location(id.orElse(null))));
        location(values.get(SkyblockValues.ISLAND).orElse(null));
        context.own(() -> {
            if (!settings.get(ENABLED)) KEPT.of(values).clear();
        });
        context.own(triggers.listen(Id.of("items.sacks_forget"), ignored -> {
            kept.mirror = mirror = new SackBook();
            pending.clear();
            publish();
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SackPatterns.SUMMARY, m -> summary = m));
        context.on(ChatReceived.class, this::receive);
        context.on(MenuChanged.class, e -> e.menu().ifPresentOrElse(menu -> {
            hand.opened(sack(menu));
            menu(menu);
        }, () -> {
            // The inventory is compared one tick after the screen is gone.
            if (hand.closed()) scheduler.after(2, () -> {
                hand.settle();
                release();
            });
        }));
        context.on(InventoryShifted.class, e -> hand.shifted(e.net(), clock.millis()));
        scheduler.every(20, () -> {
            if (profile == null || list.entries().isEmpty()) return;
            long now = clock.millis();
            // Between summaries the rate can change only when a sample leaves the window.
            if (kept.watches.due(now)) {
                var stalls = kept.watches.tick(now);
                publish();
                queue(stalls);
            }
            if (!scheduled && !pending.isEmpty()) flush();
        });
    }

    private void location(String current) {
        island = current;
        moved();
        pending.values().removeIf(n -> n.floor() > 0);
    }

    private void moved() {
        kept.watches.active(island != null);
        if (island == null || island.equals(kept.island)) return;
        kept.island = island;
        kept.watches.islandChanged();
        publish();
    }

    private void configure() {
        boolean wasEmpty = list == null || list.entries().isEmpty();
        list = WatchList.parse(settings.get(ITEMS));
        pending.values().removeIf(n -> list.resolve(n.item().id(), n.item().name()) == null);
        last.clear();
        if (list.entries().isEmpty()) {
            kept.clear();
            reset(profile);
        }
        updateOptions();
        if (wasEmpty && !list.entries().isEmpty() && profile != null) restore();
    }

    private void updateOptions() {
        options = new WatchBook.Options(settings.get(COOLDOWN), settings.get(MIN_GAIN), settings.get(WINDOW));
        kept.watches.configure(list, options);
        if (profile != null) queue(kept.watches.tick(clock.millis()));
        publish();
    }

    private void reset(String id) {
        profile = id;
        summary = null;
        early.clear();
        kept = id == null ? new Kept() : KEPT.of(values, id);
        if (options != null) kept.watches.configure(list, options);
        moved();
        mirror = new SackBook();
        pending.clear();
        held.clear();
        hand.clear();
        last.clear();
        publish();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        var waiting = List.copyOf(early);
        reset(id);
        if (list.entries().isEmpty()) return;
        restore();
        for (var one : waiting) apply(one.summary(), one.hover(), one.millis());
    }

    private void restore() {
        if (kept.mirror != null && !settings.get(SackBook.SAVED)) mirror = kept.mirror;
        else load();
        kept.mirror = mirror;
        state.menu().ifPresent(this::menu);
        publish();
    }

    private void load() {
        SackCodec.decodeMeta(saved.label("sacks").orElse(""), saved.label("meta").orElse("0")).ifPresent(meta -> {
            for (String slug : meta.slugs()) {
                saved.label("sack." + slug).flatMap(s -> SackCodec.decode(slug, s))
                        .ifPresent(data -> mirror.restore(slug, data.sack(), data.entries()));
            }
            mirror.lastUnaccountedMillis = meta.lastUnaccountedMillis();
        });
    }

    private void menu(Menu menu) {
        if (profile == null || list.entries().isEmpty()) return;
        SackReading.read(menu, prices::idForName).ifPresent(reading -> {
            mirror.apply(reading, clock.millis());
            publish();
        });
    }

    private Gain reading(String name, String id, long delta) {
        var entry = mirror.find(id).or(() -> mirror.findName(name)).orElse(null);
        if (entry == null) return new Gain(name, id, delta, -1, "");
        String prefix = mirror.inDoubt(entry) ? "~"
                : entry.certainty() == SackBook.Certainty.LOWER_BOUND ? "+" : "";
        return new Gain(name, id, delta, entry.amount(), prefix);
    }

    private void receive(ChatReceived event) {
        TextMatch match = summary;
        summary = null;
        if (list.entries().isEmpty() || match == null || !match.text().equals(event.text())) return;
        if (profile == null) early.add(new SackMessage.Early(match, event.hover(), clock.millis()));
        else apply(match, event.hover(), clock.millis());
    }

    private void apply(TextMatch match, List<String> lines, long now) {
        var hover = SackMessage.readable(lines) ? lines : List.<String>of();
        var message = SackMessage.parse(match, hover, prices, "market");
        mirror.apply(message, now);
        var rows = message.rows().stream().map(r -> reading(r.name(), r.id(), r.delta())).toList();
        held.add(new Held(rows, hover.isEmpty() || message.moreAdded() > 0 || message.moreRemoved() > 0));
        if (!hand.busy()) release();
    }

    private static boolean sack(Menu menu) {
        return menu.title().equals("Sacks") || menu.title().equals("Sack of Sacks")
                || SackContentPatterns.SACK.compiled().matcher(menu.title()).matches();
    }

    private void release() {
        if (hand.busy()) return;
        var ready = List.copyOf(held);
        held.clear();
        ready.forEach(this::count);
    }

    private void count(Held summary) {
        var result = kept.watches.onSummary(summary.rows(), clock.millis(), options, summary.uncertain(), hand);
        if (result.uncertain()) kept.missed++;
        publish();
        for (var change : result.gains()) {
            Gain g = change.item();
            if (g.delta() > 0) triggers.fire(Id.of(ID + "_gain"), Map.of("item", g.name(), "item_id", g.id(), "delta", g.delta(),
                    "session", change.session(), "stored", g.stored(), "certain", g.certain()));
            if (change.step() > 0) triggers.fire(Id.of(ID + "_every"), Map.of("item", g.name(), "item_id", g.id(),
                    "step", change.step(), "session", change.session()));
            if (change.goal() > 0) triggers.fire(Id.of(ID + "_total"), Map.of("item", g.name(), "item_id", g.id(),
                    "goal", change.goal(), "amount", g.stored(), "certain", g.certain()));
        }
        queue(result.notices());
    }

    private void publish() {
        count.set((long) list.entries().size());
        errors.set((long) list.errors());
        unseen.set(kept.missed);
        var lines = new StringJoiner(" · ");
        long total = 0;
        for (var watch : list.entries()) {
            var status = kept.watches.status(watch);
            total += status.session();
            String q = watch.query();
            String line = q + " +" + Format.shortNumber(status.session());
            if (!Double.isNaN(status.rate())) line += " · " + Format.shortNumber(status.rate()) + "/h";
            if (watch.total().isPresent() && reading(q, q.toUpperCase(Locale.ROOT), 0).stored() < 0
                    && (!watch.wildcard() || status.session() == 0)) line += " · open its sack once";
            lines.add(line);
        }
        session.set(total);
        text.set(lines.toString());
    }

    // Wait one tick so split messages share one card. The timer drains any global backlog.
    private void queue(List<Notice> notices) {
        if (notices.isEmpty()) return;
        for (var n : notices) {
            Gain g = n.item();
            if (n.floor() > 0) triggers.fire(Id.of(ID + "_stall"), Map.of("item", g.name(), "item_id", g.id(),
                    "per_hour", n.rate(), "floor", n.floor()));
            pending.merge(g.key(), n, SackWatch::merge);
        }
        if (!scheduled) {
            scheduled = true;
            scheduler.after(1, this::flush);
        }
    }

    private static Notice merge(Notice a, Notice b) {
        return new Notice(a.item().combine(b.item()), b.session(), a.plain() + b.plain(), a.held() || b.held(),
                Math.max(a.multiple(), b.multiple()), Math.max(a.goal(), b.goal()),
                b.floor() > 0 ? b.rate() : a.rate(), Math.max(a.floor(), b.floor()));
    }

    private static long size(Notice n) {
        return Math.max(n.plain(), n.item().delta());
    }

    /** "~12" is a guess, "12+" is at least that much. */
    private static String marked(Gain item, String stored) {
        return item.prefix().equals("+") ? stored + "+" : item.prefix() + stored;
    }

    private static String label(Notice n) {
        String name = n.item().name();
        if (n.held() || (n.plain() > 0 && n.multiple() == 0 && n.goal() == 0)) {
            String amount = n.plain() > 9999 ? Format.shortNumber(n.plain()) : SackCard.number(n.plain());
            name = "+" + amount + (n.held() ? " since last " : " ") + name;
        }
        if (n.multiple() > 0) name += " · " + Format.shortNumber(n.multiple()) + " gained";
        if (n.goal() > 0) name += " · " + marked(n.item(), Format.shortNumber(n.item().stored())) + " stored";
        if (n.floor() > 0) name += " slowed · " + Format.shortNumber(n.rate()) + "/h";
        return name;
    }

    /** The label says nothing but the amount stored. */
    private static boolean onlyGoal(Notice n) {
        return n.goal() > 0 && n.multiple() == 0 && n.floor() == 0 && !n.held();
    }

    private static String message(List<Notice> notices) {
        var line = new StringJoiner(" · ");
        notices.stream().limit(3).map(SackWatch::label).forEach(line::add);
        if (notices.size() > 3) line.add("+" + (notices.size() - 3) + " more");
        return line.toString();
    }

    private void flush() {
        scheduled = false;
        if (pending.isEmpty()) return;
        long now = clock.millis();
        boolean stall = pending.values().stream().anyMatch(n -> n.floor() > 0);
        boolean crossing = pending.values().stream().anyMatch(n -> n.multiple() > 0 || n.goal() > 0);
        if (!stall && !crossing && now < kept.nextGain) return;
        var batch = pending.values().stream().sorted(Comparator.comparingLong(SackWatch::size).reversed()).toList();
        pending.clear();
        if (batch.stream().anyMatch(n -> n.plain() > 0)) kept.nextGain = now + 5000;
        last.set(message(batch));
        // Pinned sack items may have said that the same amount is reached.
        var news = batch.stream().filter(n -> !onlyGoal(n) || !voice.told(OneVoice.sackGoal(n.item().name()))).toList();
        if (news.isEmpty()) return;
        String message = message(news);
        switch (settings.get(ALERT)) {
            case "off" -> { return; }
            case "line" -> alerts.line(message, 3);
            case "chat" -> {
                var detail = new StringJoiner("\n");
                for (var n : news) {
                    Gain item = reading(n.item().name(), n.item().id(), 0);
                    String stored = item.stored() < 0 ? "stored amount unknown" : marked(item, SackCard.number(item.stored())) + " stored";
                    detail.add(item.name() + " · +" + SackCard.number(n.session()) + " this session · " + stored);
                }
                alerts.chat(message, detail.toString());
            }
            default -> alerts.notice("minecraft:chest", message, 3);
        }
        String sound = settings.get(SOUND);
        if (!sound.equals("off")) alerts.sound(stall ? Alerts.Sound.WARNING : crossing ? Alerts.Sound.LEVEL_UP
                : Alerts.Sound.valueOf(sound.toUpperCase(Locale.ROOT)));
    }
}
