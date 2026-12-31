package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.foraging.HiveBook.Hive;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

/**
 * Positions come from blocks the client shows you and hives you loot yourself.
 * A hive in plain sight shows whether it is full; for the rest timers are our own estimates.
 * No hidden game state is revealed.
 */
@RegisterFeature(id = "foraging.honeyhive")
public final class Honeyhives implements Feature {
    static final String NEST = "minecraft:bee_nest";
    static final String FENCE = "minecraft:birch_fence";
    private static final Set<String> CANYON = Set.of("torrhus_canyon", "foraging_3");
    private static final Set<String> QUIET = Set.of("dungeon", "kuudra", "rift", "");
    private static final int MAX = 24;
    private static final int FULL = 5;
    private static final int SIGHT = 96;
    /** A hand reaches this far from the feet. */
    private static final double HAND = 6;
    /** A state older than this many ticks may have changed since. */
    private static final int FRESH = 100;
    /** Leads around for this long after a loot: most visits are for something else. */
    private static final long ROUND_MS = 30 * 60_000;
    private static final Kept<Set<Vec3>> PASSED = new Kept<>(HashSet::new);
    private static final String PREFIX = "foraging.honeyhive.";

    /** Hives nobody has looked at yet. The ones with a timer have {@link #LABELS}. */
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.OUTLINE);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<Boolean> SHOW_UNKNOWN = Setting.toggle(PREFIX + "show_unknown", false);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 64, 16, 128);
    public static final Setting<Boolean> REMIND = Setting.toggle(PREFIX + "remind", true);
    public static final Setting<Boolean> REMIND_ELSEWHERE = Setting.toggle(PREFIX + "remind_elsewhere", false).onlyIf(REMIND);
    public static final Setting<Boolean> QUEEN_ALERT = Setting.toggle(PREFIX + "queen_alert", true);
    public static final Setting<Long> REFILL_MINUTES = Setting.wholeNumber(PREFIX + "refill_minutes", 60, 5, 240);
    public static final Setting<String> READY_COLOR = Setting.color(PREFIX + "ready_color", "FF55FF55");
    public static final Setting<String> WAITING_COLOR = Setting.color(PREFIX + "waiting_color", "FFAAAAAA");

    public static final ValueKey<Long> KNOWN = ValueKey.of("foraging.honeyhives_known", Long.class);
    public static final ValueKey<Long> READY = ValueKey.of("foraging.honeyhives_ready", Long.class);
    public static final ValueKey<Long> UNKNOWN = ValueKey.of("foraging.honeyhives_unknown", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("foraging.honeyhive_next_ready", Long.class);
    public static final ValueKey<Long> ALL = ValueKey.of("foraging.honeyhive_all_ready", Long.class);
    public static final ValueKey<Double> NEAREST = ValueKey.of("foraging.honeyhive_nearest_ready", Double.class);
    public static final ValueKey<Long> REFILL = ValueKey.of("foraging.honeyhive_refill", Long.class);
    public static final ValueKey<Boolean> FAST = ValueKey.of("foraging.beekeeper_refill_fast", Boolean.class);
    public static final ValueKey<Long> LOOTED = ValueKey.of("foraging.honeyhives_looted", Long.class);
    public static final ValueKey<Long> QUEENS = ValueKey.of("foraging.queen_bee_procs", Long.class);
    public static final ValueKey<String> SCAN = ValueKey.of("foraging.honeyhive_scan", String.class);

    private ValuePublisher<Long> known;
    private ValuePublisher<Long> ready;
    private ValuePublisher<Long> unknown;
    private ValuePublisher<Long> next;
    private ValuePublisher<Long> all;
    private ValuePublisher<Double> nearest;
    private ValuePublisher<Long> refill;
    private ValuePublisher<Boolean> fast;
    private ValuePublisher<Long> looted;
    private ValuePublisher<Long> queens;
    private ValuePublisher<String> scan;
    private ValuePublisher<HiveCard> card;
    private Settings settings;
    private Doing doing;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private WorldShapes.Handle shapes, unlooked;
    /** The line to the next hive while the player collects, under the same switch as the beam. */
    private WorldShapes.Handle path;
    private GuideLines.Line ground;
    private RoundLead<Vec3> lead;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private int wayColor;
    private boolean wayReady;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private InstantSource clock;
    private Subscription need, watch;
    private VisibleBlocks sight;
    private VisibleBlocks.Survey survey = VisibleBlocks.Survey.NONE;
    /** Hives in sight now that are not full. */
    private final Set<Vec3> empty = new HashSet<>();
    /** Hives whose text says now that they are ready. */
    private final Set<Vec3> tagged = new HashSet<>();
    private Vec3 touched;
    private long touchedAt;
    /** Set when a hive that was never timed turned out full: news about the past needs no alert. */
    private boolean silent;
    private final HiveBook book = new HiveBook();
    /** Where to look for more. Never counted as hives: nothing is known about them. */
    private final HivePlaces places = new HivePlaces();
    private final List<Vec3> nests = new ArrayList<>();
    private String island = "";
    private BlockUsed pending;
    private RefillLearn learning;
    private int percent;
    private long buffTime, lastSave;
    private boolean dirty, limited, detached, hadReady, hadAll;

    @Override
    public void activate(FeatureContext context) {
        PASSED.open(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        sight = context.service(VisibleBlocks.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_honeyhive"));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        unlooked = context.own(context.service(WorldShapes.class).add(List.of()));
        unlooked.style(MARK);
        shapes.meaning(0x55FF55, Tone.SUCCESS);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.meaning(0x55FF55, Tone.SUCCESS);
        path.category(MarkerLook.ROUTE);
        lead = new RoundLead<>(context.service(WalkedPaths.class), hive -> hive, Honeyhives::stand, HAND);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.STARTED, this::update));
        known = context.own(values.publish(KNOWN));
        ready = context.own(values.publish(READY));
        unknown = context.own(values.publish(UNKNOWN));
        next = context.own(values.publish(NEXT));
        all = context.own(values.publish(ALL));
        nearest = context.own(values.publish(NEAREST));
        refill = context.own(values.publish(REFILL));
        fast = context.own(values.publish(FAST));
        looted = context.own(values.publish(LOOTED));
        queens = context.own(values.publish(QUEENS));
        scan = context.own(values.publish(SCAN));
        card = context.own(values.publish(HiveCard.KEY));
        doing = context.service(Doing.class);
        context.own(context.service(Hud.class).add(HiveCard.widget()));
        context.own(() -> {
            release();
            save();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // The tracker still targets the old profile during the gap before the next UUID.
            if (id.isEmpty()) save();
            profile(id.isEmpty());
            update();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> changeIsland()));
        context.own(settings.onChange(REFILL_MINUTES, ignored -> {
            learning = RefillLearn.EMPTY;
            dirty = true;
            update();
        }));
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        context.own(chat.on(owner, HivePatterns.LOOT, ignored -> loot()));
        context.own(chat.on(owner, HivePatterns.QUEEN, ignored -> queen()));
        context.own(chat.on(owner, HivePatterns.BUFF, match -> buff(match.group("perk"))));
        context.own(chat.on(owner, HivePatterns.DAY, ignored -> buff("")));
        context.on(MobsUpdated.class, ignored -> read());
        context.on(BlockUsed.class, click -> {
            if (watch == null || !NEST.equals(click.block())) return;
            pending = click;
            doing.did(Activity.HIVES, Doing.SURE);
            context.scheduler().after(60, () -> expire(click));
        });
        context.on(FeatureKeyPressed.class, key -> {
            if (!key.feature().equals(context.featureId()) || lead.target() == null || ground.waits()) return;
            lead.skip();
            update();
        });
        context.scheduler().every(20, this::update);
        context.own(doing.onChange(this::update));
        context.scheduler().every(10, this::follow);
        profile(false);
        changeIsland();
    }

    private void profile(boolean waiting) {
        detached = waiting;
        dirty = hadReady = hadAll = false;
        pending = null;
        nests.clear();
        places.open(PASSED.of(values));
        lead.rest();
        lastSave = -10_000;
        percent = 0;
        book.decode(waiting ? "" : tracker.label("hives").orElse(""));
        learning = RefillLearn.decode(waiting ? "" : tracker.label("refill_learn").orElse(""));
        String[] rate = (waiting ? "" : tracker.label("refill_fast").orElse("")).split("@");
        if (rate.length == 2) {
            buffTime = number(rate[1], -1);
            long value = number(rate[0], 0);
            if (buffTime >= 0 && value > 0 && value < 100) percent = (int) value;
        }
    }

    private static long number(String text, long fallback) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void save() {
        if (!dirty || detached) return;
        tracker.setLabel("hives", book.encode());
        tracker.setLabel("refill_learn", learning.encode());
        if (percent == 0) tracker.removeLabel("refill_fast");
        else tracker.setLabel("refill_fast", percent + "@" + buffTime);
        dirty = false;
        lastSave = clock.millis();
    }

    private void release() {
        if (watch != null) {
            watch.close();
            need.close();
            watch = null;
        }
        survey.close();
        survey = VisibleBlocks.Survey.NONE;
        empty.clear();
        tagged.clear();
        pending = null;
        nests.clear();
    }

    private void changeIsland() {
        release();
        island = values.get(SkyblockValues.ISLAND).orElse("");
        if (CANYON.contains(island)) {
            need = mobs.need();
            watch = mobs.watchBlocks(Set.of(NEST), 32, 12);
            survey = sight.survey(Set.of(NEST), SIGHT);
            limited = !mobs.blocksAvailable() || !mobs.blockAboveAvailable();
        }
        update();
    }

    private Optional<Vec3> feet() { return player.feet().or(mobs::player); }

    private void read() {
        if (watch == null || detached) return;
        nests.clear();
        limited = !mobs.blocksAvailable() || !mobs.blockAboveAvailable();
        if (mobs.blocksAvailable()) {
            long now = clock.millis();
            for (var row : mobs.blocks()) {
                if (row.holder() != BlockSeen.Holder.PLACED || !NEST.equals(row.block())) continue;
                Vec3 pos = row.position();
                var above = mobs.blockAboveAvailable() ? mobs.blockAbove(pos) : Optional.<String>empty();
                if (above.filter(FENCE::equals).isPresent()) continue;
                nests.add(pos);
                if (above.isEmpty()) limited = true;
                else {
                    book.learn(pos, now);
                    dirty = true;
                }
            }
        }
        feet().ifPresent(here -> places.visit(here, book));
        tagged.clear();
        for (var tag : mobs.nameTags()) said(tag);
        update();
    }

    /** The text over a hive says whether it is ready, also where its block shows no honey (#1454). */
    private void said(NameTag tag) {
        String text = tag.text().strip();
        boolean full = text.contains(HivePatterns.READY.anchor().orElseThrow())
                && HivePatterns.READY.compiled().matcher(text).matches();
        long left = full || !text.contains(HivePatterns.REFILLING.anchor().orElseThrow()) ? -1 : left(text);
        if (!full && left < 0) return;
        long now = clock.millis();
        Vec3 at = null;
        for (var hive : book.hives()) if (HiveBook.under(hive.position(), tag.position())) at = hive.position();
        if (at == null) {
            at = nests.stream().filter(nest -> HiveBook.under(nest, tag.position())).findFirst().orElse(null);
            if (at == null) return;
            book.learn(at, now);
            dirty = true;
        }
        var hive = book.nearest(at, 1).orElseThrow();
        // The text follows a loot a moment later.
        if (hive.position().equals(touched) && now - touchedAt < 3000) return;
        if (!full) {
            dirty |= book.seenRefilling(hive, now + left, now);
            return;
        }
        tagged.add(hive.position());
        if (hive.full()) return;
        silent |= !hive.confirmed() || book.remaining(hive, base(), now) == 0;
        dirty |= book.seenFull(hive, now);
    }

    private static long left(String text) {
        var match = HivePatterns.REFILLING.compiled().matcher(text);
        if (!match.matches()) return -1;
        long seconds = 0;
        for (String unit : List.of("hours", "minutes", "seconds")) {
            seconds = seconds * 60 + (match.group(unit) == null ? 0 : Long.parseLong(match.group(unit)));
        }
        return seconds * 1000;
    }

    /** What the hives in sight show: full ones are ready, the rest are not, and both narrow the refill time. */
    private void look(long now) {
        empty.clear();
        if (watch == null || detached) return;
        for (var block : survey.sighted()) {
            if (FENCE.equals(block.above()) || block.count().isEmpty()) continue;
            Vec3 pos = block.position();
            var hive = book.nearest(pos, 1).orElse(null);
            if (hive == null) {
                book.learn(pos, now);
                dirty = true;
                hive = book.nearest(pos, 1).orElseThrow();
            }
            long age = survey.age(pos).orElse(Integer.MAX_VALUE);
            // A loot or refill changes the block a moment later, so a state from before that says nothing.
            if (age > FRESH || hive.position().equals(touched) && now - age * 50 - touchedAt < 2000) continue;
            int honey = block.count().getAsInt();
            if (honey > 0) dirty |= book.shows(hive, true);
            // Some hives stay at zero whatever they hold, so zero counts only where honey was seen before.
            else if (!book.shows(hive)) continue;
            else if (tagged.contains(hive.position())) {
                dirty |= book.shows(hive, false);
                continue;
            }
            boolean full = honey >= FULL;
            if (full && hive.full() || !full && hive.lastLoot() < 0 && !hive.full()) {
                if (!full) empty.add(hive.position());
                continue;
            }
            // Ready news only for a hive whose timer was still running.
            boolean running = hive.confirmed() && book.remaining(hive, base(), now) > 0;
            if (!hive.full()) observe(hive, now - age * 50, full);
            if (full) {
                silent |= !running;
                dirty |= book.seenFull(hive, now);
            } else {
                dirty |= book.seenEmpty(hive, now);
                empty.add(hive.position());
            }
        }
    }

    private long base() { return learning.base(settings.get(REFILL_MINUTES) * 60_000); }

    private void observe(Hive hive, long at, boolean success) {
        if (hive == null || hive.skipLearn() || hive.lastLoot() < 0) return;
        var before = learning;
        learning = learning.observe(at - hive.lastLoot(), hive.fastAtLoot() ? book.percent(hive) : 0, success);
        dirty |= !learning.equals(before);
    }

    private void expire(BlockUsed click) {
        if (pending != click) return;
        pending = null;
        observe(book.nearest(click.position(), 1).orElse(null), click.atMillis(), false);
        update();
    }

    private void loot() {
        if (watch == null || detached) return;
        long now = clock.millis();
        Vec3 position = null;
        String matched = "none";
        if (pending != null && now >= pending.atMillis() && now - pending.atMillis() <= 3000) {
            position = pending.position();
            matched = "click";
        } else if (feet().isPresent()) {
            Vec3 here = feet().orElseThrow();
            position = book.nearest(here, 6).map(Hive::position).orElse(null);
            if (position != null) matched = "nearest";
            else {
                position = nests.stream().filter(p -> p.distanceTo(here) <= 6)
                        .min(Comparator.comparingDouble(here::distanceTo)).orElse(null);
                if (position != null) matched = "scan";
            }
        }
        pending = null;
        long previous = -1;
        if (position != null) {
            observe(book.nearest(position, 1).orElse(null), now, true);
            previous = book.loot(position, percent(), now);
            touch(position, now);
            dirty = true;
        }
        tracker.add("looted", 1);
        doing.did(Activity.HIVES, Doing.SURE);
        var fields = coordinates(position);
        fields.put("matched", matched);
        fields.put("since_last", previous < 0 ? -1L : (now - previous) / 1000);
        fields.put("fast", percent() > 0);
        triggers.fire(Id.of("foraging.honeyhive_looted"), fields);
        update();
    }

    private void touch(Vec3 position, long now) {
        touched = book.nearest(position, 1).map(Hive::position).orElse(null);
        touchedAt = now;
    }

    private static Map<String, Object> coordinates(Vec3 position) {
        var fields = new HashMap<String, Object>();
        fields.put("x", position == null ? -1 : (int) position.x());
        fields.put("y", position == null ? -1 : (int) position.y());
        fields.put("z", position == null ? -1 : (int) position.z());
        return fields;
    }

    private void queen() {
        if (watch == null || detached) return;
        var hive = book.queenBee(clock.millis());
        dirty |= hive.isPresent();
        hive.ifPresent(h -> touch(h.position(), clock.millis()));
        tracker.add("queen_bee", 1);
        triggers.fire(Id.of("foraging.queen_bee"), coordinates(hive.map(Hive::position).orElse(null)));
        update();
        if (settings.get(QUEEN_ALERT)) alerts.notice("minecraft:honeycomb", "Queen Bee · honeyhive full again", 2);
    }

    private void buff(String perk) {
        if (detached) return;
        var match = HivePatterns.REFILL.compiled().matcher(perk);
        percent = match.matches() ? Integer.parseInt(match.group("percent")) : 0;
        buffTime = clock.millis();
        dirty = true;
        triggers.fire(Id.of("foraging.beekeeper_buff"), Map.of("perk", perk, "refill_fast", percent > 0));
        update();
    }

    /** How much faster hives refill today. The perk rolls anew every SkyBlock day, and offline nobody says so. */
    private int percent() {
        return DailyRoll.chatDay(Instant.ofEpochMilli(buffTime)) < SkyblockCalendar.dayIndex(clock.instant()) ? 0 : percent;
    }

    private record Countdown(Hive hive, long seconds, double distance, boolean empty) {
        boolean ready() { return hive.confirmed() && seconds == 0; }
    }

    private void update() {
        long now = clock.millis();
        if (now - lastSave >= 10_000) save();
        look(now);
        long base = base();
        Vec3 here = watch == null ? null : feet().orElse(null);
        var timers = new ArrayList<Countdown>();
        var open = new ArrayList<Countdown>();
        long count = 0, unseen = 0, first = Long.MAX_VALUE, last = 0;
        Countdown closest = null;
        boolean collecting = false;
        long range = settings.get(RANGE);
        boolean showUnknown = settings.get(SHOW_UNKNOWN);
        for (var hive : book.hives()) {
            long remaining = book.remaining(hive, base, now);
            boolean bare = !empty.isEmpty() && empty.contains(hive.position());
            // Still empty in plain sight, so the estimate ran out too early.
            long seconds = Math.max(bare ? 60 : 0, Math.ceilDiv(remaining, 1000L));
            double distance = here == null ? Double.MAX_VALUE : hive.distanceTo(here);
            var timer = new Countdown(hive, seconds, distance, bare);
            collecting |= hive.lastLoot() >= 0 && now - hive.lastLoot() <= ROUND_MS;
            if (!hive.confirmed()) unseen++;
            else {
                first = Math.min(first, seconds);
                last = Math.max(last, seconds);
                if (timer.ready()) {
                    count++;
                    if (here != null) {
                        open.add(timer);
                        if (closest == null || distance < closest.distance) closest = timer;
                    }
                }
            }
            if (distance <= range && (hive.confirmed() || showUnknown)) {
                timers.add(timer);
            }
        }
        // A trail begins with the first hive of this visit or with the player's pick, never with an old loot (Marc, 2026-12-30).
        collecting = doing.is(Activity.HIVES) || collecting && doing.begun(Activity.HIVES);
        // What is ready comes first. Without a loot lately nobody asked, so there is nothing to show.
        var listed = here == null || detached || !showUnknown && !collecting ? List.<Vec3>of() : places.left(book);
        // Beam, line, card and value all follow this one choice. Without a known way it is the nearest.
        Vec3 goal = null;
        if (here == null || !collecting || !settings.get(BEAM)) {
            lead.rest();
            ground.rest();
        } else {
            var hives = open.isEmpty() ? listed : open.stream().map(t -> t.hive.position()).toList();
            goal = ground.waits() ? lead.pause(here, hives) : lead.next(here, hives);
        }
        if (goal != null && closest != null) {
            for (var timer : open) if (timer.hive.position().equals(goal)) closest = timer;
            if (!timers.contains(closest)) timers.add(closest);
        }
        Vec3 look = !collecting || closest != null ? null : goal != null ? goal : places.next(here, listed);
        follow(closest != null);
        draw(timers, closest, look, showUnknown ? listed.stream()
                .filter(p -> !p.equals(look) && p.distanceTo(here) <= range).toList() : List.of());
        long size = book.hives().size();
        long session = detached ? 0 : (long) tracker.session("looted");
        long procs = detached ? 0 : (long) tracker.session("queen_bee");
        known.set(size);
        unknown.set(unseen);
        ready.set(count);
        if (first == Long.MAX_VALUE || first == 0) next.clear();
        else next.set(first);
        all.set(last);
        if (closest == null) nearest.clear();
        else nearest.set(Math.round(closest.distance * 10) / 10.0);
        int fastBy = percent();
        refill.set(new HiveTimer(base, fastBy).refillMillis(fastBy > 0) / 1000);
        fast.set(fastBy > 0);
        looted.set(session);
        queens.set(procs);
        scan.set(watch == null ? "off_island" : limited ? "scan_limited" : "ok");

        boolean elsewhere = settings.get(REMIND_ELSEWHERE) && !QUIET.contains(island);
        if (size > 0 && (watch != null || (count > 0 && elsewhere))) {
            var hint = new StringJoiner(" · ");
            if (session > 0) hint.add("Looted " + session);
            if (procs > 0) hint.add("Queen Bee " + procs);
            boolean dailyHint = values.get(Lottery.BEE_STATE).isPresent() && settings.get(Lottery.BEEKEEPER);
            if (dailyHint) values.get(Lottery.BEE).ifPresent(hint::add);
            int percent = dailyHint ? 0 : fastBy;
            if (percent > 0) hint.add("Beekeeper +" + percent + "%");
            String direction = closest == null ? "" : CritterCard.direction(here, closest.hive.position(), player.look());
            card.set(new HiveCard(count, size, direction, goal != null,
                    look == null ? "" : CritterCard.direction(here, look, player.look()), first == Long.MAX_VALUE ? 0 : first,
                    unseen == size ? -1 : last, hint.toString()));
        } else card.clear();
        remind(now, count, size, count > 0 && count == size - unseen, elsewhere);
    }

    private void remind(long now, long count, long size, boolean complete, boolean elsewhere) {
        boolean first = !hadReady && count > 0;
        boolean finished = !hadAll && complete;
        hadReady = count > 0;
        hadAll = complete;
        boolean old = silent;
        silent = false;
        if (old || (!first && !finished) || QUIET.contains(island)) return;
        // Only a text read in passing: nobody who never looted a hive waits for one.
        if (book.hives().stream().noneMatch(hive -> hive.lastLoot() >= 0 || hive.skipLearn())) return;
        triggers.fire(Id.of("foraging.honeyhive_ready"), Map.of("ready", count, "known", size,
                "all", complete, "where", watch != null ? "island" : "elsewhere"));
        if (!settings.get(REMIND) || (watch == null && !(finished && elsewhere))) return;
        long previous = number(tracker.label("last_remind").orElse(""), -300_000);
        if (now - previous < 300_000) return;
        tracker.setLabel("last_remind", Long.toString(now));
        if (watch == null) alerts.chat("Honeyhives ready in Torrhus Canyon (/warp torrhus)");
        else {
            if (finished && size >= 2) alerts.notice("minecraft:honeycomb", "Honeyhives ready", 2);
            else if (first) alerts.line("Honeyhive ready · " + count, 3);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private void follow() { follow(wayReady); }

    /** Also while the player stands still: ways load in the background. */
    private void follow(boolean ready) {
        wayReady = ready;
        Vec3 feet = lead.target() == null ? null : feet().orElse(null);
        var next = feet == null ? WalkedPaths.Route.NONE : lead.follow(feet);
        ground.lead(!next.isEmpty() || feet != null && ground.leads() && lead.there(feet));
        if (next.isEmpty() && way.isEmpty()) return;
        int argb = ready ? ColorCode.of(settings.get(READY_COLOR), READY_COLOR) : ColorCode.of(settings.get(WAITING_COLOR), WAITING_COLOR);
        if (next == way && argb == wayColor) return;
        way = next;
        wayColor = argb;
        path.set(ParkQuests.line(next, argb));
    }

    /**
     * @param first the ready hive to go to, or null. It has a beam if it is one of the timers
     * @param look the listed place to go to next, or null; {@code listed} are more of them, with nothing known
     */
    private void draw(List<Countdown> timers, Countdown first, Vec3 look, List<Vec3> listed) {
        var marks = new ArrayList<Shape>();
        var words = new ArrayList<Shape.Label>();
        timers.sort(Comparator.comparing((Countdown t) -> t != first).thenComparingDouble(Countdown::distance));
        boolean beam = settings.get(BEAM);
        int green = ColorCode.of(settings.get(READY_COLOR), READY_COLOR);
        int grey = ColorCode.of(settings.get(WAITING_COLOR), WAITING_COLOR);
        for (var timer : timers.subList(0, Math.min(MAX, timers.size()))) {
            Hive hive = timer.hive;
            Box box = Box.block(hive.x(), hive.y(), hive.z());
            int argb = timer.ready() ? green : grey;
            marks.add(new Shape.Outline(box, argb, false, false));
            // Only ready labels and one beam cross walls. These are fixed public waypoints, and
            // readiness comes from our own timer or from what the player saw, never from a block out of sight.
            // Hypixel's own text over a hive says that it is ready. Minutes stand alone: "60m · 8 m" says nothing.
            if (timer.ready() && tagged.contains(hive.position())) {
                // Outline and beam are enough.
            } else if (settings.get(LABELS)) {
                String text = !hive.confirmed() ? timer.empty() ? "Empty" : "Not checked" : timer.ready() ? "Ready" : "in " + HiveCard.minutes(timer.seconds);
                marks.add(new Shape.Label(box.center().add(0, 1, 0), text, argb, timer.ready(), timer.ready()));
            } else if (timer.ready()) {
                words.add(Shape.Label.over(box, "Ready", argb));
            }
            if (beam && timer == first) marks.add(new Shape.Beam(box.center(), argb));
        }
        var open = new ArrayList<Shape>();
        for (var place : listed) {
            open.add(new Shape.Outline(at(place), grey, false, true));
            open.add(new Shape.Label(at(place).center().add(0, 1, 0), "Not checked", grey, true, true));
        }
        if (look != null) {
            Box box = at(look);
            open.add(new Shape.Outline(box, grey, false, true));
            open.add(new Shape.Label(box.center().add(0, 1, 0), "Honeyhive?", grey, true, true));
            if (beam) open.add(new Shape.Beam(box.center(), grey));
        }
        shapes.set(marks, words);
        unlooked.set(open);
    }

    /** Where to stand: the listed place within reach of the hive, else a little below it, since a hive hangs on a tree. */
    private static Vec3 stand(Vec3 hive) {
        Vec3 best = null;
        for (var place : HuntPlaces.of("honeyhive")) {
            double away = place.distanceTo(hive);
            if (away <= HAND && (best == null || away < best.distanceTo(hive))) best = place;
        }
        return best == null ? hive.add(.5, -2, .5) : best.add(.5, 0, .5);
    }

    private static Box at(Vec3 place) {
        return Box.block((int) place.x(), (int) place.y(), (int) place.z());
    }
}
