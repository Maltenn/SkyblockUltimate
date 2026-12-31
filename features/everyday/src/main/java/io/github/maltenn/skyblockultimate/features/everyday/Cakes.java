package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import java.util.function.*;

@RegisterFeature(id = "everyday.cakes")
public final class Cakes implements Feature {
    public static final Setting<Boolean> AH_MISSING = Setting.toggle("everyday.cakes.ah_missing", true);
    public static final Setting<Boolean> OWNED = Setting.toggle("everyday.cakes.owned", false);
    public static final Setting<Boolean> AH_PANEL = Setting.toggle("everyday.cakes.ah_panel", true);
    public static final Setting<Boolean> BAG_PANEL = Setting.toggle("everyday.cakes.bag_panel", true);
    public static final Setting<Boolean> REMINDER = Setting.toggle("everyday.cakes.reminder", false);
    public static final Setting<Boolean> LAST_CALL = Setting.toggle("everyday.cakes.last_call", false);

    static final ValueKey<Long> COUNT = ValueKey.of("everyday.cakes_owned", Long.class);
    static final ValueKey<Long> MISSING = ValueKey.of("everyday.cakes_missing", Long.class);
    static final ValueKey<Long> NEWEST = ValueKey.of("everyday.cakes_newest", Long.class);
    static final ValueKey<Long> IN_BAG = ValueKey.of("everyday.cakes_in_bag", Long.class);
    static final ValueKey<Boolean> CLAIMED = ValueKey.of("everyday.cake_claimed", Boolean.class);

    public static void registerPatterns(BiConsumer<String, TextPattern> observed, Consumer<TextPattern> unverified) {
        observed.accept("SkyHanni CakeTracker.kt cake.name, Skyblocker NewYearCakesHelper.java", CakePatterns.NAME);
        observed.accept("SkyHanni CakeTracker.kt cake.purchased, Skyblocker NewYearCakesHelper.java", CakePatterns.PURCHASED);
        observed.accept("SkyHanni CakeTracker.kt cake.baker.claimed, NewYearCakeReminder.kt", CakePatterns.CLAIMED);
        observed.accept("Skyblocker NewYearCakeBagHelper.java, SkyHanni CakeTracker.kt cake.container", CakePatterns.BAG);
        observed.accept("SBU 2026-12-14-menus, SkyHanni StorageApi.kt, CakeTracker.kt cake.container", CakePatterns.ENDER);
        observed.accept("SBU 2026-12-14-menus, SkyHanni StorageApi.kt, CakeTracker.kt cake.container", CakePatterns.PACK);
        observed.accept("SkyHanni CakeTracker.kt cake.container", CakePatterns.CHEST);
        observed.accept("SkyHanni NewYearCakeReminder.kt", CakePatterns.BAKER);
        observed.accept("SBU 2026-12-14-menus tick 12019 NEW_YEAR_CAKE_BAG", CakePatterns.BONUS);
    }

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(FeatureContext ctx, ValueKey<T> key) {
            publisher = ctx.own(ctx.service(Values.class).publish(key));
        }

