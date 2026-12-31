package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "foraging.quests", islands = {"hub", "the_park", "foraging_1"})
public final class ParkQuests implements Feature {
    private static final String ID = "foraging.quests";
    private static final String PREFIX = "foraging.quest_";
    private static final int ACCENT = 0xFF7AA2F7;
    /** Reads of the name tags, five a second, before a place counts as empty. */
    private static final int LOOKS = 10;
    private static final Kept<Set<String>> EMPTY = new Kept<>(HashSet::new);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> MARKER = Setting.toggle(ID + ".marker", true);
    public static final Setting<Boolean> READY_LINE = Setting.toggle(ID + ".ready_line", true);
    public static final Setting<Boolean> COUNT_SACKS = Setting.toggle(ID + ".count_sacks", true);

    public static final ValueKey<String> NAME = ValueKey.of(PREFIX + "name", String.class);
    public static final ValueKey<Long> INDEX = ValueKey.of(PREFIX + "index", Long.class);
    public static final ValueKey<String> NPC = ValueKey.of(PREFIX + "npc", String.class);
    public static final ValueKey<String> AREA = ValueKey.of(PREFIX + "area", String.class);
    public static final ValueKey<String> ITEM = ValueKey.of(PREFIX + "item", String.class);
    public static final ValueKey<Long> HAVE = ValueKey.of(PREFIX + "have", Long.class);
    public static final ValueKey<Long> NEED = ValueKey.of(PREFIX + "need", Long.class);
    public static final ValueKey<Boolean> READY = ValueKey.of(PREFIX + "ready", Boolean.class);
    public static final ValueKey<String> OBJECTIVE = ValueKey.of(PREFIX + "objective", String.class);
    public static final ValueKey<Long> DONE_COUNT = ValueKey.of(PREFIX + "done_count", Long.class);
    static final ValueKey<ParkQuestCard> CARD = ValueKey.of(PREFIX + "card", ParkQuestCard.class);

    private Settings settings;
    private Values values;
    private SkyblockState state;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Mobs mobs;
    private Doing doing;
    private Subscription demand;
    private List<NameTag> tags = List.of();
    private WorldShapes.Handle shapes;
    private ValuePublisher<String> name, npc, area, item, objective;
    private ValuePublisher<Long> index, have, need, doneCount;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<ParkQuestCard> card;

