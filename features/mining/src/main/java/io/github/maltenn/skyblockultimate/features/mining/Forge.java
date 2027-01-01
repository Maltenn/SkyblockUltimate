package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * Forge timers (roadmap area 7, feature 3) from the tab list's {@code Forges} widget, on every
 * island: each slot's item and time left, counted down here between readings, and an alert once
 * when it is ready. The slots are saved, so the timers keep running after you leave the mines or
 * restart the game, which is when they matter.
 *
 * <p>Publishes {@code mining.forge} (one line per slot, {@code Refined Diamond: 2h 5m} or
 * {@code Refined Mithril: Ready}), {@code mining.forge_ready} (slots ready) and
 * {@code mining.forge_next} (seconds until the next one); fires {@code mining.forge_ready}
 * (field {@code item}). See MiningPatterns for tab syntax.
 *
 * <p>While a slot is empty or finished, the card also says which job earns most in it ({@link ForgeAdvice}),
 * published as {@code mining.forge_best} and {@code mining.forge_best_hour}.
 *
 * <p>{@code mining.forge_warp} is {@code forge} while something is ready and the player is elsewhere, for a
 * command key ({@code /sbu key set 1 warp {mining.forge_warp}}). In dungeons and Kuudra it is empty,
 * so the key cannot end a run, and the alert waits. In a mineshaft it is empty too, but the alert comes.
 */
