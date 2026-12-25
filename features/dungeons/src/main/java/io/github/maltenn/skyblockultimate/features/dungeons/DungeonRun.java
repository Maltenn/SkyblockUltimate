package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * Live dungeon score (roadmap area 10, feature 1): floor, time, score estimate and rank, secrets
 * still needed, crypts, deaths, puzzles, and how long full speed points last. Reads the sidebar and
 * the tab list every half second. The score counts the Blood room and the boss ahead. Alerts once when the run reaches S (270) and S+ (300). Its card is
 * the one dungeon card: the other dungeon features join it with what matters now ({@link DungeonCard}).
 *
 * <p>Publishes {@code dungeon.floor}, {@code dungeon.seconds}, {@code dungeon.score},
 * {@code dungeon.rank}, {@code dungeon.secrets_needed}, {@code dungeon.crypts},
 * {@code dungeon.deaths}, {@code dungeon.puzzles} (such as {@code 1/2}) and
 * {@code dungeon.full_speed_left}; fires {@code dungeon.score_reached} (field {@code score}).
 */
@RegisterFeature(id = "dungeons.score", islands = {"dungeon"})
public final class DungeonRun implements Feature {
    public static final ValueKey<String> FLOOR = ValueKey.of("dungeon.floor", String.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("dungeon.seconds", Long.class);
    public static final ValueKey<Long> SCORE = ValueKey.of("dungeon.score", Long.class);
    public static final ValueKey<String> RANK = ValueKey.of("dungeon.rank", String.class);
    public static final ValueKey<Long> SECRETS_NEEDED = ValueKey.of("dungeon.secrets_needed", Long.class);
    /** Like {@link #SECRETS_NEEDED}, for the score the Next card aims for ({@link DungeonCopilot#TARGET_SCORE}). */
    static final ValueKey<Long> TARGET_SECRETS = ValueKey.of("dungeons.target_secrets", Long.class);
    /** The open rooms alone bring the run to that score. */
    static final ValueKey<Boolean> TARGET_ROOMS = ValueKey.of("dungeons.target_rooms", Boolean.class);
    public static final ValueKey<Long> CRYPTS = ValueKey.of("dungeon.crypts", Long.class);
    public static final ValueKey<Long> DEATHS = ValueKey.of("dungeon.deaths", Long.class);
    public static final ValueKey<String> PUZZLES = ValueKey.of("dungeon.puzzles", String.class);
    public static final ValueKey<Long> FULL_SPEED_LEFT = ValueKey.of("dungeon.full_speed_left", Long.class);

    public static final Setting<Boolean> S_ALERT = Setting.toggle("dungeons.score.s_alert", true);
    public static final Setting<Boolean> S_PLUS_ALERT = Setting.toggle("dungeons.score.s_plus_alert", true);

    /** Paul's perk, also while Jerry borrows it. Source: Skyblocker DungeonScore.java, the wiki's Paul page. */
    private static final int EZPZ_POINTS = 10;
    private static final ValueKey<Boolean> EZPZ = ValueKey.of("mayor.perk.ezpz.active", Boolean.class);

    private final RunClock clock = new RunClock();
    /** What was already said and seen this run. */
    private static final class Progress {
        private boolean sAlerted;
        private boolean sPlusAlerted;
        private boolean bloodDone;
        private String stage;
        private Finished blood;
        private Finished boss;

        /** Rooms the score counts ahead: the Blood room and, except on the Entrance, the boss. */
        int pendingRooms(String floor, int rooms, long now) {
            if (boss != null && boss.counted(rooms, now)) return 0;
            int left = blood == null || !blood.counted(rooms, now) ? 1 : 0;
            return floor.equals("E") ? left : left + 1;
        }
    }

    /** A room was just done or entered. The tab list counts it a few seconds later (Skyblocker waits 5.5 s). */
    private record Finished(int rooms, long at) {
        boolean counted(int now, long millis) {
            return now > rooms || millis - at >= 6_000;
        }
    }

    private static final KeptRun<Progress> RUN = new KeptRun<>();
    private Progress progress = new Progress();
    private Values values;
    private InstantSource time;
    private Runnable showStage = () -> { };
    private final TabScore tabScore = new TabScore();
    private Supplier<TabList> tab;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        RUN.open(context);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        Election election = context.service(Election.class);
        SkyblockState state = context.service(SkyblockState.class);
        tab = state::tabList;
        ValuePublisher<String> floorValue = context.own(values.publish(FLOOR));
        ValuePublisher<Long> seconds = context.own(values.publish(SECONDS));
        ValuePublisher<Long> score = context.own(values.publish(SCORE));
        ValuePublisher<String> rank = context.own(values.publish(RANK));
        ValuePublisher<Long> secretsNeeded = context.own(values.publish(SECRETS_NEEDED));
        ValuePublisher<Long> targetSecrets = context.own(values.publish(TARGET_SECRETS));
        ValuePublisher<Boolean> targetRooms = context.own(values.publish(TARGET_ROOMS));
        ValuePublisher<Long> crypts = context.own(values.publish(CRYPTS));
        ValuePublisher<Long> deaths = context.own(values.publish(DEATHS));
        ValuePublisher<String> puzzles = context.own(values.publish(PUZZLES));
        ValuePublisher<Long> fullSpeed = context.own(values.publish(FULL_SPEED_LEFT));
        ValuePublisher<String> stage = context.own(values.publish(DungeonCard.STAGE));
        ValuePublisher<Boolean> blood = context.own(values.publish(DungeonCard.BLOOD_DONE));
        ValuePublisher<Boolean> host = context.own(values.publish(DungeonCard.HOST));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DungeonCallouts.BLOOD_DONE, m -> {
            progress.bloodDone = true;
            progress.blood = finished();
            showStage.run();
        }));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> stage("boss")));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> stage("done")));
        showStage = () -> {
            if (progress.stage == null) stage.clear();
            else stage.set(progress.stage);
            if (progress.bloodDone) blood.set(true);
            else blood.clear();
        };
        context.on(SidebarChanged.class, change -> updateClock(DungeonText.lines(change.sidebar())));
        updateClock(DungeonText.lines(state.sidebar()));
        Runnable read = () -> {
            List<String> side = DungeonText.lines(state.sidebar());
            String floor = clock.floor();
            if (floor == null || DungeonText.floor(side).isEmpty()) {
                return;
            }
            long now = clock.seconds();
            int specialBonus = values.get(DungeonSpecial.BONUS_POINTS).orElse(0L).intValue();
            if (values.get(EZPZ).orElse(false)
                    || election.office(time.instant()).flatMap(s -> s.perk("EZPZ")).isPresent()) {
                specialBonus += EZPZ_POINTS;
            }
            tabScore.read(state.tabList());
            var cleared = DungeonText.percent(side, DungeonText.CLEARED);
            floorValue.set(floor);
            seconds.set(now);
            if (now > 0) {
                host.set(true);
            } else {
                host.clear();
            }
            fullSpeed.set(DungeonScore.fullSpeedLeft(floor, now));
            if (cleared.isEmpty() && tabScore.percent.isEmpty()) {
                return;
            }
            var p = tabScore.puzzles;
            var r = new DungeonScore.Run(floor, now, cleared.orElse(0), tabScore.rooms,
                    progress.pendingRooms(floor, tabScore.rooms, time.millis()), tabScore.percent.orElse(0), tabScore.secrets, tabScore.crypts, tabScore.deaths,
                    p.failed(), p.open(), specialBonus);
            int total = DungeonScore.of(r).total();
            score.set((long) total);
            rank.set(DungeonScore.rank(total));
            int target = settings.get(DungeonCopilot.TARGET_SCORE).intValue();
            targetRooms.set(DungeonScore.roomsReach(r, target));
            int needed = DungeonScore.secretsNeeded(r);
            if (needed >= 0) {
                secretsNeeded.set((long) needed);
                targetSecrets.set((long) DungeonScore.secretsNeeded(r, target));
            } else {
                secretsNeeded.clear();
                targetSecrets.clear();
            }
            crypts.set((long) r.crypts());
            deaths.set((long) r.deaths());
            int all = p.solved() + p.failed() + p.open();
            if (all > 0) {
                puzzles.set(p.solved() + "/" + all);
            } else {
                puzzles.clear();
            }
            if (total >= 270 && !progress.sAlerted) {
                progress.sAlerted = true;
                triggers.fire(Id.of("dungeon.score_reached"), Map.of("score", 270L));
                if (settings.get(S_ALERT) && total < 300) {
                    alerts.line("Score 270: S reached", 4);
                }
            }
            if (total >= 300 && !progress.sPlusAlerted) {
                progress.sPlusAlerted = true;
                triggers.fire(Id.of("dungeon.score_reached"), Map.of("score", 300L));
                if (settings.get(S_PLUS_ALERT)) {
                    alerts.notice("minecraft:nether_star", "300 score · S+ reached", 4);
                    alerts.sound(Alerts.Sound.PING);
                }
            }
        };
        context.scheduler().every(10, read);
        read.run();

        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.score")
                .name("hud.dungeons.score")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .content(DungeonRun::content)
                .activity(SCORE, SECRETS_NEEDED, CRYPTS, DEATHS, PUZZLES, Croesus.UNCLAIMED,
                        DungeonSpecial.MIMIC_STATE, DungeonSpecial.PRINCE_KILLED, DungeonSpecial.BAT_KILLED,
                        DungeonSpecial.BONUS_POINTS, DungeonSpecial.MISSING, ThreeWeirdos.STATE, ThreeWeirdos.CHEST,
                        ThreeWeirdos.CANDIDATES, ThreeWeirdos.SHOW, TicTacToe.MOVE,
                        BlazeOrder.STATE, BlazeOrder.SHOW, BlazeOrder.DIRECTION, BlazeOrder.SOURCE,
                        BlazeOrder.LEFT, BlazeOrder.TOTAL, PersonalSecrets.MY_SECRETS, PersonalSecrets.MY_SOURCE,
                        PersonalSecrets.MY_SHARE, PersonalSecrets.PARTY_SIZE, PersonalSecrets.SHOW,
                        DungeonCard.STAGE, DungeonCard.BLOOD_DONE)
                .preview(PersonalSecrets.MY_SECRETS, 14L)
                .preview(PersonalSecrets.MY_SOURCE, "estimate")
                .preview(PersonalSecrets.MY_SHARE, 37L)
                .preview(PersonalSecrets.PARTY_SIZE, 5L)
                .preview(FLOOR, "F7")
                .preview(SECONDS, 312L)
                .preview(SCORE, 287L)
                .preview(RANK, "S")
                .preview(SECRETS_NEEDED, 6L)
                .preview(CRYPTS, 3L)
                .preview(DEATHS, 1L)
                .preview(PUZZLES, "2/3")
                .preview(FULL_SPEED_LEFT, 528L)
                .preview(DungeonStats.BEST, 401L)
                .build()));
    }

    private void updateClock(List<String> side) {
        Progress before = progress;
        if (clock.update(side)) progress = new Progress();
        progress = RUN.sync(values, clock, time.millis(), progress);
        if (progress != before) showStage.run();
    }

    private void stage(String name) {
        progress.stage = name;
        if (progress.boss == null) progress.boss = finished();
        showStage.run();
    }

    private Finished finished() {
        tabScore.read(tab.get());
        return new Finished(tabScore.rooms, time.millis());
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

    static String clock(long seconds) {
        return seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60);
    }

    private static Element bonusRow(ValueReader values) {
        String mimic = values.get(DungeonSpecial.MIMIC_STATE).orElse("");
        boolean prince = values.get(DungeonSpecial.PRINCE_KILLED).orElse(false);
        boolean bat = values.get(DungeonSpecial.BAT_KILLED).orElse(false);
        String label = switch (mimic) {
            case "open" -> "Mimic – ";
            case "guess" -> "Mimic ? ";
            case "killed" -> "Mimic ✓ ";
            default -> "";
        };
        boolean complete = prince && bat && !"open".equals(mimic);
        boolean warning = "open".equals(mimic) && values.get(DungeonSpecial.MISSING).orElse(false);
        return Ui.row("Bonus", label + "Prince " + (prince ? "✓" : "–") + " Bat " + (bat ? "✓" : "–"),
                complete ? Tone.SUCCESS : warning ? Tone.WARNING : Tone.NEUTRAL);
    }

    private static Element blazeRow(ValueReader values, String state) {
        return switch (state) {
            case "failed" -> Ui.row("Blaze", "Failed", Tone.DANGER);
            case "done" -> Ui.row("Blaze", "Done", Tone.SUCCESS);
            case "searching" -> Ui.row("Blaze", "Find blazes", Tone.NEUTRAL);
            case "mismatch" -> Ui.row("Blaze", "Check order", Tone.WARNING);
            default -> {
                String order = values.get(BlazeOrder.DIRECTION).orElse("unknown");
                if (order.equals("unknown")) yield Ui.row("Blaze", "Order ?", Tone.WARNING);
                boolean guess = state.equals("tie") || values.get(BlazeOrder.SOURCE).orElse("").startsWith("height");
                String first = order.equals("lowest_first") ? "Lowest first" : "Highest first";
                yield Ui.row("Blaze", first + (guess ? "? · " : " · ") + values.get(BlazeOrder.LEFT).orElse(0L)
                        + "/" + values.get(BlazeOrder.TOTAL).orElse(0L) + " left", guess ? Tone.WARNING : Tone.SUCCESS);
            }
        };
    }

    static Element content(ValueReader values) {
        Optional<String> floor = values.get(FLOOR);
        var elapsed = floor.isPresent() ? values.get(SECONDS) : Optional.<Long>empty();
        if (floor.isPresent() && elapsed.orElse(0L) == 0) {
            return Element.EMPTY; // the start room: nothing to act on
        }
        String stage = values.get(DungeonCard.STAGE).orElse("");
        boolean boss = !stage.isEmpty();
        // What counts all run long, as one block: it never folds away.
        List<Element> core = new ArrayList<>();
        floor.ifPresent(f -> core.add(Ui.header("Catacombs " + f + (stage.isEmpty() ? "" : ", " + stage),
                elapsed.map(s -> Ui.value(clock(s))).orElse(Element.EMPTY))));
        values.get(SCORE).ifPresent(n -> core.add(Ui.row("Score", n + values.get(RANK).map(r -> " " + r).orElse(""),
                n >= 300 ? Tone.SUCCESS : Tone.NEUTRAL)));
        if (!boss) {
            values.get(SECRETS_NEEDED).ifPresent(n -> core.add(n == 0 ? Ui.row("Secrets", "enough", Tone.SUCCESS)
                    : Ui.row("Secrets", n + " more")));
        }
        Element facts = DungeonCard.facts(values, boss);
        if (!(facts instanceof Element.Empty)) {
            core.add(facts);
        }
        List<Element> now = new ArrayList<>(DungeonCard.now(values));
        values.get(TicTacToe.MOVE).ifPresent(move -> now.add(Ui.row("Tic Tac Toe", move.replace('_', ' '))));
        values.get(BlazeOrder.STATE).filter(s -> values.get(BlazeOrder.SHOW).orElse(true) && !s.equals("done"))
                .ifPresent(s -> now.add(blazeRow(values, s)));
        if (values.get(ThreeWeirdos.SHOW).orElse(true)) {
            values.get(ThreeWeirdos.STATE).ifPresent(state -> now.add(switch (state) {
                case "solved" -> Ui.row("Weirdos", values.get(ThreeWeirdos.CHEST).orElse("?"), Tone.SUCCESS);
                case "solved_loose" -> Ui.row("Weirdos", values.get(ThreeWeirdos.CHEST).orElse("") + "?", Tone.WARNING);
                case "narrowed" -> Ui.row("Weirdos", values.get(ThreeWeirdos.CANDIDATES).orElse("?"), Tone.WARNING);
                case "conflict" -> Ui.row("Weirdos", "Conflict", Tone.DANGER);
                case "unknown_line" -> Ui.row("Weirdos", "Unknown clue", Tone.WARNING);
                default -> Ui.row("Weirdos", "Talk to them", Tone.NEUTRAL);
            }));
        }
        List<Element> rows = new ArrayList<>();
        if (!core.isEmpty()) {
            rows.add(new Element.Flow(false, core, Ui.ROW_GAP, Align.STRETCH));
        }
        if (!now.isEmpty()) {
            rows.add(new Element.Flow(false, now, Ui.ROW_GAP, Align.STRETCH));
        }
        // The rest waits for the details key.
        values.get(PersonalSecrets.MY_SECRETS).filter(n -> values.get(PersonalSecrets.SHOW).orElse(true)).ifPresent(n -> {
            String prefix = values.get(PersonalSecrets.MY_SOURCE).orElse("").equals("hypixel") ? "" : "~";
            String share = values.get(PersonalSecrets.MY_SHARE).map(p -> " · " + p + "% of team").orElse("");
            long party = values.get(PersonalSecrets.PARTY_SIZE).orElse(1L);
            boolean fair = party > 1 && values.get(PersonalSecrets.TEAM).map(total -> n * party >= total)
                    .orElseGet(() -> values.get(PersonalSecrets.MY_SHARE).orElse(0L) * party >= 100);
            rows.add(Ui.row("Your secrets", prefix + n + share, fair ? Tone.SUCCESS : Tone.NEUTRAL));
        });
        if (floor.isPresent() && values.get(DungeonSpecial.BONUS_POINTS).isPresent()) {
            rows.add(bonusRow(values));
        }
        values.get(Croesus.UNCLAIMED).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Unclaimed chests", n.toString())));
        values.get(FULL_SPEED_LEFT).filter(s -> s > 0).ifPresent(s -> rows.add(Ui.row("Full speed bonus", clock(s) + " left")));
        values.get(DungeonStats.BEST).filter(b -> b > 0).ifPresent(b -> rows.add(Ui.row("Best time", clock(b))));
        if (rows.isEmpty()) {
            return Element.EMPTY;
        }
        return Ui.card(Element.EMPTY, rows);
    }
}
