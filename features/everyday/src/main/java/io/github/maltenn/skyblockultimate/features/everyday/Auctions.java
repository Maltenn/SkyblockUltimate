package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.AuctionBid.State;
import io.github.maltenn.skyblockultimate.features.everyday.AuctionClaims.Part;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Local auction notices. The server's clickable message stays intact. */
@RegisterFeature(id = "everyday.auctions")
public final class Auctions implements Feature {
    public static final Setting<Boolean> OUTBID = Setting.toggle("everyday.auctions.outbid", true);
    public static final Setting<Boolean> SOLD = Setting.toggle("everyday.auctions.sold", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("everyday.auctions.marks", true);
    public static final Setting<Boolean> ENDING_SOON = Setting.toggle("everyday.auctions.ending_soon", true);
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber("everyday.auctions.outbid_cooldown", 30, 0, 3600).onlyIf(OUTBID);
    public static final Setting<Long> WARN = Setting.wholeNumber("everyday.auctions.ending_warn", 60, 1, 3600);

    public static final Setting<Boolean> COLLECT = Setting.toggle("everyday.auctions.to_collect", true);

    private static final ValueKey<Card> CARD = ValueKey.of("auctions.card", Card.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("auctions.happening", Boolean.class);

    /**
     * A bid of the player's that somebody beat, for {@link Now}.
     *
     * @param top the bid to beat, 0 when not known
     * @param heard epoch second chat said so, 0 once the player bid again or saw it in a menu
     * @param end epoch second it ends, 0 when not known to the second
     */
    record Beaten(String item, long top, long heard, long end) {}
    record AllBeaten(List<Beaten> bids) {}
    static final ValueKey<AllBeaten> BEATEN = ValueKey.of("auctions.beaten", AllBeaten.class);
    /** Item to the second chat told of a higher bid. A warp starts the feature again and must not lose the news. */
    private static final Kept<Map<String, Long>> HEARD = new Kept<>(HashMap::new);

    private record Row(String item, long top, long seconds, boolean unsure, State state) {
        Element draw() {
            Tone tone = switch (state) {
                case LEADING -> Tone.SUCCESS;
                case OUTBID -> Tone.DANGER;
                default -> Tone.NEUTRAL;
            };
            String left = seconds > 0 ? " · " + (unsure ? "~" : "") + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)) + " left" : "";
            // Red alone must not carry the news.
            return Ui.row(item, (state == State.OUTBID ? "Outbid · " : "") + (top > 0 ? Format.shortNumber(top) + " coins" : "No bid") + left, tone);
        }
    }

    /**
     * @param collect auctions of the player's own that are over; {@code coins} of them, 0 when not known
     * @param old seen a day ago or more in a co-op, where another member may have collected them since
     * @param urgent whether a bid needs a look now
     */
    record Card(List<Row> rows, Part collect, Part old, boolean urgent) {
        Element draw() {
            if (rows.isEmpty() && collect.count() + old.count() == 0) return Element.EMPTY;
            // The colours of the rows in words, so the title line says something.
            long lost = rows.stream().filter(row -> row.state == State.OUTBID).count();
            long leading = rows.stream().filter(row -> row.state == State.LEADING).count();
            Element state = lost > 0 ? Ui.value(lost + " outbid", Tone.DANGER)
                    : leading > 0 ? Ui.value(leading + " leading", Tone.SUCCESS) : Element.EMPTY;
            List<Element> lines = new ArrayList<>();
            rows.forEach(row -> lines.add(row.draw()));
            // A folded card shows its first lines.
            int at = urgent ? lines.size() : 0;
            if (old.count() > 0) lines.add(at, line("Seen " + old.days() + "d ago", old, Tone.NEUTRAL));
            if (collect.count() > 0) lines.add(at, line("To collect", collect, Tone.SUCCESS));
            return Ui.card(Ui.header(rows.isEmpty() ? "Auctions" : "Bids", state), lines);
        }

