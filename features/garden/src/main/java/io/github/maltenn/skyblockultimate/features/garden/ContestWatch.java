package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Jacob's contest (roadmap area 6, feature 3), from the tab list's {@code Jacob's Contest} widget:
 * the next contest's crops and when it starts. An alert a few minutes before a contest with one of
 * your crops ({@code garden.contest.crops}, empty for any) for whoever turns {@link #REMIND} on. Fires {@code garden.contest_soon}
 * (fields {@code crops}, {@code minutes}). The widget's wording during a contest is not recorded
 * yet; only the "Starts In" form is (2026-12-14 live recording).
 */
@RegisterFeature(id = "garden.contest", islands = {"garden"})
public final class ContestWatch implements Feature {
    public static final ValueKey<String> CROPS = ValueKey.of("garden.contest_crops", String.class);
    public static final ValueKey<Long> STARTS_IN = ValueKey.of("garden.contest_starts_in", Long.class);
    /**
     * Whether a Jacob's contest is running now: the event timers' {@code event.jacobs_contest.active}
     * value, computed from the SkyBlock calendar (no game text).
     */
    public static final ValueKey<Boolean> RUNNING = ValueKey.of("event.jacobs_contest.active", Boolean.class);
    /** Off until the player asks for it, like every reminder of an event (Marc, 2026-12-28). */
    public static final Setting<Boolean> REMIND = Setting.toggle("garden.contest.remind", false).main();
    public static final Setting<String> WANTED = Setting.text("garden.contest.crops", "");
    public static final Setting<Long> WARN_MINUTES = Setting.wholeNumber("garden.contest.warn_minutes", 2, 0, 30);

    /** A contest also counts as yours while your best medal in one of its crops is below this one. */
    public static final Setting<String> MEDAL = Setting.choice("garden.contest.medal", "off",
            "off", "bronze", "silver", "gold", "platinum", "diamond");

    /** No crop has this name: every medal is won and no crop is chosen. */
    private static final Set<String> NOTHING = Set.of("-");
    /** Contests start an hour apart and the tab list rounds to minutes: closer than this is the same one. */
    private static final long SAME_CONTEST = 10 * 60_000;
    /** The clock reminds ten minutes before at the earliest. */
    private static final long CLOCK_SECONDS = 11 * 60;
    /** Start of the contest last warned about, so coming back to the Garden does not repeat it. */
    private static final AcrossWarps<AtomicLong> WARNED = new AcrossWarps<>(() -> new AtomicLong(Long.MIN_VALUE / 2));
    /** The same for the player's own rules, which hear of a contest also without the reminder. */
    private static final AcrossWarps<AtomicLong> FIRED = new AcrossWarps<>(() -> new AtomicLong(Long.MIN_VALUE / 2));

    private InventorySnapshot inventory;
    /** The contest that is due, with the player's own crops in it. */
    private long due;
    private List<String> own = List.of();
    private ValuePublisher<String> missing;
    /** A contest read after a warp before the profile id, and so before the medals. */
    private Runnable early;

    @Override
    public void activate(FeatureContext context) {
        inventory = null;
        due = 0;
        early = null;
        GardenReadings.CONTEST.join(context);
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        InstantSource clock = context.service(InstantSource.class);
        settings.get(MEDAL);
        missing = context.own(values.publish(ContestPrep.MISSING));
        context.on(InventorySnapshot.class, event -> inventory = event);
        context.scheduler().every(20, () -> {
            if (early != null && values.get(SkyblockValues.PROFILE_ID).isPresent()) {
                early.run();
                early = null;
            }
            prepare(context, clock.millis());
        });

        GardenTab.watch(context, "Jacob's Contest", widget -> {
            early = null;
            if (widget.isEmpty()) {
                return;
            }
            Next read = read(widget.get());
            if (read.seconds().isEmpty()) {
                return;
            }
            long start = clock.millis() + read.seconds().getAsLong() * 1000;
            Runnable look = () -> look(context, start, read.crops(), clock.millis());
            // Without the medals every contest would count as the player's.
            if (!settings.get(MEDAL).equals("off") && values.get(SkyblockValues.PROFILE_ID).isEmpty()) early = look;
            else look.run();
        });
    }

    private void look(FeatureContext context, long start, List<String> next, long now) {
        Settings settings = context.service(Settings.class);
        long s = (start - now) / 1000;
        long warnAt = settings.get(WARN_MINUTES) * 60;
        Set<String> mine = mine(settings, context.service(Values.class));
        if (warnAt == 0 || !next.isEmpty() && !wanted(mine, next)) unwanted(context, s);
        if (warnAt == 0 || s < 0 || s > warnAt || !wanted(mine, next)) return;
        due = start;
        own = mine.isEmpty() ? List.of() : next.stream().filter(c -> mine.contains(key(c))).toList();
        prepare(context, now);
        remind(context, start, s, next, own, settings.get(REMIND));
    }

    private void prepare(FeatureContext context, long now) {
        Values values = context.service(Values.class);
        // Without a chosen crop nobody knows whether the player will farm in it.
        String text = now >= due || own.isEmpty() ? "" : ContestPrep.missing(values,
                context.service(SkyblockState.class).tabList().widget("Pests").flatMap(w -> w.value("Spray")), inventory, own);
        if (text.equals(values.get(ContestPrep.MISSING).orElse(""))) return;
        if (text.isEmpty()) missing.clear();
        else missing.set(text);
    }

    /** The next contest's crops, and when it starts. */
    record Next(List<String> crops, OptionalLong seconds) {}

    static Next read(TabWidget widget) {
        List<String> crops = new ArrayList<>();
        OptionalLong seconds = OptionalLong.empty();
        for (String line : widget.lines()) {
            var start = GardenPatterns.START.compiled().matcher(line);
            var crop = GardenPatterns.CROP.compiled().matcher(line);
            if (start.matches()) seconds = GardenTab.seconds(start.group("time"));
            else if (crop.matches()) crops.add(name(crop.group("crop").strip()));
        }
        return new Next(crops, seconds);
    }

    /** The widget says Melon Slice (Skyblocker JacobsContestWidget.java). Everything else here says Melon. */
    private static String name(String crop) {
        String known = ContestPace.crop(crop);
        return known.isEmpty() ? crop : known;
    }

    /** The clock reminds of every contest. It stays quiet about one the player does not want to hear of. */
    static void unwanted(FeatureContext context, long seconds) {
        if (seconds >= 0 && seconds <= CLOCK_SECONDS) OneVoice.of(context).tell(OneVoice.CONTEST_UNWANTED);
    }

    /** Announces a contest once, whichever feature sees it first. */
    static void remind(FeatureContext context, long startMillis, long seconds, List<String> crops, List<String> own,
                       boolean speak) {
        Values values = context.service(Values.class);
        String list = String.join(", ", crops);
        if (first(FIRED.of(values), startMillis)) {
            context.service(Triggers.class).fire(Id.of("garden.contest_soon"), Map.of("crops", list, "minutes", seconds / 60));
        }
        if (!speak || !first(WARNED.of(values), startMillis)) return;
        String prepare = values.get(ContestPrep.MISSING).orElse("");
        String detail = prepare.isEmpty() ? FarmStart.contestFarm(context, own) : prepare;
        Alerts alerts = context.service(Alerts.class);
        alerts.notice("minecraft:wheat", "Jacob's contest in " + Math.max(1, seconds / 60) + "m"
                + (list.isEmpty() ? "" : " · " + list)
                + (detail.isEmpty() ? "" : " · " + detail), prepare.isEmpty() ? 3 : 5);
        OneVoice.of(context).tell(OneVoice.CONTEST_SOON);
        alerts.sound(Alerts.Sound.BELL);
        alerts.attention();
    }

    private static boolean first(AtomicLong last, long startMillis) {
        if (Math.abs(startMillis - last.get()) < SAME_CONTEST) return false;
        last.set(startMillis);
        return true;
    }

    /** True when no crop is chosen, or one of the contest's crops is. */
    static boolean wanted(String setting, List<String> crops) {
        return wanted(chosen(setting), crops);
    }

    private static boolean wanted(Set<String> wanted, List<String> crops) {
        return wanted.isEmpty() || crops.stream().anyMatch(c -> wanted.contains(key(c)));
    }

    /** The chosen crops and those that lack the medal, as {@link #key} writes them. Empty is every crop. */
    static Set<String> mine(Settings settings, Values values) {
        Set<String> chosen = chosen(settings.get(WANTED));
        int goal = CropMedals.NAMES.indexOf(settings.get(MEDAL));
        var medals = values.get(CropMedals.KEY);
        if (goal < 1 || medals.isEmpty()) return chosen;
        Set<String> all = medals.get().below(goal).stream().map(ContestWatch::key).collect(Collectors.toSet());
        all.addAll(chosen);
        return all.isEmpty() ? NOTHING : Set.copyOf(all);
    }

    /** The crops in the setting, as {@link #key} writes them. */
    static Set<String> chosen(String setting) {
        return Arrays.stream(setting.split(",")).map(ContestWatch::key).filter(c -> !c.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** One spelling per crop: the game writes Melon Slice in one place and Melon in another. */
    static String key(String crop) {
        String name = ContestRead.clean(crop.strip()).toLowerCase(Locale.ROOT);
        return name.equals("melon slice") ? "melon" : name;
    }
}
