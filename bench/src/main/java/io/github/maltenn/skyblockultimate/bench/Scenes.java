package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Play the recordings do not hold: a full inventory, its slots on screen, Diana's event and the Rift. Every text is made
 * up or an example from the pattern catalogue. Each kind of work has its own name, so {@link Budget} limits it apart
 * from the recordings. {@link AreaScenes} plays menus, fights and harvests after them.
 *
 * <p>The first {@value #SETTLE} steps of a scene are not counted: they hold what happens once, such as learning an item.
 */
final class Scenes {
    /** All who read the item in the hand together; each feature is listed too ({@link Bench#shares}). */
    static final Id HELD = Id.of("skyblock.held_item");
    static final int STEPS = 180;
    static final int SETTLE = 36;
    private static final int SLOTS = 36;
    private static final int LORE = 17;
    private static final long MILLIS_PER_TICK = 50;
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";

    /** Kinds of items features look at, and plain ones. */
    private static final String[] IDS = {"HYPERION", "DAEDALUS_AXE", "ANCESTRAL_SPADE", "CROWN_OF_AVARICE",
            "PERSONAL_COMPACTOR_7000", "PET", "ENCHANTED_BOOK", "MYTHOS_CLOAK", "TURBOMAX_VACUUM", "THEORETICAL_HOE_WHEAT_3",
            "ENCHANTED_DIAMOND", "GRIFFIN_FEATHER", "ENCHANTED_GOLD", "ROTTEN_FLESH", "COBBLESTONE", "SUPERBOOM_TNT"};

    final ReplayHarness game;
    private final Painter painter;
    private final Map<String, Bench.Cost> table;
    private final HudSpace space;
    final long[] millis;
    private final SkyblockItem[] slots = new SkyblockItem[SLOTS];
    private final ValuePublisher<SkyblockItem> held;
    Vec3 feet = new Vec3(.5, 70, .5);
    /** The block under the crosshair, or {@code null}. */
    TargetBlock target;
    boolean counted;
    /** Hears of every drawn frame by its scene's name, and then the player has added no card. For {@link CardCount}. */
    static Consumer<String> watcher;

    /** Whether the scenes run to be measured: then everything in them must be on. */
    static boolean measures() {
        return watcher == null;
    }

    private Scenes(ReplayHarness game, long[] millis, Painter painter, Map<String, Bench.Cost> table) {
        this.game = game;
        this.millis = millis;
        this.painter = painter;
        this.table = table;
        space = HudSpace.of(960, 540, 2, game.hud().layout());
        held = game.session().values().publish(SkyblockValues.HELD_ITEM);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() {
                return true;
            }

            @Override public Optional<Vec3> feet() {
                return Optional.of(feet);
            }

            @Override public Optional<Look> look() {
                return Optional.of(new Look(0, 0));
            }

            @Override public boolean targetAvailable() {
                return target != null;
            }

            @Override public Optional<TargetBlock> target() {
                return Optional.ofNullable(target);
            }
        });
        game.services().setParticles(new Particles() {
            @Override public boolean available() {
                return true;
            }

            @Override public boolean sentAvailable() {
                return true;
            }

            @Override public Subscription watch(Set<String> types) {
                return () -> { };
            }

            @Override public Subscription watchSent(Set<String> types) {
                return () -> { };
            }
        });
        for (String id : IDS) {
            game.prices().bazaar(id, 1_200, 1_000).lowestBin(id, 1_500_000);
        }
        // Cards the player has to add himself cost as much as the others once he did.
        if (watcher == null) {
            game.showEveryCard();
        }
    }

    /** Plays every scene once in {@code game}, whose clock reads {@code millis}. */
    static void play(ReplayHarness game, long[] millis, Painter painter, Map<String, Bench.Cost> table) {
        var scenes = new Scenes(game, millis, painter, table);
        scenes.inventory();
        scenes.diana();
        scenes.rift();
        new AreaScenes(scenes).play();
    }

    /**
     * Plays what holds for whole groups of features: every guide along the ground, what a player adds
     * himself, moments of one room or season, every island and every line of chat.
     */
    static void tour(ReplayHarness game, long[] millis, Painter painter, Map<String, Bench.Cost> table) {
        var scenes = new Scenes(game, millis, painter, table);
        AreaScenes.nameObservers(game);
        // Before the first feature starts, as in the game.
        game.services().textRewrites().account(new UUID(0, 1));
        // The chat of the tour ends hunts for good, so the guides come first.
        new GuideScenes(scenes).play();
        new PlayScenes(scenes).play();
        new MomentScenes(scenes).play();
        new TourScenes(scenes).play();
    }

    private void inventory() {
        join("mini1A", "hub", "Village");
        fill();
        for (int step = 0; step < STEPS; step++) {
            counted = step >= SETTLE;
            changeOne(step, "inventory change");
            tick("");
            work("player slots", () -> drawPlayerSlots(Optional.empty()));
            work("player slots unchanged", () -> drawPlayerSlots(Optional.empty()));
        }
        counted = false;
        accept("", new Facts.MenuOpened(7, GameText.of("Create BIN Auction"), 54));
        for (int step = 0; step < STEPS; step++) {
            counted = step >= SETTLE;
            // The server repaints a menu for every countdown in it, and an open menu holds inventory news back.
            accept("", new Facts.MenuContents(7, List.of(new SlotItem(13, "minecraft:clock", null, 1,
                    GameText.of("Duration"), List.of(GameText.of("Ends in " + (STEPS - step) + "s"))))));
            slots[step % SLOTS] = item(step % SLOTS, step + 1_000);
            tick("");
            var menu = game.kernel().services().get(SkyblockState.class).menu();
            work("player slots, menu", () -> drawPlayerSlots(menu));
            work("player slots, menu unchanged", () -> drawPlayerSlots(menu));
        }
        counted = false;
        accept("", new Facts.MenuClosed(7));
    }

    private void diana() {
        Instant now = Instant.ofEpochMilli(millis[0]);
        var term = Election.Term.at(now);
        var mayor = new Election.Snapshot("Diana", "diana", List.of(new Election.Perk("Mythological Ritual", "")),
                Optional.empty(), term.year(), now, List.of(), term.open(now));
        work("", () -> game.election(Optional.of(mayor)));
        join("mini2B", "hub", "Wilderness");
        say("", "You summoned your Griffin!");
        SkyblockItem spade = item(2, 0);
        SkyblockItem blade = item(1, 0);
        hold("", spade);
        fill();
        for (int step = 0; step < STEPS; step++) {
            counted = step >= SETTLE;
            feet = new Vec3(step % 40 + .5, 70, .5);
            changeOne(step, "diana inventory");
            tick("diana tick");
            accept("diana mobs", creature(step));
            if (step % 3 == 0) {
                hold("diana held item", step % 6 == 0 ? blade : spade);
            }
            if (step % 6 == 0) {
                Vec3 burrow = feet.add(12, 0, step % 5 * 4);
                String kind = step % 12 == 0 ? "minecraft:enchanted_hit" : "minecraft:dripping_lava";
                work("diana burrow", () -> burrow(burrow, kind));
            }
            if (step % 9 == 0) {
                Vec3 target = feet.add(60, 0, step % 7 * 5);
                work("diana spade", () -> cast(spade, target));
            }
            if (step % 4 == 0) {
                say("diana chat", step % 8 == 0 ? "You dug out a Griffin Burrow! (" + (step / 8 % 4 + 1) + "/4)"
                        : "Look out! You dug out a " + (step % 16 == 4 ? "Minos Hunter" : "Gaia Construct") + "!");
            }
            if (step % 9 == 4) {
                post("diana prices", new PricesUpdated(PricesUpdated.Source.BAZAAR));
            }
            frame("diana frame");
        }
        counted = false;
        if (measures() && game.session().values().get(Id.of("diana.burrows_known")).isEmpty()) {
            throw new IllegalStateException("Diana's event is not on: the scene measures nothing");
        }
    }

    private void rift() {
        join("mini3C", "rift", "West Village");
        hold("", item(8, 0));
        fill();
        for (int step = 0; step < STEPS; step++) {
            counted = step >= SETTLE;
            feet = new Vec3(step % 20 + .5, 64, .5);
            changeOne(step, "rift inventory");
            tick("rift tick");
            accept("rift mobs", riftMobs(step));
            int left = 900 - step;
            accept("rift time", new Facts.Chat(GameText.of("1,000/1,000\uE010     " + left / 60 + "m"
                    + left % 60 + "s\uE020 Left     22/100\uE003"), true));
            if (step % 4 == 0) {
                accept("rift sidebar", sidebar("ф West Village", String.format(Locale.ROOT, "Motes: %,d", 137_242 + step)));
            }
            if (step % 8 == 0) {
                say("rift chat", step % 16 == 0 ? "You vacuumed a Silverfish!" : "ORB! Picked up +10 Motes!");
            }
            frame("rift frame");
        }
        counted = false;
    }

    /** One new world: the clock, the place and the profile. None of it is counted. */
    void join(String server, String mode, String area) {
        work("", () -> game.warp(server, mode, "Apple", PROFILE));
        accept("", sidebar("⏣ " + area, "Purse: 1,234,567"));
        for (int i = 0; i < 40; i++) {
            tick("");
        }
    }

    void fill() {
        for (int slot = 0; slot < SLOTS; slot++) {
            slots[slot] = item(slot, 0);
        }
        post("", snapshot());
    }

    /** One stack becomes another one, as a counter or a pickup does. The other stacks stay the same objects. */
    void changeOne(int step, String name) {
        int slot = step % SLOTS;
        slots[slot] = item(slot, step + 1);
        var snapshot = snapshot();
        var gained = new ItemGained(slots[slot].id(), slots[slot].id(), slots[slot].name(), 1);
        work(name, () -> {
            game.kernel().events().post(snapshot);
            game.kernel().events().post(gained);
        });
    }

    private InventorySnapshot snapshot() {
        Map<Integer, SkyblockItem> items = new HashMap<>();
        for (int slot = 0; slot < SLOTS; slot++) {
            items.put(slot, slots[slot]);
        }
        return new InventorySnapshot(items);
    }

    /** A stack with {@value #LORE} lore lines; {@code version} changes its counter, one line and the size of a pile. */
    static SkyblockItem item(int slot, int version) {
        String id = IDS[slot % IDS.length];
        boolean gear = slot % IDS.length < 10;
        List<String> lore = new ArrayList<>();
        lore.add("Gear Score: " + (500 + slot));
        lore.add("Damage: +" + (100 + slot));
        lore.add("Strength: +" + (50 + slot));
        lore.add("Magic Find: +2");
        lore.add("");
        lore.add("Ability: Made Up Smash RIGHT CLICK");
        lore.add("Hits everything in front of you and");
        lore.add("grants +5\uE01A Magic Find on \uE07E");
        lore.add("Mythological mobs for a while.");
        lore.add("Mana Cost: 300");
        lore.add("Cooldown: 3s");
        lore.add("");
        lore.add("Coins Consumed: " + (1_000 + version));
        lore.add("\uE07E Mythological Bestiary Tiers: 129");
        lore.add("");
        lore.add("This item can be reforged!");
        lore.add(gear ? "LEGENDARY SWORD" : "RARE");
        if (lore.size() != LORE) {
            throw new AssertionError(lore.size());
        }
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        if (gear) {
            data.put("uuid", "00000000-0000-0000-0000-0000000001" + (10 + slot));
            data.put("modifier", "heroic");
            data.put("enchantments", Map.of("looting", 5, "sharpness", 6));
            data.put("collected_coins", 1_000L + version);
        }
        if (id.equals("PET")) {
            data.put("petInfo", "{\"type\":\"GRIFFIN\",\"active\":true,\"exp\":25353230.0,\"tier\":\"LEGENDARY\"}");
        }
        String name = id.equals("PET") ? "[Lvl 100] Griffin" : id.equals("ANCESTRAL_SPADE") ? "Ancestral Spade"
                : "Made Up " + id.toLowerCase(Locale.ROOT).replace('_', ' ');
        return ItemReader.read(data, name, lore, gear ? 1 : 1 + version % 64).orElseThrow();
    }

    /** What {@code ItemHooks.drawSlots} asks for the player's own slots. */
    private void drawPlayerSlots(Optional<Menu> menu) {
        SlotOverlayRegistry overlays = game.services().slotOverlays();
        for (int slot = 0; slot < SLOTS; slot++) {
            var item = Optional.of(slots[slot]);
            if (overlays.playerSlotDecoration(slot, item, SlotSurface.INVENTORY).isEmpty()) {
                overlays.decoration(slots[slot], menu);
            }
            if (menu.isPresent()) {
                overlays.playerSlotTint(slot, slots[slot], menu.get());
            }
        }
    }

    void hold(String name, SkyblockItem item) {
        work(name, () -> take(item));
    }

    /** The item comes into the hand, or changes there. */
    void take(SkyblockItem item) {
        Id before = CostMeter.enter(HELD);
        try {
            held.set(item);
        } finally {
            CostMeter.leave(before);
        }
    }

    static Facts.Scoreboard sidebar(String area, String money) {
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" Late Winter 12th"),
                GameText.of(" 6:30pm ☽"), GameText.of(" " + area), GameText.of(""), GameText.of(money),
                GameText.of("Bits: 1,200"), GameText.of(""), GameText.of("www.hypixel.net")));
    }

    private Facts.Entities creature(int step) {
        List<SeenEntity> seen = lobby(step);
        double x = feet.x() + 4;
        seen.add(new SeenEntity(500, SeenEntity.MOB, null, x, 70, 3, .6, 1.95));
        seen.add(new SeenEntity(501, SeenEntity.NAME_TAG, "[Lv280] ✿ King Minos " + (1_000 - step) + "M/1B❤",
                x, 72.2, 3, 0, 0));
        return new Facts.Entities("Player", feet.x(), feet.y(), feet.z(), seen);
    }

    private Facts.Entities riftMobs(int step) {
        List<SeenEntity> seen = lobby(step);
        seen.add(new SeenEntity(600, SeenEntity.BODY, "minecraft:player", 6, 64, 4, .6, 1.8, "npc", 1L + step, 5., 20.));
        seen.add(new SeenEntity(600, SeenEntity.NPC_NAME, "Shy", 6, 64, 4, 0, 0));
        seen.add(new SeenEntity(601, SeenEntity.NAME_TAG, step % 30 < 5 ? "Look away!" : "Shy", 6, 66, 4, 0, 0));
        seen.add(new SeenEntity(602, SeenEntity.BODY, "minecraft:silverfish", 3, 64, 2, .4, .3));
        return new Facts.Entities("Player", feet.x(), feet.y(), feet.z(), seen);
    }

    /** Twenty walking mobs with name tags, some of which lose health. */
    private static List<SeenEntity> lobby(int step) {
        List<SeenEntity> seen = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            double x = i % 5 * 3 + Math.sin((step + i) / 5.0);
            seen.add(new SeenEntity(100 + i, SeenEntity.MOB, "Zombie", x, 70, 8 + i / 5 * 3, .6, 1.95));
            seen.add(new SeenEntity(200 + i, SeenEntity.NAME_TAG, "[Lv15] Zombie " + (100 + (step / 5 + i) % 100)
                    + "/200❤", x, 72, 8 + i / 5 * 3, 0, 0));
        }
        return seen;
    }

    /** Two puffs half a second apart, which is what a marker needs. */
    private void burrow(Vec3 at, String kind) {
        for (int puff = 0; puff < 2; puff++) {
            for (int i = -2; i <= 2; i++) {
                Vec3 position = at.add(i * .18, .1, 0);
                game.kernel().events().post(new ParticleSeen("minecraft:enchant", position, millis[0] + puff * 500L));
                game.kernel().events().post(new ParticleSeen(kind, position, millis[0] + puff * 500L));
            }
        }
    }

    /** One use of the spade and the first points of its trail, on the game's curve towards {@code target}. */
    private void cast(SkyblockItem spade, Vec3 target) {
        Vec3 eye = feet.add(0, 1.62, 0);
        game.kernel().events().post(new ItemUsed(spade, eye, new Vec3(1, 0, 0), millis[0]));
        Vec3 from = eye.add(1, 0, 0);
        for (int i = 0; i < 4; i++) {
            double t = i / (from.distanceTo(target) / 1.8875);
            double lift = 3 * t * (1 - t);
            double along = t * t * (3 - 2 * t);
            Vec3 point = from.add(lift * (1 - t) * 4 + along * (target.x() - from.x()),
                    3 * lift + along * (target.y() - from.y()), along * (target.z() - from.z()));
            game.kernel().events().post(new ParticleSent("minecraft:dripping_lava", point, new Vec3(0, 0, 0), 2, -.5f,
                    false, millis[0] + (i + 1) * 100L));
        }
    }

    void tick(String name) {
        millis[0] += MILLIS_PER_TICK;
        work(name, () -> game.ticks(1));
    }

    void frame(String name) {
        work(name, () -> game.hud().frame(painter, space, Map.of(), null));
        if (watcher != null) {
            watcher.accept(name);
        }
    }

    void say(String name, String line) {
        accept(name, new Facts.Chat(GameText.of(line), false));
    }

    void accept(String name, Fact fact) {
        work(name, () -> game.accept(fact));
    }

    void post(String name, Event event) {
        work(name, () -> game.kernel().events().post(event));
    }

    /** Work without a name, and the first steps of a scene, go to a table nobody reads. */
    void work(String name, Runnable work) {
        Bench.measure(counted && !name.isEmpty() ? table : new TreeMap<>(),
                counted && !name.isEmpty() ? name : "not counted", work);
    }
}