        void set(T next) {
            if (Objects.equals(last, next)) return;
            last = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private FeatureContext ctx;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Output<Long> count, missing, newest, inBag;
    private Output<Boolean> claimed;
    private CakeBook book;
    private final List<Subscription> views = new ArrayList<>();
    private Menu auction;
    private MenuContents last;
    private Subscription storageView;
    private Element bagPanel = Element.EMPTY;
    private Element auctionPanel = Element.EMPTY;
    private int latest = -1;
    private Subscription timer;
    private boolean polling;

    @Override public void activate(FeatureContext context) {
        ctx = context;
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("cakes"));
        clock = ctx.service(InstantSource.class);
        count = new Output<>(ctx, COUNT);
        missing = new Output<>(ctx, MISSING);
        newest = new Output<>(ctx, NEWEST);
        inBag = new Output<>(ctx, IN_BAG);
        claimed = new Output<>(ctx, CLAIMED);
        ctx.own(this::leave);
        ctx.own(() -> storageView.close());
        ctx.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        ctx.on(InventorySnapshot.class, event -> update("inventory", CakeRead.scan(event.slots().values())));
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), CakePatterns.CLAIMED, ignored -> claim()));
        for (var toggle : List.of(AH_MISSING, OWNED, AH_PANEL, BAG_PANEL, REMINDER, LAST_CALL)) {
            settings.get(toggle);
            ctx.own(settings.onChange(toggle, ignored -> {
                refresh();
                check();
            }));
        }
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> restore())));
        ctx.on(GameContextChanged.class, ignored -> {
            leave();
            invalidateStorage();
            check();
        });
        ctx.on(ServerChanged.class, ignored -> leave());
        restore();
        menu(ctx.service(SkyblockState.class).menu().orElse(null));
    }

    private void restore() {
        last = null;
        invalidateStorage();
        book = CakeBook.decode(tracker::label);
        latest = CakeBook.newest(clock.instant());
        refresh();
        check();
    }

    private void save() {
        book.encode().forEach((key, value) -> {
            if (tracker.label(key).filter(value::equals).isEmpty()) tracker.setLabel(key, value);
        });
    }

    private void update(String place, CakeRead read) {
        boolean changed = bonus(read.bonus());
        if (place != null && !book.unchanged(place, read.years())) {
            int year = SkyblockCalendar.at(clock.instant()).year();
            boolean newCurrent = read.years().years().contains(year) && !book.owned().years().contains(year);
            var added = book.put(place, read.years());
            if (newCurrent) claim();
            for (int y : added.years()) {
                ctx.service(Triggers.class).fire(Id.of("everyday.cake_added"), Map.of("year", y, "place", place));
            }
            changed = true;
        }
        if (changed) {
            save();
            refresh();
            check();
        }
    }

    private boolean bonus(int health) {
        if (health < 0 || book.bagBonus == health) return false;
        book.bagBonus = health;
        return true;
    }

    // The panel registry caches equal contents even across islands and setting changes.
    private void invalidateStorage() {
        if (storageView != null) storageView.close();
        storageView = ctx.service(MenuPanels.class).add(ctx.featureId(), this::storage);
    }

    private Element storage(MenuContents contents) {
        if (contents.equals(last)) return bagPanel;
        last = null;
        bagPanel = Element.EMPTY;
        if (contents.menu().isEmpty() || contents.items().isEmpty()) {
            last = contents;
            return Element.EMPTY;
        }
        var menu = contents.menu().orElseThrow();
        // A chest on another player's island holds that player's cakes.
        String place = CakeRead.place(menu.title(), values.get(SkyblockValues.GUEST).orElse(false) ? ""
                : values.get(SkyblockValues.ISLAND).orElse(""));
        if (place != null) {
            update(place, CakeRead.scan(contents.items()));
            if ("bag".equals(place) && settings.get(BAG_PANEL)) bagPanel = CakeMarks.bagPanel(book, latest);
        } else if (menu.items().isEmpty()) {
            // Otherwise MenuChanged already checked all IDs, including bags in unrelated menus.
            // Rendered stacks can arrive before the captured slots.
            for (var item : contents.items()) {
                if (item.id().equals("NEW_YEAR_CAKE_BAG")) readBonus(item.lore());
            }
        }
        last = contents;
        return bagPanel;
    }

    private void readBonus(List<String> lore) {
        if (bonus(CakeRead.health(lore))) {
            save();
            inBag.set((long) book.bagBonus);
            if (auction != null) refreshAuction();
        }
    }

    private void menu(Menu menu) {
        if (menu == null) {
            leave();
            return;
        }
        if (CakePatterns.BAKER.compiled().matcher(menu.title()).matches()) claim();
        // Read the bonus even in non-storage menus and in replays without rendered stacks.
        for (var item : menu.items()) {
            if (item.skyblockId().orElse("").equals("NEW_YEAR_CAKE_BAG")) readBonus(item.lore());
        }
        if (CakeMarks.auction(menu)) {
            if (menu.equals(auction)) return;
            auction = menu;
            refreshAuction();
        } else if (auction != null) leave();
    }

    private void leave() {
        closeViews();
        auction = null;
        last = null;
        bagPanel = Element.EMPTY;
    }

    private void closeViews() {
        views.forEach(Subscription::close);
        views.clear();
    }

    private void refreshAuction() {
        closeViews();
        var marks = CakeMarks.build(auction, book.owned(), settings.get(AH_MISSING), settings.get(OWNED));
        if (!marks.marks().isEmpty()) {
            views.add(ctx.service(SlotOverlays.class).addMenuSlots(ctx.featureId(), (item, menu) ->
                    menu.equals(auction) ? Optional.ofNullable(marks.marks().get(item.slot())) : Optional.empty()));
        }
        if (settings.get(AH_PANEL)) {
            auctionPanel = marks.panel(auction.type().equals("auction_view"), book.bagOutOfDate());
            views.add(ctx.service(MenuPanels.class).add(ctx.featureId(), contents ->
                    contents.menu().filter(menu -> menu.equals(auction)).isPresent() ? auctionPanel : Element.EMPTY));
        }
    }

    private void refresh() {
        int size = book.owned().size();
        count.set(size == 0 ? null : (long) size);
        newest.set((long) latest);
        missing.set(latest - book.owned().years().stream().filter(y -> y <= latest).count());
        inBag.set(book.bagBonus < 0 ? null : (long) book.bagBonus);
        if (auction != null) refreshAuction();
        if (last != null && last.menu().isPresent() && !last.items().isEmpty()
                && CakePatterns.BAG.compiled().matcher(last.menu().orElseThrow().title()).matches()) {
            bagPanel = settings.get(BAG_PANEL) ? CakeMarks.bagPanel(book, latest) : Element.EMPTY;
            invalidateStorage();
        }
    }

    private void claim() {
        Instant now = clock.instant();
        if (!SkyblockEvent.NEW_YEAR.current(now).isActive(now)) return;
        int year = SkyblockCalendar.at(now).year();
        if (book.claimedYear == year) return;
        book.claimedYear = year;
        save();
        claimed.set(true);
        ctx.service(Triggers.class).fire(Id.of("everyday.cake_claimed"), Map.of("year", year));
    }

    private void check() {
        Instant now = clock.instant();
        var window = SkyblockEvent.NEW_YEAR.current(now);
        boolean active = window.isActive(now);
        int year = CakeBook.newest(now);
        if (year != latest) {
            latest = year;
            refresh();
        }
        claimed.set(active ? book.claimedYear == year : null);
        if (active && book.claimedYear != year && (book.bagSeen() || book.owned().size() > 0)) {
            // The last call says it all: both lines at once would leave only one of them readable.
            if (settings.get(LAST_CALL) && book.lastCallYear != year && !now.isBefore(window.end().minusSeconds(600))) {
                book.lastCallYear = year;
                if (settings.get(REMINDER)) book.remindedYear = year;
                save();
                long minutes = Math.max(1, Math.round(Duration.between(now, window.end()).toSeconds() / 60.0));
                ctx.service(Alerts.class).asked("New Year Cake: " + minutes + " min left", 4);
            } else if (settings.get(REMINDER) && book.remindedYear != year) {
                book.remindedYear = year;
                save();
                // The clock may have sent the player there a minute ago.
                if (!OneVoice.of(ctx).told(OneVoice.NEW_YEAR_CAKE, Duration.ofMinutes(10))) {
                    ctx.service(Alerts.class).asked("New Year Cake: visit the Baker", 4);
                }
            }
        }
        long wait = Duration.between(now, window.start()).getSeconds();
        boolean near = active || wait <= 60;
        if (timer != null && near == polling) return;
        if (timer != null) timer.close();
        polling = near;
        if (near) timer = ctx.scheduler().every(20, this::check);
        else timer = ctx.scheduler().after((int) Math.min(Integer.MAX_VALUE, (wait - 60) * 20), () -> {
            timer = null;
            check();
        });
    }
}
