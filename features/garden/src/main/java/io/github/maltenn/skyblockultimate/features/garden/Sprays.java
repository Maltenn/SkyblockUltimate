package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "garden.sprays", islands = {"garden"}, ownOnly = true)
public final class Sprays implements Feature {
    private static final String PREFIX = "garden.sprays.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> SHOW_UNSPRAYED = Setting.toggle(PREFIX + "show_unsprayed", false).onlyIf(HUD);
    public static final Setting<String> AIM = Setting.text(PREFIX + "aim", "farming");
    public static final Setting<Long> WARN_MINUTES = Setting.wholeNumber(PREFIX + "warn_minutes", 0, 0, 30);
    public static final Setting<Boolean> ENDED_ALERT = Setting.toggle(PREFIX + "ended_alert", true);
    public static final Setting<Boolean> REPELLENT_ALERT = Setting.toggle(PREFIX + "repellent_alert", true);
    public static final Setting<Boolean> AWAY_SUMMARY = Setting.toggle(PREFIX + "away_summary", true);

    public static final ValueKey<String> SPRAY_MATERIAL = ValueKey.of("garden.spray_material", String.class);
    public static final ValueKey<Long> SPRAY_LEFT = ValueKey.of("garden.spray_left", Long.class);
    public static final ValueKey<String> SPRAY_PESTS = ValueKey.of("garden.spray_pests", String.class);
    public static final ValueKey<Long> SPRAYED_PLOTS = ValueKey.of("garden.sprayed_plots", Long.class);
    public static final ValueKey<Long> SPRAY_NEXT_END = ValueKey.of("garden.spray_next_end", Long.class);
    public static final ValueKey<String> REPELLENT_TIER = ValueKey.of("garden.repellent_tier", String.class);
    public static final ValueKey<Long> REPELLENT_LEFT = ValueKey.of("garden.repellent_left", Long.class);
    public static final ValueKey<String> SPRAY_TARGET = ValueKey.of("garden.spray_target", String.class);
    public static final ValueKey<String> SPRAY_ADVICE = ValueKey.of("garden.spray_advice", String.class);
    public static final ValueKey<String> SPRAY_ADVICE_STATE = ValueKey.of("garden.spray_advice_state", String.class);

    record Details(boolean unsprayed, long lead, Optional<SprayAdvice> advice, List<String> plots) {}
    static final ValueKey<Details> DETAILS = ValueKey.of("garden.spray_details", Details.class);
    /** Running sprays by plot name, for the plot map. */
    record Running(Map<String, SprayBook.Effect> plots) {
        Running {
            plots = Map.copyOf(plots);
        }
    }

    static final ValueKey<Running> RUNNING = ValueKey.of("garden.spray_running", Running.class);
    static final ValueKey<String> ENDED = ValueKey.of("garden.spray_last_ended", String.class);

