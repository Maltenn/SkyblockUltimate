package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@RegisterFeature(id = "foraging.capsule", islands = {"safari"})
public final class CapsuleHelper implements Feature {
    private static final String PREFIX = "foraging.capsule.";
    private static final String PLAIN = "CRITTER_CAPSULE";
    private static final String MASTER = "MASTERFUL_CRITTER_CAPSULE";
    public static final Setting<Boolean> MARKER = Setting.toggle(PREFIX + "marker", true);
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "");
    /** Used while {@link #COLOR} is blank. */
    public static final Setting<Boolean> RARITY_COLORS = Setting.toggle(PREFIX + "rarity_colors", true).more();
    public static final Setting<Boolean> CROSSHAIR_LINE = Setting.toggle(PREFIX + "crosshair_line", false);
    public static final Setting<Boolean> SKIP_SURE = Setting.toggle(PREFIX + "skip_sure", true).more();
    public static final Setting<Boolean> RESULT_CARD = Setting.toggle(PREFIX + "result_card", true);
    public static final Setting<Long> LOW_CAPSULES = Setting.wholeNumber(PREFIX + "low_capsules", 3, 0, 64);
    public static final Setting<Long> TIMEOUT_SECONDS = Setting.wholeNumber(PREFIX + "timeout_seconds", 20, 5, 60);

    public static final ValueKey<String> TARGET = ValueKey.of("foraging.capsule_target", String.class);
    public static final ValueKey<Double> SECONDS_LEFT = ValueKey.of("foraging.capsule_seconds_left", Double.class);
    public static final ValueKey<Long> THROW = ValueKey.of("foraging.capsule_throw", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of("foraging.capsule_state", String.class);
    public static final ValueKey<Long> MARKED = ValueKey.of("foraging.capsule_marked", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("foraging.capsules_left", Long.class);
    public static final ValueKey<Long> MASTERFUL_LEFT = ValueKey.of("foraging.capsules_masterful_left", Long.class);
    public static final ValueKey<Long> THROWN_SESSION = ValueKey.of("foraging.capsule_thrown_session", Long.class);
    public static final ValueKey<Long> CAUGHT_SESSION = ValueKey.of("foraging.capsule_caught_session", Long.class);
    public static final ValueKey<Long> ESCAPED_SESSION = ValueKey.of("foraging.capsule_escaped_session", Long.class);
    public static final ValueKey<Double> CATCH_RATE = ValueKey.of("foraging.capsule_catch_rate", Double.class);

    @Override
    public void activate(FeatureContext context) {
        new Session(context);
    }

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T previous;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void show(T value) {
            if (Objects.equals(value, previous)) return;
            previous = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private static final class Session {
        private final FeatureContext context;
        private final InstantSource clock;
        private final Mobs mobs;
        private final Values values;
        private final Settings settings;
        private final CapsuleBook book;
        private final Triggers triggers;
        private final WorldShapes.Handle shapes;
        private final Map<CapsuleRun.Attempt, Box> boxes = new IdentityHashMap<>();
        private List<Shape> drawn = List.of();
        private int inRange;
        private CapsuleSight sight = new CapsuleSight();
        private CapsuleSight.Throw ray;
        private Subscription demand, ticks, warning, resultExpiry;
        private CapsuleRun run = new CapsuleRun();
        private CapsuleRun.Result result;
        private long until;
        private CapsuleBook.Record stats;
        private Long plain, master;
        private boolean lowArmed;
        private final Output<CapsuleCard> card;
        private final Output<String> target;
        private final Output<Double> secondsLeft;
        private final Output<Long> number;
        private final Output<String> state;
        private final Output<Long> marked;
        private final Output<Long> left;
        private final Output<Long> masterfulLeft;
        private final Output<Long> thrownSession;
        private final Output<Long> caughtSession;
        private final Output<Long> escapedSession;
        private final Output<Double> catchRate;

        Session(FeatureContext context) {
            this.context = context;
            clock = context.service(InstantSource.class);
            mobs = context.service(Mobs.class);
            settings = context.service(Settings.class);
            values = context.service(Values.class);
            triggers = context.service(Triggers.class);
            book = new CapsuleBook(context.service(Trackers.class).tracker(Id.of("foraging_capsule")));
            context.own(book.tracker().onReset(this::refresh));
            shapes = context.own(context.service(WorldShapes.class).add(List.of()));
            shapes.style(MARK);
            card = new Output<>(context, CapsuleCard.KEY);
            target = new Output<>(context, TARGET);
            secondsLeft = new Output<>(context, SECONDS_LEFT);
            number = new Output<>(context, THROW);
            state = new Output<>(context, STATE);
            marked = new Output<>(context, MARKED);
            left = new Output<>(context, LEFT);
            masterfulLeft = new Output<>(context, MASTERFUL_LEFT);
            thrownSession = new Output<>(context, THROWN_SESSION);
            caughtSession = new Output<>(context, CAUGHT_SESSION);
            escapedSession = new Output<>(context, ESCAPED_SESSION);
            catchRate = new Output<>(context, CATCH_RATE);
            context.own(context.service(Hud.class).add(CapsuleCard.widget()));
            context.own(this::disarm);
            context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> arm()));
            context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
            context.on(ProfileChanged.class, ignored -> reset());
            context.on(MobsUpdated.class, ignored -> read());
            context.on(ItemUsed.class, event -> {
                if (demand != null && capsule(event.item().id())) {
                    ray = new CapsuleSight.Throw(event.eye(), event.look(), event.atMillis());
                }
            });
            context.on(InventorySnapshot.class, this::inventory);
            for (var setting : List.of(MARKER, SKIP_SURE, RARITY_COLORS, CROSSHAIR_LINE)) {
                context.own(settings.onChange(setting, ignored -> marks()));
            }
            context.own(settings.onChange(COLOR, ignored -> marks()));
            context.own(settings.onChange(LOW_CAPSULES, ignored -> {
                cancelWarning();
                checkLow();
                display();
            }));
            context.own(settings.onChange(RESULT_CARD, ignored -> {
                schedule();
                display();
            }));
            context.own(settings.onChange(TIMEOUT_SECONDS, ignored -> tick()));
            var chat = context.service(ChatPatterns.class);
            context.own(chat.on(context.featureId(), CapsulePatterns.THROWN, m -> start(m.group("critter").strip())));
            context.own(chat.on(context.featureId(), CapsulePatterns.CAUGHT,
                    m -> finish(m.group("critter").strip(), CapsuleRun.Outcome.CAUGHT)));
            context.own(chat.on(context.featureId(), CapsulePatterns.ESCAPED,
                    m -> finish(m.group("critter").strip(), CapsuleRun.Outcome.ESCAPED)));
            refresh();
        }

        private void reset() {
            disarm();
            run = new CapsuleRun();
            result = null;
            plain = master = null;
            left.show(null);
            masterfulLeft.show(null);
            lowArmed = false;
            refresh();
        }

        private static boolean capsule(String id) {
            return PLAIN.equals(id) || MASTER.equals(id);
        }

        private void arm() {
            boolean held = values.get(SkyblockValues.HELD_ITEM).filter(i -> capsule(i.id())).isPresent();
            if ((!held && run.open.isEmpty())
                    || !values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("safari")) {
                disarm();
            } else if (demand == null) demand = mobs.need();
        }

        private void disarm() {
            if (demand == null) return;
            demand.close();
            demand = null;
            sight = new CapsuleSight();
            ray = null;
        }

        private Optional<Vec3> player() {
            return mobs.player().or(() -> context.service(PlayerPosition.class).feet());
        }

        private void read() {
            if (demand == null) return;
            sight.see(mobs.nameTags(), mobs.nearby(), clock.millis());
            if (!boxes.isEmpty() && rangeMask() != inRange) marks();
        }

        private void start(String name) {
            if (name.isEmpty()) return;
            long now = clock.millis();
            expire(now);
            var point = sight.find(name, Optional.ofNullable(ray), player(), now);
            ray = null;
            run.start(name, now, point);
            var attempt = run.open.getLast();
            point.ifPresent(p -> boxes.put(attempt, sight.box(name, p)));
            book.thrown(name);
            result = null;
            refresh();
            triggers.fire(Id.of("foraging.capsule_thrown"), Map.of("critter", name,
                    "throw", attempt.number(), "marked", visible(run.open.size() - 1)));
        }

        private void finish(String name, CapsuleRun.Outcome outcome) {
            long now = clock.millis();
            boolean expired = expire(now);
            var closed = run.close(name, outcome, now);
            if (closed.isEmpty()) {
                if (expired) refresh();
                return;
            }
            var done = closed.get();
            book.record(done);
            result = run.open.isEmpty() ? done : null;
            until = now + 3000;
            var totals = book.get(done.critter());
            refresh();
            triggers.fire(Id.of("foraging.capsule_" + outcome.name().toLowerCase(Locale.ROOT)),
                    Map.of("critter", done.critter(), "throw", done.number(), "seconds", done.millis() / 1000.0,
                            "caught", totals.caught(), "escaped", totals.escaped()));
        }

        private boolean expire(long now) {
            int before = run.open.size();
            long timeout = settings.get(TIMEOUT_SECONDS) * 1000;
            while (run.expire(now, timeout).isPresent()) {
                // All overdue attempts leave silently, including after a pause.
            }
            return before != run.open.size();
        }

        private void tick() {
            long now = clock.millis();
            if (expire(now) || result != null && now >= until) {
                result = null;
                refresh();
            } else if (!run.open.isEmpty()) display();
        }

        private void refresh() {
            arm();
            boxes.keySet().removeIf(a -> run.open.stream().noneMatch(active -> active == a));
            marks();
            long caught = (long) book.tracker().session("caught");
            long escaped = (long) book.tracker().session("escaped");
            thrownSession.show((long) book.tracker().session("thrown"));
            caughtSession.show(caught);
            escapedSession.show(escaped);
            catchRate.show(caught + escaped == 0 ? null : 100.0 * caught / (caught + escaped));
            stats = !run.open.isEmpty() ? book.get(run.open.getFirst().critter())
                    : result == null ? null : book.get(result.critter());
            schedule();
            checkLow();
            display();
        }

        private void schedule() {
            boolean active = !run.open.isEmpty() || result != null && settings.get(RESULT_CARD);
            if (active && ticks == null) ticks = context.scheduler().every(1, this::tick);
            if (!active && ticks != null) {
                ticks.close();
                ticks = null;
            }
            if (resultExpiry != null) resultExpiry.close();
            resultExpiry = null;
            if (result != null && !active) {
                // A hidden result still publishes its state for three seconds.
                int delay = Math.clamp((until - clock.millis() + 49) / 50, 1, 60);
                resultExpiry = context.scheduler().after(delay, () -> {
                    if (clock.millis() >= until) tick();
                    else schedule();
                });
            }
        }

        private void display() {
            if (run.open.isEmpty()) {
                target.show(null);
                number.show(null);
                secondsLeft.show(null);
                state.show(result == null ? null : result.outcome().name().toLowerCase(Locale.ROOT));
                card.show(result == null || !settings.get(RESULT_CARD) ? null
                        : new CapsuleCard(result.critter(), 0, result.number(), result.outcome(), result.millis(),
                                null, stats, plain, master, low()));
                return;
            }
            var attempt = run.open.getFirst();
            long unit = stats.samples() >= 3 ? 100 : 1000;
            long elapsed = Math.max(0, clock.millis() - attempt.startedAt()) / unit * unit;
            Double remaining = stats.samples() < 3 ? null
                    : Math.max(0, Math.ceil((stats.meanMillis() - elapsed) / 100) / 10);
            target.show(attempt.critter());
            number.show((long) attempt.number());
            secondsLeft.show(remaining);
            state.show("catching");
            card.show(new CapsuleCard(attempt.critter(), run.open.size(), attempt.number(), null,
                    elapsed, remaining, stats, plain, master, low()));
        }

        // One bit per pending throw. Moving within range never rebuilds the shapes.
        private int rangeMask() {
            if (boxes.isEmpty()) return 0;
            Vec3 feet = player().orElse(null);
            if (feet == null) return 0;
            int mask = 0;
            for (int i = 0; i < run.open.size(); i++) {
                Vec3 point = run.open.get(i).position().orElse(null);
                if (point != null && feet.distanceTo(point) <= 48) mask |= 1 << i;
            }
            return mask;
        }

        private boolean visible(int index) {
            return (inRange & (1 << index)) != 0 && settings.get(MARKER)
                    && (!settings.get(SKIP_SURE) || !book.get(run.open.get(index).critter()).sure());
        }

        private int color(String critter) {
            var chosen = ColorCode.parse(settings.get(COLOR));
            if (chosen.isPresent()) return 0xFF000000 | chosen.getAsInt();
            return (settings.get(RARITY_COLORS) ? SafariCritter.color(critter) : Optional.<Integer>empty())
                    .orElse(CritterKind.BIRRIES.argb());
        }

        private void marks() {
            inRange = rangeMask();
            var next = new ArrayList<Shape>();
            long count = 0;
            for (int i = 0; i < run.open.size(); i++) {
                if (!visible(i)) continue;
                var attempt = run.open.get(i);
                count++;
                Box box = boxes.get(attempt);
                int color = color(attempt.critter());
                next.add(new Shape.Outline(box, color, false, false));
                if (settings.get(CROSSHAIR_LINE)) next.add(new Shape.Lead(box.center(), color));
                Vec3 top = new Vec3(box.center().x(), box.max().y() + .2, box.center().z());
                next.add(new Shape.Label(top, attempt.critter(), color, false, false));
            }
            if (!drawn.equals(next)) {
                drawn = next;
                shapes.set(next);
            }
            marked.show(count);
        }

        private void inventory(InventorySnapshot inventory) {
            long normal = 0, special = 0;
            for (int slot = 0; slot < 36; slot++) {
                var item = inventory.slots().get(slot);
                if (item == null) continue;
                if (PLAIN.equals(item.id())) normal += item.count();
                if (MASTER.equals(item.id())) special += item.count();
            }
            plain = normal;
            master = special;
            left.show(plain);
            masterfulLeft.show(master);
            checkLow();
            display();
        }

        private boolean low() {
            long threshold = settings.get(LOW_CAPSULES);
            return threshold > 0 && plain != null && plain <= threshold;
        }

        private void cancelWarning() {
            if (warning != null) warning.close();
            warning = null;
        }

        private void checkLow() {
            if (!low() || !run.open.isEmpty()) {
                cancelWarning();
                if (!low()) lowArmed = plain != null && settings.get(LOW_CAPSULES) > 0;
            } else if (lowArmed && warning == null) {
                warnAfter(clock.millis() + 5000);
            }
        }

        private void warnAfter(long deadline) {
            int delay = Math.clamp((deadline - clock.millis() + 49) / 50, 1, 100);
            warning = context.scheduler().after(delay, () -> {
                warning = null;
                if (clock.millis() < deadline) {
                    warnAfter(deadline);
                    return;
                }
                lowArmed = false;
                context.service(Alerts.class).line(plain + (plain == 1 ? " Critter Capsule left" : " Critter Capsules left"), 3);
                triggers.fire(Id.of("foraging.capsules_low"), Map.of("left", plain));
            });
        }
    }
}
