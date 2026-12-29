package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.time.InstantSource;
import java.util.*;
import java.util.Locale;
import java.util.stream.Collectors;

@RegisterFeature(id = "foraging.contest", islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3"})
public final class Contest implements Feature {
    public static final Setting<Boolean> COMPACT = Setting.toggle("foraging.contest.compact", true);
    public static final ValueKey<String> SISTER = ValueKey.of("foraging.contest_sister", String.class);
    public static final ValueKey<Long> POINTS = ValueKey.of("foraging.contest_points", Long.class);
    public static final ValueKey<String> BRACKET = ValueKey.of("foraging.contest_bracket", String.class);
    public static final ValueKey<Long> BEST = ValueKey.of("foraging.contest_best", Long.class);
    public static final ValueKey<Boolean> PB = ValueKey.of("foraging.contest_personal_best", Boolean.class);
    public static final ValueKey<String> HISTORY = ValueKey.of("foraging.contest_history", String.class);
    /** Only ever true: the first three contests of a real day pay extra, and this one is surely among them. */
    public static final ValueKey<Boolean> BONUS = ValueKey.of("foraging.contest_bonus", Boolean.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("foraging.contest_seconds", Long.class);

    // Display runs synchronously. The original facts arrive separately, even for hidden chat.
    private final ContestBlock display = new ContestBlock();
    private final ContestBlock facts = new ContestBlock();
    private ValuePublisher<String> name, bracket, history;
    private ValuePublisher<Long> points, best, seconds;
    private ValuePublisher<Boolean> pb, bonus;
    private InstantSource clock;
    private Tracker tracker;
    private Values values;
    private Triggers triggers;
    private String sister, key;
    private long end, high, inventory = -1;
    private InventorySnapshot latest;
    private boolean playing;

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        name = context.own(values.publish(SISTER));
        points = context.own(values.publish(POINTS));
        bracket = context.own(values.publish(BRACKET));
        best = context.own(values.publish(BEST));
        pb = context.own(values.publish(PB));
        bonus = context.own(values.publish(BONUS));
        history = context.own(values.publish(HISTORY));
        seconds = context.own(values.publish(LEFT));
        var settings = context.service(Settings.class);
        context.own(context.service(ChatFilter.class).add(context.featureId(), line -> {
            if (!settings.get(COMPACT)) return ChatFilter.Decision.KEEP;
            var done = display.accept(line, sister, clock.millis());
            return done == null ? ChatFilter.Decision.KEEP : done.display(sister, high);
        }));
        context.own(settings.onChange(COMPACT, ignored -> display.reset()));
        context.on(ChatReceived.class, this::chat);
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(InventorySnapshot.class, this::inventory);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(context.service(Hud.class).add(HudWidget.builder("foraging.contest").hiddenByDefault()
                .name("Starlyn contest").show(Show.WHEN_ACTIVE).activity(LEFT)
                .placement(Placement.below(Id.of("foraging.sweep"), 4))
                .happening(r -> r.get(LEFT).isPresent()).content(Contest::card)
                .preview(SISTER, "Agatha").preview(LEFT, 328L).preview(BEST, 2506L).build()));
        context.scheduler().every(20, () -> { if (end != 0) tick(); });
        reset();
    }

    private static Element card(ValueReader reader) {
        long left = reader.get(LEFT).orElse(0L);
        if (left <= 0) return Element.EMPTY;
        String title = reader.get(SISTER).orElseThrow() + "'s Contest";
        var rows = new ArrayList<Element>();
        reader.get(BEST).ifPresent(n -> rows.add(Ui.row("Best seen", String.format(Locale.US, "%,d points", n))));
        if (reader.get(BONUS).orElse(false)) rows.add(Ui.row("Daily bonus", "Open", Tone.SUCCESS));
        return Ui.card(Ui.header(title, Ui.value(SkyblockCalendar.countdown(Duration.ofSeconds(left)) + " left")), rows);
    }

    private void reset() {
        display.reset();
        facts.reset();
        stop();
        latest = null;
        sister = Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("torrhus_canyon") ? "Miria" : "Agatha";
        name.set(sister);
        key = sister.toLowerCase(Locale.ROOT) + "_";
        high = 0;
        best.clear();
        points.clear();
        bracket.clear();
        pb.clear();
        history.clear();
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) load();
    }

    /**
     * Sources do not say whether the three count per host, nor when the day turns. Fewer than three results from both
     * hosts in the last 24 hours is enough either way. The first day of watching says nothing.
     */
    private boolean bonusOpen() {
        long time = clock.millis() / 1000, day = 86_400;
        double since = tracker.total("since");
        if (tracker.label("watching").isEmpty() || time - since < day) return false;
        return paid().stream().filter(at -> time - at < day).count() < 3;
    }

    private List<Long> paid() {
        var times = new ArrayList<Long>();
        for (String at : tracker.label("results").orElse("").split(",")) {
            if (at.matches("\\d{1,12}")) times.add(Long.parseLong(at));
        }
        return times;
    }

    private void load() {
        if (tracker.label("watching").isEmpty()) {
            tracker.replace("since", clock.millis() / 1000);
            tracker.setLabel("watching", "true");
        }
        double saved = tracker.total(key + "best");
        if (saved > 0 && saved <= Integer.MAX_VALUE && saved == Math.rint(saved)) {
            high = (long) saved;
            best.set(high);
        }
        var rows = new StringJoiner(" · ");
        for (int i = 0; i < 5; i++) {
            String line = tracker.label(key + i).orElse("");
            String[] fields = line.split(" ", 3);
            if (fields.length != 3 || !StarlynPatterns.BRACKETS.contains(fields[1])
                    || !(fields[2].equals("PB") || fields[2].equals("-"))) continue;
            try {
                int score = Integer.parseInt(fields[0]);
                if (score <= 0 || score > high) continue;
                boolean record = fields[2].equals("PB");
                if (rows.length() == 0) {
                    points.set((long) score);
                    bracket.set(fields[1]);
                    pb.set(record);
                }
                rows.add(score + " " + fields[1] + (record ? " · personal best" : ""));
            } catch (NumberFormatException damaged) {
                // Keep the other saved contests.
            }
        }
        if (rows.length() > 0) history.set(rows.toString());
    }

    private void chat(ChatReceived event) {
        String line = event.text();
        var block = facts.accept(line, sister, clock.millis());
        if (end > 0 && !playing) {
            if (line.startsWith("[NPC] ")) {
                var record = StarlynPatterns.RECORD.compiled().matcher(line);
                if (record.matches() && sister.equals(record.group("sister"))) join();
            } else if (!event.hover().isEmpty() && SackPatterns.SUMMARY.compiled().matcher(line).matches()) {
                for (String hover : event.hover()) for (String row : hover.split("\n")) {
                    var item = SackPatterns.ROW.compiled().matcher(row);
                    if (item.matches() && item.group("delta").startsWith("+")
                            && Woods.byName(item.group("item")).filter(hit -> local(hit.wood())).isPresent()) join();
                }
            }
        }
        if (block == null || block.result() == null) return;
        stop();
        var result = block.result();
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            tracker.replace(key + "best", Math.max(high, result.points()));
            for (int i = 4; i > 0; i--) {
                var older = tracker.label(key + (i - 1));
                if (older.isPresent()) tracker.setLabel(key + i, older.get());
                else tracker.removeLabel(key + i);
            }
            var times = paid();
            times.add(clock.millis() / 1000);
            tracker.setLabel("results", times.subList(Math.max(0, times.size() - 3), times.size()).stream()
                    .map(String::valueOf).collect(Collectors.joining(",")));
            tracker.setLabel(key + 0, result.points() + " " + result.bracket() + (result.personalBest() ? " PB" : " -"));
            load();
        }
        triggers.fire(Id.of("foraging.contest_result"), Map.of("sister", sister, "points", result.points(),
                "bracket", result.bracket(), "personal_best", result.personalBest()));
    }

    private boolean local(Woods.Wood wood) {
        return sister.equals("Miria") ? wood.type().equals("helix")
                : wood.type().equals("fig") || wood.type().equals("mangrove");
    }

    private void inventory(InventorySnapshot snapshot) {
        latest = snapshot;
        if (end == 0 || playing) return;
        long total = 0;
        var slots = snapshot.slots();
        for (int slot = 0; slot < 36; slot++) {
            var item = slots.get(slot);
            if (item == null) continue;
            var hit = Woods.byId(item.id()).orElse(null);
            if (hit != null && local(hit.wood())) total += hit.logs(item.count());
        }
        if (inventory >= 0 && total > inventory) join();
        inventory = total;
    }

    private void sidebar(Sidebar board) {
        for (String line : board.lines()) {
            if (!line.contains("Contest")) continue;
            var timer = StarlynPatterns.TIMER.compiled().matcher(line);
            if (!timer.matches() || !sister.equals(timer.group("sister"))) continue;
            long left = 60L * Integer.parseInt(timer.group("minutes")) + Integer.parseInt(timer.group("seconds"));
            long now = clock.millis();
            if (end <= now || now + left * 1000 > end + 3000) stop();
            end = now + left * 1000;
            if (inventory < 0 && latest != null) inventory(latest);
            tick();
            return;
        }
        stop();
    }

    private void join() {
        playing = true;
        if (values.get(SkyblockValues.PROFILE_ID).isPresent() && bonusOpen()) bonus.set(true);
        tick();
    }

    private void stop() {
        if (end == 0 && !playing) return;
        playing = false;
        end = 0;
        inventory = -1;
        seconds.clear();
        bonus.clear();
    }

    private void tick() {
        long left = (end - clock.millis() + 999) / 1000;
        if (left <= 0) stop();
        else if (playing) seconds.set(left);
    }
}
