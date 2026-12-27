package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/**
 * The score of the run in progress and what it still lacks, from the sidebar and the tab list, and its stage from chat.
 * Runs for whoever needs it: the Next card, the roles and the Mimic's reader ask for these also while the score card
 * ({@link DungeonRun}) is off.
 */
final class ScoreReading implements Feature {
    static final SharedReading<ScoreReading> READING = new SharedReading<>(ScoreReading::new);

    /** Paul's perk, also when Jerry borrows it. The election is asked as well, as the mayor panel can be off. */
    private static final ValueKey<Boolean> EZPZ = ValueKey.of("mayor.perk.ezpz.active", Boolean.class);

    /** What was seen in this run. */
    private static final class Progress {
        private boolean bloodDone;
        private String stage;
        private final Counted blood = new Counted();
        private final Counted boss = new Counted();
    }

    /**
     * Whether "Completed Rooms" has a room that was just finished. It follows a few seconds later, and until then the
     * score would drop for a moment.
     */
    static final class Counted {
        private static final int WAIT = 6;
        private boolean finished;
        private boolean counted;
        private long at;
        private int before;

        void finish(long seconds, int rooms) {
            if (finished) return;
            finished = true;
            at = seconds;
            before = rooms;
        }

        int pending(long seconds, int rooms) {
            counted |= finished && (rooms > before || seconds - at >= WAIT);
            return counted ? 0 : 1;
        }
    }

