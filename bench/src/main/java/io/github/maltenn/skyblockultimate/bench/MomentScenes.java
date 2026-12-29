package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/**
 * Moments that only happen in one room, one fight or one season: terminals, dungeon puzzles, the last phases of floor 7,
 * a commission in the Dwarven Mines, a Mineshaft, a fishing hotspot with a flare beside it, Hoppity's Hunt, the ballista
 * of Kuudra's Hollow, a dragon, and the tooltips of an inventory.
 *
 * <p>Their features sleep on the {@link TourScenes tour}, so nothing knew what they cost. Each scene names a value
 * its feature publishes and fails when that value does not change.
 */
final class MomentScenes {
    /** Before a terminal and a puzzle in the name of its work. */
    static final String TERMINAL = "terminal ", PUZZLE = "puzzle ";
    static final List<String> TERMINALS = List.of("order", "colour", "starts with", "panes", "same colour");
    static final List<String> PUZZLES = List.of("ice fill", "ice path", "creeper", "boulder");
    private static final int STEPS = Scenes.SETTLE + 72;
    private static final String FLOOR = "The Catacombs (F7)";
    private static final String SOS = "texture:c0062cc98ebda72a6a4b89783adcef2815b483a01d73ea87b3df76072a89d13b";
    private static final String BUTTON = "minecraft:stone_button", LANTERN = "minecraft:sea_lantern";
    private static final long HOUR = 3_600_000;

    private final Scenes scenes;
    private final ReplayHarness game;
    private final AreaScenes areas;
    /** Changes what the player looks at. */
    private int seen;