@RegisterFeature(id = "mining.forge")
public final class Forge implements Feature {
    public static final ValueKey<String> SLOTS = ValueKey.of("mining.forge", String.class);
    public static final ValueKey<Long> READY = ValueKey.of("mining.forge_ready", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("mining.forge_next", Long.class);
    /** Slots without a process, the locked ones left out. Absent until the tab list told. */
    public static final ValueKey<Long> FREE = ValueKey.of("mining.forge_free", Long.class);
    public static final Setting<Boolean> READY_ALERT = Setting.toggle("mining.forge.ready_alert", true);
    /** The command named in the alert: Fred when he is a contact, the warp, or nothing. */
    public static final Setting<String> GO = Setting.choice("mining.forge.go", "auto", "auto", "warp", "none");
    public static final Setting<Long> REMIND = Setting.wholeNumber("mining.forge.remind_minutes", 0, 0, 240);
    public static final Setting<Boolean> ADVICE = Setting.toggle("mining.forge.advice", true);
    /** The job that earns most an hour, while a slot is open. */
    public static final ValueKey<String> BEST = ValueKey.of("mining.forge_best", String.class);
    public static final ValueKey<Double> BEST_HOUR = ValueKey.of("mining.forge_best_hour", Double.class);
    static final ValueKey<ForgeAdvice> JOBS = ValueKey.of("mining.forge_jobs", ForgeAdvice.class);
    public static final ValueKey<String> WARP = ValueKey.of("mining.forge_warp", String.class);
    /** Saved slots, {@code slot|item|ready epoch second|0, 1 alerted, 2 reminded too|when it was done} joined by {@code ;}. Not shown in settings. */
    static final Setting<String> SAVED = Setting.text("mining.forge.saved", "");

    /**
     * One busy slot.
     *
     * @param readyAt when it is ready, or when that was told
     * @param doneAt when the job ended, 0 when it lay there before we ever saw it
     */
    record Slot(String item, long readyAt, boolean alerted, boolean reminded, long doneAt) {
    }

    /** So many waits are remembered, a few visits' worth. */
    private static final int WAITS = 20;
    /** A slot that stood full longer says that the player was away, not how often they come. */
    private static final long LONGEST_WAIT = 24 * 3600;

    /** After a warp the tab list can be read before the profile, whose saved slots say what was announced. */
    private static final long PROFILE_WAIT = 15;
    /** Whether this game has seen a profile, so that another one can be expected after a warp. */
    private static final AcrossWarps<AtomicBoolean> IDENTIFIED = new AcrossWarps<>(AtomicBoolean::new);

    private final Map<Integer, Slot> slots = new TreeMap<>();
    /** Slots the tab list itself called ready. A time there again is the next process, however short. */
    private final Set<Integer> calledReady = new HashSet<>();
    /** Seconds each of the last finished jobs lay in its slot, oldest first. */
    private final List<Long> waits = new ArrayList<>();
    private boolean known;
    /** Empty slots in the last tab list, without the locked ones. */
    private long free;
    private boolean freeKnown;
    /** What the last advice was worked out from. */
    private boolean stale;
    private long recipesSeen;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        InstantSource clock = context.service(InstantSource.class);
        ValuePublisher<String> text = context.own(values.publish(SLOTS));
        ValuePublisher<Long> ready = context.own(values.publish(READY));
        ValuePublisher<Long> next = context.own(values.publish(NEXT));
        ValuePublisher<Long> unused = context.own(values.publish(FREE));
        SessionCard card = SessionCard.of(context);
        ValuePublisher<String> warp = context.own(values.publish(WARP));
        // Every profile has its own Forge. The setting only holds slots seen before the profile is known.
        Tracker tracker = context.service(Trackers.class).tracker(Id.of("mining.forge"));
        HotmReading.READING.join(context);
        ProgressReading.READING.join(context);
        Prices prices = context.service(Prices.class);
        Recipes recipes = context.service(Recipes.class);
        ValuePublisher<ForgeAdvice> jobs = context.own(values.publish(JOBS));
        ValuePublisher<String> best = context.own(values.publish(BEST));
        ValuePublisher<Double> bestHour = context.own(values.publish(BEST_HOUR));
        free = 0;
        freeKnown = false;
        stale = true;
        slots.clear();
        calledReady.clear();
        slots.putAll(decode(settings.get(SAVED)));
        known = false;
        AtomicBoolean identified = IDENTIFIED.of(values);
        long quietUntil = identified.get() ? clock.instant().getEpochSecond() + PROFILE_WAIT : 0;
        Runnable save = () -> {
            if (known) {
                tracker.setLabel("slots", encode(slots));
                if (freeKnown) tracker.setLabel("free", Long.toString(free));
                if (!waits.isEmpty()) tracker.setLabel("waits", waits.stream().map(String::valueOf).collect(Collectors.joining(",")));
            } else settings.set(SAVED, encode(slots));
        };
        Runnable load = () -> {
            known = true;
            identified.set(true);
            String saved = tracker.label("slots").orElseGet(() -> settings.get(SAVED));
            slots.clear();
            calledReady.clear();
            slots.putAll(decode(saved));
            waits.clear();
            for (String wait : tracker.label("waits").orElse("").split(",")) if (wait.matches("\\d{1,6}")) waits.add(Long.valueOf(wait));
            stale = true;
            var saidFree = tracker.label("free").filter(n -> n.matches("\\d{1,2}")).map(Long::valueOf);
            free = saidFree.orElse(0L);
            freeKnown = saidFree.isPresent();
            settings.reset(SAVED);
            context.service(SkyblockState.class).tabList().widget("Forges")
                    .ifPresent(widget -> read(widget, clock.instant()));
            save.run();
        };
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) load.run();

