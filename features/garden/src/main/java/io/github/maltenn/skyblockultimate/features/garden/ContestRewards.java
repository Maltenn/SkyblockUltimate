package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Consumer;

@RegisterFeature(id = "garden.contest_rewards")
public final class ContestRewards implements Feature {
    private static final String PREFIX = "garden.contest_rewards.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> TINT = Setting.toggle(PREFIX + "tint", true);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(PREFIX + "slot_text", true);
    public static final Setting<Boolean> GUESS = Setting.toggle(PREFIX + "guess", true);
    public static final Setting<Boolean> BEST_GAIN = Setting.toggle(PREFIX + "best_gain", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 13).onlyIf(PANEL);

    static final ValueKey<Long> UNCLAIMED = ValueKey.of("garden.contest_unclaimed", Long.class);
    static final ValueKey<String> UNCLAIMED_BRACKETS = ValueKey.of("garden.contest_unclaimed_brackets", String.class);
    static final ValueKey<Long> WAITING_GOLD = ValueKey.of("garden.contest_waiting_gold", Long.class);
    static final ValueKey<Long> WAITING_SILVER = ValueKey.of("garden.contest_waiting_silver", Long.class);
    static final ValueKey<Long> WAITING_BRONZE = ValueKey.of("garden.contest_waiting_bronze", Long.class);
    static final ValueKey<Long> LIKELY_NEW = ValueKey.of("garden.contest_likely_new", Long.class);
    static final ValueKey<Long> HISTORY_COUNT = ValueKey.of("garden.contest_history_count", Long.class);
    static final ValueKey<String> LAST = ValueKey.of("garden.contest_last", String.class);
    static final ValueKey<Long> CLAIMED_TICKETS = ValueKey.of("garden.contest_claimed_tickets", Long.class);
    static final ValueKey<Long> CLAIMED_MEDALS = ValueKey.of("garden.contest_claimed_medals", Long.class);
    static final ValueKey<Long> CLAIMED_BITS = ValueKey.of("garden.contest_claimed_bits", Long.class);
    static final ValueKey<Double> GOLD_RATE = ValueKey.of("garden.contest_gold_per_contest", Double.class);
    static final ValueKey<ContestTally.Card> REWARDS_CARD = ValueKey.of("garden.contest_rewards_card", ContestTally.Card.class);

    private FeatureContext ctx;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Tracker tracker;
    private InstantSource clock;
    /** The best medal per crop in the contests read so far. */
    static final ValueKey<CropMedals> BEST = ValueKey.of("garden.contest_best_medals", CropMedals.class);
    private ValuePublisher<CropMedals> best;
    private ContestBook book;
    private boolean counted;
    private final Map<ContestRead.Bracket, ValuePublisher<Long>> won = new EnumMap<>(ContestRead.Bracket.class);
    private ContestWindow window;
    private ContestClaims chat;
    private boolean identified;
    private Menu open;
    private List<ContestRead.Entry> live = List.of();
    private final Set<Integer> visited = new HashSet<>();
    private int pages;
    private final List<Subscription> views = new ArrayList<>();
    private final List<Consumer<ContestBook>> pending = new ArrayList<>();
    private final Map<String, Long> pendingCounters = new HashMap<>();
    private final List<Consumer<ContestTally>> outputs = new ArrayList<>();
    private ContestTally tally;
    private ValuePublisher<ContestTally.Card> hud;
    private Subscription timer;
    private Subscription ageTimer;
    private Subscription cropChanges;