    private static final KeptRun<Progress> RUN = new KeptRun<>();
    private final TabScore tabScore = new TabScore();
    private RunClock clock = new RunClock();
    private Progress progress = new Progress();
    private boolean here;
    private Values values;
    private SkyblockState state;
    private InstantSource time;
    private Election election;
    private ValuePublisher<Long> score, secretsNeeded, crypts, deaths, fullSpeed;
    private ValuePublisher<DungeonRun.Losses> losses;
    private ValuePublisher<String> rank, puzzles, stage;
    private ValuePublisher<Boolean> blood;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        election = context.service(Election.class);
        state = context.service(SkyblockState.class);
        score = context.own(values.publish(DungeonRun.SCORE));
        losses = context.own(values.publish(DungeonRun.LOSSES));
        rank = context.own(values.publish(DungeonRun.RANK));
        secretsNeeded = context.own(values.publish(DungeonRun.SECRETS_NEEDED));
        crypts = context.own(values.publish(DungeonRun.CRYPTS));
        deaths = context.own(values.publish(DungeonRun.DEATHS));
        puzzles = context.own(values.publish(DungeonRun.PUZZLES));
        fullSpeed = context.own(values.publish(DungeonRun.FULL_SPEED_LEFT));
        stage = context.own(values.publish(DungeonCard.STAGE));
        blood = context.own(values.publish(DungeonCard.BLOOD_DONE));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DungeonCallouts.BLOOD_DONE, m -> saw(run -> {
            run.bloodDone = true;
            run.blood.finish(clock.seconds(), tabScore.rooms);
        })));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> saw(run -> {
            run.boss.finish(clock.seconds(), tabScore.rooms);
            run.stage = "boss";
        })));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> saw(run -> run.stage = "done")));
        context.on(SidebarChanged.class, change -> updateClock(DungeonText.lines(change.sidebar())));
        // A feature that runs on every island can be the one that keeps this going.
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> move()));
        move();
        context.scheduler().every(10, this::read);
        read();
    }

    private void move() {
        boolean next = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("dungeon");
        if (next == here) return;
        here = next;
        clock = new RunClock();
        progress = new Progress();
        clear();
        showStage();
        if (here) updateClock(DungeonText.lines(state.sidebar()));
    }

    private void clear() {
        for (var value : List.of(score, losses, rank, secretsNeeded, crypts, deaths, puzzles, fullSpeed)) value.clear();
    }

    private void saw(Consumer<Progress> news) {
        if (!here) return;
        news.accept(progress);
        showStage();
    }

    private void showStage() {
        if (progress.stage == null) stage.clear();
        else stage.set(progress.stage);
        if (progress.bloodDone) blood.set(true);
        else blood.clear();
    }

    private void updateClock(List<String> side) {
        if (!here) return;
        Progress before = progress;
        if (clock.update(side)) {
            progress = new Progress();
            // Nobody may take the last run's score for this one's.
            clear();
        }
        progress = RUN.sync(values, clock, time.millis(), progress);
        if (progress != before) showStage();
    }

    private void read() {
        if (!here) return;
        List<String> side = DungeonText.lines(state.sidebar());
        String floor = clock.floor();
        if (floor == null || DungeonText.floor(side).isEmpty()) return;
        long now = clock.seconds();
        int specialBonus = values.get(DungeonSpecial.BONUS_POINTS).orElse(0L).intValue()
                + (ezpz() ? DungeonScore.EZPZ : 0);
        tabScore.read(state.tabList());
        var cleared = DungeonText.percent(side, DungeonText.CLEARED);
        fullSpeed.set(DungeonScore.fullSpeedLeft(floor, now));
        if (cleared.isEmpty() && tabScore.percent.isEmpty()) {
            return;
        }
        var p = tabScore.puzzles;
        int pending = progress.blood.pending(now, tabScore.rooms)
                + (floor.equals("E") ? 0 : progress.boss.pending(now, tabScore.rooms));
        var r = new DungeonScore.Run(floor, now, cleared.orElse(0), tabScore.rooms, pending,
                tabScore.percent.orElse(0), tabScore.secrets, tabScore.crypts, tabScore.deaths,
                p.failed(), p.open(), specialBonus);
        int total = DungeonScore.of(r).total();
        score.set((long) total);
        losses.set(new DungeonRun.Losses(DungeonScore.losses(r)));
        rank.set(DungeonScore.rank(total));
        int needed = DungeonScore.secretsNeeded(r);
        if (needed >= 0) {
            secretsNeeded.set((long) needed);
        } else {
            secretsNeeded.clear();
        }
        crypts.set((long) r.crypts());
        deaths.set((long) r.deaths());
        int all = p.solved() + p.failed() + p.open();
        if (all > 0) {
            puzzles.set(p.solved() + "/" + all);
        } else {
            puzzles.clear();
        }
    }

    private boolean ezpz() {
        return values.get(EZPZ).orElse(false) || election.snapshot().filter(term ->
                term.perks().stream().anyMatch(perk -> perk.name().equals("EZPZ"))
                        || term.minister().filter(m -> m.perk().name().equals("EZPZ")).isPresent()).isPresent();
    }

    /** Keep only tab-derived inputs. Time, clearance and special bonuses can change independently. */
    private static final class TabScore {
        private TabList last;
        private List<java.util.regex.Pattern> patterns;
        private DungeonText.Puzzles puzzles;
        private OptionalDouble percent;
        private int rooms;
        private int secrets;
        private int crypts;
        private int deaths;

        void read(TabList tab) {
            var live = List.of(DungeonText.PUZZLE.compiled(), DungeonText.SECRETS_PCT.compiled(),
                    DungeonText.ROOMS.compiled(), DungeonText.SECRETS.compiled(),
                    DungeonText.CRYPTS.compiled(), DungeonText.DEATHS.compiled());
            if (tab.equals(last) && live.equals(patterns)) return;
            var lines = DungeonText.lines(tab);
            puzzles = DungeonText.puzzles(lines);
            percent = DungeonText.percent(lines, DungeonText.SECRETS_PCT);
            rooms = DungeonText.integer(lines, DungeonText.ROOMS).orElse(0);
            secrets = DungeonText.integer(lines, DungeonText.SECRETS).orElse(0);
            crypts = DungeonText.integer(lines, DungeonText.CRYPTS).orElse(0);
            deaths = DungeonText.integer(lines, DungeonText.DEATHS).orElse(0);
            last = tab;
            patterns = live;
        }
    }
}