    MomentScenes(Scenes scenes) {
        this.scenes = scenes;
        game = scenes.game;
        areas = new AreaScenes(scenes);
        game.services().setBlockChanges(new BlockChanges() {
            @Override
            public boolean available() {
                return true;
            }

            @Override
            public Subscription watch(Set<String> blocks) {
                return () -> { };
            }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override
            public boolean available() {
                return true;
            }

            @Override
            public Optional<TargetBlock> aimed(double raise, int reach) {
                return Optional.of(new TargetBlock("minecraft:stone", new Vec3(4 + seen / 3, 70, 3)));
            }

            @Override
            public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
                return Optional.of(new BlockCube(corner, IntStream.range(0, 40 + seen % 20).mapToObj(i -> new TargetBlock(
                        i % 7 == 0 ? "minecraft:gold_ore" : "minecraft:stone", corner.add(i % 5, i / 25, i / 5 % 5)))
                        .toList()));
            }
        });
    }

    void play() {
        terminals();
        puzzles();
        goldor();
        dragons();
        commission();
        shaft();
        hotspot();
        eggs();
        ballista();
        nest();
        hover();
    }

    private void terminals() {
        scenes.join("m30A", "dungeon", FLOOR);
        areas.menu(TERMINAL + "order", "Click in order!", "dungeon.terminal_order_next", 14,
                (i, version) -> pane(i, version % 2 == 1 ? "lime" : "red", i + 1));
        String[] colours = {"light_blue", "blue", "red", "orange", "yellow", "lime"};
        areas.menu(TERMINAL + "colour", "Select all the LIGHT BLUE items!", "dungeon.terminal_color_left", 28,
                (i, version) -> new SlotItem(slot(i), "minecraft:" + colours[i % 6] + (i % 2 == 0 ? "_wool" : "_carpet"),
                        null, 1, GameText.of("Something " + i), List.of(), version % 2 == 1));
        areas.menu(TERMINAL + "starts with", "What starts with: 'S'?", "dungeon.terminal_left", 28,
                (i, version) -> new SlotItem(slot(i), "minecraft:stone", null, 1,
                        GameText.of(i % 3 == 0 ? "Stone " + i : "Apple " + i), List.of(), version % 2 == 1));
        areas.menu(TERMINAL + "panes", "Correct all the panes!", "dungeon.terminal_lights_left", 25,
                (i, version) -> new SlotItem(2 + i % 5 + i / 5 * 9, "minecraft:" + ((i + version) % 2 == 0 ? "red" : "lime")
                        + "_stained_glass_pane", null, 1, GameText.of("Pane"), List.of()));
        areas.menu(TERMINAL + "same colour", "Change all to same color!", "dungeon.terminal_same_clicks", 9,
                (i, version) -> new SlotItem(12 + i % 3 + i / 3 * 9, "minecraft:" + List.of("red", "orange", "yellow",
                        "green", "blue").get((i + version) % 5) + "_stained_glass_pane", null, 1, GameText.of("Pane"),
                        List.of()));
    }

    private static int slot(int i) {
        return 10 + i % 7 + i / 7 * 9;
    }

    private static SlotItem pane(int i, String colour, int count) {
        return new SlotItem(slot(i), "minecraft:" + colour + "_stained_glass_pane", null, count, GameText.of("Pane"), List.of());
    }

    /** The puzzle stays open in the tab list for most of a run, and its room is read at each update of the mobs. */
    private void puzzles() {
        puzzle("ice fill", "Ice Fill", "dungeon.ice_fill_left", new Vec3(0, 67, 0), this::iceFill, step -> { });
        puzzle("ice path", "Ice Path", "dungeon.silverfish_pushes_left", new Vec3(8.5, 71, 18), this::icePath, step -> { });
        puzzle("creeper", "Creeper Beams", "dungeon.creeper_beams_done", new Vec3(3, 71, 3), step -> creeper(), step -> {
            Vec3 lantern = lantern(step / 6 % 12);
            game.kernel().events().post(new BlockChanged(step / 72 % 2 == 0 ? LANTERN : "minecraft:prismarine",
                    step / 72 % 2 == 0 ? "minecraft:prismarine" : LANTERN, lantern, scenes.millis[0]));
        });
        puzzle("boulder", "Boulder", "dungeon.boulder_next", new Vec3(10, 71, 22), this::boulder, step -> { });
    }

    private void puzzle(String name, String title, String reached, Vec3 at, IntFunction<List<SeenEntity>> room,
                        IntConsumer change) {
        scenes.join("m31" + (char) ('A' + PUZZLES.indexOf(name)), "dungeon", FLOOR);
        scenes.accept("", AreaScenes.tab("Party (3)", "[31] Ash α (Mage XXXIV)", "", "Dungeon: Catacombs", "Opened Rooms: 20",
                "Completed Rooms: 18", "Secrets Found: 2", "Time: 05m 12s", "", "Puzzles: (1)", title + ": [✦]", ""));
        scenes.tick("");
        areas.scene(title, () -> game.session().values().get(Id.of(reached)), STEPS, step -> {
            scenes.feet = name.equals("ice fill") ? at.add(walk(step)[0] + .5, 0, walk(step)[1] + .5) : at.add(step % 3 * .3, 0, 0);
            for (int i = 0; i < 4; i++) {
                scenes.tick("puzzle tick");
            }
            List<SeenEntity> rows = new ArrayList<>(room.apply(step));
            rows.addAll(AreaScenes.crowd(step, 6, 1, 0, "[Lv90] Zombie"));
            var read = areas.entities(rows);
            scenes.work(PUZZLE + name, () -> {
                change.accept(step);
                game.accept(read);
            });
            scenes.frame("puzzle frame");
        });
    }

    /** One tile a step, row by row, and from the start once all are walked: a new route each time. */
    private static int[] walk(int step) {
        int tile = step % 49, row = tile / 7;
        return new int[] {row % 2 == 0 ? tile % 7 : 6 - tile % 7, row};
    }

    private List<SeenEntity> iceFill(int step) {
        List<SeenEntity> rows = new ArrayList<>();
        for (int n = 3; n <= 7; n += 2) {
            // The largest board is the one the player walks. The others lie one step lower each, in a row.
            int y = 63 + n / 2, z = n == 7 ? 0 : n == 5 ? -8 : -14, x = 3 - n / 2;
            for (int i = 0; i < n * n; i++) {
                boolean walked = false;
                if (n == 7) {
                    for (int back = 0; back <= step % 49; back++) {
                        int[] tile = walk(back);
                        walked |= tile[1] * 7 + tile[0] == i;
                    }
                }
                rows.add(new SeenEntity(0, SeenEntity.BLOCK, walked ? "minecraft:packed_ice" : "minecraft:ice", x + i % n, y,
                        z + i / n, 1, 1, "minecraft:air", null));
            }
        }
        return rows;
    }

    /** A room of 17 x 17 with walls, one opening, and a fish that is hit every two seconds or so. */
    private List<SeenEntity> icePath(int step) {
        List<SeenEntity> rows = new ArrayList<>();
        int stop = step / 12 % 5;
        rows.add(new SeenEntity(1, SeenEntity.BODY, "minecraft:silverfish", 2 + stop * 3 + .5, 71, 14.5, .4, .3));
        for (int i = 0; i < 17 * 17; i++) {
            int x = i % 17, z = i / 17;
            boolean edge = x == 0 || z == 0 || x == 16 || z == 16;
            // The wall at 9, 15 stops the fish below the opening. The last two rows and that column stay free.
            boolean wall = edge ? x != 8 || z != 0 : x == 9 && z == 15 || (x * 7 + z * 5) % 11 == 0 && z < 14 && x != 8;
            rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:ice", x, 70, z, 1, 1,
                    wall ? "minecraft:stone" : "minecraft:air", null));
        }
        return rows;
    }

    private static Vec3 lantern(int i) {
        double angle = Math.PI * i / 6;
        return new Vec3(Math.round(9 * Math.cos(angle)), 72 + i % 6 % 3, Math.round(9 * Math.sin(angle)));
    }

    private List<SeenEntity> creeper() {
        List<SeenEntity> rows = new ArrayList<>();
        rows.add(new SeenEntity(1, SeenEntity.BODY, "minecraft:creeper", .5, 73, .5, .6, 2));
        rows.add(new SeenEntity(0, SeenEntity.BLOCK, LANTERN, 0, 72, 0, 1, 1));
        for (int i = 0; i < 12; i++) {
            rows.add(new SeenEntity(0, SeenEntity.BLOCK, LANTERN, lantern(i).x(), lantern(i).y(), lantern(i).z(), 1, 1));
        }
        return rows;
    }

    /** Boxes of 3 x 3 x 3 planks; one of them is pushed every two seconds or so. */
    private List<SeenEntity> boulder(int step) {
        String board = "......." + "......#" + "######." + "......." + "#......" + ".######" + ".......";
        List<SeenEntity> rows = new ArrayList<>();
        int moved = 28 + step / 12 % 4;
        for (int i = 0; i < 49; i++) {
            if (i == 28 ? moved != 28 : board.charAt(i) != '#' && i != moved) {
                continue;
            }
            for (int part = 0; part < 27; part++) {
                rows.add(new SeenEntity(0, SeenEntity.BLOCK, i % 2 == 0 ? "minecraft:birch_planks" : "minecraft:jungle_planks",
                        i % 7 * 3 + part % 3, 70 + part / 9, i / 7 * 3 + part / 3 % 3, 1, 1));
            }
        }
        rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:chest", 10, 70, -2, 1, 1));
        return rows;
    }

    /** Simon Says and Lights On in the third phase of floor 7. */
    private void goldor() {
        scenes.join("m32A", "dungeon", FLOOR);
        scenes.feet = new Vec3(4.5, 64, 0.5);
        scenes.say("", "[BOSS] Goldor: Who dares trespass into my domain?");
        areas.scene("dungeon.simon_next", STEPS, step -> {
            scenes.tick("goldor tick");
            var events = game.kernel().events();
            long now = scenes.millis[0];
            int stage = step / 12 % 5 + 1, moment = step % 12;
            if (moment == 0) {
                scenes.work("goldor block", () -> {
                    events.post(new BlockChanged(BUTTON, "minecraft:air", new Vec3(0, 65, 1), now));
                    for (int i = 0; i < stage; i++) {
                        events.post(new BlockChanged("minecraft:obsidian", LANTERN, cell(i), now));
                        events.post(new BlockChanged(LANTERN, "minecraft:obsidian", cell(i), now));
                    }
                    events.post(new BlockChanged("minecraft:air", BUTTON, new Vec3(0, 65, 1), now));
                });
            } else if (moment <= stage) {
                scenes.work("goldor block", () -> events.post(new BlockUsed(BUTTON, cell(moment - 1).add(0, 0, 1), now)));
            }
            List<SeenEntity> rows = new ArrayList<>(AreaScenes.crowd(step, 20, 4, 0, "[Lv90] Wither Miner"));
            for (int i = 0; i < 6; i++) {
                rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:lever", 6, 65 + i % 2, i / 2, 1, 1, null, null, null,
                        i < step / 4 % 6 ? 1.0 : 0.0));
            }
            scenes.accept("goldor mobs", areas.entities(rows));
            scenes.frame("goldor frame");
        });
    }

    private static Vec3 cell(int i) {
        return new Vec3(i * 3 % 4, 65 + i * 5 % 4, 0);
    }

    /** All five dragons of the Master Mode floor, one after another, up to three at a time. */
    private void dragons() {
        scenes.join("m33A", "dungeon", "The Catacombs (M7)");
        scenes.feet = new Vec3(60, 10, 90);
        scenes.say("", "[BOSS] Necron: All this, for nothing...");
        Vec3[] spawns = {new Vec3(27, 14, 59), new Vec3(85, 14, 56), new Vec3(84, 14, 94), new Vec3(56, 14, 125),
                new Vec3(27, 14, 94)};
        areas.scene("dungeon.dragon_priority_health", STEPS, step -> {
            for (int i = 0; i < 4; i++) {
                scenes.tick("dragon tick");
            }
            if (step % 20 == 0) {
                Vec3 at = spawns[step / 20 % 5];
                scenes.post("dragon flame", new ParticleSent("minecraft:flame", at.add(0, 5, 0), new Vec3(2, 3, 2), 20, 0,
                        false, scenes.millis[0]));
            }
            List<SeenEntity> rows = new ArrayList<>();
            for (int i = 0; i < 3 && i <= step / 20; i++) {
                int dragon = (step / 20 - i) % 5;
                rows.add(new SeenEntity(150 + step / 20 - i, SeenEntity.BODY, "minecraft:ender_dragon",
                        spawns[dragon].x() + Math.sin(step / 5.), 14, spawns[dragon].z(), 16, 8, null, null,
                        1e9 - step % 60 * 1e7, 200.0));
            }
            scenes.accept("dragon mobs", areas.entities(rows));
            scenes.frame("dragon frame");
        });
    }

    /** Two commissions that count up, the mob one of them asks for, and a drill that hits a block with particles. */
    private void commission() {
        scenes.join("mini34A", "mining_3", "Royal Mines");
        SkyblockItem drill = ItemReader.read(Map.of("id", "DIVAN_DRILL", "uuid", "00000000-0000-0000-0000-000000000301"),
                "Made Up Drill", List.of("Breaking Power 10", "", "Ability: Pickobulus  RIGHT CLICK", "", "MYTHIC DRILL"), 1)
                .orElseThrow();
        scenes.hold("", drill);
        areas.scene("mining.pickobulus_blocks", STEPS, step -> {
            scenes.feet = new Vec3(step % 20 * .3, 70, .5);
            seen = step / 4;
            if (step % 4 == 0) {
                scenes.target = new TargetBlock("minecraft:gold_ore", new Vec3(4 + step / 12, 70, 3));
            }
            scenes.tick("commission tick");
            Vec3 spot = scenes.target.position().add(.5, 1.05, .5);
            scenes.post("commission particle", new ParticleSeen(step % 6 < 3 ? "minecraft:crit" : "minecraft:happy_villager",
                    spot, scenes.millis[0]));
            if (step % 4 == 0) {
                scenes.accept("commission tab", AreaScenes.tab("Area: Dwarven Mines", "Commissions:",
                        " Goblin Slayer: " + step / 4 + "%", " Royal Mines Titanium: " + step / 8 + "%",
                        " Mithril Miner: " + step / 2 % 100 + "%", " Lava Springs Mithril: DONE", "", "Powders:",
                        " Mithril: " + String.format(Locale.ROOT, "%,d", 1_234_567 + step * 21), " Gemstone: 812,345",
                        " Glacite: 40,000", ""));
                scenes.accept("commission mobs", areas.entities(AreaScenes.crowd(step, 30, 4, 0, "[Lv25] Goblin")));
            }
            scenes.frame("commission frame");
        });
        scenes.target = null;
        if (Scenes.measures() && game.session().values().get(Id.of("mining.commissions")).isEmpty()) {
            throw new IllegalStateException("The commissions were not read");
        }
    }

    private void shaft() {
        scenes.join("mini35A", "mineshaft", "Glacite Mineshaft");
        scenes.accept("", AreaScenes.tab("Area: Glacite Mineshaft", "Frozen Corpses:", " Lapis: NOT LOOTED",
                " Tungsten: NOT LOOTED", ""));
        areas.scene("mining.mineshaft_corpse_distance", STEPS, step -> {
            scenes.feet = new Vec3(step * .3, 80, .5);
            scenes.tick("shaft tick");
            if (step % 4 == 0) {
                List<SeenEntity> rows = new ArrayList<>(AreaScenes.crowd(step, 10, 2, 0, "[Lv100] Glacite Caver"));
                rows.add(new SeenEntity(1, SeenEntity.WORN_ITEM, "MINERAL_HELMET", 12, 80, 4, 1, 2, "sight", 1L));
                rows.add(new SeenEntity(2, SeenEntity.WORN_ITEM, "LAPIS_ARMOR_HELMET", 30, 80, 8, 1, 2, "sight", 1L));
                scenes.accept("shaft mobs", areas.entities(rows));
            }
            scenes.frame("shaft frame");
        });
    }

    /** Fishing between two hotspots with a flare overhead, and walking out of its reach and back. */
    private void hotspot() {
        var range = Setting.toggle("combat.deployables.show_range", false);
        game.kernel().settings().set(range, true);
        scenes.join("mini36A", "fishing_1", "Backwater Bayou");
        scenes.hold("", ItemReader.read(Map.of("id", "FISHING_ROD"), "Fishing Rod", List.of("RARE FISHING ROD"), 1).orElseThrow());
        areas.scene("fishing.hotspot_nearest_distance", STEPS, step -> {
            // The edge of the flare lies 40 blocks from it.
            scenes.feet = new Vec3(28 + step % 48 * .3, 64, 0);
            scenes.tick("hotspot tick");
            for (int i = 0; i < 4; i++) {
                double angle = (step * 4 + i) * .7;
                scenes.post("hotspot particle", new ParticleSent("minecraft:dust", new Vec3(20 + 4 * Math.cos(angle), 64,
                        4 * Math.sin(angle)), new Vec3(1, 0, 0), 0, 0, false, scenes.millis[0]));
            }
            if (step % 4 == 0) {
                List<SeenEntity> rows = new ArrayList<>(AreaScenes.crowd(step, 15, 2, 0, "[Lv30] Bayou Sludge"));
                for (int i = 0; i < 2; i++) {
                    rows.add(new SeenEntity(10 + i, SeenEntity.NAME_TAG, "HOTSPOT", 20 + i * 30, 65, 0, .5, 1));
                    rows.add(new SeenEntity(12 + i, SeenEntity.NAME_TAG, "+5\uE021 Sea Creature Chance", 20 + i * 30, 64.5, 0, .5, 1));
                }
                rows.add(new SeenEntity(55, SeenEntity.BODY, "minecraft:fishing_bobber", 20, 64, 0, .2, .2, "own", 1L));
                rows.add(new SeenEntity(7, SeenEntity.HEAD, SOS, 0, 64, 0, 0, 0, (long) step));
                scenes.accept("hotspot mobs", areas.entities(rows));
            }
            scenes.frame("hotspot frame");
        });
        game.kernel().settings().set(range, false);
    }

    /** Hoppity's Hunt in the Hub: eggs that appear, their known places, and one found. */
    private void eggs() {
        scenes.join("mini37A", "hub", "Village");
        for (int hour = 0; hour < 130 && !hunt(); hour++) {
            scenes.millis[0] += HOUR;
            game.ticks(20);
        }
        areas.scene("world.hoppity_next_egg_seconds", STEPS, step -> {
            scenes.feet = new Vec3(step % 40 * .3, 70, .5);
            for (int i = 0; i < 20; i++) {
                scenes.tick("egg tick");
            }
            if (step % 12 == 0) {
                scenes.say("egg chat", "HOPPITY'S HUNT A Chocolate Lunch Egg has appeared!");
            } else if (step % 12 == 9) {
                scenes.say("egg chat", "HOPPITY'S HUNT You found a Chocolate Lunch Egg behind Emissary Sisko!");
            }
            scenes.accept("egg mobs", areas.entities(AreaScenes.crowd(step, 15, 0, 0, "[Lv1] Graveyard Zombie")));
            scenes.frame("egg frame");
        });
    }

    private boolean hunt() {
        return game.session().values().get(Id.of("world.hoppity_hunt_active")).isPresent();
    }

    /** Six piles that get built, once all supplies are in. */
    private void ballista() {
        scenes.join("mini38A", "kuudra", "Kuudra's Hollow (T5)");
        scenes.say("", "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!");
        scenes.say("", "[NPC] Elle: The supplies are in the lava!");
        for (int i = 1; i <= 6; i++) {
            scenes.say("", "Ash recovered one of Elle's supplies! (" + i + "/6)");
        }
        areas.scene("combat.kuudra_build_percent", STEPS, step -> {
            scenes.feet = new Vec3(step % 20 * .3, 70, .5);
            scenes.tick("build tick");
            if (step % 4 == 0) {
                List<SeenEntity> rows = new ArrayList<>(AreaScenes.crowd(step, 15, 4, 0, "[Lv400] Blaze"));
                for (int i = 0; i < 6; i++) {
                    rows.add(new SeenEntity(20 + i, SeenEntity.NAME_TAG, i < step / 24 ? "Complete!" : i == 5
                            ? "Building Progress " + step * 100 / STEPS + "% (3 Players Helping)"
                            : "Progress " + (step + i * 7) % 100 + "%", i * 5, 72, 6, 0, 0));
                    rows.add(new SeenEntity(30 + i, SeenEntity.NAME_TAG, "Sneak and punch to build!", i * 5, 71.7, 6, 0, 0));
                }
                scenes.accept("build mobs", areas.entities(rows));
            }
            scenes.frame("build frame");
        });
    }

    /** A protector and then a dragon, whose health and the player's damage the sidebar repeats all the time. */
    private void nest() {
        scenes.join("mini39A", "combat_3", "Dragon's Nest");
        scenes.accept("", AreaScenes.tab("Area: The End", "Protector: Stage: 3", ""));
        scenes.say("", "☬ You placed a Summoning Eye! (2/8)");
        scenes.say("", "☬ The Old Dragon has spawned!");
        scenes.say("", "BEWARE - An End Stone Protector has risen!");
        Set<Object> damage = new HashSet<>();
        areas.scene("protector.hp", STEPS, step -> {
            scenes.feet = new Vec3(step % 20 * .3 - 650, 70, -300);
            scenes.tick("nest tick");
            if (step % 4 == 0) {
                scenes.accept("nest sidebar", new Facts.Scoreboard(GameText.of("SKYBLOCK"), AreaScenes.texts(
                        " Late Winter 12th", " 6:30pm ☽", " ⏣ Dragon's Nest", "",
                        (step < STEPS * 2 / 3 ? "Protector" : "Dragon") + " HP: "
                                + String.format(Locale.ROOT, "%,d", 5_000_000 - step * 20_000) + " ❤",
                        "Your Damage: " + String.format(Locale.ROOT, "%,d", step * 9_000) + ".5", "", "www.hypixel.net")));
                scenes.accept("nest mobs", areas.entities(AreaScenes.crowd(step, 30, 4, 0, "[Lv55] Zealot")));
            }
            game.session().values().get(Id.of("dragon.fight_damage")).ifPresent(damage::add);
            scenes.frame("nest frame");
        });
        if (Scenes.measures() && damage.size() < 2) {
            throw new IllegalStateException("The dragon's fight does not follow the sidebar: " + damage);
        }
    }

    /** The mouse goes over the inventory and rests on each item. The game asks for the same tooltip again every frame. */
    private void hover() {
        scenes.join("mini40A", "hub", "Village");
        scenes.fill();
        var tooltips = game.services().tooltips();
        Set<Object> lines = new HashSet<>();
        for (int step = 0; step < STEPS; step++) {
            scenes.counted = step >= Scenes.SETTLE;
            scenes.tick("");
            var item = step % 9 == 0 ? pet(step) : Scenes.item(step % 16, step);
            boolean shift = step % 2 == 0;
            for (String work : List.of("hover", "hover unchanged", "hover unchanged")) {
                scenes.work(work, () -> {
                    tooltips.ownedEdits(item, shift);
                    tooltips.priceCard(item);
                    lines.add(tooltips.ownedLinesBesideCard(item, shift));
                });
            }
        }
        scenes.counted = false;
        if (Scenes.measures() && lines.size() < 2) {
            throw new IllegalStateException("No tooltip says anything");
        }
    }

    private static SkyblockItem pet(int step) {
        return ItemReader.read(Map.of("id", "PET", "petInfo", "{\"type\":\"GRIFFIN\",\"active\":false,\"exp\":"
                + (1_353_230 + step * 1_000) + ".0,\"tier\":\"LEGENDARY\"}"), "[Lvl 60] Griffin",
                List.of("Combat Pet", "", "LEGENDARY"), 1).orElseThrow();
    }
}