    @Override public void activate(FeatureContext context) {
        GardenReadings.CONTEST.join(context);
        ctx = context;
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        triggers = ctx.service(Triggers.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        clock = ctx.service(InstantSource.class);
        pending.clear();
        pendingCounters.clear();
        identified = false;
        chat = new ContestClaims();
        window = new ContestWindow();
        outputs.clear();
        for (var medal : List.of(ContestRead.Bracket.DIAMOND, ContestRead.Bracket.PLATINUM, ContestRead.Bracket.GOLD)) {
            var key = ValueKey.of("garden.contest_won_" + medal.name().toLowerCase(Locale.ROOT), Long.class);
            won.put(medal, ctx.own(values.publish(key)));
        }
        publish(UNCLAIMED, ContestTally::count);
        publish(UNCLAIMED_BRACKETS, ContestTally::brackets);
        publish(WAITING_GOLD, t -> t.medals().gold());
        publish(WAITING_SILVER, t -> t.medals().silver());
        publish(WAITING_BRONZE, t -> t.medals().bronze());
        publish(LIKELY_NEW, ContestTally::likely);
        publish(HISTORY_COUNT, ContestTally::history);
        publish(LAST, t -> t.last().replace(" crops", ""));
        publish(CLAIMED_TICKETS, ContestTally::tickets);
        publish(CLAIMED_MEDALS, ContestTally::claimedMedals);
        publish(CLAIMED_BITS, ContestTally::bits);
        publish(GOLD_RATE, t -> t.goldRate() > 0 ? t.goldRate() : null);
        hud = ctx.own(values.publish(REWARDS_CARD));
        best = ctx.own(values.publish(BEST));
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("garden.contest_rewards").hiddenByDefault()
                .name("Contest rewards").placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(REWARDS_CARD)
                .content(v -> v.get(REWARDS_CARD).map(ContestCards::hud).orElse(Element.EMPTY))
                .preview(REWARDS_CARD, ContestCards.PREVIEW).build()));
        for (Setting<?> setting : List.of(PANEL, HOVER, TINT, SLOT_TEXT, ROWS, GUESS)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> {
                if (setting == GUESS) syncWindow();
                refresh();
            }));
        }
        ctx.own(() -> {
            leave();
            stopSampling();
            timer = null;
            ageTimer = null;
        });
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> updateHud()));
        ctx.own(values.observe(ContestWatch.RUNNING, state -> running(state.orElse(null))));
        ctx.own(values.observe(ContestMedals.PLAN, ignored -> {
            if (open != null) refresh();
        }));
        ctx.on(MenuChanged.class, event -> menu(event.menu()));
        for (var pattern : ContestRewardPatterns.CHAT) {
            ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), pattern, this::line));
        }
        load();
        menu(ctx.service(SkyblockState.class).menu());
    }

    private <T> void publish(ValueKey<T> key, java.util.function.Function<ContestTally, T> read) {
        var publisher = ctx.own(values.publish(key));
        outputs.add(t -> {
            T next = read.apply(t);
            if (Objects.equals(next, 0L) || Objects.equals(next, "")) next = null;
            if (Objects.equals(values.get(key).orElse(null), next)) return;
            if (next == null) publisher.clear();
            else publisher.set(next);
        });
    }

    private void load() {
        if (identified) {
            leave();
            chat = new ContestClaims();
            window = new ContestWindow();
        }
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        counted = identified && tracker.label("counted").isPresent();
        book = new ContestBook();
        if (identified) {
            var labels = new HashMap<String, String>();
            for (String key : List.of("state", "folded", "contests.0", "contests.1", "contests.2",
                    "contests.3", "contests.4", "contests.5")) {
                tracker.label(key).ifPresent(value -> labels.put(key, value));
            }
            book = ContestBook.decode(labels);
            pendingCounters.forEach((key, n) -> tracker.add(key, n));
            pendingCounters.clear();
            if (!pending.isEmpty()) {
                pending.forEach(change -> change.accept(book));
                pending.clear();
                save();
            }
        }
        refresh();
        syncWindow();
    }

    private void change(Consumer<ContestBook> operation) {
        operation.accept(book);
        if (identified) save();
        else pending.add(operation);
        refresh();
    }

    private void save() {
        var labels = book.encode();
        labels.forEach((key, text) -> {
            if (!tracker.label(key).filter(text::equals).isPresent()) tracker.setLabel(key, text);
        });
        for (int i = 0; i < 6; i++) {
            String key = "contests." + i;
            if (!labels.containsKey(key) && tracker.label(key).isPresent()) tracker.removeLabel(key);
        }
    }

    private void menu(Optional<Menu> menu) {
        var page = menu.flatMap(m -> ContestRead.page(m.title()));
        if (page.isEmpty()) {
            leave();
            return;
        }
        Menu current = menu.orElseThrow();
        if (current.equals(open)) return;
        closeViews();
        open = current;
        live = List.of();
        if (current.items().isEmpty()) return;
        var p = page.get();
        if (pages != p.pages()) visited.clear();
        pages = p.pages();
        visited.add(p.number());
        var read = Set.copyOf(visited);
        var entries = current.items().stream().map(ContestRead::read).flatMap(Optional::stream).toList();
        live = entries;
        long before = book.unclaimed();
        var now = clock.instant();
        change(b -> b.merge(entries, now, p, read));
        if (book.unclaimed() > before) {
            var m = tally.medals();
            triggers.fire(Id.of("garden.contest_rewards_waiting"), Map.of("count", tally.count(),
                    "brackets", tally.brackets(), "gold", m.gold(), "silver", m.silver(), "bronze", m.bronze()));
        }
    }

    private void syncWindow() {
        running(settings.get(GUESS) ? values.get(ContestWatch.RUNNING).orElse(null) : null);
    }

    private void stopSampling() {
        if (cropChanges != null) cropChanges.close();
        cropChanges = null;
    }

    private void syncTimer() {
        if (chat.active() || cropChanges != null) {
            if (timer == null) timer = ctx.scheduler().every(20, this::tick);
        } else if (timer != null) {
            timer.close();
            timer = null;
        }
    }

    private void tick() {
        if (chat.active()) chat.expire(clock.millis()).ifPresent(this::claim);
        if (cropChanges != null) {
            window.sample(clock.instant(), values.get(ContestWatch.CROPS).orElse(""), values.get(FarmingRate.CROP).orElse(""));
        }
        syncTimer();
    }

    private void running(Boolean active) {
        if (settings.get(GUESS) && Boolean.TRUE.equals(active)) {
            window.open(clock.instant(), values.get(ContestWatch.CROPS).orElse(""));
            if (cropChanges == null) cropChanges = values.observe(ContestWatch.CROPS,
                    crops -> window.open(clock.instant(), crops.orElse("")));
            syncTimer();
            return;
        }
        stopSampling();
        syncTimer();
        window.close(active).filter(g -> g.day() != book.lastGuess).ifPresent(g -> {
            change(b -> {
                if (g.day() != b.lastGuess) b.likely++;
                b.lastGuess = g.day();
            });
            triggers.fire(Id.of("garden.contest_likely"), Map.of("crop", g.crop()));
        });
    }

    private void line(TextMatch line) {
        long now = clock.millis();
        chat.accept(line, now).ifPresent(this::claim);
        chat.personal(line, now).ifPresent(result -> {
            var best = result.best();
            change(b -> b.bests.put(result.crop(), best));
            triggers.fire(Id.of("garden.contest_personal_best"), Map.of("crop", result.crop(),
                    "score", best.score(), "previous", best.previous(), "fortune", best.fortune()));
            double gain = best.gained();
            if (gain >= 0.01 && settings.get(BEST_GAIN)) ctx.service(Alerts.class).line(String.format(Locale.ROOT,
                    "%s best · +%.2f Fortune", result.crop(), gain), 5);
        });
        syncTimer();
    }

    private void add(String key, long n) {
        tracker.add(key, n);
        if (!identified) pendingCounters.merge(key, n, Long::sum);
    }

    private void claim(ContestClaims.Claim claim) {
        claim.rewards().forEach(this::add);
        add("claims", 1);
        change(b -> {
            for (var contest : claim.contests()) {
                var d = contest.date();
                b.claimed(contest.crop(), d.year(), d.season(), d.day());
            }
        });
        triggers.fire(Id.of("garden.contest_claimed"), Map.of("contests", (long) claim.contests().size(),
                "tickets", claim.count("jacob_tickets"), "carnival", claim.count("carnival_tickets"),
                "gold", claim.count("medals_gold"), "silver", claim.count("medals_silver"),
                "bronze", claim.count("medals_bronze"), "bits", claim.count("bits"), "books", claim.count("books")));
    }

    private void leave() {
        open = null;
        live = List.of();
        visited.clear();
        closeViews();
    }

    private void closeViews() {
        views.forEach(Subscription::close);
        views.clear();
    }

    // Age the visible HUD at the next change of wording without re-reading the book or menu.
    private void updateHud() {
        if (ageTimer != null) {
            ageTimer.close();
            ageTimer = null;
        }
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        if (!(island.equals("garden") || island.equals("hub")) || tally.count() + tally.likely() == 0) {
            if (values.get(REWARDS_CARD).isPresent()) hud.clear();
            return;
        }
        var card = tally.card();
        if (book.seenAt != null) {
            var now = clock.instant();
            var age = java.time.Duration.between(book.seenAt, now);
            String seen = ContestTally.ageText(book.seenAt, now);
            card = new ContestTally.Card(card.claim(), card.medals(), card.last(), seen, card.tickets());
            long unit = age.toDays() > 0 ? 86400 : 3600;
            long seconds = seen.isEmpty() ? 21601 - age.getSeconds() : unit - age.getSeconds() % unit;
            ageTimer = ctx.scheduler().after((int) Math.min(seconds, 86400) * 20, this::updateHud);
        }
        if (!values.get(REWARDS_CARD).filter(card::equals).isPresent()) hud.set(card);
    }

    private void refresh() {
        tally = ContestTally.from(book, settings.get(GUESS), clock.instant(),
                key -> identified ? (long) tracker.total(key) : pendingCounters.getOrDefault(key, 0L));
        outputs.forEach(output -> output.accept(tally));
        var medals = new HashMap<String, Integer>();
        book.stats().forEach((crop, stats) -> stats.best().ifPresent(b -> medals.put(crop, CropMedals.rank(b))));
        if (medals.isEmpty()) best.clear();
        else best.set(new CropMedals(medals));
        if (book.complete && !counted && identified) tracker.setLabel("counted", "true");
        counted |= book.complete;
        if (counted) {
            var stats = book.stats().values();
            won.forEach((medal, out) -> {
                long all = stats.stream().mapToLong(s -> s.brackets().getOrDefault(medal, 0L)).sum();
                long waiting = book.waiting.values().stream().filter(w -> w.bracket().orElse(null) == medal).count();
                out.set(Math.max(0L, all - waiting));
            });
        } else won.values().forEach(ValuePublisher::clear);
        updateHud();
        closeViews();
        if (open == null || open.items().isEmpty()) return;
        var cards = new ContestCards(tally, book,
                values.get(ContestMedals.PLAN).map(ContestPaceCards.Plan::crops).orElse(Map.of()));
        var panels = ctx.service(MenuPanels.class);
        var owner = ctx.featureId();
        if (settings.get(PANEL)) {
            var panel = cards.panel(settings.get(ROWS));
            views.add(panels.add(owner, contents -> open.equals(contents.menu().orElse(null)) ? panel : Element.EMPTY));
        }
        var hover = new HashMap<Integer, Element>();
        var marks = new HashMap<Integer, SlotDecoration>();
        for (var entry : live) {
            var e = book.waiting.containsKey(entry.date().index()) ? entry : entry.claimed();
            if (settings.get(HOVER)) hover.put(e.slot(), cards.hover(e));
            ContestCards.mark(e, settings.get(SLOT_TEXT), settings.get(TINT)).ifPresent(mark -> marks.put(e.slot(), mark));
        }
        if (!hover.isEmpty()) views.add(panels.addHover(owner, (menu, item, shift) -> menu.equals(open)
                ? hover.getOrDefault(item.slot(), Element.EMPTY) : Element.EMPTY));
        if (!marks.isEmpty()) views.add(ctx.service(SlotOverlays.class).addMenuSlots(owner, (item, menu) ->
                menu.equals(open) ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty()));
    }
}
