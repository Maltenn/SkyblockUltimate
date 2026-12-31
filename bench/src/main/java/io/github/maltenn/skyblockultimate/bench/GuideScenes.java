package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.core.doing.ActivityTable;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.Footing;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.foraging.Critters;
import io.github.maltenn.skyblockultimate.features.mining.TunnelGems;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Every guide that draws a line along the ground, one after another on its island, on the ways that come with the mod.
 *
 * <p>The player stands still, follows the line, walks away from it, and does it all again after a warp. Each of the
 * three has a name of its own ("guide souls still", "guide souls walk", "guide souls off"), since a guide that works while nobody moves
 * hides in an average. One tick is one step, as in the game. The mobs come every fourth tick. The other guides of
 * the island are on as well and wait. A scene fails when the line of its guide does not move.
 */
final class GuideScenes {
    /** Work of a guide by what the player does. */
    static final List<String> PARTS = List.of("still", "walk", "off");
    /** Before a guide in the name of its work. */
    static final String GUIDE = "guide ";
    static final String MOBS = "guides mobs", FRAME = "guides frame";
    private static final int STILL = 40, WALK = 60, OFF = 40, ROUNDS = 2;
    private static final double PACE = 0.28;

    /** @param color of its line, without alpha */
    record Guide(String name, String feature, int color, Runnable begin) {
    }

    private final Scenes scenes;
    private final ReplayHarness game;
    private final Settings settings;
    private List<SeenEntity> mobs = List.of();
    private int server;
    private String mode;
    private Vec3 start;
    private boolean placed;
    private int container = 60;

    GuideScenes(Scenes scenes) {
        this.scenes = scenes;
        game = scenes.game;
        settings = game.kernel().settings();
        game.services().setFooting(new Footing() {
            @Override
            public boolean read(Step into) {
                Vec3 feet = scenes.feet;
                into.set(feet.x(), feet.y(), feet.z(), Kind.GROUND, placed, 0.75);
                placed = false;
                return true;
            }

            @Override
            public boolean walkable(double x, double y, double z, double toX, double toY, double toZ) {
                return true;
            }

            @Override
            public boolean blocked(double x, double y, double z, double toX, double toY, double toZ) {
                return false;
            }
        });
    }

    void play() {
        settings.set(Setting.text("world.guide_line.color", "FF7AA2F7"), "FF010203");
        hub();
        park();
        torrhus();
        galatea();
        safari();
        mines();
        den();
        rift();
        isle();
    }

    private void hub() {
        go("hub", 54.5, 68, -21.5);
        play(line(-60, 70, 60));
        play(souls());
        play(new Guide("radar", "fishing.hotspots", 0x6FD8FF, () -> radar(new Vec3(40.5, 68.492, -52.5))));
        play(new Guide("area", "world.areas", 0x010203, () -> game.services().modCommands().run("area library")));
    }

    private void park() {
        go("foraging_1", -350.5, 94, 32.5);
        play(new Guide("park", "foraging.quests", 0x7AA2F7,
                () -> scenes.say("", "You must complete the Into the Woods Quest to use this!")));
    }

    private void torrhus() {
        settings.set(Setting.text("foraging.critters.spots_data", ""), "torrhus_canyon|hideonsun|-550,97,184|1|5\n"
                + "torrhus_canyon|hideonsun|-671,121,268|1|5\ntorrhus_canyon|hideonsun|-620,131,176|1|5");
        settings.set(Critters.SPOT_BEAM, true);
        go("foraging_3", -621.5, 122, 277.5);
        play(new Guide("critters", "foraging.critters", 0xE0AF68,
                () -> game.kernel().services().get(Doing.class).did(Activity.CRITTERS, Doing.SURE)));
        play(new Guide("hives", "foraging.honeyhive", 0xAAAAAA, () -> {
            game.kernel().events().post(new BlockUsed("minecraft:bee_nest", scenes.feet.add(2, 2, 0), scenes.millis[0]));
            scenes.say("", "You stick your hand into the honeyhive and feel around...");
        }));
        settings.set(Critters.SPOT_BEAM, false);
    }

    /**
     * Takes no time of its own: what the scenes after it cost depends on the hour they play at. Nothing on Galatea
     * holds the line from before, and the next guide moves the clock on by more than this one took.
     */
    private void galatea() {
        long before = scenes.millis[0];
        changes(true);
        go("foraging_2", -753.5, 115, -34.5);
        rounds(new Guide("next tree", "foraging.tree_regrow", 0x8FD694, () -> {
            for (int y = 115; y < 125; y++) {
                game.kernel().events().post(new BlockMined("minecraft:stripped_spruce_wood", new Vec3(-756, y, -35), scenes.millis[0]));
            }
            scenes.say("", "You helped cut 100% of the Fig Tree.");
        }));
        changes(false);
        scenes.millis[0] = before;
    }