        Runnable advise = () -> {
            boolean open = free > 0 || slots.values().stream()
                    .anyMatch(slot -> slot.readyAt() <= clock.instant().getEpochSecond());
            if (!open || !settings.get(ADVICE)) {
                jobs.clear();
                best.clear();
                bestHour.clear();
                stale = true;
                return;
            }
            if (!stale && recipesSeen == recipes.version()) return;
            stale = false;
            recipesSeen = recipes.version();
            var tier = values.get(Hotm.TIER);
            var advice = ForgeAdvice.of(recipes.byKind(RecipeKind.FORGE), prices, SaleFees.of(values),
                    tier.isPresent() ? OptionalLong.of(tier.get()) : OptionalLong.empty(),
                    speed(values.get(Hotm.TREE).map(tree -> tree.perks().get(HotmCosts.key("Quick Forge"))).orElse(null),
                            values.get(ForgeTime.MOLTEN).orElse(false)), ForgeAdvice.wait(waits),
                    slots.values().stream().map(Slot::item).toList(), values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE));
            if (advice.best().isEmpty()) {
                jobs.clear();
                best.clear();
                bestHour.clear();
            } else {
                jobs.set(advice);
                best.set(advice.best().getFirst().name());
                bestHour.set(advice.best().getFirst().hourly(advice.idle()));
            }
        };
        Runnable tick = () -> {
            advise.run();
            if (freeKnown) unused.set(free);
            else unused.clear();
            if (slots.isEmpty()) {
                text.set("");
                ready.set(0L);
                next.clear();
                warp.clear();
                return;
            }
            long now = clock.instant().getEpochSecond();
            boolean changed = false;
            long finished = 0;
            long earliest = Long.MAX_VALUE;
            boolean busy = CallKey.busy(values);
            boolean there = values.get(SkyblockValues.AREA)
                    .filter(area -> CallPatterns.FORGE.compiled().matcher(area.strip()).matches()).isPresent();
            // There is no way back into a mineshaft.
            boolean shaft = values.get(SkyblockValues.ISLAND).map(Islands::id)
                    .filter("glacite_mineshafts"::equals).isPresent();
            long remind = settings.get(REMIND) * 60;
            List<String> news = new ArrayList<>();
            List<String> left = new ArrayList<>();
            for (Map.Entry<Integer, Slot> e : slots.entrySet()) {
                Slot slot = e.getValue();
                if (slot.readyAt() > now) {
                    earliest = Math.min(earliest, slot.readyAt());
                    continue;
                }
                finished++;
                if (busy || !known && now < quietUntil) {
                    continue;
                }
                if (!slot.alerted()) {
                    // From now on, not from when it finished: the reminder must not follow right behind a late alert.
                    e.setValue(new Slot(slot.item(), now, true, false, slot.doneAt()));
                    changed = true;
                    triggers.fire(Id.of("mining.forge_ready"), Map.of("item", slot.item()));
                    news.add(slot.item());
                } else if (remind > 0 && !slot.reminded() && !there && now - slot.readyAt() >= remind) {
                    e.setValue(new Slot(slot.item(), slot.readyAt(), true, true, slot.doneAt()));
                    changed = true;
                    left.add(slot.item());
                }
            }
            String go = there || shaft ? "" : go(values, settings.get(GO));
            if (!news.isEmpty() && settings.get(READY_ALERT)) {
                card.unlessCarried(context.scheduler(), SessionCard.FORGE, () -> {
                    alerts.notice("minecraft:furnace", items(news) + " ready" + go, go.isEmpty() ? 3 : 5);
                    alerts.sound(Alerts.Sound.BELL);
                });
            } else if (!left.isEmpty()) {
                alerts.asked("minecraft:furnace", "Still in the Forge: " + items(left) + go, 5);
            }
            if (changed) {
                save.run();
            }
            text.set(text(now));
            ready.set(finished);
            if (finished > 0 && !there && !busy && !shaft) warp.set("forge");
            else warp.clear();
            if (finished == slots.size()) next.clear();
            else next.set(earliest - now);
        };
        MiningTab.watch(context, "Forges", widget -> {
            if (widget.isPresent() && read(widget.get(), clock.instant())) {
                save.run();
            }
            tick.run();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent()) {
                load.run();
            } else {
                known = false;
                free = 0;
                freeKnown = false;
                slots.clear();
                calledReady.clear();
                waits.clear();
                stale = true;
            }
            tick.run();
        }));
        context.own(values.observe(SkyblockValues.AREA, ignored -> tick.run()));
        Runnable renew = () -> {
            stale = true;
            advise.run();
        };
        context.on(PricesUpdated.class, ignored -> renew.run());
        for (var key : List.of(PlayerProgress.VALUE, Hotm.TIER, Hotm.TREE, ForgeTime.MOLTEN, BazaarTax.PERCENT, AuctionFees.CLAIM_PERCENT)) {
            context.own(values.observe(key, ignored -> renew.run()));
        }
        context.own(settings.onChange(ADVICE, ignored -> renew.run()));
        // watch publishes the initial snapshot, including an empty forge.
        context.scheduler().every(20, () -> {
            if (!slots.isEmpty() || free > 0) tick.run();
        });

        context.own(context.service(Hud.class).add(HudWidget.builder("mining.forge")
                .name("hud.mining.forge")
                .placement(Placement.below(Id.of("everyday.bits"), 4))
                .content(Forge::content)
                .activity(READY) // a slot finishing; the countdowns tick on their own
                .hiddenByDefault() // density first: Forge ready alerts come through chat and titles
                .preview(SLOTS, "Refined Diamond: 2h 5m\nRefined Mithril: Ready\nDivan's Drill: 14h 2m")
                .preview(READY, 1L)
                .preview(JOBS, new ForgeAdvice(List.of(new ForgeAdvice.Job("Golden Plate", 940_000, 6 * 3600, 0)),
                        new ForgeAdvice.Job("Golden Plate", 940_000, 6 * 3600, 0), ForgeAdvice.USUAL_WAIT))
                .build()));
    }

    /** The part of a job's time that is left. The two speedups multiply: docs/game/guides/forge.md, Making it faster. */
    static double speed(HotmPerk quick, boolean molten) {
        return new ForgeTime(HotmReading.quickLevel(quick), molten).speed();
    }

    /** The second line of an alert: what the player can do about it from here. */
    private static String go(Values values, String choice) {
        if (choice.equals("warp")) return " · /warp forge";
        return choice.equals("auto") && values.get(CallKey.FORGE).orElse(false) ? " · /call " + CallKey.FRED : "";
    }

    /** {@code 2x Refined Diamond, Titanium Drill +1 more}: two kinds by name, then how many items more. */
    static String items(List<String> names) {
        Map<String, Integer> kinds = new LinkedHashMap<>();
        names.forEach(name -> kinds.merge(name, 1, Integer::sum));
        List<String> shown = new ArrayList<>();
        int more = 0;
        for (var kind : kinds.entrySet()) {
            if (shown.size() == 2) more += kind.getValue();
            else shown.add((kind.getValue() > 1 ? kind.getValue() + "x " : "") + kind.getKey());
        }
        return String.join(", ", shown) + (more > 0 ? " +" + more + " more" : "");
    }

    /** Reads the widget into the slots; true when anything changed. */
    boolean read(TabWidget widget, Instant now) {
        boolean changed = false;
        boolean any = false;
        long open = 0;
        var empty = new LineMatcher(MiningPatterns.FREE);
        var busy = new LineMatcher(MiningPatterns.FORGE);
        for (String raw : widget.lines()) {
            String line = raw.strip();
            Matcher free = empty.match(line);
            if (free != null) {
                any = true;
                if (!line.toLowerCase(Locale.ROOT).contains("locked")) open++;
                int slot = Integer.parseInt(free.group("slot"));
                calledReady.remove(slot);
                Slot taken = slots.remove(slot);
                changed |= taken != null;
                took(taken, now);
                continue;
            }
            Matcher m = busy.match(line);
            if (m == null) {
                continue;
            }
            any = true;
            int index = Integer.parseInt(m.group("slot"));
            String item = m.group("item").strip();
            String time = m.group("time");
            long left = Character.isDigit(time.charAt(0)) ? MiningTab.seconds(time).orElse(0) : 0;
            long readyAt = now.getEpochSecond() + left;
            boolean restarted = left > 0 && calledReady.remove(index);
            if (left == 0) calledReady.add(index);
            Slot old = slots.get(index);
            if (!restarted && old != null && old.item().equals(item) && (left == 0 ? old.readyAt() <= readyAt
                    : Math.abs(old.readyAt() - readyAt) < 90)) {
                continue; // same process; keep the finer countdown and the alerted flag
            }
            boolean same = left == 0 && old != null && old.item().equals(item);
            if (!same) took(old, now);
            slots.put(index, new Slot(item, readyAt, same && old.alerted(), same && old.reminded(), left == 0 && !same ? 0 : readyAt));
            changed = true;
        }
        if (any && this.free != open) {
            this.free = open;
            changed = true;
        }
        if (any && !freeKnown) freeKnown = changed = true;
        // What runs already decides how many more of it are worth forging.
        if (changed) stale = true;
        return changed;
    }

    /** Remembers how long a finished job lay there until its slot was used again. */
    private void took(Slot slot, Instant now) {
        if (slot == null || slot.doneAt() == 0 || slot.doneAt() > now.getEpochSecond()) return;
        waits.add(Math.min(LONGEST_WAIT, now.getEpochSecond() - slot.doneAt()));
        if (waits.size() > WAITS) waits.removeFirst();
        stale = true;
    }

    /** One line per slot, as published. */
    String text(long now) {
        List<String> lines = new ArrayList<>();
        slots.values().forEach(s -> lines.add(s.item() + ": "
                + (s.readyAt() <= now ? "Ready" : MiningTab.duration(s.readyAt() - now))));
        return String.join("\n", lines);
    }

    static String encode(Map<Integer, Slot> slots) {
        List<String> parts = new ArrayList<>();
        slots.forEach((i, s) -> parts.add(i + "|" + s.item().replace("|", "").replace(";", "") + "|" + s.readyAt()
                + "|" + (s.reminded() ? 2 : s.alerted() ? 1 : 0) + "|" + s.doneAt()));
        return String.join(";", parts);
    }

    static Map<Integer, Slot> decode(String saved) {
        Map<Integer, Slot> out = new TreeMap<>();
        for (String part : saved.split(";")) {
            String[] f = part.split("\\|");
            // Four fields are from before the end of a job was kept.
            if (f.length == 4 || f.length == 5) {
                try {
                    out.put(Integer.parseInt(f[0]), new Slot(f[1], Long.parseLong(f[2]),
                            f[3].equals("1") || f[3].equals("2"), f[3].equals("2"),
                            f.length == 5 ? Long.parseLong(f[4]) : f[3].equals("0") ? Long.parseLong(f[2]) : 0));
                } catch (NumberFormatException ignored) {
                    // a hand-edited or damaged entry: skip it
                }
            }
        }
        return out;
    }

    static Element content(ValueReader values) {
        String text = values.get(SLOTS).orElse("");
        var advice = values.get(JOBS).orElse(ForgeAdvice.NONE);
        if (text.isBlank()) {
            return advice.best().isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, advice(values, advice));
        }
        // No title (the items name the rows); ready slots first, so the two shown rows are the useful ones.
        List<Element> ready = new ArrayList<>();
        List<Element> waiting = new ArrayList<>();
        for (String line : text.split("\n")) {
            int colon = line.lastIndexOf(": ");
            String item = line.substring(0, colon);
            String time = line.substring(colon + 2);
            if (time.equals("Ready")) {
                ready.add(Ui.row(item, "Ready", Tone.SUCCESS));
            } else {
                waiting.add(Ui.row(item, time + " left"));
            }
        }
        // Between what to take out and what still runs: the next thing to put in.
        if (!advice.best().isEmpty()) ready.addAll(advice(values, advice));
        ready.addAll(waiting);
        return Ui.card(Element.EMPTY, ready);
    }

    private static List<Element> advice(ValueReader values, ForgeAdvice advice) {
        List<Element> rows = new ArrayList<>();
        var first = advice.best().getFirst();
        rows.add(Ui.row("Next: " + first.name(), hourly(first, advice.idle())));
        if (!values.get(HudWidget.EXPANDED).orElse(false)) return rows;
        advice.best().stream().skip(1).forEach(job -> rows.add(Ui.row("Or: " + job.name(), hourly(job, advice.idle()))));
        var run = advice.longRun();
        rows.add(Ui.row("Best per run: " + run.name(), MiningTab.compact(Math.round(run.profit())) + " in "
                + MiningTab.duration(run.seconds()) + (run.auction() ? " · Auction" : "") + need(run)));
        rows.add(Ui.hint("Taken out after: about " + MiningTab.duration(advice.idle())));
        return rows;
    }

    private static String hourly(ForgeAdvice.Job job, long wait) {
        return MiningTab.compact(Math.round(job.hourly(wait))) + "/h" + (job.auction() ? " · Auction" : "") + need(job);
    }

    private static String need(ForgeAdvice.Job job) {
        String mountain = job.need() > 0 ? " · HotM " + job.need() : "";
        if (job.collection().isEmpty()) return mountain;
        return mountain + (mountain.isEmpty() ? " · " : ", ") + job.collection();
    }
}
