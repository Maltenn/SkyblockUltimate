package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RegisterFeature(id = "dungeons.secrets", islands = {"dungeon"})
public final class PersonalSecrets implements Feature {
    // Verify against the tab total in a party recording.
    static final boolean SUMMARY_IS_PERSONAL = true;
    static final int SUMMARY_WAIT_MS = 5000;
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.secrets.hud", true);
    public static final Setting<Boolean> SUMMARY_CHAT = Setting.toggle("dungeons.secrets.summary_chat", false);
    public static final Setting<Boolean> COUNT_LEVERS = Setting.toggle("dungeons.secrets.count_levers", true);
    public static final Setting<Boolean> PB_ALERT = Setting.toggle("dungeons.secrets.pb_alert", false);

    public static final ValueKey<Long> TEAM = ValueKey.of("dungeon.secrets_found", Long.class);
    public static final ValueKey<Long> MY_SECRETS = ValueKey.of("dungeon.my_secrets", Long.class);
    public static final ValueKey<String> MY_SOURCE = ValueKey.of("dungeon.my_secrets_source", String.class);
    public static final ValueKey<Long> OTHERS = ValueKey.of("dungeon.others_secrets", Long.class);
    public static final ValueKey<Long> PARTY_SIZE = ValueKey.of("dungeon.party_size", Long.class);
    public static final ValueKey<Long> MY_SHARE = ValueKey.of("dungeon.my_secrets_share", Long.class);
    public static final ValueKey<Double> FAIR = ValueKey.of("dungeon.my_secrets_fair", Double.class);
    public static final ValueKey<Boolean> SHOW = ValueKey.of("dungeon.my_secrets_hud", Boolean.class);
    public static final ValueKey<Long> LAST = ValueKey.of("dungeon.my_secrets_last", Long.class);
    public static final ValueKey<Long> ERROR = ValueKey.of("dungeon.my_secrets_estimate_error", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("dungeon.my_secrets_best", Long.class);
    public static final ValueKey<Double> AVG = ValueKey.of("dungeon.my_secrets_avg", Double.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("dungeon.my_secrets_session", Long.class);

    /** Source: Odin ExtraStats.kt; OBSERVED */
    static final TextPattern SUMMARY = TextPattern.anchored("chat.dungeon.summary_secrets", "Secrets Found:",
            "^\\s*Secrets Found: (?<count>\\d+|\\d{1,3}(?:,\\d{3})+)(?: \\(NEW RECORD!\\))?\\s*$",
            "                         Secrets Found: 14", "Secrets Found: 3 (NEW RECORD!)");
    /** Source: SkyHanni DungeonChatFilter.kt, Skyblocker Room.java; OBSERVED */
    static final TextPattern SEARCHED = TextPattern.anchored("chat.dungeon.chest_searched", "This chest",
            "^This chest has already been searched!$", "This chest has already been searched!");
    /** Source: no reference (Skyblocker and Odin count bats by entity, not by name); UNVERIFIED */
    static final TextPattern BAT = TextPattern.of("mob.dungeon.secret_bat", "^(?:Secret )?Bat$", "Bat", "Secret Bat");

    private final RunClock clock = new RunClock();
    /** Your finds so far, and whether this run is in the history already. */
    private static final class Run {
        final SecretLedger ledger = new SecretLedger();
        boolean finished;
    }

    private static final KeptRun<Run> RUN = new KeptRun<>();
    private Run run = new Run();
    private SecretHistory history;
    private SkyblockState state;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource instants;
    private Scheduler scheduler;
    private Mobs mobs;
    private Subscription watching;
    private Subscription timeout;
    private TabList lastTab;
    private String floor;
    private int party = 1;
    private String profile;
    private boolean started;

    private ValuePublisher<Long> team;
    private ValuePublisher<Long> mySecrets;
    private ValuePublisher<String> mySource;
    private ValuePublisher<Long> others;
    private ValuePublisher<Long> partySize;
    private ValuePublisher<Long> myShare;
    private ValuePublisher<Double> fair;
    private ValuePublisher<Boolean> show;
    private ValuePublisher<Long> last;
    private ValuePublisher<Long> error;
    private ValuePublisher<Long> best;
    private ValuePublisher<Double> avg;
    private ValuePublisher<Long> session;

    @Override
    public void activate(FeatureContext context) {
        state = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        instants = context.service(InstantSource.class);
        scheduler = context.scheduler();
        mobs = context.service(Mobs.class);
        history = new SecretHistory(context.service(Trackers.class).tracker(context.featureId()));
        context.own(history.tracker().onReset(this::publishHistory));
        values = context.service(Values.class);
        RUN.open(context);
        team = context.own(values.publish(TEAM));
        mySecrets = context.own(values.publish(MY_SECRETS));
        mySource = context.own(values.publish(MY_SOURCE));
        others = context.own(values.publish(OTHERS));
        partySize = context.own(values.publish(PARTY_SIZE));
        myShare = context.own(values.publish(MY_SHARE));
        fair = context.own(values.publish(FAIR));
        show = context.own(values.publish(SHOW));
        last = context.own(values.publish(LAST));
        error = context.own(values.publish(ERROR));
        best = context.own(values.publish(BEST));
        avg = context.own(values.publish(AVG));
        session = context.own(values.publish(SESSION));
        context.own(settings.onChange(HUD, enabled -> {
            if (run.ledger.known() || run.finished) show.set(enabled);
        }));
        context.own(this::leave);
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                reset();
                profile = null;
                for (var publisher : List.of(last, error, best, avg, session)) publisher.clear();
            }
        });
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(next -> {
            if (profile != null && !profile.equals(next)) reset();
            profile = next;
            restore();
        })));
        context.on(SidebarChanged.class, change -> sidebar(change.sidebar()));
        context.on(ItemUsed.class, this::click);
        // Left clicks only: Combat XP from the rest of the room would credit a teammate's bat.
        context.on(MobDied.class, death -> {
            if (live() && death.hitByPlayerRecently() && BAT.compiled().matcher(death.name().strip()).matches()) {
                run.ledger.evidence("bat", instants.millis());
            }
        });
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SEARCHED, match -> {
            if (live()) run.ledger.cancelLatest("click_chest", "click_trapped_chest");
        }));
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, match -> {
            if (!started || run.finished || timeout != null) return;
            stopWatching();
            readTab();
            timeout = scheduler.after(SUMMARY_WAIT_MS / 50, this::finish);
        }));
        context.own(chat.on(context.featureId(), SUMMARY, match -> {
            if (!started || run.finished || !SUMMARY_IS_PERSONAL) return;
            int exact;
            try {
                exact = Integer.parseInt(match.group("count").replace(",", ""));
            } catch (NumberFormatException ignored) {
                return;
            }
            readTab();
            run.ledger.settle(exact);
            finish();
        }));
        restore();
        sidebar(state.sidebar());
        scheduler.every(5, this::poll);
    }

    private void restore() {
        restoreLabel("last", last);
        restoreLabel("error", error);
        publishHistory();
    }

    private void restoreLabel(String key, ValuePublisher<Long> publisher) {
        try {
            publisher.set(Long.parseLong(history.tracker().label(key).orElse("")));
        } catch (NumberFormatException ignored) {
            publisher.clear();
        }
    }

    private void sidebar(Sidebar sidebar) {
        if (clock.update(DungeonText.lines(sidebar))) {
            leave();
            reset();
            floor = clock.floor().toLowerCase(Locale.ROOT);
            publishHistory();
        }
        // After a rejoin your finds from before still count, and a saved run is not saved again.
        var before = run;
        run = RUN.sync(values, clock, instants.millis(), run);
        if (run != before) {
            lastTab = null;
            if (run.ledger.known()) publish();
        }
        if (clock.started()) started = true;
        else stopWatching();
    }

    private void leave() {
        stopWatching();
        if (timeout != null) finish();
    }

    private void reset() {
        stopWatching();
        cancelTimeout();
        if (floor != null) lastTab = state.tabList(); // May still be the previous run.
        run = new Run();
        started = false;
        party = 1;
        for (var publisher : List.of(team, mySecrets, mySource, others, partySize, myShare, fair, show)) {
            publisher.clear();
        }
    }

    private void cancelTimeout() {
        if (timeout != null) {
            timeout.close();
            timeout = null;
        }
    }

    private void stopWatching() {
        if (watching != null) {
            watching.close();
            watching = null;
        }
    }

    private boolean live() {
        return clock.started() && started && !run.finished && timeout == null;
    }

    private void click(ItemUsed use) {
        if (!live()) return;
        SecretClick.target(use.eye(), use.look(), mobs.blocks()).ifPresent(target -> {
            String block = target.block().substring("minecraft:".length());
            if (block.equals("lever") && !settings.get(COUNT_LEVERS)) return;
            run.ledger.evidence(block.equals("player_head") ? "click_essence" : "click_" + block, instants.millis());
        });
    }

    private void poll() {
        if (!clock.started() || !started || run.finished) return;
        if (live() && watching == null) {
            var demand = mobs.need();
            var blocks = mobs.watchBlocks(SecretClick.SECRET_BLOCKS);
            watching = () -> {
                blocks.close();
                demand.close();
            };
        }
        readTab();
    }

    private void readTab() {
        TabList tab = state.tabList();
        if (tab == lastTab) return;
        lastTab = tab;
        var lines = DungeonText.lines(tab);
        party = PartyRoster.size(lines);
        partySize.set((long) party);
        run.ledger.alone(PartyRoster.alone(lines));
        var count = DungeonText.integer(lines, DungeonText.SECRETS);
        if (count.isEmpty()) {
            if (run.ledger.known()) publish();
            return;
        }
        var additions = run.ledger.team(count.getAsInt(), instants.millis());
        publish();
        for (var addition : additions) {
            triggers.fire(Id.of("dungeon.secret_found"), Map.of("team", (long) addition.team(),
                    "mine", Boolean.toString(addition.mine()), "kind", addition.kind()));
        }
    }

    private long share() {
        return run.ledger.team() == 0 ? 0 : Math.round(100.0 * run.ledger.mine() / run.ledger.team());
    }

    private void publish() {
        if (run.ledger.known()) {
            team.set((long) run.ledger.team());
            fair.set(Math.round(10.0 * run.ledger.team() / party) / 10.0);
        }
        mySecrets.set((long) run.ledger.mine());
        mySource.set(run.ledger.source());
        if (run.ledger.known()) others.set((long) run.ledger.others());
        if (run.ledger.known() && run.ledger.team() > 0) myShare.set(share());
        else myShare.clear();
        show.set(settings.get(HUD));
    }

    private void publishHistory() {
        session.set(Math.round(history.tracker().session("secrets")));
        if (floor == null) return;
        history.best(floor).ifPresentOrElse(n -> best.set((long) n), best::clear);
        history.average(floor).ifPresentOrElse(n -> avg.set(Math.round(n * 10) / 10.0), avg::clear);
    }

    private void finish() {
        if (run.finished) return;
        run.finished = true;
        stopWatching();
        cancelTimeout();
        // Neither the tab list nor the summary was readable: no run of 0 secrets.
        if (!run.ledger.known() && !run.ledger.source().equals("hypixel")) return;
        boolean improved = history.record(floor, run.ledger.mine());
        history.tracker().setLabel("last", Integer.toString(run.ledger.mine()));
        boolean settled = run.ledger.source().equals("hypixel");
        if (settled) history.tracker().setLabel("error", Integer.toString(run.ledger.error()));
        else history.tracker().removeLabel("error");
        restore();
        publish();
        String display = floor.toUpperCase(Locale.ROOT);
        triggers.fire(Id.of("dungeon.my_secrets_final"), Map.of("floor", display, "secrets", (long) run.ledger.mine(),
                "team", run.ledger.known() ? (long) run.ledger.team() : 0L, "party", (long) party, "share", run.ledger.known() ? share() : 0L,
                "source", run.ledger.source(), "best", Boolean.toString(improved)));
        if (settings.get(SUMMARY_CHAT)) {
            alerts.chat("Secrets: you " + (settled ? "" : "~") + run.ledger.mine()
                    + (run.ledger.known() ? " of " + run.ledger.team() : "")
                    + (run.ledger.known() && run.ledger.team() > 0 ? " (" + share() + "%)" : "") + " · " + display + " average "
                    + String.format(Locale.ROOT, "%.1f", history.average(floor).orElse(0))
                    + (improved ? " · new best" : ""));
        }
        if (improved && settings.get(PB_ALERT)) alerts.sound(Alerts.Sound.LEVEL_UP);
    }
}