    private void changes(boolean available) {
        game.services().setBlockChanges(new BlockChanges() {
            @Override public boolean available() { return available; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
        });
    }

    private void safari() {
        go("safari", -49.5, 68, 22.5);
        play(new Guide("hideyho", "foraging.safari", 0x75CFFF, () -> scenes.say("", "[MOB] Hideyho: No peeking!")));
        play(new Guide("floor drops", "foraging.floor_drops", 0xFFB454,
                () -> scenes.say("", "FLOOR DROP! You found Mossybit Shard on the ground!")));
        play(new Guide("area round", "world.areas", 0x010203,
                () -> game.services().modCommands().run("area safari bell")));
    }

    private void mines() {
        go("mining_3", 5.5, 128, 308.5);
        play(new Guide("commission", "mining.commission_route", 0x7FB2FF, () -> {
            area("Glacite Tunnels");
            tab("Info", "Area: Dwarven Mines", "Commissions:", " Peridot Gemstone Collector: 10%",
                    " Royal Mines Titanium: 10%");
        }));
        play(new Guide("gems", "mining.tunnel_gems", 0xFF9047, () -> {
            area("Glacite Tunnels");
            settings.set(TunnelGems.GEM, "amber");
        }));
        settings.set(TunnelGems.GEM, "none");
    }

    private void den() {
        go("combat_1", -237.5, 50, -239.5);
        play(new Guide("relics", "world.relics", 0xFF9F6B, () -> scenes.say("", "+10,000 Coins! (1/28 Relics)")));
    }

    private void rift() {
        go("rift", -44.5, 122, 69.5);
        play(new Guide("enigma", "world.enigma_souls", 0xBB9AF7,
                () -> menu("Wyld Woods ➜ Enigma Souls", "Enigma: Fleespook", "✖ Not completed yet!")));
    }

    private void isle() {
        go("crimson_isle", -411.5, 79, -440.5);
        play(new Guide("quest", "combat.crimson_quests", 0xE8B84A, () -> {
            tab("Info", "Mage Reputation:", " 3,000", "Faction Quests:", " ✖ Force Rank A", " ✖ Slugfish x1");
            scenes.say("", "You completed your Dojo quest! Visit the Town Board to claim the rewards.");
        }));
        play(new Guide("rescue", "combat.rescue", 0xFF8A94, () -> {
            tab("Info", "Barbarian Reputation:");
            scenes.say("", "[NPC] Rescue Recruiter: You want to help us rescue a hostage from those filthy brutes over there?");
            menu("Rescue", "Ⓒ Rescue Mission", "");
            scenes.say("", "[NPC] Undercover Agent: Here's what you need to do.");
        }));
    }

    private Guide line(int x, int y, int z) {
        return new Guide("line", "world.guide_line", 0x010203, () -> game.services().triggers()
                .fire(Id.of("world.guide_line_command"), Map.of("text", x + " " + y + " " + z)));
    }

    private Guide souls() {
        return new Guide("souls", "world.fairy_souls", 0xE08CFF, () -> menu("Fairy Souls Guide", "Hub", "Fairy Souls: 0/81"));
    }

    private void play(Guide guide) {
        // A hunt ends after half an hour without a sign of it, so the last guide does not hold the line.
        scenes.millis[0] += 31 * 60_000L;
        rounds(guide);
    }

    /** What only shows once the player has begun with it: they have. */
    private void begun(Id feature) {
        var doing = game.services().doing();
        for (var activity : Activity.values()) {
            if (!doing.wants(feature)) doing.did(activity, ActivityTable.shows(feature, activity) ? Doing.SURE : 0);
        }
    }

    private void rounds(Guide guide) {
        Set<List<Shape>> drawn = new HashSet<>();
        for (int round = 0; round < ROUNDS; round++) {
            warp();
            guide.begin.run();
            begun(Id.of(guide.feature));
            // The first ticks of a guide may load its places and work out a round.
            ticks("", Scenes.SETTLE, null);
            scenes.counted = true;
            ticks(GUIDE + guide.name + " still", STILL, null);
            ticks(GUIDE + guide.name + " walk", WALK, () -> along(guide));
            double walked = scenes.feet.distanceTo(start);
            if (Scenes.measures() && walked < WALK * PACE / 4) {
                throw new IllegalStateException(guide + " leads nowhere: " + walked + " blocks walked");
            }
            drawn.add(line(guide));
            ticks(GUIDE + guide.name + " off", OFF, () -> scenes.feet.add(-PACE, 0, PACE));
            drawn.add(line(guide));
            scenes.counted = false;
        }
        if (Scenes.measures() && drawn.size() < 2) {
            throw new IllegalStateException(guide + ": its line does not follow the player, which measures nothing: " + drawn);
        }
    }

    private void ticks(String name, int ticks, Supplier<Vec3> step) {
        for (int i = 0; i < ticks; i++) {
            if (step != null) {
                scenes.feet = step.get();
            }
            scenes.tick(name);
            if (i % 4 == 0) {
                look();
            }
            if (i % 2 == 0) {
                scenes.frame(FRAME);
            }
        }
    }

    private void look() {
        List<SeenEntity> seen = new ArrayList<>(mobs);
        for (int i = 0; i < 10; i++) {
            seen.add(new SeenEntity(100 + i, SeenEntity.MOB, "Zombie", start.x() + i * 3, start.y(), start.z() + 8, .6, 1.95));
        }
        scenes.accept(MOBS, new Facts.Entities("Player", scenes.feet.x(), scenes.feet.y(), scenes.feet.z(), seen));
    }

    /** One tick's walk along the line of this guide, past its corners as somebody who holds the key down. */
    private Vec3 along(Guide guide) {
        Vec3 feet = scenes.feet;
        for (Shape shape : line(guide)) {
            Vec3 to = shape instanceof Shape.Guide first ? first.to() : ((Shape.Line) shape).to();
            double dx = to.x() - feet.x(), dz = to.z() - feet.z(), away = Math.hypot(dx, dz);
            if (away > 1) {
                // The line floats above the ground.
                double dy = to.y() - 0.6 - feet.y(), step = PACE / Math.hypot(away, dy);
                return feet.add(dx * step, dy * step, dz * step);
            }
        }
        return feet;
    }

    private List<Shape> line(Guide guide) {
        return game.services().worldShapes().shapes().stream().filter(shape ->
                shape instanceof Shape.Guide g && (g.argb() & 0xFFFFFF) == guide.color
                || shape instanceof Shape.Line l && (l.argb() & 0xFFFFFF) == guide.color).toList();
    }

    private void go(String island, double x, double y, double z) {
        mode = island;
        start = new Vec3(x, y, z);
    }

    private void warp() {
        scenes.feet = start;
        placed = true;
        scenes.join("mini" + ++server + "Z", mode, "None");
        scenes.hold("", ROD);
        look();
    }

    private static final SkyblockItem ROD = ItemReader.read(Map.of("id", "FISHING_ROD"), "Fishing Rod",
            List.of("RARE FISHING ROD"), 1).orElseThrow();
    private static final SkyblockItem RADAR = ItemReader.read(Map.of("id", "HOTSPOT_RADAR"), "Hotspot Radar",
            List.of("RARE"), 1).orElseThrow();

    /** The start of a flight to this place, as the radar sends it. */
    private void radar(Vec3 target) {
        Vec3 eye = scenes.feet.add(0, 1.62, 0);
        scenes.millis[0] += 1000;
        game.kernel().events().post(new ItemUsed(RADAR, eye, new Vec3(1, 0, 0), scenes.millis[0]));
        for (int i = 0; i < 15; i++) {
            scenes.millis[0] += 40;
            double t = i / 120.0;
            double u = 1 - t;
            double a = 3 * t * u * u;
            double b = t * t * (1.5 * u + t);
            game.kernel().events().post(new ParticleSent("minecraft:flame", eye.add(a * 4 + b * (target.x() - eye.x()),
                    a * 3 + b * (target.y() - eye.y()), b * (target.z() - eye.z())), new Vec3(0, 0, 0), 1, 0, false,
                    scenes.millis[0]));
        }
        scenes.millis[0] += 400;
    }

    private void area(String name) {
        scenes.accept("", Scenes.sidebar("⏣ " + name, "Purse: 1,234,567"));
    }

    private void tab(String... lines) {
        scenes.accept("", new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void menu(String title, String name, String lore) {
        scenes.accept("", new Facts.MenuOpened(++container, GameText.of(title), 54));
        scenes.accept("", new Facts.MenuContents(container, List.of(new SlotItem(22, "minecraft:paper", null, 1,
                GameText.of(name), lore.isEmpty() ? List.of() : List.of(GameText.of(lore))))));
        scenes.accept("", new Facts.MenuClosed(container));
    }
}
