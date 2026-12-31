package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "items.stonks")
public final class Stonks implements Feature {
    private static final TitleMatch TITLE = new TitleMatch(StonksPatterns.TITLE);
    private static final String ID = "items.stonks";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Long> REMIND_MINUTES = Setting.wholeNumber(ID + ".remind_minutes", 5, 0, 30);
    public static final Setting<Boolean> RESULT_LINE = Setting.toggle(ID + ".result_line", true);
    /** Also for players who never opened the auction, so it is a choice. */
    public static final Setting<Boolean> NEW_ROUND = Setting.toggle(ID + ".new_round", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);

    public static final ValueKey<Long> SECONDS = ValueKey.of(ID + "_seconds", Long.class);
    public static final ValueKey<Long> BID = ValueKey.of(ID + "_bid", Long.class);
    public static final ValueKey<Long> POSITION = ValueKey.of(ID + "_position", Long.class);
    public static final ValueKey<Long> BEST_PROFIT = ValueKey.of(ID + "_best_profit", Long.class);
    static final ValueKey<StonksCard> CARD = ValueKey.of(ID + ".card", StonksCard.class);

    private InstantSource clock;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private Prices prices;
    private BazaarTax tax;
    private Election election;
    private ValuePublisher<Long> seconds, bid, position, bestProfit;
    private ValuePublisher<StonksCard> card;
    private String profile;
    private StonksRound round = StonksRound.EMPTY;
    private List<StonksReading.Rank> ranks = List.of();
    private StonksPanel panel = StonksPanel.EMPTY;
    private boolean open;
    private Values values;
    private HelpOffers.Handle help;
    /** The reminder came in this lobby, and the auction was not opened since. */
    private boolean offered;

