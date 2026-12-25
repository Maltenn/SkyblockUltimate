package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.rift_crafting", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftCrafting implements Feature {
    private static final String PREFIX = "world.rift_crafting.";
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> LEFT_HERE = Setting.toggle(PREFIX + "left_here", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> FULL_LINE = Setting.toggle(PREFIX + "full_line", true);
    public static final Setting<Boolean> CRAFT_ROOM = Setting.toggle(PREFIX + "craft_room", true);
    public static final Setting<Boolean> CRAFT_NAMES = Setting.toggle(PREFIX + "craft_names", true).onlyIf(CRAFT_ROOM);
    public static final Setting<Boolean> CRAFT_HEALTH = Setting.toggle(PREFIX + "craft_health", true).onlyIf(CRAFT_ROOM);
    public static final Setting<Boolean> HIDE_PLAYERS = Setting.toggle(PREFIX + "hide_players", true);

    static final ValueKey<Long> COUNT = ValueKey.of("world.punch_count", Long.class);
    static final ValueKey<Long> MAX = ValueKey.of("world.punch_max", Long.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("world.punch_seconds", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("world.punch_left_here", Long.class);
    static final ValueKey<Boolean> FULL = ValueKey.of("world.punch_full", Boolean.class);
    static final ValueKey<Long> MARKED = ValueKey.of("world.craft_mobs", Long.class);
    static final Id PUNCHED = Id.of("world.punched");
    static final Id FILLED = Id.of("world.punch_full");
    static final Id REPEAT = Id.of("world.punch_repeat");

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private SkyblockState state;
    private Triggers triggers;
    private Mobs mobs;
    private PlayerPosition player;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> count, max, seconds, left, marked;
    private ValuePublisher<Boolean> full;
    private ValuePublisher<PunchCard> card;
    private PunchBook book;
    private String self = "";
    private TabList last;
    private List<String> names = List.of();
    private final Map<String, String> cache = new LinkedHashMap<>();
    private Subscription identity, tabPoll, areaPoll, roomPoll, demand, watch;
    private Set<CraftRoom.Key> drawn = Set.of();
    private int lastCount = -1;
    private RoomPlayers others;
    private PunchMarks unpunched;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        count = context.own(values.publish(COUNT));
        max = context.own(values.publish(MAX));
        seconds = context.own(values.publish(SECONDS));
        left = context.own(values.publish(LEFT));
        full = context.own(values.publish(FULL));
        marked = context.own(values.publish(MARKED));
        card = context.own(values.publish(PunchCard.CARD));
        context.own(context.service(Hud.class).add(PunchCard.widget()));
        unpunched = new PunchMarks(context);
        others = new RoomPlayers(context, HIDE_PLAYERS);
        context.own(this::stop);
        context.on(MobsUpdated.class, e -> {
            if (self.isEmpty() && !e.self().isBlank()) {
                self = e.self();
                releaseIdentity();
                display();
            }
            unpunched.read(book, self);
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PunchPatterns.PUNCH,
                m -> punch(m.group("name"), Long.parseLong(m.group("amount")))));
        context.own(chat.on(context.featureId(), PunchPatterns.LIMIT, m -> {
            boolean wasFull = book.full();
            book.limit(Long.parseLong(m.group("max")));
            publish();
            if (!wasFull) filled();
        }));
        context.own(chat.on(context.featureId(), PunchPatterns.REPEAT, m -> {
            book.repeat();
            display();
            triggers.fire(REPEAT, Map.of("count", book.count()));
        }));
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> reset()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> area()));
        context.own(settings.onChange(CARD, ignored -> display()));
        context.own(settings.onChange(LEFT_HERE, ignored -> lobby()));
        context.own(settings.onChange(OUTLINE, ignored -> mark()));
        context.own(settings.onChange(CRAFT_ROOM, ignored -> {
            area();
            if (areaPoll != null) enter();
        }));
        for (var setting : List.of(CRAFT_NAMES, CRAFT_HEALTH))
            context.own(settings.onChange(setting, ignored -> {
                if (roomPoll != null) sample();
            }));
        reset();
    }

    /** Only once a card was begun, and not among the mirrored mobs. */
    private void mark() {
        unpunched.want(settings.get(OUTLINE) && book.count() > 0 && !book.full() && roomPoll == null);
    }

    private void stop() {
        stopLobby();
        self = "";
        if (areaPoll != null) areaPoll.close();
        areaPoll = null;
        leave();
        unpunched.want(false);
    }

    private void reset() {
        stop();
        book = new PunchBook();
        count.clear();
        seconds.clear();
        full.clear();
        max.set(book.max());
        card.clear();
        area();
    }

    private void punch(String name, long amount) {
        boolean wasFull = book.full();
        if (!book.punched(name, amount, context.service(InstantSource.class).millis())) return;
        publish();
        triggers.fire(PUNCHED, Map.of("name", name, "count", book.count(), "max", book.max(),
                "seconds", book.seconds()));
        if (!wasFull && book.full()) filled();
    }

    private void publish() {
        count.set(book.count());
        max.set(book.max());
        seconds.set(book.seconds());
        full.set(book.full());
        lobby();
        mark();
    }

    private void filled() {
        if (settings.get(FULL_LINE)) {
            String time = book.seconds() == 0 ? "" : " · +" + RiftClock.format(book.seconds()) + " Rift Time";
            context.service(Alerts.class).line("Punchcard full" + time, 3);
        }
        triggers.fire(FILLED, Map.of("count", book.count(), "seconds", book.seconds()));
    }

    private void releaseIdentity() {
        if (identity != null) identity.close();
        identity = null;
    }

    private void stopLobby() {
        releaseIdentity();
        if (tabPoll != null) tabPoll.close();
        tabPoll = null;
        cache.clear();
        last = null;
        names = List.of();
        left.clear();
    }

    private void lobby() {
        if (book.count() == 0 || book.full() || !settings.get(LEFT_HERE)) {
            stopLobby();
        } else if (tabPoll == null) {
            if (self.isEmpty()) identity = mobs.need();
            tabPoll = context.scheduler().every(10, this::tab);
            tab();
            return;
        }
        display();
    }

    private void tab() {
        var tab = state.tabList();
        if (last == tab) return;
        last = tab;
        var parsed = new ArrayList<String>();
        for (var row : tab.players()) {
            String name = cache.computeIfAbsent(row, raw -> {
                var match = DianaLobbyPatterns.PLAYER.compiled().matcher(raw);
                return match.matches() ? match.group("name") : "";
            });
            if (cache.size() > DianaLobbyWatch.LIMIT) cache.remove(cache.keySet().iterator().next());
            if (!name.isEmpty()) parsed.add(name);
        }
        names = parsed;
        display();
    }

    private void display() {
        if (book.count() == 0 || book.full()) {
            card.clear();
            return;
        }
        boolean known = !names.isEmpty() && !self.isEmpty();
        List<String> remaining = known ? book.leftHere(names, self) : List.of();
        if (known) left.set((long) remaining.size());
        else left.clear();
        if (settings.get(CARD))
            card.set(new PunchCard(book.count(), book.max(), book.seconds(), known, remaining, book.repeats()));
        else card.clear();
    }

    private void area() {
        if (settings.get(CRAFT_ROOM) && values.get(SkyblockValues.AREA)
                .filter(a -> state.compiled(DancePatterns.AREA).matcher(a).matches()).isPresent()) {
            if (areaPoll == null) areaPoll = context.scheduler().every(10, this::enter);
        } else {
            if (areaPoll != null) areaPoll.close();
            areaPoll = null;
            leave();
        }
    }

    private Vec3 feet() {
        return player.feet().or(mobs::player).orElse(null);
    }

    private void enter() {
        if (roomPoll != null || !CraftRoom.inside(feet())) return;
        others.enter(CraftRoom.ROOM);
        demand = mobs.need();
        watch = mobs.watchBodies(CraftRoom.WATCH);
        roomPoll = context.scheduler().every(2, this::sample);
        mark();
        sample();
    }

    private void leave() {
        boolean inside = roomPoll != null;
        if (roomPoll != null) roomPoll.close();
        if (watch != null) watch.close();
        if (demand != null) demand.close();
        roomPoll = watch = demand = null;
        others.leave();
        clearMarks();
        if (inside) mark();
    }

    private void clearMarks() {
        if (!drawn.isEmpty()) shapes.set(List.of());
        drawn = Set.of();
        if (lastCount >= 0) marked.clear();
        lastCount = -1;
    }

    private void sample() {
        var feet = feet();
        if (!CraftRoom.inside(feet)) {
            leave();
            return;
        }
        if (!mobs.bodiesAvailable()) {
            clearMarks();
            return;
        }
        var marks = CraftRoom.marks(feet, mobs.bodies(), mobs.nearby(),
                settings.get(CRAFT_NAMES), settings.get(CRAFT_HEALTH));
        var keys = new HashSet<CraftRoom.Key>();
        for (var mark : marks) keys.add(mark.key());
        if (lastCount != marks.size()) {
            lastCount = marks.size();
            marked.set((long) lastCount);
        }
        if (keys.equals(drawn)) return;
        drawn = keys;
        var next = new ArrayList<Shape>();
        for (var mark : marks) mark.draw(next);
        shapes.set(next);
    }
}
