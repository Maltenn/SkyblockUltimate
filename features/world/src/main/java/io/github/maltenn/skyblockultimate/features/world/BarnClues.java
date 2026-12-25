package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "world.barn_clues", islands = {"farming_islands", "farming_1"})
public final class BarnClues implements Feature {
    private static final String PREFIX = "world.barn_clues.";
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> TREASURE = Setting.toggle(PREFIX + "treasure", true);
    public static final Setting<Boolean> MARKER = Setting.toggle(PREFIX + "marker", true);
    public static final Setting<Boolean> ARRIVE_LINE = Setting.toggle(PREFIX + "arrive_line", true).onlyIf(TREASURE);
    public static final Setting<Boolean> HIKER = Setting.toggle(PREFIX + "hiker", true);

    static final ValueKey<String> PLACE = ValueKey.of("world.treasure_place", String.class);
    static final ValueKey<String> TARGET = ValueKey.of("world.treasure_target", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.treasure_distance", Long.class);
    static final ValueKey<String> FOOD = ValueKey.of("world.hiker_food", String.class);
    static final ValueKey<Boolean> CARRIED = ValueKey.of("world.hiker_carried", Boolean.class);
    static final Id HINT = Id.of("world.treasure_hint");
    static final Id ARRIVED = Id.of("world.treasure_arrived");
    static final Id WANTS = Id.of("world.hiker_wants");
    private static final int COLOR = 0xff55aaff;
    /** The places are not checked live, so a chest beside the marker is the one too. */
    private static final double CHEST_NEAR = 3;

    private final TreasureHints table;
    /** The food is bought elsewhere, and a chest can wait for a trip: both outlive a warp. */
    private static final Kept<BarnBook> KEPT = new Kept<>(BarnBook::new);
    private BarnBook book;
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private InventoryQuery inventory;
    private PlayerPosition player;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private Subscription marker, treasureTimer, foodTimer;
    private ValuePublisher<String> place, target, food;
    private ValuePublisher<Long> distance;
    private ValuePublisher<Boolean> carried;
    private ValuePublisher<BarnCard> card;

    public BarnClues() {
        this(TreasureHints.BUNDLED);
    }

    BarnClues(TreasureHints table) {
        this.table = table;
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        inventory = context.service(InventoryQuery.class);
        player = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        place = context.own(values.publish(PLACE));
        target = context.own(values.publish(TARGET));
        distance = context.own(values.publish(DISTANCE));
        food = context.own(values.publish(FOOD));
        carried = context.own(values.publish(CARRIED));
        card = context.own(values.publish(BarnCard.KEY));
        context.own(context.service(Hud.class).add(BarnCard.widget()));
        context.own(this::stopTasks);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), BarnPatterns.HINT, match -> {
            if (here() && settings.get(TREASURE)) treasure(match.group("hint"));
        }));
        context.own(chat.on(context.featureId(), BarnPatterns.WANT, match -> {
            if (here() && settings.get(HIKER)) request(match.group("food"), match.group("kind").startsWith("I asked"));
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> resume()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            var next = KEPT.of(values);
            if (next == book) return;
            withdraw();
            book = next;
            resume();
        }));
        context.own(settings.onChange(MARKER, ignored -> draw()));
        context.own(settings.onChange(CARD, ignored -> show()));
        context.own(settings.onChange(TREASURE, on -> {
            if (!on) clearTreasure();
        }));
        context.own(settings.onChange(HIKER, on -> {
            if (!on) clearRequest();
        }));
        context.on(BlockUsed.class, event -> {
            if (opened(event)) clearTreasure();
        });
        book = KEPT.open(context);
        resume();
    }

    /** Shows again what was asked before the warp, without saying it again. */
    private void resume() {
        withdraw();
        if (!here()) return;
        if (book.hint != null) {
            if (!settings.get(TREASURE) || book.expired(clock.instant())) book.clearTreasure();
            else follow();
        }
        if (book.request != null) {
            if (!settings.get(HIKER) || book.requestExpired(clock.instant())) book.clearRequest();
            else await();
        }
        show();
    }

    private boolean here() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("farming_islands");
    }

    private void treasure(String text) {
        var hint = table.find(text).orElse(null);
        if (!book.treasure(hint, clock.instant())) {
            show();
            return;
        }
        follow();
        boolean known = hint.position().isPresent();
        if (!known) show();
        triggers.fire(HINT, Map.of("place", hint.place(), "known", known));
        if (known) track(true);
    }

    /** The chest itself is the end of the hunt: a right click on it at the place the riddle names. */
    private boolean opened(BlockUsed event) {
        if (book.hint == null || !event.block().endsWith("chest") || !here()) return false;
        var at = book.hint.position().orElse(null);
        return at != null && event.position().distanceTo(new Vec3(at.x(), at.y(), at.z())) <= CHEST_NEAR;
    }

    private void follow() {
        var hint = book.hint;
        if (treasureTimer != null) treasureTimer.close();
        place.set(hint.place());
        if (hint.position().isEmpty()) distance.clear();
        hint.position().ifPresentOrElse(p -> target.set(p.x() + " " + p.y() + " " + p.z()), target::clear);
        draw();
        treasureTimer = context.scheduler().every(hint.position().isPresent() ? 10 : 20, () -> track(false));
    }

    private void track(boolean initial) {
        var now = clock.instant();
        if (book.expired(now)) {
            clearTreasure();
            return;
        }
        if (book.hint == null || book.hint.position().isEmpty()) return;
        Long previous = book.distance;
        boolean arrived = book.approach(player.feet(), now);
        if (initial || !Objects.equals(previous, book.distance)) {
            if (book.distance == null) distance.clear();
            else distance.set(book.distance);
            show();
        }
        if (arrived) {
            String name = book.hint.place();
            if (settings.get(ARRIVE_LINE)) context.service(Alerts.class).line("Treasure around here · " + name, 3);
            triggers.fire(ARRIVED, Map.of("place", name));
        }
    }

    private void draw() {
        if (marker != null) marker.close();
        marker = null;
        if (!settings.get(MARKER) || book.hint == null || book.hint.position().isEmpty()) {
            shapes.set(List.of());
            return;
        }
        var p = book.hint.position().get();
        var point = new Waypoint("Treasure", p.x(), p.y(), p.z(), COLOR);
        marker = context.service(Waypoints.class)
                .temporary(values.get(SkyblockValues.ISLAND).orElse("farming_1"), point);
        shapes.set(List.of(new Shape.Beam(point.center(), COLOR),
                new Shape.Label(point.center().add(0, 1.5, 0), book.hint.place(), COLOR, true, true),
                new Shape.Outline(Box.block(p.x(), p.y(), p.z()), COLOR, false, false)));
    }

    private void request(String description, boolean reminder) {
        var wanted = HikerFood.find(description);
        if (!book.ask(wanted, reminder, player.feet(), clock.instant(),
                wanted != null && inventory.contains(wanted::matches))) {
            show();
            return;
        }
        await();
        show();
        triggers.fire(WANTS, Map.of("food", wanted.item, "reminder", reminder, "carried", book.carried));
    }

    private void await() {
        if (foodTimer != null) foodTimer.close();
        food.set(book.request.food().item);
        carried.set(book.carried);
        foodTimer = context.scheduler().every(20, this::checkFood);
    }

    private void checkFood() {
        if (book.requestExpired(clock.instant())) {
            clearRequest();
            return;
        }
        boolean available = inventory.contains(book.request.food()::matches);
        if (available == book.carried) return;
        book.inventory(available, player.feet());
        if (book.request == null) clearRequest();
        else {
            carried.set(available);
            show();
        }
    }

    private void clearRequest() {
        if (foodTimer != null) foodTimer.close();
        foodTimer = null;
        book.clearRequest();
        food.clear();
        carried.clear();
        show();
    }

    private void clearTreasure() {
        if (treasureTimer != null) treasureTimer.close();
        treasureTimer = null;
        book.clearTreasure();
        place.clear();
        target.clear();
        distance.clear();
        draw();
        show();
    }

    private void stopTasks() {
        if (marker != null) marker.close();
        if (treasureTimer != null) treasureTimer.close();
        if (foodTimer != null) foodTimer.close();
        marker = treasureTimer = foodTimer = null;
    }

    private void withdraw() {
        stopTasks();
        shapes.set(List.of());
        place.clear();
        target.clear();
        distance.clear();
        food.clear();
        carried.clear();
        card.clear();
    }

    private void show() {
        var hint = book.hint;
        if (!settings.get(CARD) || (hint == null && book.request == null)) {
            card.clear();
            return;
        }
        card.set(new BarnCard(hint == null ? null : hint.place(), hint == null ? null : hint.text(),
                hint != null && hint.position().isPresent(), book.distance,
                book.request == null ? null : book.request.food(), book.carried, book.unknownHints, book.unknownRequests));
    }
}
