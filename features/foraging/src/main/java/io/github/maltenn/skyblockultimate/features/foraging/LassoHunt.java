package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

// GameContext currently receives raw Mod API modes as well as the dataset names used by tools.
@RegisterFeature(id = "foraging.lasso", islands = {"galatea", "torrhus_canyon", "foraging_2", "foraging_3"})
public final class LassoHunt implements Feature {
    private static final Set<String> ISLANDS = Set.of("galatea", "torrhus_canyon", "foraging_2", "foraging_3");
    private static final String PREFIX = "foraging.lasso.";
    /** Require a held lasso. Turn off to also cover the Hunting Toolkit. */
    public static final Setting<Boolean> LASSO_ONLY = Setting.toggle(PREFIX + "lasso_only", true);
    /** Ping once per bar when ready. */
    public static final Setting<Boolean> READY_SOUND = Setting.toggle(PREFIX + "ready_sound", true);
    /** Show a brief title on the real REEL tag. */
    public static final Setting<Boolean> READY_TITLE = Setting.toggle(PREFIX + "ready_title", false);
    /** Early ping in milliseconds before the estimate, zero to wait for REEL. */
    public static final Setting<Long> LEAD_MS = Setting.wholeNumber(PREFIX + "lead_ms", 0, 0, 1000);
    /** Show catches and catch rate for this session. */
    public static final Setting<Boolean> SESSION_ROW = Setting.toggle(PREFIX + "session_row", false);
    /** Keep results visible for three seconds. */
    public static final Setting<Boolean> RESULT_CARD = Setting.toggle(PREFIX + "result_card", true);

