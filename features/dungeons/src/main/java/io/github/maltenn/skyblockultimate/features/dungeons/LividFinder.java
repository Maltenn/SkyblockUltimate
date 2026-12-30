package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.LividPick.Candidate;
import io.github.maltenn.skyblockultimate.features.dungeons.LividPick.State;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.livid", islands = {"dungeon"})
public final class LividFinder implements Feature {
    private static final String ID = "dungeons.livid";
    private static final String ENDERMAN = "minecraft:enderman";
    private static final String PLAYER = "minecraft:player";
    /** The ceiling may still take its colour while the shadows get their names. */
    private static final long SETTLE_MILLIS = 1000;
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(ID + ".label", true);
    public static final Setting<Boolean> MARK_TAG = Setting.toggle(ID + ".mark_tag", true).more();
    public static final Setting<Boolean> HIDE_WRONG_TAGS = Setting.toggle(ID + ".hide_wrong_tags", false).more();
    public static final Setting<Boolean> HIDE_WRONG = Setting.toggle(ID + ".hide_wrong", true);
    public static final Setting<Boolean> HIT_TIMER = Setting.toggle(ID + ".hit_timer", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Long> HOLD_SECONDS = Setting.wholeNumber(ID + ".hold_seconds", 3, 1, 10).more();
    public static final Setting<String> COLOR = Setting.color(ID + ".color", "").more();

    public static final ValueKey<String> LIVID_COLOR = ValueKey.of("dungeon.livid_color", String.class);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.livid_state", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("dungeon.livid_distance", Long.class);
    public static final ValueKey<Long> WRONG_KILLS = ValueKey.of("dungeon.livid_wrong_kills", Long.class);
    public static final ValueKey<Long> SIGNAL_CHANGES = ValueKey.of("dungeon.livid_signal_changes", Long.class);
    public static final ValueKey<Long> HIT_IN = ValueKey.of("dungeon.livid_hit_in", Long.class);
    public static final ValueKey<Long> HIDDEN = ValueKey.of("dungeon.livid_hidden", Long.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.livid_card", Card.class);

    record Card(String color, String label, Tone tone, Long distance, long wrong, long changes, long hitIn) {
        Element render() {
            var rows = new ArrayList<Element>();
            // Found is what the colour says already; only a doubt or the end needs a word.
            if (!label.equals("Found")) rows.add(Ui.value(label, tone));
            if (hitIn > 0) rows.add(Ui.row("Can be hit", "within " + hitIn + "s"));
            if (wrong > 0) rows.add(Ui.row("Wrong kills", Long.toString(wrong)));
            if (changes > 1) rows.add(Ui.row("Color changes", Long.toString(changes)));
            return Ui.card(Ui.header("Livid", Ui.value(distance == null ? color : color + " · " + distance + " m")), rows);
        }
    }

    private record Classified(List<String> lines, boolean livid) {}
    private final Map<Integer, Classified> cache = new HashMap<>();
    private final RunClock run = new RunClock();
    private final LividSignal signal = new LividSignal();
    private final LividPick pick = new LividPick();
    private final LividBodies named = new LividBodies();
    private final LividGuard guard = new LividGuard();
    private final Set<LividColors> seen = EnumSet.noneOf(LividColors.class);
    private final List<Candidate> candidates = new ArrayList<>();
    private FeatureContext context;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private Mobs mobs;
    private BlockChanges changes;
    private Subscription demand, bodies, watch, timer, beats, samples;
    private RenderLimits renderer;
    private RenderLimits.Handle limits;
    private Set<Integer> hidden = Set.of();
    private LividMarks marks;
    private NameTagText.Handle tags;
    private LividTags.Decision decision;
    private ValuePublisher<String> state, color;
    private ValuePublisher<Long> distance, kills, count, hitIn, concealed;
    private ValuePublisher<Card> card;
    private boolean ended, done, mark, hide, rawTagsOnly;
    private long wrong, doneAt, announced, waitShown;
    private int matchedRgb;
    private Integer announcedId;
    private Long namedAt;
    private final List<Subscription> ceiling = new ArrayList<>();

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        changes = context.service(BlockChanges.class);
        marks = new LividMarks(context);
        renderer = context.service(RenderLimits.class);
        limits = context.own(renderer.apply(Limits.NONE));
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        color = context.own(values.publish(LIVID_COLOR));
        distance = context.own(values.publish(DISTANCE));
        kills = context.own(values.publish(WRONG_KILLS));
        count = context.own(values.publish(SIGNAL_CHANGES));
        hitIn = context.own(values.publish(HIT_IN));
        concealed = context.own(values.publish(HIDDEN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("dungeons.score", 90).name("Livid finder")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 270)).show(Show.ALWAYS)
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, new Card("Red", "Found", Tone.SUCCESS, 12L, 1, 2, 0)).build()));
        for (var setting : List.of(HUD, OUTLINE, LABEL, MARK_TAG, HIDE_WRONG_TAGS, HIDE_WRONG, HIT_TIMER, ALERT, SOUND, HOLD_SECONDS, COLOR)) {
            context.own(settings.onChange(setting, ignored -> {
                if (demand != null) {
                    configure();
                    if (pick.state() == State.HELD) pick.update(signal.colour(), candidates, time.millis());
                    redraw(true);
                }
            }));
        }
        run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        count(context);
        context.on(SidebarChanged.class, event -> {
            boolean known = run.floor() != null;
            if (run.update(DungeonText.lines(event.sidebar())) && (known || !five())) reset(false);
            count(context);
        });
        context.on(ProfileChanged.class, event -> reset(false));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> {
            if ("Livid".equals(match.group("boss")) && arm()) guard(LividGuard.WELCOME_TICKS);
        }));
        context.own(chat.on(context.featureId(), LividPatterns.INTRO, match -> {
            if (arm() && match.group("orb") != null) guard(LividGuard.ORB_TICKS);
        }));
        context.own(chat.on(context.featureId(), LividPatterns.WRONG, match -> {
            if (!arm()) return;
            wrong++;
            redraw(false);
            triggers.fire(Id.of("dungeon.livid_wrong"), Map.of("name", match.group("name"), "count", wrong));
        }));
        context.own(chat.on(context.featureId(), LividPatterns.FOUND, match -> finish(match.group("name"))));
        context.own(chat.on(context.featureId(), SplitCues.END, match -> reset(true)));
        context.on(MobsUpdated.class, this::read);
        context.on(BlockChanged.class, this::change);
    }

    private boolean five() { return "F5".equals(run.floor()) || "M5".equals(run.floor()); }

    /** Server ticks are only read on Livid's floor. */
    private void count(FeatureContext context) {
        if (five() == (beats != null)) return;
        if (beats != null) {
            beats.close();
            samples.close();
            beats = samples = null;
            return;
        }
        beats = context.on(ServerHeartbeat.class, beat -> guard.accept(beat, time.millis()));
        samples = context.on(ConnectionSample.class, sample -> guard.accept(sample, time.millis()));
    }

    private void guard(int ticks) {
        guard.start(ticks, time.millis());
        redraw(false);
    }

    private void configure() {
        mark = settings.get(MARK_TAG);
        hide = settings.get(HIDE_WRONG_TAGS);
        pick.holdSeconds(settings.get(HOLD_SECONDS));
    }

    private boolean arm() {
        if (ended || done || run.floor() != null && !five()) return false;
        if (demand != null) return true;
        configure();
        demand = context.own(mobs.need());
        bodies = context.own(mobs.watchBodies(Set.of(ENDERMAN, PLAYER)));
        if (changes.available()) watch = context.own(changes.watch(LividColors.ids()));
        for (var block : LividSignal.CEILING) ceiling.add(context.own(mobs.watchBlock(block)));
        tags = context.own(context.service(NameTagText.class).add(context.featureId(),
                tag -> LividTags.edit(tag, decision, mark, hide || !hidden.isEmpty())));
        timer = context.scheduler().every(5, this::tick);
        redraw(false);
        return true;
    }

    private void reset(boolean ended) {
        this.ended = ended;
        cache.clear();
        if (demand == null) return;
        timer.close();
        tags.close();
        if (watch != null) watch.close();
        watch = null;
        ceiling.forEach(Subscription::close);
        ceiling.clear();
        namedAt = null;
        bodies.close();
        demand.close();
        demand = null;
        decision = null;
        candidates.clear();
        seen.clear();
        signal.reset();
        pick.reset();
        named.reset();
        guard.reset();
        hide(Set.of());
        announcedId = null;
        wrong = announced = waitShown = 0;
        done = false;
        rawTagsOnly = false;
        marks.update(null);
        state.clear();
        color.clear();
        distance.clear();
        kills.clear();
        count.clear();
        hitIn.clear();
        card.clear();
    }

    private void finish(String name) {
        if (!arm()) return;
        done = true;
        doneAt = time.millis();
        redraw(false);
        long seconds = signal.colour() == null ? 0 : Math.max(0, doneAt - signal.firstAt()) / 1000;
        triggers.fire(Id.of("dungeon.livid_done"), Map.of("name", name, "seconds", seconds, "wrong", wrong));
    }

    private void tick() {
        long now = time.millis();
        if (done) {
            if (now - doneAt >= 20_000) reset(true);
        } else if (watch != null && !changes.available()) {
            watch.close();
            watch = null;
            redraw(false);
        } else if (pick.state() == State.HELD) {
            pick.update(signal.colour(), candidates, now);
            redraw(false);
        } else if (guard.seconds(now) != waitShown) {
            redraw(false);
        }
    }

    private boolean livid(Mob mob) {
        var old = cache.get(mob.id());
        if (old != null && old.lines.equals(mob.lines())) return old.livid;
        boolean matches = mob.lines().stream().anyMatch(line -> LividPatterns.TAG.compiled().matcher(line).matches());
        cache.put(mob.id(), new Classified(mob.lines(), matches));
        return matches;
    }

    private void read(MobsUpdated event) {
        if (ended || done) return;
        if (demand == null) {
            // A shared read predates our Enderman watch. Wait for the next read before picking.
            if (five() && hasTag()) arm();
            return;
        }
        var ids = new HashSet<Integer>();
        var endermen = new HashSet<Integer>();
        for (var body : mobs.bodies()) if (ENDERMAN.equals(body.type())) endermen.add(body.id());
        seen.clear();
        candidates.clear();
        for (var mob : event.mobs()) {
            ids.add(mob.id());
            if (!livid(mob)) continue;
            var rgb = mobs.tagColorsAvailable() ? mobs.tagColor(mob.id()) : OptionalInt.empty();
            var candidate = new Candidate(mob.id(), rgb, mob.position(), mob.box(), endermen.contains(mob.id()));
            candidates.add(candidate);
        }
        named.read(mobs, candidates);
        for (var c : candidates) if (!c.enderman() && c.tagColour().isPresent()) seen.add(c.color());
        cache.keySet().retainAll(ids);
        // Some decorations (notably a closing bracket after the heart) can keep the
        // generic mob reader from producing a Mob at all. Never infer a body for these.
        rawTagsOnly = candidates.isEmpty() && hasTag();
        long now = time.millis();
        signal.observe(seen, now);
        if (namedAt == null && named.several()) namedAt = now;
        if (namedAt != null && now - namedAt >= SETTLE_MILLIS) signal.read(mobs.areas(), now);
        decide(now);
    }

    private boolean hasTag() {
        for (var tag : mobs.nameTags()) {
            if (LividPatterns.TAG.compiled().matcher(tag.text()).matches()) return true;
        }
        return false;
    }

    private void change(BlockChanged event) {
        if (watch == null || done || !changes.available()) return;
        long before = signal.changes(), proven = signal.proven();
        signal.offer(event, seen, event.atMillis());
        if (signal.changes() != before || signal.proven() != proven) decide(event.atMillis());
        else if (signal.colour() == null) redraw(false);
    }

    private void decide(long now) {
        pick.update(signal.colour(), candidates, now);
        if (pick.state() == State.FOUND) matchedRgb = pick.picked().tagColour().orElseThrow();
        redraw(false);
    }

    private void redraw(boolean refresh) {
        boolean available = watch != null && changes.available() || mobs.areasAvailable();
        boolean tagsOnly = !mobs.bodiesAvailable() || rawTagsOnly || !named.any() && !mobs.tagColorsAvailable()
                || seen.isEmpty() && candidates.stream().anyMatch(c -> !c.enderman());
        var dye = available ? signal.colour() : null;
        if (available && tagsOnly && dye == null) dye = signal.provisional();
        String key = dye == null ? "" : dye.dye();
        String title = title(key);
        var selected = done || !available || tagsOnly ? null : pick.picked();
        Long blocks = null;
        LividMarks.View view = null;
        if (selected != null && selected.box().isPresent()) {
            int argb = ColorCode.of(settings.get(COLOR), matchedRgb | 0xff000000);
            if (pick.state() == State.HELD) argb = (argb & 0xffffff) | (((argb >>> 24) / 2) << 24);
            view = new LividMarks.View(selected.box().get(), argb, settings.get(OUTLINE), settings.get(LABEL));
            if (mobs.player().isPresent()) blocks = Math.round(selected.position().distanceTo(mobs.player().get()));
        }
        marks.update(view);
        boolean conceal = selected != null && settings.get(HIDE_WRONG) && renderer.propsAvailable();
        boolean tagRule = hide(conceal ? named.wrong(pick, signal.colour(), signal.proven()) : Set.of());
        // Span colours remain readable independently of body colours. Only the tag decision
        // may use a provisional dye. Never publish a body match from it.
        State tagState = tagsOnly && pick.state() != State.HELD ? State.FOUND : pick.state();
        var next = done || dye == null || tagState == State.UNSURE ? null : new LividTags.Decision(dye, tagState);
        if (refresh || tagRule || !Objects.equals(next, decision)) {
            decision = next;
            tags.refresh();
        }
        if (blocks == null) distance.clear();
        else distance.set(blocks);
        if (key.isEmpty()) color.clear();
        else color.set(key);
        waitShown = done || !settings.get(HIT_TIMER) ? 0 : guard.seconds(time.millis());
        if (waitShown > 0) hitIn.set(waitShown);
        else hitIn.clear();
        kills.set(wrong);
        count.set(signal.changes());
        String status = done ? "done" : !available ? "no_signal" : tagsOnly && dye != null ? "unsure"
                : pick.state().name().toLowerCase(Locale.ROOT);
        state.set(status);
        if (settings.get(HUD)) {
            String label = switch (status) {
                case "held" -> "Last seen here";
                case "no_signal" -> "Color not seen";
                default -> title(status);
            };
            Tone tone = switch (status) {
                case "found", "done" -> Tone.SUCCESS;
                case "unsure", "no_signal" -> Tone.WARNING;
                default -> Tone.NEUTRAL;
            };
            if (status.equals("unsure") && tagsOnly) {
                label = "By name only";
                tone = Tone.NEUTRAL;
            } else if (status.equals("unsure")) label = pick.matches() == 0 ? "Out of sight" : "Not sure, " + pick.matches() + " possible";
            card.set(new Card(title, label, tone, blocks, wrong, "M5".equals(run.floor()) ? signal.changes() : 0, waitShown));
        } else card.clear();
        if (selected != null && pick.state() == State.FOUND
                && (announced != signal.changes() || !Objects.equals(announcedId, selected.id()))) {
            announce(selected.id(), key, blocks);
        }
    }

    /** True when the name tags of the wrong ones must be read again. */
    private boolean hide(Set<Integer> bodies) {
        if (bodies.equals(hidden)) return false;
        boolean tagRule = bodies.isEmpty() != hidden.isEmpty();
        hidden = bodies;
        limits.set(bodies.isEmpty() ? Limits.NONE : Limits.of(new Props(bodies, Set.of(), Set.of(), Set.of())));
        if (bodies.isEmpty()) concealed.clear();
        else concealed.set((long) bodies.size());
        return tagRule;
    }

    private void announce(int id, String key, Long blocks) {
        boolean newColor = announced != signal.changes();
        var fields = new HashMap<String, Object>();
        fields.put("color", key);
        fields.put("changed", announcedId != null && announcedId != id);
        fields.put("matches", (long) pick.matches());
        if (blocks != null) fields.put("distance", blocks);
        announced = signal.changes();
        announcedId = id;
        triggers.fire(Id.of("dungeon.livid_found"), Map.copyOf(fields));
        if (newColor && settings.get(ALERT)) {
            var alerts = context.service(Alerts.class);
            alerts.urgent("Livid: " + title(key), 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private static String title(String key) {
        return key.isEmpty() ? "" : Character.toUpperCase(key.charAt(0)) + key.substring(1).replace('_', ' ');
    }
}