    private ValuePublisher<String> sprayMaterial;
    private ValuePublisher<Long> sprayLeft;
    private ValuePublisher<String> sprayPests;
    private ValuePublisher<Long> sprayedPlots;
    private ValuePublisher<Long> sprayNextEnd;
    private ValuePublisher<String> repellentTier;
    private ValuePublisher<Long> repellentLeft;
    private ValuePublisher<String> sprayTarget;
    private ValuePublisher<String> sprayAdvice;
    private ValuePublisher<String> sprayAdviceState;
    private ValuePublisher<Details> details;
    private ValuePublisher<Running> running;
    private ValuePublisher<String> ended;
    private Instant hideEnded = Instant.MIN;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Prices prices;
    private InstantSource clock;
    private Tracker tracker;
    private SprayBook book;
    private Instant entered;
    private boolean attached;
    private String plot = "";
    /** When to read the tab once more after a new plot: it is not told again when both plots say the same. */
    private Instant reread;
    private static final long TAB_SECONDS = 5;
    private String lastSpray = "";
    private String lastRepellent = "";

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.CONTEST.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        sprayMaterial = context.own(values.publish(SPRAY_MATERIAL));
        sprayLeft = context.own(values.publish(SPRAY_LEFT));
        sprayPests = context.own(values.publish(SPRAY_PESTS));
        sprayedPlots = context.own(values.publish(SPRAYED_PLOTS));
        sprayNextEnd = context.own(values.publish(SPRAY_NEXT_END));
        repellentTier = context.own(values.publish(REPELLENT_TIER));
        repellentLeft = context.own(values.publish(REPELLENT_LEFT));
        sprayTarget = context.own(values.publish(SPRAY_TARGET));
        sprayAdvice = context.own(values.publish(SPRAY_ADVICE));
        sprayAdviceState = context.own(values.publish(SPRAY_ADVICE_STATE));
        details = context.own(values.publish(DETAILS));
        running = context.own(values.publish(RUNNING));
        ended = context.own(values.publish(ENDED));
        book = null;
        entered = clock.instant();
        SkyblockState state = context.service(SkyblockState.class);
        profile();
        area();
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) profile();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> area()));
        context.own(values.observe(SkyblockValues.HELD_ITEM,
                item -> book.hold(item.map(i -> i.id()).orElse(""), clock.instant())));
        context.own(values.observe(FarmingRate.CROP, ignored -> publish(clock.instant())));
        context.own(values.observe(ContestWatch.CROPS, ignored -> publish(clock.instant())));
        context.own(settings.onChange(AIM, ignored -> publish(clock.instant())));
        context.own(settings.onChange(HUD, ignored -> publish(clock.instant())));
        context.own(settings.onChange(SHOW_UNSPRAYED, ignored -> publish(clock.instant())));
        GardenTab.watch(context, "Pests", widget -> widget.ifPresent(this::tab));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SprayPatterns.SPRAYED, match -> {
            Instant now = clock.instant();
            String name = match.group("plot");
            String material = match.group("material");
            int minutes = book.minutes(now);
            book.sprayed(name, material, now, minutes);
            if (name.equals(plot)) lastSpray = "";
            waitForTab(now);
            ended.clear();
            changed(now);
            triggers.fire(Id.of("garden.spray_applied"), Map.of("plot", name, "material", material, "minutes", minutes));
        }));
        context.own(chat.on(context.featureId(), SprayPatterns.WASHED, match -> {
            book.washed();
            lastSpray = "";
            waitForTab(clock.instant());
            changed(clock.instant());
        }));
        context.own(chat.on(context.featureId(), SprayPatterns.DRANK, match -> {
            String factor = match.group("factor");
            if (!factor.equals("2") && !factor.equals("4")) return;
            Instant now = clock.instant();
            book.drank(factor.equals("4") ? "max" : "regular", now, seconds(match.group("time"), 3600));
            lastRepellent = "";
            waitForTab(now);
            changed(now);
        }));
        context.scheduler().every(20, () -> {
            Instant now = clock.instant();
            if (reread != null && !now.isBefore(reread)) {
                reread = null;
                state.tabList().widget("Pests").ifPresent(this::tab);
            }
            tick(now);
        });
    }

    /** Chat is ahead of the tab list, which would take back what the player just did. */
    private void waitForTab(Instant now) {
        if (reread != null) reread = now.plusSeconds(TAB_SECONDS);
    }

    private void profile() {
        Instant now = clock.instant();
        boolean identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        if (book == null || attached || !identified) {
            book = new SprayBook();
            book.hold(values.get(SkyblockValues.HELD_ITEM).map(i -> i.id()).orElse(""), now);
            ended.clear();
            lastSpray = lastRepellent = "";
        }
        attached = identified;
        if (attached) {
            var away = book.attach(tracker, now);
            if (!away.isEmpty() && settings.get(AWAY_SUMMARY)) {
                alerts.chat("Spray ended while away: " + names(away));
            }
        }
        publish(now);
    }

    private void area() {
        var match = SprayPatterns.PLOT.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
        // The timers are for the player's own plots, not for the same plot of somebody else's Garden.
        plot = match.matches() && !values.get(SkyblockValues.GUEST).orElse(false) ? match.group("plot") : "";
        lastSpray = "";
        reread = plot.isEmpty() ? null : clock.instant().plusSeconds(TAB_SECONDS);
        publish(clock.instant());
    }

    private static long seconds(String time, long fallback) {
        return time == null || time.length() > 16 ? fallback : GardenTab.seconds(time).orElse(fallback);
    }

    private void tab(TabWidget widget) {
        Instant now = clock.instant();
        String spray = widget.value("Spray").orElse("");
        String repellent = widget.value("Repellent").orElse("");
        if (lastSpray.equals(spray) && lastRepellent.equals(repellent)) return;
        // A None update can arrive between the deadline and the next scheduled tick.
        expire(now);
        var s = SprayPatterns.SPRAY.compiled().matcher(spray);
        if (!plot.isEmpty() && !lastSpray.equals(spray) && s.matches()) {
            book.tab(plot, s.group("material"), seconds(s.group("time"), -1), now);
        }
        var r = SprayPatterns.REPELLENT.compiled().matcher(repellent);
        if (!lastRepellent.equals(repellent) && r.matches()) {
            String tier = r.group("tier").toLowerCase(Locale.ROOT);
            if (List.of("regular", "max", "none").contains(tier)) {
                book.tab(SprayBook.REPELLENT, tier, seconds(r.group("time"), -1), now);
            }
        }
        lastSpray = spray;
        lastRepellent = repellent;
        changed(now);
    }

    private void save() {
        if (attached) book.save(tracker);
    }

    private void changed(Instant now) {
        save();
        tick(now);
    }

    private void tick(Instant now) {
        expire(now);
        // After a warp the profile comes a little later: until then an effect may be one it was already warned about.
        var soon = attached || now.isAfter(entered.plusSeconds(15)) ? book.soon(now, settings.get(WARN_MINUTES) * 60) : Map.<String, SprayBook.Effect>of();
        if (!soon.isEmpty()) save();
        soon.forEach((name, effect) -> {
            long left = effect.left(now);
            if (name.isEmpty()) {
                if (settings.get(REPELLENT_ALERT)) alerts.chat("Repellent ends in " + time(left));
            } else {
                alerts.chat("Spray on Plot " + name + " (" + effect.material() + ") ends in " + time(left));
                triggers.fire(Id.of("garden.spray_ending"),
                        Map.of("plot", name, "material", effect.material(), "seconds", left));
            }
        });
        publish(now);
    }

    static String time(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }

    private static String names(Map<String, SprayBook.Effect> plots) {
        return "Plot " + String.join(", Plot ", plots.keySet());
    }

    private void expire(Instant now) {
        var due = book.expired(now);
        if (due.isEmpty()) return;
        save();
        var repellent = due.remove(SprayBook.REPELLENT);
        if (repellent != null) {
            if (settings.get(REPELLENT_ALERT)) {
                alerts.notice("PEST_REPELLENT|minecraft:glass_bottle", "Repellent ended", 2);
                alerts.sound(Alerts.Sound.PING);
            }
            triggers.fire(Id.of("garden.repellent_ended"), Map.of("tier", repellent.material()));
        }
        if (due.isEmpty()) return;
        if (settings.get(ENDED_ALERT)) {
            alerts.notice("SPRAYONATOR|minecraft:glass_bottle", "Spray ended · " + names(due), 2);
            alerts.sound(Alerts.Sound.PING);
        }
        if (settings.get(HUD)) {
            ended.set(names(due));
            hideEnded = now.plusSeconds(10);
        }
        due.forEach((name, effect) -> triggers.fire(Id.of("garden.spray_ended"),
                Map.of("plot", name, "material", effect.material())));
    }

    private void publish(Instant now) {
        if (!now.isBefore(hideEnded) || !settings.get(HUD)) ended.clear();
        var plots = book.plots();
        var current = Optional.ofNullable(plots.get(plot));
        current.map(SprayBook.Effect::material).ifPresentOrElse(sprayMaterial::set, sprayMaterial::clear);
        current.map(e -> e.left(now)).ifPresentOrElse(sprayLeft::set, sprayLeft::clear);
        current.map(e -> String.join(", ", SprayTable.pestsFor(e.material()))).filter(s -> !s.isBlank())
                .ifPresentOrElse(sprayPests::set, sprayPests::clear);
        sprayedPlots.set((long) plots.size());
        running.set(new Running(plots));
        var sorted = plots.entrySet().stream().sorted(Map.Entry.comparingByValue(
                Comparator.comparing(SprayBook.Effect::expiresAt))).toList();
        if (sorted.isEmpty()) sprayNextEnd.clear();
        else sprayNextEnd.set(sorted.getFirst().getValue().left(now));
        var repellent = Optional.ofNullable(book.get(SprayBook.REPELLENT));
        repellent.map(SprayBook.Effect::material).ifPresentOrElse(repellentTier::set, repellentTier::clear);
        repellent.map(e -> e.left(now)).ifPresentOrElse(repellentLeft::set, repellentLeft::clear);
        var advice = SprayAdvice.advise(settings.get(AIM), values.get(FarmingRate.CROP).orElse(""),
                values.get(ContestWatch.CROPS).orElse(""), prices);
        advice.map(SprayAdvice::pest).ifPresentOrElse(sprayTarget::set, sprayTarget::clear);
        advice.map(SprayAdvice::material).ifPresentOrElse(sprayAdvice::set, sprayAdvice::clear);
        advice.filter(a -> !plot.isEmpty()).map(a -> a.state(current.map(SprayBook.Effect::material).orElse("")))
                .ifPresentOrElse(sprayAdviceState::set, sprayAdviceState::clear);
        if (!settings.get(HUD)) {
            details.clear();
            return;
        }
        details.set(new Details(!plot.isEmpty() && settings.get(SHOW_UNSPRAYED), settings.get(WARN_MINUTES) * 60,
                advice, sorted.stream().map(e -> "Plot " + e.getKey() + " · " + e.getValue().material()
                        + " " + time(e.getValue().left(now))).toList()));
    }
}