    public static final ValueKey<String> TARGET = ValueKey.of("foraging.lasso_target", String.class);
    public static final ValueKey<Long> PROGRESS = ValueKey.of("foraging.lasso_progress", Long.class);
    public static final ValueKey<Double> SECONDS_LEFT = ValueKey.of("foraging.lasso_seconds_left", Double.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("foraging.lasso_ready", Boolean.class);
    public static final ValueKey<Long> STAGE = ValueKey.of("foraging.lasso_stage", Long.class);
    public static final ValueKey<Boolean> LEARNING = ValueKey.of("foraging.lasso_learning", Boolean.class);
    public static final ValueKey<Long> CAUGHT_SESSION = ValueKey.of("foraging.lasso_caught_session", Long.class);
    public static final ValueKey<Long> ATTEMPTS_SESSION = ValueKey.of("foraging.lasso_attempts_session", Long.class);
    public static final ValueKey<Long> EARLY_SESSION = ValueKey.of("foraging.lasso_early_session", Long.class);
    public static final ValueKey<Double> CATCH_RATE = ValueKey.of("foraging.lasso_catch_rate", Double.class);
    public static final ValueKey<Long> REACTION_MS = ValueKey.of("foraging.lasso_reaction_ms", Long.class);
    public static final ValueKey<Long> REACTION_AVG_MS = ValueKey.of("foraging.lasso_reaction_avg_ms", Long.class);

    /** Source: SkyHanni LassoDisplay.kt; OBSERVED */
    static final TextPattern REEL = TextPattern.anchored("foraging.lasso.reel", "REEL",
            "\\s*REEL!?\\s*", "REEL", "  REEL  ",
            "REEL!");
    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    static final TextPattern CAUGHT = TextPattern.anchored("foraging.lasso.caught", "Shard",
            "(?:LASSO! )?You caught (?:an? )?(?:x[1-9][0-9,]* )?(?<name>[A-Za-z][A-Za-z0-9 .’'&-]{0,59}) Shards?!?",
            "You caught a Cinderbat Shard!", "LASSO! You caught a Hideonleaf Shard!",
            "You caught x2 Bal Shards!",
            "You caught a Birries Shard!",
            "You caught an Invisibug Shard!",
            "You caught x2 Hideonleaf Shards!",
            "You caught x2 Voracious Spider Shards!");
    private static final Id ATTACHED = Id.of("foraging.lasso_attached");
    private static final Id REELED = Id.of("foraging.lasso_reel");
    private static final Id CAPTURE = Id.of("foraging.lasso_caught");
    private static final Id LOST = Id.of("foraging.lasso_lost");

    private InstantSource clock;
    private Mobs mobs;
    private NameTagText tags;
    private SkyblockState skyblock;
    private boolean localReel;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private Id owner;
    private Subscription demand, observer;
    private ValuePublisher<String> target;
    private ValuePublisher<Long> progress;
    private ValuePublisher<Double> secondsLeft;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<Long> stage;
    private ValuePublisher<Boolean> learning;
    private ValuePublisher<Long> caughtSession;
    private ValuePublisher<Long> attemptsSession;
    private ValuePublisher<Long> earlySession;
    private ValuePublisher<Double> catchRate;
    private ValuePublisher<Long> reactionMs;
    private ValuePublisher<Long> reactionAvgMs;
    private ValuePublisher<LassoCard> card;

    private final LinkedHashSet<Integer> seen = new LinkedHashSet<>();
    private final LassoOwner leash = new LassoOwner();
    private long lastFresh = -3000;
    private String held = "";
    private String lasso;
    private LassoRun run;
    private boolean attached, pinged, early;
    /** Whether the last early click is the one that was counted. */
    private boolean earlyCounted;
    private LassoRun.State previous;
    private int stageNumber;
    private Long shownPercent;
    private Double shownSeconds;
    private long shownElapsed;
    private boolean shownLearning;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        tags = context.service(NameTagText.class);
        skyblock = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_lasso"));
        context.own(tracker.onReset(() -> {
            earlyCounted = false; // the early reel it stands for is no longer counted
            publishSession();
            refreshCard();
        }));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        target = context.own(values.publish(TARGET));
        progress = context.own(values.publish(PROGRESS));
        secondsLeft = context.own(values.publish(SECONDS_LEFT));
        ready = context.own(values.publish(READY));
        stage = context.own(values.publish(STAGE));
        learning = context.own(values.publish(LEARNING));
        caughtSession = context.own(values.publish(CAUGHT_SESSION));
        attemptsSession = context.own(values.publish(ATTEMPTS_SESSION));
        earlySession = context.own(values.publish(EARLY_SESSION));
        catchRate = context.own(values.publish(CATCH_RATE));
        reactionMs = context.own(values.publish(REACTION_MS));
        reactionAvgMs = context.own(values.publish(REACTION_AVG_MS));
        card = context.own(values.publish(LassoCard.KEY));
        publishSession();
        context.own(context.service(Hud.class).add(LassoCard.widget()));
        context.own(this::disarm);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE, ignored -> reset()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> arm()));
        context.own(settings.onChange(LASSO_ONLY, ignored -> arm()));
        context.own(settings.onChange(SESSION_ROW, ignored -> refreshCard()));
        context.own(settings.onChange(RESULT_CARD, ignored -> refreshCard()));
        context.on(ItemUsed.class, this::used);
        context.on(MobsUpdated.class, ignored -> read());
        context.own(context.service(ChatPatterns.class).on(owner, CAUGHT, match -> {
            if (run == null) return;
            long now = clock.millis();
            if (run.confirmed(match.group("name"), now)) {
                if (earlyCounted) tracker.add("early", -1);
                earlyCounted = false;
                caught();
                publishSession();
                refreshCard();
                return;
            }
            if (run.state != LassoRun.State.READY) return;
            run.caught("chat", now);
            update(now);
        }));
        context.scheduler().every(1, this::tick);
        arm();
    }

    private void reset() {
        if (run != null && run.outcome == null) {
            run.finish(LassoRun.Outcome.GONE, clock.millis());
            lost();
        }
        clear();
        seen.clear();
        leash.clear();
        lastFresh = -3000;
        publishSession();
        arm();
    }

    private boolean putAway() {
        return settings.get(LASSO_ONLY) && !held.endsWith("_LASSO");
    }

    private void arm() {
        held = values.get(SkyblockValues.HELD_ITEM).map(item -> item.id()).orElse("");
        if (run != null && run.holding()) {
            run.tick(clock.millis(), putAway());
            return;
        }
        if (putAway() || values.get(SkyblockValues.ISLAND).filter(ISLANDS::contains).isEmpty()) {
            if (run != null && run.state == LassoRun.State.CAST) clear();
            disarm();
        } else if (observer == null) {
            demand = mobs.need();
            observer = tags.add(owner, tag -> {
                var bar = LassoBar.read(tag);
                if (bar.isPresent()) readBar(bar.get());
                return Optional.empty();
            });
        }
    }

    private void disarm() {
        if (observer != null) observer.close();
        if (demand != null) demand.close();
        observer = demand = null;
        seen.clear();
        leash.clear();
    }

    private void start(String id) {
        run = new LassoRun();
        lasso = id.isEmpty() ? "unknown" : id.toLowerCase(Locale.ROOT);
        var fill = average("reel_fill_", .9);
        if (!fill.empty()) run.reelFill = fill.mean();
        run.reelSeconds = average("reel_seconds_", Double.MAX_VALUE).mean();
        attached = pinged = early = false;
        earlyCounted = false;
        previous = LassoRun.State.IDLE;
        stageNumber = 1;
    }

    private void used(ItemUsed use) {
        if (observer == null) return;
        String id = use.item().id();
        boolean tool = !settings.get(LASSO_ONLY) && (id.contains("HUNTING_TOOLKIT")
                || ForagingPatterns.TOOLKIT.compiled().matcher(use.item().name()).matches());
        if (!id.endsWith("_LASSO") && !tool) return;
        if (run == null || run.outcome != null) start(id);
        boolean reaction = run.state == LassoRun.State.READY && run.reaction == null;
        run.cast(use.atMillis(), use.eye(), use.look(), mobs.nearby());
        if (reaction) {
            tracker.add("reaction_count", 1);
            tracker.add("reaction_sum_ms", run.reaction);
            tracker.setLabel("last_reaction_ms", run.reaction.toString());
            publishSession();
        }
        update(use.atMillis());
    }

    private void readBar(LassoBar bar) {
        long now = clock.millis();
        boolean first = seen.add(bar.entityId());
        if (seen.size() > 1024) seen.removeFirst();
        boolean fresh = first && bar.fraction() >= .75;
        boolean alone = now - lastFresh > 2500;
        if (fresh) lastFresh = now;
        if (leash.foreign(bar.entityId()) || leash.offer(bar, fresh, !mobs.leashed().isEmpty(), now)) return;
        if (run == null) {
            if (settings.get(LASSO_ONLY) || !fresh || !alone) return;
            start(held);
            run.begin(now);
        }
        run.bar(bar, now, first);
        update(now);
    }

    /** Settles whose bar it is from the player's own visible leash. */
    private void settle(long now) {
        var ends = mobs.leashed();
        var own = leash.own(ends, mobs::tagPosition);
        if (own.isPresent()) {
            var bar = own.get();
            if (run == null && !settings.get(LASSO_ONLY)) {
                start(held);
                run.begin(bar.at());
            }
            if (run != null) {
                run.own(bar.first(), bar.last(), bar.at(), now);
                update(now);
            }
        }
        for (var bar : leash.unplaced(now)) {
            if (run == null) continue;
            run.bar(bar.first(), bar.at(), true);
            run.bar(bar.last(), now, false);
            update(now);
        }
        if (run == null) return;
        if (run.bar().filter(leash::foreign).isPresent()) {
            run.disown();
            update(now);
        }
        run.leash(ends, mobs.nearby());
    }

    private void read() {
        if (mobs.player().isEmpty()) return;
        long now = clock.millis();
        String name = run == null ? "" : run.name();
        settle(now);
        if (run == null || run.outcome != null) return;
        run.reelTag(mobs.nameTags(), mobs.player(), mobs.nearby(), reelPattern(), now);
        if (previous != run.state || !name.equals(run.name())) update(now);
    }

    private Pattern reelPattern() {
        if (!localReel) {
            try {
                return skyblock.compiled(REEL);
            } catch (IllegalArgumentException missing) {
                // The domain catalogue currently has no registration port for feature-local tags.
                localReel = true;
            }
        }
        return REEL.compiled();
    }

    private void tick() {
        if (run == null) return;
        long now = clock.millis();
        run.tick(now, putAway());
        if (run.outcome != null && previous == run.state && now - run.finished < 3000) return;
        if (previous == LassoRun.State.READY && run.state == previous) return;
        update(now);
    }

    private void refreshCard() {
        if (run == null) return;
        shownElapsed = -1;
        update(clock.millis());
    }

    private void update(long now) {
        boolean changed = previous != run.state;
        previous = run.state;
        boolean newStage = stageNumber != run.stage;
        if (newStage) {
            stageNumber = run.stage;
            pinged = false;
        }
        if (!attached && run.holding()) {
            attached = true;
            tracker.add("attempts", 1);
            publishSession();
            triggers.fire(ATTACHED, Map.of("target", run.name(), "lasso", lasso));
        }
        if (run.outcome != null) {
            if (changed) {
                if (run.outcome == LassoRun.Outcome.CAUGHT) caught();
                else lost();
                publishSession();
                arm();
            }
            if (now - run.finished >= 3000) {
                if (run.outcome == LassoRun.Outcome.EARLY && now - run.finished <= 4000) clearLive();
                else clear();
                return;
            }
            if (!settings.get(RESULT_CARD) || run.outcome == LassoRun.Outcome.GONE) {
                clearLive();
                return;
            }
        }

        boolean isReady = run.state == LassoRun.State.READY;
        Long percent = run.outcome == null ? run.progress(now) : null;
        Double left = run.secondsLeft(now);
        long lead = settings.get(LEAD_MS);
        long eta = lead > 0 && !pinged ? run.remainingMillis(now) : -1;
        if (!pinged && settings.get(READY_SOUND) && (isReady || eta >= 0 && eta <= lead)) {
            pinged = true;
            alerts.sound(Alerts.Sound.PING);
        }
        long elapsed = percent == null && run.outcome == null ? (now - run.started) / 1000 : 0;
        if (changed || newStage || shownLearning != run.learning() || shownElapsed != elapsed
                || !Objects.equals(shownPercent, percent) || !Objects.equals(shownSeconds, left)
                || !run.name().equals(values.get(TARGET).orElse(null))) {
            shownElapsed = elapsed;
            shownLearning = run.learning();
            shownPercent = percent;
            shownSeconds = left;
            target.set(run.name());
            ready.set(isReady);
            stage.set((long) run.stage);
            learning.set(shownLearning);
            if (percent == null) progress.clear();
            else progress.set(percent);
            if (left == null) secondsLeft.clear();
            else secondsLeft.set(left);
            card.set(new LassoCard(run.outcome, run.reaction, elapsed, settings.get(SESSION_ROW)));
        }
        if (changed && isReady) {
            boolean learned = !run.learning();
            if (run.observedFill() != null) run.reelFill = learn("reel_fill_", run.observedFill(), .9);
            if (run.observedSeconds() > 0) {
                run.reelSeconds = learn("reel_seconds_", run.observedSeconds(), Double.MAX_VALUE);
            }
            if (settings.get(READY_TITLE)) alerts.title("REEL", .6);
            triggers.fire(REELED, Map.of("target", run.name(), "stage", (long) run.stage,
                    "progress_learned", learned));
        }
    }

    private LassoRun.Average average(String prefix, double limit) {
        String key = prefix + lasso;
        return new LassoRun.Average(tracker.label(key).orElse(""), tracker.label(key + "_samples").orElse(""), limit);
    }

    private double learn(String prefix, double value, double limit) {
        var avg = average(prefix, limit);
        avg.add(value, limit);
        tracker.setLabel(prefix + lasso, avg.summary());
        tracker.setLabel(prefix + lasso + "_samples", avg.history());
        return avg.mean();
    }

    private void caught() {
        tracker.add("caught", 1);
        tracker.add("caught_" + run.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), 1);
        var fields = new HashMap<String, Object>();
        fields.put("target", run.name());
        fields.put("seconds", (run.finished - run.started) / 1000.0);
        fields.put("stages", (long) run.stage);
        fields.put("how", run.how);
        if (run.reaction != null) fields.put("reaction_ms", run.reaction);
        triggers.fire(CAPTURE, Map.copyOf(fields));
    }

    private void lost() {
        if (run.outcome == LassoRun.Outcome.EARLY) {
            earlyCounted = !early;
            if (early) return;
            early = true;
            tracker.add("early", 1);
        } else if (run.outcome == LassoRun.Outcome.ESCAPED) tracker.add("escaped", 1);
        triggers.fire(LOST, Map.of("target", run.name(), "reason", run.outcome.name().toLowerCase(Locale.ROOT)));
    }

    private void publishSession() {
        long attempts = (long) tracker.session("attempts");
        long caught = (long) tracker.session("caught");
        attemptsSession.set(attempts);
        caughtSession.set(caught);
        earlySession.set((long) tracker.session("early"));
        if (attempts > 0) catchRate.set(100.0 * caught / attempts);
        else catchRate.clear();
        double count = tracker.session("reaction_count");
        if (count > 0) {
            reactionAvgMs.set(Math.round(tracker.session("reaction_sum_ms") / count));
            tracker.label("last_reaction_ms").flatMap(SavedNumbers::whole).ifPresent(reactionMs::set);
        } else {
            reactionAvgMs.clear();
            reactionMs.clear();
        }
    }

    private void clear() {
        run = null;
        clearLive();
    }

    private void clearLive() {
        card.clear();
        target.clear();
        progress.clear();
        ready.clear();
        secondsLeft.clear();
        stage.clear();
        learning.clear();
    }
}
