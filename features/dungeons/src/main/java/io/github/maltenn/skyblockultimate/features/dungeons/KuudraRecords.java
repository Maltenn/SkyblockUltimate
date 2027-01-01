package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraCues.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import java.util.function.Consumer;

@RegisterFeature(id = "dungeons.kuudra_records")
public final class KuudraRecords implements Feature {
    private static final String ID = "dungeons.kuudra_records";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> ON_ISLE = Setting.toggle(ID + ".on_isle", false);
    public static final Setting<Boolean> CHEST = Setting.toggle(ID + ".chest", true);
    public static final Setting<Long> RESULT_SECONDS = Setting.wholeNumber(ID + ".result_seconds", 30, 0, 300);

    public static final ValueKey<Long> TIER_NUMBER = ValueKey.of("kuudra.records_tier", Long.class);
    public static final ValueKey<Long> RUNS = ValueKey.of("kuudra.records_runs", Long.class);
    public static final ValueKey<Long> TODAY = ValueKey.of("kuudra.records_today", Long.class);
    public static final ValueKey<Double> BEST = ValueKey.of("kuudra.records_best", Double.class);
    public static final ValueKey<Double> TYPICAL = ValueKey.of("kuudra.records_typical", Double.class);
    public static final ValueKey<Double> LAST = ValueKey.of("kuudra.records_last", Double.class);
    public static final ValueKey<Long> UNFINISHED = ValueKey.of("kuudra.records_unfinished", Long.class);
    public static final ValueKey<Long> OFFER = ValueKey.of("kuudra.records_chest", Long.class);
    private static final ValueKey<KuudraRecordCard> CARD = ValueKey.of("kuudra.records_card", KuudraRecordCard.class);

