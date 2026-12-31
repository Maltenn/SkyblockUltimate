package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.StringTokenizer;

@RegisterFeature(id = "everyday.frozen_treasure", islands = {"winter", "jerrys_workshop"})
public final class FrozenTreasure implements Feature {
    private static final String ID = "everyday.frozen_treasure";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> CAVE_ONLY = Setting.toggle(ID + ".cave_only", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 5, 1, 12).onlyIf(HUD);
    public static final Setting<Boolean> RARE_TITLE = Setting.toggle(ID + ".rare_title", true);
    public static final Setting<String> RARE_ITEMS = Setting.text(ID + ".rare_items", "Einary's Red Hoodie");
    public static final Setting<Boolean> HIGHLIGHT = TreasureMarks.HIGHLIGHT;
    public static final Setting<String> HIGHLIGHT_COLOR = TreasureMarks.COLOR;
    public static final Setting<String> CHAT = Setting.choice(ID + ".chat", "keep", "keep", "compact", "hide");

    public static final ValueKey<Long> FINDS = ValueKey.of("frozen_treasure.finds", Long.class);
    public static final ValueKey<Long> FINDS_TOTAL = ValueKey.of("frozen_treasure.finds_total", Long.class);
    public static final ValueKey<Long> COINS = ValueKey.of("frozen_treasure.coins", Long.class);
    public static final ValueKey<Long> COINS_PER_HOUR = ValueKey.of("frozen_treasure.coins_per_hour", Long.class);
    public static final ValueKey<Long> ICE = ValueKey.of("frozen_treasure.ice", Long.class);
    public static final ValueKey<Long> COMPACT = ValueKey.of("frozen_treasure.compact", Long.class);
    public static final ValueKey<String> LAST_ITEM = ValueKey.of("frozen_treasure.last_item", String.class);
    public static final ValueKey<Long> SINCE_LAST = ValueKey.of("frozen_treasure.since_last", Long.class);
    public static final ValueKey<Long> UNMEASURED = ValueKey.of("frozen_treasure.unmeasured", Long.class);
    public static final ValueKey<Long> UNPRICED = ValueKey.of("frozen_treasure.unpriced", Long.class);
    public static final ValueKey<Boolean> CAVE = ValueKey.of("frozen_treasure.cave", Boolean.class);
    static final ValueKey<Boolean> SHOW = ValueKey.of("frozen_treasure.show", Boolean.class);
    static final ValueKey<TreasureCard.Breakdown> BREAKDOWN = ValueKey.of("frozen_treasure.breakdown", TreasureCard.Breakdown.class);

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T next) {
            if (Objects.equals(last, next)) return;
            last = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private Output<Long> finds;
    private Output<Long> findsTotal;
    private Output<Long> coins;
    private Output<Long> coinsPerHour;
    private Output<Long> ice;
    private Output<Long> compact;
    private Output<String> lastItem;
    private Output<Long> sinceLast;
    private Output<Long> unmeasured;
    private Output<Long> unpriced;
    private Output<Boolean> cave;
    private Output<Boolean> show;
    private Output<TreasureCard.Breakdown> breakdown;
    private Settings settings;
    private Values values;
    private Trackers trackers;
    private Tracker tracker;
    private InstantSource clock;
    private Prices prices;
    private Valuation valuation;
    private Alerts alerts;
    private Triggers triggers;
    private TreasureBook book = new TreasureBook();
    private boolean identified;
    private String server;
    private final Map<String, Long> deferred = new HashMap<>();
    private Double worth;
    private TreasureMarks marks;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        finds = new Output<>(context, FINDS);
        findsTotal = new Output<>(context, FINDS_TOTAL);
        coins = new Output<>(context, COINS);
        coinsPerHour = new Output<>(context, COINS_PER_HOUR);
        ice = new Output<>(context, ICE);
        compact = new Output<>(context, COMPACT);
        lastItem = new Output<>(context, LAST_ITEM);
        sinceLast = new Output<>(context, SINCE_LAST);
        unmeasured = new Output<>(context, UNMEASURED);
        unpriced = new Output<>(context, UNPRICED);
        cave = new Output<>(context, CAVE);
        show = new Output<>(context, SHOW);
        breakdown = new Output<>(context, BREAKDOWN);
        marks = new TreasureMarks(context, this::rare);
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) load();
        else refresh();
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                identified = false;
                deferred.clear();
                book = new TreasureBook();
                refresh();
            }
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignore -> {
            if (identified) book = new TreasureBook();
            load();
        })));
        server = values.get(SkyblockValues.SERVER).orElse(null);
        context.own(values.observe(SkyblockValues.SERVER, next -> {
            if (server != null) {
                book.leaveWorld();
                refresh();
            }
            server = next.orElse(null);
        }));
        context.own(values.observe(SkyblockValues.AREA, ignored -> visibility()));
        context.own(settings.onChange(HUD, ignored -> visibility()));
        context.own(settings.onChange(CAVE_ONLY, ignored -> visibility()));
        context.own(settings.onChange(TreasureMarks.HIGHLIGHT, ignored -> visibility()));
        context.own(settings.onChange(RARE_ITEMS, ignored -> marks.draw()));
        context.own(settings.onChange(ROWS, ignored -> refresh()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), FrozenTreasurePatterns.FOUND, this::found));
        context.own(chat.on(context.featureId(), FrozenTreasurePatterns.COMPACT, this::proc));
        context.own(context.service(ChatFilter.class).add(context.featureId(), ChatFilter.Filter.named(
                new ChatFilter.Kind("Frozen Treasure", () -> settings.set(CHAT, "keep")), this::filter)));
        context.on(ItemGained.class, this::gain);
        context.on(PricesUpdated.class, ignored -> {
            checkReset();
            reprice();
        });
        context.scheduler().every(20, this::tick);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Frozen Treasure")
                .placement(Placement.below(Id.of("everyday.jerry"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(SHOW, FINDS, COMPACT).happening(v -> v.get(SHOW).orElse(false))
                .content(TreasureCard::content).preview(SHOW, true).preview(FINDS, 5L).preview(COINS, 1200L)
                .preview(COMPACT, 2L).preview(COINS_PER_HOUR, 18000L).preview(ICE, 11840L)
                .preview(UNMEASURED, 1L).preview(UNPRICED, 1L)
                .preview(BREAKDOWN, new TreasureCard.Breakdown(List.of(
                        new TreasureCard.Row("Enchanted Ice", 4, 72.0, 1200.0, true),
                        new TreasureCard.Row("Glacial Fragment", 1, 1.0, null, false)))).build()));
    }

    private void add(String key, long delta) {
        // A pause keeps finds out before this. What still comes is the amount of a find from before it.
        if (identified && trackers.paused()) tracker.add(key, delta);
        else if (identified) tracker.count(key, delta);
        else deferred.merge(key, delta, Long::sum);
    }

    private void load() {
        identified = true;
        // Restore session counters on re-entry, never the previous world's pending gains or alerts.
        for (String key : tracker.sessionCounters()) {
            if (!key.startsWith("find.") || tracker.session(key) <= 0) continue;
            String id = key.substring(5);
            String item = tracker.label(key).orElseGet(() -> prices.nameForId(id).orElse(id));
            var entry = book.entries.computeIfAbsent(id, ignored -> new TreasureBook.Entry(item, 0, 0, 0));
            entry.finds += (long) tracker.session(key);
            entry.amount += (long) tracker.session("amount." + id);
            entry.measured += (long) tracker.session("measured." + id);
        }
        deferred.forEach(tracker::add);
        deferred.clear();
        book.finds = (long) tracker.session("finds");
        book.compact = (long) tracker.session("compact");
        book.entries.forEach((id, entry) -> tracker.setLabel("find." + id, entry.item));
        reprice();
    }

    private String idFor(String item) {
        return prices.idForName(item).orElseGet(() -> {
            var id = new StringBuilder();
            item.toUpperCase(Locale.ROOT).codePoints().forEach(c -> {
                if (Character.isLetterOrDigit(c)) id.appendCodePoint(c);
                else if (c == ' ') id.append('_');
            });
            return id.toString();
        });
    }

    private void reprice() {
        for (String old : List.copyOf(book.entries.keySet())) {
            String item = book.entries.get(old).item;
            String id = prices.idForName(item).orElse(old);
            if (old.equals(id)) continue;
            for (String prefix : List.of("find.", "amount.", "measured.")) {
                String from = prefix + old;
                String to = prefix + id;
                if (identified) {
                    double session = tracker.session(from);
                    double saved = tracker.total(from) - session;
                    if (saved != 0) {
                        double current = tracker.session(to);
                        tracker.replace(to, tracker.total(to) - current + saved);
                        session += current;
                    }
                    tracker.replace(from, 0);
                    if (session != 0) tracker.add(to, session);
                } else if (deferred.containsKey(from)) {
                    deferred.merge(to, deferred.remove(from), Long::sum);
                }
            }
            if (identified) tracker.setLabel("find." + id, item);
            book.resolve(old, id);
        }
        refresh();
    }

    private void checkReset() {
        if (identified && (book.finds != tracker.session("finds") || book.compact != tracker.session("compact"))) {
            book = new TreasureBook();
            load();
        }
    }

    private void found(TextMatch match) {
        checkReset();
        String item = match.group("item");
        String id = idFor(item);
        Long amount = match.group("amount") == null ? null : match.number("amount");
        if (trackers.paused()) {
            if (!book.fresh(match.text(), clock.millis())) return;
            var held = book.entries.get(id);
            announce(item, id, amount, held == null ? 0 : held.finds);
            return;
        }
        if (!book.find(match.text(), id, item, amount, clock.millis())) return;
        add("finds", 1);
        add("find." + id, 1);
        if (identified) tracker.setLabel("find." + id, item);
        long session = book.entries.get(id).finds;
        if (amount != null) recordAmount(id, amount);
        refresh();
        announce(item, id, amount, session);
    }

    private void announce(String item, String id, Long amount, long session) {
        triggers.fire(Id.of("frozen_treasure.found"), Map.of("item", item, "id", id,
                "session", session, "finds", book.finds));
        if (amount != null) measured(item, amount);
        if (!rare(item)) return;
        triggers.fire(Id.of("frozen_treasure.rare"), Map.of("item", item, "session", session));
        if (settings.get(RARE_TITLE)) {
            alerts.notice("minecraft:packed_ice", item + "!", 3);
            alerts.sound(Alerts.Sound.RARE);
        }
    }

    private boolean rare(String item) {
        var names = new StringTokenizer(settings.get(RARE_ITEMS), ",");
        while (names.hasMoreTokens()) {
            if (item.equalsIgnoreCase(names.nextToken().strip())) return true;
        }
        return false;
    }

    private void proc(TextMatch match) {
        if (trackers.paused()) return;
        checkReset();
        book.proc(clock.millis());
        add("compact", 1);
        add("compact_items." + idFor(match.group("item")), 1);
        refresh();
        triggers.fire(Id.of("frozen_treasure.compact"), Map.of("session", book.compact));
    }

    private void gain(ItemGained gain) {
        if (book.entries.isEmpty()) return;
        checkReset();
        String id = book.gain(gain.id(), gain.priceKey(), gain.count(), clock.millis());
        if (id == null) return;
        recordAmount(id, gain.count());
        refresh();
        measured(book.entries.get(id).item, gain.count());
    }

    private void recordAmount(String id, long amount) {
        add("amount." + id, amount);
        add("measured." + id, 1);
    }

    private void measured(String item, long amount) {
        triggers.fire(Id.of("frozen_treasure.measured"), Map.of("item", item, "amount", amount));
    }

    private Decision filter(String line) {
        if (!line.contains("FROZEN TREASURE!") && !line.contains("COMPACT!")) return Decision.KEEP;
        String mode = settings.get(CHAT);
        if (mode.equals("keep")) return Decision.KEEP;
        if (FrozenTreasurePatterns.COMPACT.compiled().matcher(line).matches()) return Decision.HIDE;
        var match = FrozenTreasurePatterns.FOUND.compiled().matcher(line);
        if (!match.matches()) return Decision.KEEP;
        if (mode.equals("hide")) return Decision.HIDE;
        checkReset();
        String item = match.group("item");
        var entry = book.entries.get(idFor(item));
        long count = entry == null ? 0 : entry.finds;
        // Display filtering may precede dispatch of the queued chat fact.
        if (!trackers.paused() && !book.echo(line, clock.millis())) count++;
        return Decision.replace("Frozen Treasure: " + item + (count == 0 ? "" : " · " + count));
    }

    private void tick() {
        checkReset();
        if (book.expire(clock.millis()) || prices.valuation() != valuation) refresh();
        else if (book.finds > 0) visibility();
    }

    private void visibility() {
        String area = values.get(SkyblockValues.AREA).orElse(null);
        boolean inside = "Glacial Cave".equals(area);
        cave.update(area == null ? null : inside);
        marks.watch(inside);
        long now = clock.millis();
        sinceLast.update(book.since(now));
        long active = identified ? tracker.activeTime().toMillis() : 0;
        coinsPerHour.update(worth != null && active >= 60_000 ? Math.round(worth * 3_600_000 / active) : null);
        show.update(settings.get(HUD) && book.visible(now) && (inside || area == null || !settings.get(CAVE_ONLY))
                ? true : null);
    }

    private void refresh() {
        valuation = prices.valuation();
        long total = identified ? (long) tracker.total("finds") : 0;
        findsTotal.update(total > 0 ? total : null);
        finds.update(book.finds > 0 ? book.finds : null);
        compact.update(book.compact > 0 ? book.compact : null);
        lastItem.update(book.lastItem);
        var rows = new ArrayList<TreasureCard.Row>();
        long unknown = 0;
        long missing = 0;
        double frozen = book.compact * 160.0;
        worth = null;
        for (var pair : book.entries.entrySet()) {
            String id = pair.getKey();
            var entry = pair.getValue();
            long saved = identified ? (long) tracker.total("amount." + id) - entry.amount : 0;
            long samples = identified ? (long) tracker.total("measured." + id) - entry.measured : 0;
            Double quantity = entry.quantity(saved, samples);
            missing += entry.missing();
            if (quantity != null) frozen += quantity * TreasureBook.ice(id);
            var price = prices.worthOf(id);
            Double value = null;
            if (quantity != null && price.isPresent()) {
                value = quantity * price.getAsDouble();
                worth = (worth == null ? 0 : worth) + value;
            }
            unknown += value == null ? entry.finds : entry.finds - entry.measured - entry.missing();
            rows.add(new TreasureCard.Row(entry.item, entry.finds, quantity, value, entry.missing() > 0));
        }
        rows.sort(Comparator.comparing(TreasureCard.Row::coins, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(TreasureCard.Row::item));
        breakdown.update(rows.isEmpty() ? null : new TreasureCard.Breakdown(rows.stream().limit(settings.get(ROWS)).toList()));
        coins.update(worth == null ? null : Math.round(worth));
        ice.update(frozen > 0 ? Math.round(frozen) : null);
        unmeasured.update(missing > 0 ? missing : null);
        unpriced.update(unknown > 0 ? unknown : null);
        visibility();
    }
}