    private String profile = "";
    private String island = "";
    private ParkQuestBook book = new ParkQuestBook();
    private InventorySnapshot inventory;
    private Long total;
    /** Logs in the inventory that {@link #total} counts. */
    private long held;
    private boolean estimated;
    private boolean sackKnown;
    private Optional<ParkQuestRead> guidance = Optional.empty();
    private final Map<Integer, Long> lastReady = new HashMap<>();
    private Map<Integer, String> gates = Map.of();
    private final Map<String, ParkQuestBook> pendingSpots = new HashMap<>();
    /** What the player saw of a giver, live or before: all that is marked while no way is known. */
    private Marker seen;
    private Goal goal;
    private Marker shown, beside;
    private PlayerPosition position;
    private WalkedPaths.Trail trail;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    /** Whether a way to the goal is known, which its mark depends on. */
    private boolean known;
    /** Where that way leads: another goal is asked for again. */
    private Vec3 asked;
    private WorldShapes.Handle path;
    private GuideLines.Line ground;
    /** Givers who were not at their bundled place, and the reads so far at the one looked at now. */
    private Set<String> empty = Set.of();
    private int looks;
    private NameTag sighting;
    private VisibleBlocks blocks;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        state = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        doing = context.service(Doing.class);
        blocks = context.service(VisibleBlocks.class);
        context.own(() -> { if (demand != null) demand.close(); });
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.ROUTE);
        position = context.service(PlayerPosition.class);
        trail = context.service(WalkedPaths.class).trail();
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.TASK, this::lead));
        EMPTY.open(context);
        name = context.own(values.publish(NAME));
        index = context.own(values.publish(INDEX));
        npc = context.own(values.publish(NPC));
        area = context.own(values.publish(AREA));
        item = context.own(values.publish(ITEM));
        have = context.own(values.publish(HAVE));
        need = context.own(values.publish(NEED));
        ready = context.own(values.publish(READY));
        objective = context.own(values.publish(OBJECTIVE));
        doneCount = context.own(values.publish(DONE_COUNT));
        card = context.own(values.publish(CARD));
        reload();
        if (demand != null) state.menu().ifPresent(menu -> {
            tasks(menu, false);
            refresh();
        });
        context.on(GameContextChanged.class, ignored -> reload());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reload()));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent() && profile.isEmpty()) {
                book = new ParkQuestBook();
                pendingSpots.clear();
            }
            reload();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), ParkQuestPatterns.GATE_CHAT,
                m -> ParkQuestChain.lookup(m.group("quest")).ifPresent(q -> gate(q, "chat"))));
        context.on(MobsUpdated.class, ignored -> scan());
        context.on(MenuChanged.class, event -> {
            if (demand != null) event.menu().ifPresent(menu -> tasks(menu, true));
        });
        context.on(SidebarChanged.class, event -> {
            if (book.open() != null) read(event.sidebar());
        });
        context.on(InventorySnapshot.class, next -> {
            boolean baseline = inventory == null;
            inventory = next;
            if (book.open() == null || !baseline && total != null && held(book.open()) == held) return;
            stock(!baseline);
        });
        context.own(values.observe(SackStock.STOCK, ignored -> {
            if (book.open() != null && settings.get(COUNT_SACKS)) stock(sackKnown);
        }));
        context.own(settings.onChange(COUNT_SACKS, ignored -> stock(false)));
        context.own(settings.onChange(HUD, ignored -> display()));
        context.own(settings.onChange(MARKER, ignored -> mark()));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("hud.foraging.quests")
                .placement(Placement.below(Id.of("foraging.wood_rate"), 4)).takesTurns("foraging.lasso", -20)
                // No standing card: it shows when something about the quest changes, the line leads meanwhile.
                .show(Show.WHEN_ACTIVE).activity(CARD)
                .content(v -> v.get(CARD).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, ParkQuestCard.preview()).build()));
        context.scheduler().every(10, this::lead);
    }

    private void reload() {
        String next = values.get(SkyblockValues.PROFILE_ID).orElse("");
        String location = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        // The editor may activate every feature. Never request mobs outside these islands.
        boolean scoped = location.equals("hub") || location.equals("the_park");
        if (scoped && demand == null) demand = mobs.need();
        if (!scoped && demand != null) {
            demand.close();
            demand = null;
        }
        if (!profile.equals(next) || !island.equals(location)) loadBook(next, location);
        inventory = null;
        gates = Map.of();
        empty = EMPTY.of(values);
        looks = 0;
        sighting = null;
        tags = List.of();
        refresh();
    }

    private void loadBook(String next, String location) {
        // The tracker still belongs to the last known profile until the UUID arrives.
        ParkQuestBook pending = profile.isEmpty() ? book : null;
        if (pending != null && pending.hasSpots()) pendingSpots.put(island, pending);
        if (!profile.equals(next)) lastReady.clear();
        profile = next;
        island = location;
        if (demand == null) {
            pendingSpots.clear();
            book = new ParkQuestBook();
            return;
        }
        if (profile.isEmpty()) {
            book = new ParkQuestBook();
            if (pendingSpots.containsKey(island)) book.mergeSpots(pendingSpots.get(island));
        } else {
            for (var spot : pendingSpots.entrySet()) {
                String key = "spots." + spot.getKey();
                var saved = ParkQuestBook.decode("", tracker.label(key).orElse(""));
                saved.mergeSpots(spot.getValue());
                tracker.setLabel(key, saved.sightings());
            }
            pendingSpots.clear();
            book = ParkQuestBook.decode(tracker.label("profile." + profile).orElse(""),
                    tracker.label("spots." + island).orElse(""));
        }
        if (pending != null) {
            book.applyPending(pending);
            save();
        }
    }

    private void save() {
        if (!profile.isEmpty()) {
            String key = "profile." + profile;
            String encoded = book.encode();
            if (!tracker.label(key).orElse("1:0:0").equals(encoded)) tracker.setLabel(key, encoded);
        }
    }

    private void saveSpots() {
        if (!profile.isEmpty()) tracker.setLabel("spots." + island, book.sightings());
    }

    private void gate(ParkQuestChain q, String source) {
        if (demand == null || book.done(q)) return;
        doing.did(Activity.QUESTS, Doing.SURE);
        var old = book.open();
        if (book.gate(q)) {
            save();
            refresh();
            if (old != null && book.done(old)) finished(old);
        }
        triggers.fire(Id.of(PREFIX + "gate"), Map.of("quest", q.name(), "index", (long) q.index(), "source", source));
    }

    private void finished(ParkQuestChain q) {
        triggers.fire(Id.of(PREFIX + "done"), Map.of("quest", q.name(), "index", (long) q.index()));
    }

    private void tasks(Menu menu, boolean live) {
        boolean questMenu = menu.title().toLowerCase(Locale.ROOT).contains("quest");
        var old = book.open();
        boolean changed = false;
        for (var stack : menu.items()) {
            if (!questMenu && !stack.name().equals("Complete Objectives")) continue;
            for (String line : stack.lore()) {
                boolean done = line.contains("✔");
                if (!done && !line.contains("✖")) continue;
                var match = (done ? ParkQuestPatterns.TASK_DONE : ParkQuestPatterns.TASK_OPEN).compiled().matcher(line);
                if (match.matches()) {
                    var q = ParkQuestChain.lookup(match.group("quest"));
                    if (q.isPresent()) changed |= book.task(q.get(), done);
                }
            }
        }
        if (!changed) return;
        save();
        if (!live) return;
        doing.did(Activity.QUESTS, Doing.SURE);
        if (old == book.open()) {
            if (old != null) {
                publishDone();
                display();
            }
        } else refresh();
        if (old != null && book.done(old)) finished(old);
    }

    private void publishDone() {
        int count = book.completed().size();
        if (count == 0) doneCount.clear();
        else doneCount.set((long) count);
    }

    private void refresh() {
        var q = book.open();
        if (q == null) {
            name.clear();
            index.clear();
            area.clear();
            npc.clear();
            doneCount.clear();
            guidance = Optional.empty();
            objective.clear();
        } else {
            name.set(q.name());
            index.set((long) q.index());
            area.set(q.area());
            npc.set(q.npc());
            publishDone();
            guidance = ParkQuestRead.read(state.sidebar(), values.get(SkyblockValues.OBJECTIVE), q);
            guidance.map(ParkQuestRead::text).ifPresentOrElse(objective::set, objective::clear);
        }
        stock(false);
        mark();
    }

    private void read(Sidebar sidebar) {
        var next = ParkQuestRead.read(sidebar, values.get(SkyblockValues.OBJECTIVE), book.open());
        if (next.equals(guidance)) return;
        guidance = next;
        guidance.map(ParkQuestRead::text).ifPresentOrElse(objective::set, objective::clear);
        display();
        mark();
    }

    private long held(ParkQuestChain q) {
        long held = 0;
        for (int slot = 0; slot < 36; slot++) {
            var stack = inventory.slots().get(slot);
            if (stack != null && q.woodId().equals(stack.id())) held += stack.count();
        }
        return held;
    }

    private void stock(boolean live) {
        var q = book.open();
        Long previous = total;
        total = null;
        estimated = false;
        sackKnown = false;
        if (q == null || q.asks().isEmpty()) {
            item.clear();
            need.clear();
        } else {
            long target = q.asks().getAsLong();
            item.set(q.item());
            need.set(target);
            var entry = settings.get(COUNT_SACKS) ? values.get(SackStock.STOCK)
                    .flatMap(s -> s.forItem(q.woodId()).or(() -> s.forName(q.wood() + " Log")
                            .or(() -> s.forName(q.item())).filter(e -> e.itemId().isEmpty())))
                    : Optional.<SackStock.Entry>empty();
            sackKnown = entry.isPresent();
            estimated = entry.isPresent() && !entry.get().exact();
            if (inventory != null) {
                held = held(q);
                total = entry.isPresent() ? held + entry.get().amount() : held;
                have.set(total);
                ready.set(total >= target);
                if (live && previous != null && previous < target && total >= target) announce(q, target);
            }
        }
        if (total == null) {
            have.clear();
            ready.clear();
        }
        display();
    }

    private void announce(ParkQuestChain q, long target) {
        long now = clock.millis();
        if (now - lastReady.getOrDefault(q.index(), now - 60_000) < 60_000) return;
        lastReady.put(q.index(), now);
        if (settings.get(READY_LINE)) alerts.line(target + " " + q.item() + " ready · back to " + q.npc(), 4);
        triggers.fire(Id.of(PREFIX + "ready"), Map.of("quest", q.name(), "item", q.item(),
                "have", total, "need", target));
    }

    private void display() {
        if (book.open() == null || !settings.get(HUD) || !onIsland(book.open())) card.clear();
        else card.set(new ParkQuestCard(book.open(), book.completed(), total, estimated, guidance));
    }

    /** The first quest is done in the Hub, the others in The Park. */
    private boolean onIsland(ParkQuestChain q) { return island.equals(q.index() == 1 ? "hub" : "the_park"); }

    private void scan() {
        if (demand == null) return;
        var player = mobs.player().orElse(null);
        tags = mobs.nameTags();
        Map<Integer, String> nearby = null;
        for (var tag : tags) {
            if (!tag.text().stripLeading().startsWith("Requires ") || player == null
                    || tag.position().distanceTo(player) > 16) continue;
            if (nearby == null) nearby = new HashMap<>();
            nearby.put(tag.id(), tag.text());
            if (tag.text().equals(gates.get(tag.id()))) continue;
            var match = ParkQuestPatterns.GATE_TAG.compiled().matcher(tag.text());
            if (match.matches()) ParkQuestChain.lookup(match.group("quest")).ifPresent(q -> gate(q, "tag"));
        }
        gates = nearby == null ? Map.of() : nearby;
        if (book.open() == null) return;
        mark();
        if (foundEmpty(player)) mark();
    }

    /** @param beam also a beam: the NPC itself is not in view */
    private record Marker(Vec3 point, String text, boolean beam) {}

    /**
     * Whose turn it is, and where.
     *
     * @param marker drawn once a way is known
     * @param end where the way leads
     * @param bundled a place that comes with the mod, not seen by the player
     */
    private record Goal(String giver, Marker marker, Vec3 end, boolean bundled) {}

    private void mark() {
        var q = book.open();
        if (q == null || !settings.get(MARKER) || !onIsland(q)) {
            seen = null;
            goal = null;
            ground.rest();
            lead();
            return;
        }
        var player = mobs.player().orElse(null);
        if (!q.first().equals(q.last()) && !book.met() && close(tagOf(q.first(), player), player)) {
            book.meet();
            save();
        }
        NameTag nearest = tagOf(null, player);
        if (nearest != null) {
            if (!nearest.equals(sighting) && player != null && blocks.clearTo(player, nearest.position())) {
                book.learn(nearest.text().strip(), nearest.position());
                saveSpots();
                sighting = nearest;
            }
            seen = close(nearest, player) ? null : live(nearest);
        } else {
            sighting = null;
            seen = book.nearest(q, player).map(ParkQuests::remembered).orElse(null);
        }
        goal = goal(turn(q), player);
        lead();
    }

    private static boolean close(NameTag tag, Vec3 player) {
        return tag != null && player != null && tag.position().distanceTo(player) <= 6;
    }

    /** The nearest tag of this giver of the open quest, or of any with null. */
    private NameTag tagOf(String giver, Vec3 player) {
        NameTag nearest = null;
        for (var tag : tags) {
            String text = tag.text().strip();
            if (!book.open().givers().contains(text) || giver != null && !ParkQuestChain.giver(text).equals(giver)) continue;
            if (nearest == null || player != null && tag.position().distanceTo(player) < nearest.position().distanceTo(player)) {
                nearest = tag;
            }
        }
        return nearest;
    }

    private Marker live(NameTag tag) {
        return new Marker(tag.position(), tag.text().strip() + " · " + book.open().name(), false);
    }

    private static Marker remembered(ParkQuestBook.Spot spot) {
        return new Marker(spot.position(), spot.npc() + " (seen here)", true);
    }

    /** The one the objective names, else the first until the player has been there or found the place empty. */
    private String turn(ParkQuestChain q) {
        if (q.first().equals(q.last())) return q.first();
        if (guidance.isPresent()) {
            String text = guidance.get().text().toLowerCase(Locale.ROOT);
            for (String name : q.givers()) {
                if (text.contains(name.toLowerCase(Locale.ROOT))) return ParkQuestChain.giver(name);
            }
        }
        boolean gone = empty.contains(q.first()) && book.nearest(q.first(), null).isEmpty();
        return book.met() || gone ? q.last() : q.first();
    }

    /** What the player saw comes before the place that comes with the mod. Null when there or when nobody knows. */
    private Goal goal(String giver, Vec3 player) {
        NameTag tag = tagOf(giver, player);
        if (tag != null) return close(tag, player) ? null : new Goal(giver, live(tag), tag.position(), false);
        var spot = book.nearest(giver, player);
        if (spot.isPresent()) return new Goal(giver, remembered(spot.get()), spot.get().position(), false);
        if (empty.contains(giver)) return null;
        return ParkGivers.find(giver, island).map(place -> new Goal(giver,
                new Marker(place.feet().add(0, 2, 0), giver + " (should be here)", true), place.feet(), true)).orElse(null);
    }

    /** Whether the player has now stood at a bundled place long enough to know that the NPC is not there. */
    private boolean foundEmpty(Vec3 player) {
        if (goal == null || !goal.bundled || player == null || goal.end.distanceTo(player) > 5) {
            looks = 0;
            return false;
        }
        if (++looks < LOOKS) return false;
        looks = 0;
        return empty.add(goal.giver);
    }

    /** Also while the player stands still: ways load in the background. Without a way, only what was seen is marked. */
    private void lead() {
        Vec3 feet = goal != null && position.available() ? position.feet().orElse(null) : null;
        boolean waits = ground.waits();
        var next = WalkedPaths.Route.NONE;
        if (feet == null) known = false;
        else if (!waits || !known || !goal.end.equals(asked)) {
            // While another guide leads, this is only asked until the mark is settled.
            next = trail.to(feet, goal.end);
            known = !next.isEmpty();
            asked = goal.end;
        }
        if (waits) next = WalkedPaths.Route.NONE;
        else ground.lead(!next.isEmpty());
        if (next != way) {
            way = next;
            path.set(line(next, ACCENT));
        }
        if (!known) draw(seen, null);
        else draw(goal.marker, seen != null && !seen.beam && !seen.equals(goal.marker) ? seen : null);
    }

    /** From the player to a known way, faint where that stretch is unknown, and along it. */
    static List<Shape> line(WalkedPaths.Route way, int argb) {
        if (way.isEmpty()) return List.of();
        List<Shape> lines = new ArrayList<>(way.lines(argb, false));
        lines.addFirst(way.lead(argb, false));
        return lines;
    }

    private void draw(Marker first, Marker second) {
        if (Objects.equals(shown, first) && Objects.equals(beside, second)) return;
        shown = first;
        beside = second;
        List<Shape> marks = new ArrayList<>();
        for (Marker marker : Arrays.asList(first, second)) {
            if (marker == null) continue;
            if (marker.beam) marks.add(new Shape.Beam(marker.point, ACCENT));
            marks.add(new Shape.Label(marker.point.add(0, .6, 0), marker.text, ACCENT, true, true));
        }
        shapes.set(marks);
    }
}
