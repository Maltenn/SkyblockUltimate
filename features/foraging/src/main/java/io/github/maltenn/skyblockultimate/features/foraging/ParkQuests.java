package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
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
    private Marker shown;
    private NameTag sighting;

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
        context.own(() -> { if (demand != null) demand.close(); });
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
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
                .placement(Placement.below(Id.of("foraging.wood_rate"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, ParkQuestCard.preview()).build()));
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
        if (book.open() == null || !settings.get(HUD)) card.clear();
        else card.set(new ParkQuestCard(book.open(), book.completed(), total, estimated, guidance));
    }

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
        if (book.open() != null) mark();
    }

    private record Marker(Vec3 point, String text, boolean learned) {}

    private void mark() {
        var q = book.open();
        if (q == null || !settings.get(MARKER) || !island.equals(q.index() == 1 ? "hub" : "the_park")) {
            replace(null);
            return;
        }
        var player = mobs.player().orElse(null);
        NameTag nearest = null;
        for (var tag : tags) {
            String text = tag.text().strip();
            if (text.contains("[") || text.contains("Lv") || text.contains("❤") || !q.givers().contains(text)) continue;
            if (nearest == null || player != null && tag.position().distanceTo(player) < nearest.position().distanceTo(player)) {
                nearest = tag;
            }
        }
        if (nearest != null) {
            String giver = nearest.text().strip();
            if (!nearest.equals(sighting)) {
                book.learn(giver, nearest.position());
                saveSpots();
                sighting = nearest;
            }
            replace(player != null && nearest.position().distanceTo(player) <= 6 ? null :
                    new Marker(nearest.position(), giver + " · " + q.name(), false));
        } else {
            sighting = null;
            replace(book.nearest(q, player).map(s -> new Marker(s.position(), s.npc() + " (seen here)", true))
                    .orElse(null));
        }
    }

    private void replace(Marker target) {
        if (Objects.equals(shown, target)) return;
        shown = target;
        if (target == null) {
            shapes.set(List.of());
            return;
        }
        int accent = 0xFF7AA2F7;
        var label = new Shape.Label(target.point.add(0, .6, 0), target.text, accent, true, true);
        shapes.set(target.learned ? List.of(new Shape.Beam(target.point, accent), label) : List.of(label));
    }
}