        private static Element line(String label, Part part, Tone tone) {
            return Ui.row(label, part.count() + (part.count() == 1 ? " auction" : " auctions")
                    + (part.coins() > 0 ? " · " + Format.shortNumber(part.coins()) : ""), tone);
        }
    }

    private record Rival(String item, String bidder) {}

    private final AuctionListings listings = new AuctionListings();
    private final AuctionClaims claims = new AuctionClaims();
    private final Map<String, AuctionBid> bids = new LinkedHashMap<>();
    private final Map<Rival, Long> duplicates = new HashMap<>();
    private final Map<String, Long> titles = new HashMap<>();
    private InstantSource clock;
    private Values values;
    private Alerts alerts;
    private Prices prices;
    private ItemUpgrades costs;
    private Settings settings;
    private Triggers triggers;
    private Tracker tracker;
    private SessionCard session;
    private Scheduler scheduler;
    private ValuePublisher<Long> leading, count, next, lastBy, sold, running, collect, collectCoins, seenDays;
    private ValuePublisher<String> lastItem;
    private ValuePublisher<Boolean> happening;
    private ValuePublisher<Card> card;
    private ValuePublisher<AllBeaten> beaten;
    private Map<String, Long> heard;
    private long recentUntil;
    private String recentItem = "";
    /** The open page of one auction was counted already. */
    private boolean viewed;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        prices = context.service(Prices.class);
        try {
            costs = context.service(ItemUpgrades.class);
        } catch (IllegalStateException unavailable) {
            // The upgrade catalogue is optional in replays.
        }
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("auctions"));
        session = SessionCard.of(context);
        scheduler = context.scheduler();
        values = context.service(Values.class);
        leading = context.own(values.publish(ValueKey.of("auctions.leading", Long.class)));
        count = context.own(values.publish(ValueKey.of("auctions.outbid", Long.class)));
        next = context.own(values.publish(ValueKey.of("auctions.next_end_seconds", Long.class)));
        lastItem = context.own(values.publish(ValueKey.of("auctions.last_outbid_item", String.class)));
        lastBy = context.own(values.publish(ValueKey.of("auctions.last_outbid_by", Long.class)));
        sold = context.own(values.publish(ValueKey.of("auctions.sold_coins", Long.class)));
        running = context.own(values.publish(ValueKey.of("auctions.listings", Long.class)));
        collect = context.own(values.publish(ValueKey.of("auctions.to_collect", Long.class)));
        collectCoins = context.own(values.publish(ValueKey.of("auctions.to_collect_coins", Long.class)));
        seenDays = context.own(values.publish(ValueKey.of("auctions.to_collect_seen_days", Long.class)));
        happening = context.own(values.publish(SHOW));
        card = context.own(values.publish(CARD));
        beaten = context.own(values.publish(BEATEN));
        heard = HEARD.open(context);
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.auctions").hiddenByDefault().name("Bids")
                .placement(Placement.below(Id.of("everyday.mayor"), 4))
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(SHOW).orElse(false))
                .content(r -> r.get(CARD).map(Card::draw).orElse(Element.EMPTY))
                .preview(CARD, new Card(List.of(new Row("Hyperion", 1000000, 42, false, State.LEADING),
                        new Row("Firedust Dagger", 559083, 193, false, State.OUTBID)), new Part(2, 12400000, 0), Part.NONE, true))
                .build()));

        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.addMenuSlots(context.featureId(), (slot, menu) -> settings.get(MARKS)
                ? mark(slot, menu) : Optional.empty()));
        context.own(settings.onChange(MARKS, ignored -> overlays.refreshMarks()));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), AuctionPatterns.BID_PLACED, this::placed));
        context.own(chat.on(context.featureId(), AuctionPatterns.OUTBID, this::outbid));
        context.own(chat.on(context.featureId(), AuctionPatterns.SOLD, this::sale));
        context.own(chat.on(context.featureId(), AuctionPatterns.COLLECTED, m -> {
            alerts.settled("sold/" + m.group("item"));
            alerts.settled("over/" + m.group("item"));
            if (claims.collected(m.group("item"), m.number("coins"))) saveClaims();
            triggers.fire(Id.of("auction.collected"), Map.of("item", m.group("item"), "coins", m.number("coins")));
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> restore())));
        restore();
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        context.on(MenuChanged.class, change -> {
            if (change.menu().filter(m -> m.type().equals("auction_view")).isEmpty()) viewed = false;
            change.menu().ifPresent(this::menu);
        });
        context.scheduler().every(20, () -> update(false));
    }

    private void restore() {
        heard = HEARD.of(values);
        duplicates.clear();
        titles.clear();
        recentUntil = 0;
        lastItem.clear();
        lastBy.clear();
        AuctionBid.restore(tracker.label("bids").orElse(""), bids);
        AuctionBid.restoreCopies(tracker.label("bid_copies").orElse(""), bids);
        listings.restore(tracker.label("listings").orElse(""));
        claims.restore(tracker.label("to_collect").orElse(""));
        update(false);
    }

    private AuctionBid current(String item, long now) {
        AuctionBid bid = bids.get(item);
        if (bid == null || bid.stale(now) || bid.over(now)) {
            bid = new AuctionBid(item);
        }
        bid.seen = now;
        bids.put(item, bid);
        return bid;
    }

    private void placed(TextMatch match) {
        AuctionBid bid = current(match.group("item"), clock.instant().getEpochSecond());
        bid.top = bid.mine = match.number("coins");
        bid.state = State.LEADING;
        heard.remove(bid.item);
        alerts.settled("outbid/" + bid.item);
        update(true);
    }

    private void outbid(TextMatch match) {
        long millis = clock.millis();
        String item = match.group("item");
        String bidder = match.group("bidder");
        Rival rival = new Rival(item, bidder);
        boolean duplicate = duplicates.getOrDefault(rival, Long.MIN_VALUE) > millis;
        if (duplicate && bids.get(item) != null && bids.get(item).state == State.OUTBID) return;
        long by = match.number("by");
        AuctionBid bid = current(item, clock.instant().getEpochSecond());
        bid.state = State.OUTBID;
        bid.top = bid.mine == 0 ? 0 : bid.mine + by;
        if (duplicate) {
            update(true);
            return;
        }
        duplicates.put(rival, millis + 5000);
        long second = millis / 1000;
        heard.values().removeIf(at -> second - at > 3600);
        heard.put(item, second);
        recentItem = item;
        recentUntil = millis + 60000;
        tracker.add("outbid", 1);
        lastItem.set(item);
        lastBy.set(by);
        update(true);
        triggers.fire(Id.of("auction.outbid"), Map.of("item", item, "bidder", bidder, "by", by, "top_bid", bid.top));
        Long previous = titles.get(item);
        if (!settings.get(OUTBID) || (previous != null && millis - previous < settings.get(COOLDOWN) * 1000)) return;
        titles.put(item, millis);
        if (alerts.hold("outbid/" + item, "Outbid on " + item, true)) return;
        alerts.notice(Ui.COIN, "Outbid on " + item, 3);
        // Hypixel's own line names the bidder. Ours only speaks when it knows how the price compares.
        if (bid.top > 0) {
            String comparison = BidCopy.comparison(bid, prices);
            if (!comparison.isEmpty()) {
                alerts.chat(bidder + " bid " + coins(by) + " more · top bid " + coins(bid.top) + " · " + comparison);
            }
        }
        alerts.sound(bid.end > 0 && bid.slack == 0 && bid.end - bid.seen < 120 ? Alerts.Sound.WARNING : Alerts.Sound.PING);
    }

    private static String coins(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private void sale(TextMatch match) {
        String item = match.group("item");
        long amount = match.number("coins");
        alerts.settled("over/" + item);
        tracker.add("sold_coins", amount);
        sold.set((long) tracker.session("sold_coins"));
        if (listings.sold(item, amount)) saveListings();
        claims.sold(item, amount, clock.instant().getEpochSecond());
        saveClaims();
        triggers.fire(Id.of("auction.sold"), Map.of("item", item, "buyer", match.group("buyer"), "coins", amount));
        // Hypixel's own line says it with a button. Ours only says it again after a fight, where that line is long gone.
        if (settings.get(SOLD)) alerts.hold("sold/" + item + "/" + amount, "Sold " + item + " for " + Format.shortNumber(amount), true);
    }

    /** Green: coins or an item wait to be claimed. Red: an expired auction to take back. Orange: outbid. */
    static Optional<SlotDecoration> mark(MenuItem slot, Menu menu) {
        boolean own = menu.type().equals("manage_auctions");
        if (!own && !menu.type().equals("your_bids") || slot.slot() >= menu.slots()) return Optional.empty();
        return AuctionBid.status(slot).flatMap(state -> switch (state) {
            case ENDED -> Optional.of(SlotDecoration.highlight(0x6050FA7B));
            case EXPIRED -> Optional.of(SlotDecoration.highlight(0x60F7768E));
            case OUTBID -> own ? Optional.empty() : Optional.of(SlotDecoration.highlight(0x60FF9E64));
            default -> Optional.empty();
        });
    }

    private void menu(Menu menu) {
        if (!menu.type().equals("your_bids") && !menu.type().equals("manage_auctions")
                && !menu.type().equals("auction_view")) return;
        long now = clock.instant().getEpochSecond();
        if (menu.type().equals("manage_auctions")) {
            alerts.settled("sold");
            alerts.settled("over");
            if (listings.read(menu, now)) saveListings();
        }
        if (menu.type().equals("manage_auctions")) {
            if (claims.read(menu, now)) saveClaims();
        } else if (menu.type().equals("auction_view") && !viewed && claims.opened(menu, now)) {
            viewed = true;
            saveClaims();
        }
        boolean changed = false;
        for (MenuItem slot : menu.items()) {
            String item = slot.name().strip();
            if (item.isEmpty() || slot.slot() >= menu.slots()) continue;
            AuctionBid bid = bids.get(item);
            if (bid == null || bid.stale(now)) bid = new AuctionBid(item);
            // Looking around before a bid: the auction looked at last is the one a bid goes to.
            boolean browsing = bid.state == State.VIEWED && bid.mine == 0;
            if (!bid.read(slot, menu.type(), now)) continue;
            if (bid.state != State.ENDED && bid.state != State.EXPIRED && slot.auctionItem().isPresent()) {
                BidCopy copy = BidCopy.read(slot.auctionItem().get(), prices, costs);
                bid.copy = bid.copy == null || browsing ? copy : bid.copy.and(copy);
            }
            changed = true;
            // Read in a menu: the player knows how this bid stands.
            alerts.settled("outbid/" + item);
            heard.remove(item);
            // An auction page can be anybody's. Your own expired ones are in Manage Auctions.
            if (bid.state == State.EXPIRED && menu.type().equals("auction_view")) {
                bids.remove(item);
                continue;
            }
            bids.put(item, bid);
        }
        if (changed) update(true);
    }

    private void saveListings() {
        if (listings.size() == 0) tracker.removeLabel("listings");
        else tracker.setLabel("listings", listings.encode());
        running.set((long) listings.size());
    }

    private void saveClaims() {
        if (claims.size() == 0) tracker.removeLabel("to_collect");
        else tracker.setLabel("to_collect", claims.encode());
        update(false);
    }

    /** Hypixel says when an auction sells, not when its time runs out. Sold while you were away also waits there. */
    private void ended(long now) {
        List<AuctionListings.Listing> over = listings.ended(now);
        if (over.isEmpty()) return;
        saveListings();
        over.forEach(listing -> claims.ended(listing, now));
        saveClaims();
        for (var listing : over) {
            triggers.fire(Id.of("auction.listing_ended"), Map.of("item", listing.item(), "price", listing.price()));
        }
        if (settings.get(SOLD)) {
            var ended = over;
            session.unlessCarried(scheduler, SessionCard.AUCTIONS, () -> {
                var left = ended.stream().filter(l -> !alerts.hold("over/" + l.item(), l.item() + ": auction over", false)).toList();
                if (left.isEmpty()) return;
                alerts.notice("minecraft:gold_ingot", (left.size() == 1 ? left.getFirst().item() + ": auction"
                        : left.size() + " auctions") + " over, collect at the Auction House", 4);
            });
        }
    }

    private void update(boolean changed) {
        long now = clock.instant().getEpochSecond();
        ended(now);
        if (claims.forgetOld(now)) saveClaims();
        running.set((long) listings.size());
        collect.set((long) claims.size());
        claims.coins().ifPresentOrElse(collectCoins::set, collectCoins::clear);
        // Anybody in a co-op can collect for all of them, and only the own chat line would tell.
        boolean coop = values.get(SkyblockValues.COOP).orElse(false);
        Part old = coop ? claims.part(true, now) : Part.NONE;
        if (old.count() > 0) seenDays.set(old.days());
        else seenDays.clear();
        long millis = clock.millis();
        duplicates.values().removeIf(until -> until <= millis);
        titles.values().removeIf(time -> millis - time >= 3600000);
        changed |= bids.values().removeIf(bid -> bid.stale(now));
        long leaders = 0, nearest = Long.MAX_VALUE;
        List<Row> rows = new ArrayList<>();
        List<Row> warnings = new ArrayList<>();
        List<Beaten> lost = new ArrayList<>();
        for (AuctionBid bid : bids.values()) {
            if (!bid.active() || bid.over(now)) continue;
            long left = bid.left(now);
            if (left > 0) nearest = Math.min(nearest, left);
            Row row = new Row(bid.item, bid.top, left, bid.slack > 0, bid.state);
            rows.add(row);
            if (bid.state == State.OUTBID) {
                lost.add(new Beaten(bid.item, bid.top, heard.getOrDefault(bid.item, 0L), bid.slack > 0 ? 0 : bid.end));
            }
            if (bid.state != State.LEADING) continue;
            leaders++;
            if (!bid.warned && left > 0 && bid.end - now <= settings.get(WARN)) {
                warnings.add(bid.slack == 0 ? row : new Row(bid.item, bid.top, bid.end + bid.slack - now, true, bid.state));
                bid.warned = true;
                changed = true;
            }
        }
        if (changed) {
            tracker.setLabel("bids", bids.values().stream().map(AuctionBid::encode).collect(Collectors.joining("\n")));
            String copies = bids.values().stream().filter(bid -> bid.copy != null).map(AuctionBid::encodeCopy)
                    .collect(Collectors.joining("\n"));
            if (copies.isEmpty()) tracker.removeLabel("bid_copies");
            else tracker.setLabel("bid_copies", copies);
        }
        if (lost.isEmpty()) beaten.clear();
        else beaten.set(new AllBeaten(List.copyOf(lost)));
        leading.set(leaders);
        count.set((long) tracker.session("outbid"));
        sold.set((long) tracker.session("sold_coins"));
        if (nearest == Long.MAX_VALUE) next.clear();
        else next.set(nearest);
        boolean recent = millis < recentUntil;
        happening.set(recent || nearest <= 600 || claims.size() > 0 && settings.get(COLLECT));
        rows.sort(Comparator.comparingLong(row -> recent && recentItem.equals(row.item) ? -1
                : row.seconds == 0 ? Long.MAX_VALUE : row.seconds));
        card.set(new Card(rows.stream().limit(4).toList(), settings.get(COLLECT) ? coop ? claims.part(false, now) : claims.all() : Part.NONE,
                settings.get(COLLECT) ? old : Part.NONE, recent || nearest <= 600));
        for (Row row : warnings) {
            triggers.fire(Id.of("auction.ending_soon"), Map.of("item", row.item, "seconds", row.seconds, "leading", true));
            if (settings.get(ENDING_SOON)) {
                alerts.notice(Ui.COIN, row.item + " · your bid leads, ends " + (row.unsure
                        ? "within " + SkyblockCalendar.countdown(Duration.ofSeconds(row.seconds)) : "in " + row.seconds + "s"), 3);
            }
        }
    }
}