    @Override
    public void activate(FeatureContext context) {
        var owner = context.featureId();
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(owner);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        tax = context.service(BazaarTax.class);
        election = context.service(Election.class);
        values = context.service(Values.class);
        help = context.own(context.service(HelpOffers.class).open(owner));
        offered = false;
        seconds = context.own(values.publish(SECONDS));
        bid = context.own(values.publish(BID));
        position = context.own(values.publish(POSITION));
        bestProfit = context.own(values.publish(BEST_PROFIT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Stonks Auction")
                .placement(Placement.screen(Anchor.TOP_LEFT, 8, 8)).takesTurns("everyday.event_timers", 20)
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(CARD).map(StonksCard::happening).orElse(false))
                .content(r -> r.get(CARD).map(c -> c.draw(r.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .preview(CARD, new StonksCard(245L, 2500500L, 100L, false, true)).build()));
        context.own(context.service(MenuPanels.class).add(owner, contents ->
                open && settings.get(PANEL) && contents.menu().filter(Stonks::auction).isPresent()
                        ? panel.panel() : Element.EMPTY));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, StonksPatterns.PLACED, match -> confirmation(match, false)));
        context.own(chat.on(owner, StonksPatterns.RAISED, match -> confirmation(match, true)));
        context.on(MenuChanged.class, e -> menu(e.menu().orElse(null)));
        context.on(PricesUpdated.class, e -> reprice());
        context.own(values.observe(BazaarTax.PERCENT, ignored -> reprice()));
        context.on(ElectionUpdated.class, e -> tick());
        context.own(settings.onChange(HUD, ignored -> tick()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        context.own(context.scheduler().every(20, () -> {
            if (round != StonksRound.EMPTY || follows() && StonksRound.unread(now(), election.snapshot()) > 0) tick();
        }));
    }

    private long now() { return clock.instant().getEpochSecond(); }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        if (profile != null) {
            open = false;
            offered = false;
            help.clear();
            seconds.clear();
            round = StonksRound.EMPTY;
            ranks = List.of();
            reprice();
        }
        profile = id;
        if (id != null) {
            var pending = round;
            round = tracker.label("round").map(StonksCodec::decode).orElse(StonksRound.EMPTY);
            if (!pending.equals(StonksRound.EMPTY)) {
                if (round.ended(now()) && pending.late() == 0) round = StonksRound.EMPTY;
                change(round.merge(pending));
            }
        }
        publishBid();
        tick();
    }

    private void change(StonksRound next) {
        if (round.equals(next)) return;
        round = next;
        if (profile != null) tracker.setLabel("round", StonksCodec.encode(round));
    }

    private static boolean auction(Menu menu) {
        return TITLE.test(menu.title());
    }

    private void menu(Menu menu) {
        open = menu != null && auction(menu);
        if (!open) return;
        var paper = menu.item(menu.title()).orElse(null);
        if (paper == null) {
            open = false;
            return;
        }
        offered = false;
        help.clear();
        alerts.settled("round");
        var read = StonksReading.parse(paper.lore());
        long now = now();
        if (round.ended(now)) tick();
        change(round.read(read, now));
        ranks = read.ranks();
        reprice();
        publishBid();
        tick();
    }

    private void confirmation(TextMatch match, boolean increase) {
        long amount;
        try {
            amount = match.number("amount");
        } catch (NumberFormatException ignored) {
            return;
        }
        if (round.ended(now())) tick();
        change(round.bid(amount, increase, now()));
        publishBid();
        tick();
    }

    private void reprice() {
        if (ranks.isEmpty() && panel == StonksPanel.EMPTY) return;
        panel = StonksPanel.build(ranks, prices, tax.rate());
        if (panel.best() == null) bestProfit.clear();
        else bestProfit.set(panel.best());
    }

    private void publishBid() {
        boolean current = !round.ended(now());
        if (current && round.hasBid()) bid.set(round.bid());
        else bid.clear();
        if (current && round.position() != null && round.position() > 0) position.set(round.position());
        else position.clear();
    }

    /** Whether this player ever looked at the auction on this profile, or asked to hear of every round. */
    private boolean follows() {
        return settings.get(NEW_ROUND) || round != StonksRound.EMPTY
                || profile != null && tracker.label("round").isPresent();
    }

    /** No countdown was read for this round: its end is worked out and only shown with the details key. */
    private void estimate(long now, long guess) {
        long end = guess > now ? guess : follows() ? StonksRound.unread(now, election.snapshot()) : 0;
        if (end > now && settings.get(HUD)) card.set(new StonksCard(end - now, null, null, true, false));
        else card.clear();
        started(now, end);
    }

    /** One line and one trigger as the round before runs out, not when the player comes back to a later one. */
    private void started(long now, long end) {
        if (profile == null || end <= now) return;
        long before = tracker.label("seen").flatMap(SavedNumbers::whole).orElse(0L);
        if (end <= before + 300) return;
        tracker.setLabel("seen", Long.toString(end));
        // A reading that only corrects an estimate names the same round again.
        if (before == 0 || now < before || now - before > 600) return;
        triggers.fire(Id.of(ID + "_started"), Map.of("seconds", end - now));
        if (settings.get(NEW_ROUND) && !alerts.hold("round", "New Stonks round", false)) alerts.asked("New Stonks round", 3);
    }

    /** One press or click warps there, for as long as a bid can still be placed. */
    private void offer(Long left, String line) {
        String island = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        boolean elsewhere = !island.isEmpty() && !island.equals("hub");
        if (InFight.leavingCosts(values) || left == null || left <= 0 || profile == null || !round.reminded() || round.hasBid()
                || settings.get(REMIND_MINUTES) == 0 || !offered && !elsewhere) {
            help.clear();
            return;
        }
        help.set(new HelpOffers.Warp(HelpOffers.Place.STONKS), line, Math.min(left, 600) * 1000);
    }

    private void tick() {
        if (round == StonksRound.EMPTY) {
            help.clear();
            seconds.clear();
            estimate(now(), 0);
            return;
        }
        long now = now();
        if (round.ended(now)) {
            help.clear();
            alerts.settled("round/ending");
            if (!round.told()) {
                bid.clear();
                position.clear();
                seconds.clear();
                if (profile != null) change(round.markResult());
                if (profile != null && round.hasBid() && now - round.late() <= 600) {
                    triggers.fire(Id.of(ID + "_over"), Map.of("bid", round.bid()));
                    if (settings.get(RESULT_LINE) && !alerts.hold("round/over", "Stonks Auction over, claim at Richard", false)) {
                        alerts.line("Stonks Auction over · claim at Richard", 3);
                    }
                }
            }
            ranks = List.of();
            reprice();
            long guess = round.guess(now, election.snapshot());
            estimate(now, guess);
            return;
        }
        if (round.late() != 0) started(now, round.early());
        Long left = round.late() == 0 ? null : Math.max(0, round.early() - now);
        if (left == null) seconds.clear();
        else seconds.set(left);
        String line = "";
        // Wait for saved flags before speaking, even if the paper arrived before the profile on a warp.
        if (profile != null && round.opened() && !round.hasBid() && !round.reminded() && left != null && left > 0) {
            long minutes = settings.get(REMIND_MINUTES);
            if (left <= 60 * (minutes == 0 ? REMIND_MINUTES.defaultValue() : minutes)) {
                change(round.markReminder());
                triggers.fire(Id.of(ID + "_ending"), Map.of("seconds", left));
                if (minutes > 0) {
                    line = "Stonks Auction · no bid yet";
                    offered = true;
                    if (!alerts.hold("round/ending", "Stonks Auction ends soon, no bid", settings.get(SOUND))) {
                        alerts.line("Stonks Auction ends soon · you have no bid", 3);
                        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                    }
                }
            }
        }
        offer(left, line);
        boolean recent = round.hasBid() && round.lastBidAt() > 0 && now - round.lastBidAt() < 60;
        boolean active = (round.opened() || round.hasBid()) && (recent || left != null && left <= 600);
        if (settings.get(HUD) && (left != null || round.hasBid())) {
            card.set(new StonksCard(left, round.bid(), round.position(), false, active));
        } else card.clear();
    }
}
