package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Candidate;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One line the day before a mayor who takes four times the taxes may take over. The winner is only known when his
 * term starts, which is too late to sell anything, so it goes by the candidate who leads the vote and says "if".
 * Derpy's page in our live recording 2026-12-17 has QUAD TAXES!!!; his old AH CLOSED!!! is gone from the game.
 * Only for a profile that has used the Auction House: it means nothing to an Ironman or a new player.
 */
@RegisterFeature(id = "everyday.derpy_ready")
public final class DerpyReady implements Feature {
    public static final Setting<Long> HOURS = Setting.wholeNumber("everyday.derpy_ready.hours", 24, 1, 72);
    public static final Setting<Boolean> LAST_CALL = Setting.toggle("everyday.derpy_ready.last_call", true);
    private static final long LAST = 3600;
    private static final Set<String> AUCTION_MENUS = Set.of("auction_house", "auctions_browser", "manage_auctions",
            "your_bids", "create_auction", "create_bin_auction");

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Election election;
    private SkyblockState state;
    private InstantSource clock;
    private Tracker tracker;
    /** Its own copy: this works with the auction notices switched off too. */
    private final AuctionListings listings = new AuctionListings();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        election = context.service(Election.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        restore();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> restore())));
        context.on(MenuChanged.class, e -> e.menu().ifPresent(this::menu));
        state.menu().ifPresent(this::menu);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), AuctionPatterns.SOLD, m -> {
            if (listings.sold(m.group("item"), m.number("coins"))) save();
        }));
        context.on(ElectionUpdated.class, ignored -> check());
        context.own(settings.onChange(HOURS, ignored -> check()));
        settings.get(LAST_CALL);
        context.scheduler().every(200, this::check);
        check();
    }

    private void restore() {
        listings.restore(tracker.label("auctions").orElse(""));
    }

    private void save() {
        tracker.setLabel("auctions", listings.encode());
    }

    private void menu(Menu menu) {
        if (AUCTION_MENUS.contains(menu.type()) && tracker.label("trades").isEmpty()) tracker.setLabel("trades", "1");
        if (!menu.type().equals("manage_auctions")) return;
        if (listings.read(menu, clock.instant().getEpochSecond())) save();
    }

    private void check() {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty() || tracker.label("trades").isEmpty()) return;
        Instant now = clock.instant();
        Term term = Term.at(now);
        long left = term.end().getEpochSecond() - now.getEpochSecond();
        if (!term.open(now) || left > settings.get(HOURS) * 3600) return;
        Candidate taxer = taxer(term).orElse(null);
        if (taxer == null) return;
        String year = Integer.toString(term.year());
        String in = SkyblockCalendar.countdown(Duration.ofSeconds(left));
        long open = listings.running(now.getEpochSecond());
        String auctions = open + (open == 1 ? " auction" : " auctions") + " still open";
        if (!said("told", year)) {
            tracker.setLabel("told", year);
            if (left <= LAST) tracker.setLabel("last", year);
            boolean minions = taxer.perks().stream().anyMatch(p -> p.named("Turbo Minions"));
            alerts.chat("If " + taxer.name() + " wins, AH and Bazaar taxes are 4x in " + in
                    + (open > 0 ? " · " + auctions : "")
                    + (minions ? " · minions make double, so empty them first" : ""));
            triggers.fire(Id.of("everyday.quad_taxes_soon"),
                    Map.of("mayor", taxer.name(), "seconds", left, "auctions", open));
        } else if (left <= LAST && open > 0 && settings.get(LAST_CALL) && !said("last", year)) {
            tracker.setLabel("last", year);
            alerts.line("Taxes may be 4x in " + in + " · " + auctions, 5);
        }
    }

    private boolean said(String label, String year) {
        return tracker.label(label).filter(year::equals).isPresent();
    }

    /** The candidate in the lead, when his own perks raise the taxes. */
    private Optional<Candidate> taxer(Term term) {
        var ballot = election.snapshot().filter(s -> s.year() == term.year()).map(Election.Snapshot::candidates)
                .orElse(List.of());
        var taxer = ballot.stream().filter(c -> c.perks().stream().anyMatch(p -> p.named("Quad Taxes"))).findFirst();
        if (taxer.isEmpty()) return taxer;
        var leaders = ElectionReadings.leaders(ballot, state.tabList().widget("Election"));
        return taxer.filter(c -> !leaders.isEmpty() && leaders.getFirst().name().equalsIgnoreCase(c.name()));
    }
}
