package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Candidate;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * When to start long Forge jobs. Cole's Molten Forge takes a quarter off a job that starts while the perk is active,
 * so waiting for him wins when he comes within a quarter of the job's time. Both lines need an open slot and a player
 * who runs jobs long enough to gain from it.
 */
@RegisterFeature(id = "mining.forge_timing")
public final class ForgeTiming implements Feature {
    public static final Setting<Long> LAST_HOURS = Setting.wholeNumber("mining.forge_timing.last_hours", 3, 0, 24);
    public static final Setting<Boolean> WAIT = Setting.toggle("mining.forge_timing.wait", true);
    private static final String PERK = "Molten Forge";
    /** Below this a quarter less is not worth a word. */
    static final long LONG_JOB = 4 * 3600;
    private static final ValueKey<Boolean> ACTIVE = ValueKey.of("mayor.perk.molten_forge.active", Boolean.class);
    private static final ValueKey<Long> JERRY = ValueKey.of("mayor.jerry_seconds", Long.class);
    /** Knows the tab list's percentages, which are fresher than the public votes. */
    private static final ValueKey<String> LEADER = ValueKey.of("election.leader", String.class);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Election election;
    private InstantSource clock;
    private Tracker tracker;
    private Optional<TabWidget> widget = Optional.empty();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        election = context.service(Election.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        settings.get(LAST_HOURS);
        settings.get(WAIT);
        MiningTab.watch(context, "Forges", next -> {
            widget = next;
            learn();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> learn()));
        context.scheduler().every(200, this::check);
    }

    /** Remembers the free slots and the longest job this profile ran, for the other islands. */
    private void learn() {
        if (widget.isEmpty() || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        long free = 0;
        long longest = number("longest");
        for (String raw : widget.get().lines()) {
            String line = raw.strip();
            if (MiningPatterns.FREE.compiled().matcher(line).matches()) {
                if (!line.toLowerCase(Locale.ROOT).contains("locked")) free++;
                continue;
            }
            var busy = MiningPatterns.FORGE.compiled().matcher(line);
            if (busy.matches()) longest = Math.max(longest, MiningTab.seconds(busy.group("time")).orElse(0));
        }
        save("free", free);
        save("longest", longest);
    }

    private long number(String label) {
        try {
            return Long.parseLong(tracker.label(label).orElse("0"));
        } catch (NumberFormatException damaged) {
            return 0;
        }
    }

    private void save(String label, long value) {
        if (tracker.label(label).isEmpty() || number(label) != value) tracker.setLabel(label, Long.toString(value));
    }

    private void check() {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        long longest = number("longest");
        long open = number("free") + values.get(Forge.READY).orElse(0L);
        if (longest < LONG_JOB || open <= 0) return;
        Instant now = clock.instant();
        Term term = Term.at(now);
        Snapshot data = election.snapshot().filter(s -> s.year() == term.year()).orElse(null);
        if (data == null) return;
        long close = term.end().getEpochSecond() - now.getEpochSecond();
        boolean office = data.perks().stream().anyMatch(p -> p.named(PERK))
                || data.minister().filter(m -> m.perk().named(PERK)).isPresent();
        if (office || values.get(ACTIVE).orElse(false)) {
            // Otherwise Jerry borrowed the perk, until his next step.
            long left = office ? close : values.get(JERRY).orElse(0L);
            if (left <= 0 || left > settings.get(LAST_HOURS) * 3600) return;
            // Rounded, so the same end keeps its name while the seconds jitter.
            if (said("last", (now.getEpochSecond() + left + 1800) / 3600)) return;
            // Mayor and minister sit out one election, but Diaz's Long Term Investment lets the minister stand again.
            boolean again = office && leader(data).filter(ForgeTiming::molten).isPresent();
            alerts.notice("minecraft:furnace", "Forge bonus " + (again ? "may end in " : "ends in ") + time(left)
                    + " · " + open
                    + (open == 1 ? " slot open" : " slots open"), 5);
            triggers.fire(Id.of("mining.forge_bonus_ending"), Map.of("seconds", left, "slots", open));
            return;
        }
        // Here the player stands before a free slot. Elsewhere the advice would come too early.
        if (!settings.get(WAIT) || widget.isEmpty() || !term.open(now) || longest <= 4 * close) return;
        var cole = leader(data).filter(ForgeTiming::molten).orElse(null);
        if (cole == null || said("wait", term.year())) return;
        alerts.chat("If " + cole.name() + " wins in " + time(close) + ", Forge jobs over " + time(4 * close)
                + " are done sooner when you start them then");
    }

    private static boolean molten(Candidate candidate) {
        return candidate.perks().stream().anyMatch(p -> p.named(PERK));
    }

    private Optional<Candidate> leader(Snapshot data) {
        String name = values.get(LEADER).orElse("");
        return name.isEmpty()
                ? data.candidates().stream().filter(c -> c.votes() > 0).max(Comparator.comparingLong(Candidate::votes))
                : data.candidates().stream().filter(c -> c.name().equalsIgnoreCase(name)).findFirst();
    }

    /** Whether this was said before; remembers it. */
    private boolean said(String label, long what) {
        if (number(label) == what) return true;
        save(label, what);
        return false;
    }

    private static String time(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }
}