    private static final int NEWEST = 10;
    private final ZoneId zone = ZoneId.systemDefault();
    private final Map<Integer, KuudraRecordBook> books = new HashMap<>();
    private final TickClock ticks = new TickClock();
    private FeatureContext context;
    private InstantSource clock;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private Consumer<Long> tierNumber, runs, today, unfinished, offer;
    private Consumer<Double> best, typical, last;
    private Consumer<KuudraRecordCard> card;
    private Subscription timer;
    private String profile, server;
    private long started = -1, lastDown = -1, result = -1;
    private int attempt, selected, chestTier;
    private boolean reading, showingResult;
    private KuudraRecordRun pending;
    private Map<String, Object> timing;
    private LocalDate publishedDay;
    private RunHistory.Books history;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        history = RunHistory.join(context);
        history.kuudra = books;
        history.revision++;
        context.own(() -> {
            history.kuudra = null;
            history.revision++;
        });
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        tierNumber = publisher(TIER_NUMBER);
        runs = publisher(RUNS);
        today = publisher(TODAY);
        unfinished = publisher(UNFINISHED);
        best = publisher(BEST);
        typical = publisher(TYPICAL);
        last = publisher(LAST);
        offer = publisher(OFFER);
        card = publisher(CARD);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Kuudra run history")
                .placement(Placement.below(Id.of("dungeons.kuudra_splits"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(KuudraRecords::content)
                .preview(CARD, KuudraRecordCard.preview()).build()));

        context.own(context.service(ModCommands.class).add(context.featureId(), "kuudra", new ModCommands.Command() {
            @Override
            public String run(String input) {
                return history(input);
            }

            @Override
            public List<String> suggest(String typed) {
                return books.entrySet().stream().filter(b -> !b.getValue().empty()).map(b -> b.getKey().toString()).toList();
            }
        }));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), START, m -> start()));
        context.own(chat.on(context.featureId(), DOWN, m -> down()));
        context.own(triggers.listen(Id.of("kuudra.run_done"), fields -> {
            timing = fields;
            context.scheduler().after(1, () -> {
                if (timing == fields && pending == null) timing = null;
            });
        }));
        context.own(triggers.listen(Id.of("combat.kuudra_chest_value"), this::priced));
        context.on(SidebarChanged.class, e -> {
            if (started >= 0) readTier();
            if (selected != 0 && !day().equals(publishedDay)) refresh();
        });
        context.on(MenuChanged.class, this::menu);
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> load(id.orElse(null))));
        server = values.get(SkyblockValues.SERVER).orElse(null);
        context.own(values.observe(SkyblockValues.SERVER, id -> id.ifPresent(next -> {
            if (server != null && !server.equals(next)) leave();
            server = next;
        })));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) leave();
            if (hollow()) ticks.accept(sample, clock.millis());
        });
        context.on(ServerHeartbeat.class, beat -> ticks.accept(beat, clock.millis()));
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            if (island.map(Islands::id).filter("kuudras_hollow"::equals).isEmpty()) leave();
            else {
                requestParty();
                refresh();
            }
        }));
        for (var setting : List.of(HUD, ON_ISLE, CHEST, RESULT_SECONDS))
            context.own(settings.onChange(setting, v -> {
                if (!settings.get(CHEST)) closeChest();
                refresh();
            }));
        load(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.scheduler().after(1, this::requestParty);
    }

    private <T> Consumer<T> publisher(ValueKey<T> key) {
        var output = context.own(values.publish(key));
        return next -> {
            if (Objects.equals(values.get(key).orElse(null), next)) return;
            if (next == null) output.clear();
            else output.set(next);
        };
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(c -> c.render(values.get(HudWidget.EXPANDED).orElse(false)))
                .orElse(Element.EMPTY);
    }

    /** Browse every finish. Chat still gives one tier's totals and newest offers without a window. */
    private String history(String input) {
        if (!input.isEmpty() && !input.matches("[tT]?[1-5]")) throw new IllegalArgumentException("Type a tier: /sbu kuudra 5");
        int tier = input.isEmpty() ? selected : input.charAt(input.length() - 1) - '0';
        int filter = input.isEmpty() ? 0 : tier;
        boolean finished = filter == 0 ? books.values().stream().anyMatch(b -> b.latestDate() >= 0)
                : book(filter).latestDate() >= 0;
        if (finished && context.service(RankedPages.class).open(
                new RunsPage(history, values, settings, clock, zone, "", filter == 0 ? -1 : filter))) return "";
        if (tier == 0 || book(tier).empty()) return tier == 0 ? "No Kuudra runs yet." : "No T" + tier + " runs yet.";
        return KuudraRecordCard.line(tier, book(tier).stats(clock.millis(), zone), book(tier).newest(NEWEST));
    }

    private boolean isle() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("crimson_isle"::equals).isPresent();
    }

    private void reset() {
        history.revision++;
        started = lastDown = result = -1;
        attempt = selected = 0;
        timing = null;
        pending = null;
        closeChest();
        books.clear();
        refresh();
    }

    private void load(String id) {
        if (profile != null && profile.equals(id)) return;
        history.revision++;
        if (profile != null) reset();
        profile = id;
        if (id != null) {
            long newest = -1;
            int previous = selected;
            for (int i = 1; i <= 5; i++) {
                var book = KuudraRecordBook.read(i, tracker.label("T" + i).orElse(""));
                var buffered = books.put(i, book);
                if (buffered != null && !buffered.empty()) {
                    book.merge(buffered, zone);
                    save(i);
                }
                if (book.latestDate() > newest || (selected == 0 && !book.empty())) {
                    newest = book.latestDate();
                    selected = i;
                }
            }
            if (previous != 0) selected = previous;
        }
        refresh();
    }

    private KuudraRecordBook book(int tier) {
        return books.computeIfAbsent(tier, KuudraRecordBook::new);
    }

    private void save(int tier) {
        history.revision++;
        if (profile != null) tracker.setLabel("T" + tier, book(tier).encode());
    }

    private int sidebarTier() {
        var lines = DungeonText.lines(context.service(SkyblockState.class).sidebar());
        return DungeonText.find(lines, TIER).map(m -> Integer.parseInt(m.group("tier"))).orElse(0);
    }

    private void readTier() {
        int tier = sidebarTier();
        if (tier != 0 && tier != attempt) {
            attempt = selected = tier;
            refresh();
        }
    }

    private boolean hollow() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isPresent();
    }

    private void requestParty() {
        if (hollow() && settings.get(RunLog.TOGETHER) && PlayedBefore.ACTIVE.running(values).isPresent())
            context.service(Party.class).refresh();
    }

    private void start() {
        if (!hollow()) return;
        leave();
        requestParty();
        started = clock.millis();
        ticks.since(started, started);
        readTier();
        refresh();
    }

    private void leave() {
        closeChest();
        int missed = attempt;
        started = -1;
        attempt = 0;
        if (missed != 0) {
            book(missed).miss();
            save(missed);
            triggers.fire(Id.of("kuudra.run_unfinished"), Map.of("tier", missed, "count", book(missed).unfinished()));
        }
        refresh();
    }

    private void down() {
        long now = clock.millis();
        if (!hollow() || pending != null || (lastDown >= 0 && now - lastDown < 10000)) return;
        int tier = sidebarTier();
        if (tier == 0) tier = attempt;
        long millis = started < 0 ? -1 : Math.max(0, now - started);
        long lag = started < 0 ? -1 : millis(ticks.lagMillis(started, now).orElse(-1000) / 1000);
        started = -1;
        attempt = 0;
        if (tier == 0) {
            refresh();
            return;
        }
        lastDown = now;
        if (hollow()) PlayedBefore.ACTIVE.running(values).ifPresent(before ->
                before.snapshot(now, context.service(Party.class), context.service(SkyblockState.class)));
        chestTier = settings.get(CHEST) ? tier : 0;
        reading = false;
        pending = new KuudraRecordRun(now, tier, millis, lag, null);
        context.scheduler().after(1, this::finish);
    }

    private static long millis(Object value) {
        return value instanceof Number n && n.doubleValue() >= 0 ? Math.round(n.doubleValue() * 1000) : -1;
    }

    private void finish() {
        if (pending == null) return;
        int tier = pending.tier();
        if (timing != null && timing.get("tier") instanceof Number n && n.intValue() == tier)
            pending = new KuudraRecordRun(pending.end(), tier, millis(timing.get("seconds")),
                    millis(timing.get("lag")), pending.coins());
        boolean told = timing != null;
        timing = null;
        var run = pending;
        pending = null;
        if (!told && run.millis() >= 0) done(run);
        result = run.end();
        selected = tier;
        book(tier).add(run, zone);
        PlayedBefore.ACTIVE.running(values).ifPresent(before -> before.finished(run));
        save(tier);
        refresh();
        var stats = book(tier).stats(clock.millis(), zone);
        triggers.fire(Id.of("kuudra.run_recorded"), Map.of("tier", tier, "runs", stats.runs(),
                "today", stats.today(), "seconds", secondsOrMissing(run.millis()),
                "typical", secondsOrMissing(stats.typical())));
        if (run.coins() != null) paid(tier, run.coins());
    }

    /** Kuudra splits says it with its phases. While it is off, the end of a run is still news for others. */
    private void done(KuudraRecordRun run) {
        long best = Math.max(0, book(run.tier()).stats(clock.millis(), zone).best());
        triggers.fire(Id.of("kuudra.run_done"), Map.of("tier", run.tier(), "seconds", run.millis() / 1000.0,
                "lag", secondsOrMissing(run.lag()), "best", best / 1000.0,
                "delta", best > 0 ? (run.millis() - best) / 1000.0 : 0.0, "new_best", best > 0 && run.millis() < best,
                "phase_bests", 0));
        // We heard ourselves.
        timing = null;
    }

    private void closeChest() {
        chestTier = 0;
        reading = false;
    }

    private void menu(MenuChanged event) {
        if (chestTier == 0) return;
        if (reading && (event.opened() || event.menu().isEmpty())) {
            closeChest();
            return;
        }
        if (event.opened()) {
            var match = KuudraRecordPatterns.CHEST.compiled().matcher(event.menu().orElseThrow().title());
            reading = match.matches() && match.group("kind").equals("Paid");
        }
        if (!reading) return;
        var prices = context.service(Prices.class);
        for (var item : event.menu().orElseThrow().items()) {
            var value = CroesusLore.profit(item.lore(), prices);
            if (value.isEmpty()) continue;
            // A key cost is not in the coin line. Kuudra profit prices it while the chest stays open.
            if (value.get().complete()) offered(value.get().coins());
            return;
        }
    }

    private void priced(Map<String, Object> fields) {
        if (!reading || chestTier == 0 || !"Paid".equals(fields.get("kind"))
                || !Boolean.TRUE.equals(fields.get("complete"))
                || !(fields.get("profit") instanceof Number profit)
                || fields.get("tier") instanceof Number tier && tier.intValue() != chestTier) return;
        offered(profit.longValue());
    }

    private void offered(long coins) {
        int tier = chestTier;
        closeChest();
        if (pending != null) pending = pending.offered(coins);
        else {
            book(tier).offer(coins);
            save(tier);
            refresh();
            paid(tier, coins);
        }
    }

    private void paid(int tier, long coins) {
        triggers.fire(Id.of("kuudra.paid_chest"), Map.of("tier", tier, "coins", coins));
    }

    private static double secondsOrMissing(Long ms) {
        return ms == null || ms < 0 ? -1 : ms / 1000.0;
    }

    private LocalDate day() { return clock.instant().atZone(zone).toLocalDate(); }

    private void tick() {
        if (started >= 0 && clock.millis() - started >= 1800000) leave();
        else if ((showingResult && !showResult()) || !day().equals(publishedDay)) refresh();
    }

    private boolean showResult() {
        return result >= 0 && clock.millis() - result < settings.get(RESULT_SECONDS) * 1000;
    }

    private void refresh() {
        publishedDay = day();
        showingResult = settings.get(HUD) && showResult() && (hollow() || isle());
        if (started >= 0 || showingResult) {
            if (timer == null) timer = context.scheduler().every(1, this::tick);
        } else if (timer != null) {
            timer.close();
            timer = null;
        }
        var s = selected == 0 ? null : book(selected).stats(clock.millis(), zone);
        tierNumber.accept(s == null ? null : (long) selected);
        runs.accept(s == null ? null : s.runs());
        today.accept(s == null ? null : s.today());
        unfinished.accept(s == null ? null : s.unfinished());
        best.accept(s == null || s.best() < 0 ? null : s.best() / 1000.0);
        typical.accept(s == null || s.typical() == null ? null : s.typical() / 1000.0);
        last.accept(s == null || s.latest() < 0 ? null : s.latest() / 1000.0);
        offer.accept(s == null ? null : s.chest());
        boolean onIsle = settings.get(ON_ISLE) && isle() && books.values().stream().anyMatch(b -> b.latestDate() >= 0);
        card.accept(s != null && settings.get(HUD) && (showingResult || onIsle) ? new KuudraRecordCard(selected, s) : null);
    }
}
