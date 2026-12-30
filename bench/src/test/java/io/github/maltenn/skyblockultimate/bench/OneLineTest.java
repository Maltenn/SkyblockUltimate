package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.GuideLines.Rank;
import io.github.maltenn.skyblockultimate.core.ServiceRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.foraging.Critters;
import io.github.maltenn.skyblockultimate.features.mining.TunnelGems;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The guides of all modules together, on the ways that come with the mod: one line along the ground at a time. */
class OneLineTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";

    private ReplayHarness game;
    private Settings settings;
    private ValuePublisher<SkyblockItem> hand;
    private Vec3 feet = new Vec3(.5, 77, -1.5);
    private long now = 100_000;
    private int server;
    private String mode;
    /** How often each feature asked for a way or a round. */
    private final Map<String, Integer> asked = new HashMap<>();
    /** Hears what is told to all trails at once. */
    private java.util.function.Consumer<List<WalkedPaths.Avoided>> dangers = places -> {};
    private boolean closed;

    /** @param color of its line, without alpha */
    private record Guide(String feature, String name, Rank rank, int color, Runnable begin, Runnable end) {
        @Override public String toString() { return name; }
    }

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = Stream.of(new io.github.maltenn.skyblockultimate.features.world.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.combat.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.mining.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.foraging.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.fishing.GeneratedModule().modules())
                .flatMap(List::stream).toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules);
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            @Override public boolean available() { return true; }
            @Override public boolean sentAvailable() { return true; }
            @Override public Subscription watch(Set<String> types) { return () -> {}; }
            @Override public Subscription watchSent(Set<String> types) { return () -> {}; }
        });
        hand = game.session().values().publish(SkyblockValues.HELD_ITEM);
        count();
    }

    @SuppressWarnings("unchecked")
    private void count() {
        try {
            var field = ServiceRegistry.class.getDeclaredField("services");
            field.setAccessible(true);
            var services = (Map<Class<?>, Object>) field.get(game.kernel().services());
            services.put(WalkedPaths.class, counted(WalkedPaths.class, services.get(WalkedPaths.class), null));
        } catch (ReflectiveOperationException changed) {
            throw new AssertionError(changed);
        }
    }

    private <T> T counted(Class<T> type, Object real, String owner) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            if (owner != null && !method.getName().equals("avoid")) asked.merge(owner, 1, Integer::sum);
            Object result;
            try {
                result = method.invoke(real, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
            if (result instanceof WalkedPaths.Dangers told) return new WalkedPaths.Dangers() {
                @Override public void set(List<WalkedPaths.Avoided> places) {
                    dangers.accept(places);
                    told.set(places);
                }

                @Override public void close() {
                    closed = true;
                    told.close();
                }
            };
            if (result instanceof WalkedPaths.Trail) return counted(WalkedPaths.Trail.class, result, feature());
            return result instanceof WalkedPaths.Round ? counted(WalkedPaths.Round.class, result, feature()) : result;
        }));
    }

    /** The class of the feature that is being started, or that measures. */
    private static String feature() {
        return StackWalker.getInstance().walk(frames -> frames.map(StackWalker.StackFrame::getClassName)
                .filter(name -> name.contains(".features.")).reduce((first, last) -> last))
                .map(name -> name.substring(name.lastIndexOf('.') + 1)).orElse("");
    }

    private void warp(String mode, Vec3 to) {
        this.mode = mode;
        feet = to;
        now += 6000;
        game.warp("mini" + ++server + "A", mode, "Apple", PROFILE);
        hand.set(item("FISHING_ROD"));
        read();
        game.ticks(20);
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(entities)));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ " + name))));
    }

    private void tab(String... lines) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void menu(String title, String name, String lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(22, "minecraft:paper", null, 1, GameText.of(name),
                lore.isEmpty() ? List.of() : List.of(GameText.of(lore))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void on(String feature, boolean on) {
        settings.set(Setting.toggle(feature + ".enabled", true), on);
        game.kernel().features().refresh();
    }

    private void fail(String feature) {
        for (int i = 0; i < 3; i++) game.kernel().features().report(Id.of(feature), "a test", new IllegalStateException("broken"));
    }

    private static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), id.endsWith("_ROD") ? "FISHING ROD" : "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    /** The start of a flight to this place, as the radar sends it. */
    private void radar(Vec3 target) {
        hand.set(item("FISHING_ROD"));
        Vec3 eye = feet.add(0, 1.62, 0);
        now += 1000;
        game.kernel().events().post(new ItemUsed(item("HOTSPOT_RADAR"), eye, new Vec3(1, 0, 0), now));
        for (int i = 0; i < 15; i++) {
            now += 40;
            double t = i / 120.0, u = 1 - t, a = 3 * t * u * u, b = t * t * (1.5 * u + t);
            game.kernel().events().post(new ParticleSent("minecraft:flame", eye.add(a * 4 + b * (target.x() - eye.x()),
                    a * 3 + b * (target.y() - eye.y()), b * (target.z() - eye.z())), new Vec3(0, 0, 0), 1, 0, false, now));
        }
        now += 400;
        game.ticks(2);
    }

    private Guide guide(String feature, String name, Rank rank, int color, Runnable begin) {
        String id = "world.guide_line".equals(feature) ? null : feature;
        return new Guide(feature, name, rank, color, () -> {
            if (id != null) on(id, true);
            begin.run();
        }, () -> {
            if (id != null) on(id, false);
            else line("off");
        });
    }

    private void line(String text) {
        game.services().triggers().fire(Id.of("world.guide_line_command"), Map.of("text", text));
    }

    private Guide byHand() {
        settings.set(Setting.color("world.guide_line.color", "FF7AA2F7"), "FF010203");
        return guide("world.guide_line", "GuideLine", Rank.ASKED, 0x010203, () -> line((int) (feet.x() + 25) + " "
                + (int) feet.y() + " " + (int) (feet.z() + 20)));
    }

    private Guide souls() {
        return guide("world.fairy_souls", "FairySouls", Rank.STARTED, 0xE08CFF, () -> {
            var total = ValueKey.of("world.fairy_souls_island_total", Long.class);
            try {
                for (int i = 0; i < 200 && game.session().values().get(total).isEmpty(); i++) {
                    Thread.sleep(20);
                    game.ticks(1);
                }
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
            menu("Fairy Souls Guide", "Hub", "Fairy Souls: 0/81");
        });
    }

    /** A guide for new players, at a step with a place in the Hub. */
    private Guide newPlayer() {
        var step = ValueKey.of("world.guides_step", String.class);
        return guide("world.guides", "Guides", Rank.STARTED, 0x7AA2F7, () -> {
            game.services().modCommands().run("guides your first dungeon");
            if (!game.session().values().get(step).orElseThrow().equals("Go to the Dungeon Hub"))
                game.services().modCommands().run("guides next");
        });
    }

    /** A quest whose giver is in the Hub. */
    private Guide quest() {
        return guide("world.quests", "Quests", Rank.STARTED, 0xE0AF68,
                () -> game.services().modCommands().run("quests lost and found"));
    }

    /** The guides whose line is drawn now. */
    private List<Guide> drawn(List<Guide> guides) {
        var colors = new HashSet<Integer>();
        for (Shape s : game.services().worldShapes().shapes()) {
            if (s instanceof Shape.Line l) colors.add(l.argb() & 0xFFFFFF);
            else if (s instanceof Shape.Guide g) colors.add(g.argb() & 0xFFFFFF);
        }
        return guides.stream().filter(g -> colors.contains(g.color)).toList();
    }

    private static Guide first(Guide holds, Guide next) {
        // A quest waits for the whole of a rescue mission.
        if (holds.name.equals("CrimsonQuests") && next.name.equals("Rescue")) return next;
        return next.rank.compareTo(holds.rank) < 0 ? next : holds;
    }

    /** Every two of them in both orders: one line all the time, no question of the other, and it is back when this one ends. */
    private void pairs(List<Guide> guides) {
        for (var guide : guides) guide.end.run();
        for (var a : guides) for (var b : guides) {
            if (a.feature.equals(b.feature)) continue;
            String why = mode + ": " + a.rank + " " + a + ", then " + b.rank + " " + b;
            a.begin.run();
            game.ticks(20);
            assertEquals(List.of(a), drawn(guides), why);
            b.begin.run();
            game.ticks(20);
            Guide leads = first(a, b), waits = leads == a ? b : a;
            assertEquals(List.of(leads), drawn(guides), why);
            int before = asked.getOrDefault(waits.name, 0);
            for (int i = 0; i < 60; i++) {
                game.ticks(1);
                assertEquals(List.of(leads), drawn(guides), why);
            }
            assertEquals(before, asked.getOrDefault(waits.name, 0), "asked while it waits, " + why);
            leads.end.run();
            game.ticks(1);
            assertEquals(List.of(waits), drawn(guides), "back at once, " + why);
            leads.begin.run();
            game.ticks(20);
            assertEquals(List.of(first(waits, leads)), drawn(guides), "again, " + why);
            a.end.run();
            b.end.run();
            game.ticks(1);
            assertEquals(List.of(), drawn(guides), why);
        }
        assertEquals(List.of(), game.errors());
    }

    /** The one that leads breaks, or the player warps to the same kind of place meanwhile. */
    private void breaksAndWarps(Guide high, Guide low) {
        var both = List.of(high, low);
        low.begin.run();
        high.begin.run();
        game.ticks(20);
        assertEquals(List.of(high), drawn(both));
        warp(mode, feet);
        game.ticks(40);
        assertTrue(drawn(both).size() <= 1, "after a warp");
        low.begin.run();
        high.begin.run();
        game.ticks(20);
        assertEquals(List.of(high), drawn(both), "begun again");
        assertEquals(List.of(), game.errors());
        fail(high.feature);
        game.ticks(1);
        assertEquals(List.of(low), drawn(both), "the broken one gives the line back");
    }

    private Guide park() {
        return guide("foraging.quests", "ParkQuests", Rank.TASK, 0x7AA2F7,
                () -> chat("You must complete the Into the Woods Quest to use this!"));
    }

    private Guide hotspot(Vec3 target) {
        return guide("fishing.hotspots", "Hotspots", Rank.SEARCH, 0x6FD8FF, () -> {
            read(pigs);
            radar(target);
        });
    }

    /** The start of a flight to the Village's upper egg place. */
    private Guide egg() {
        return guide("world.hoppity_eggs", "HoppityEggs", Rank.SEARCH, 0x74B9FF, () -> {
            Vec3 eye = feet.add(0, 1.62, 0), target = new Vec3(-13.5, 88.5, -51.5);
            now += 1000;
            game.kernel().events().post(new ItemUsed(item("EGGLOCATOR"), eye, new Vec3(1, 0, 0), now));
            for (int i = 0; i < 15; i++) {
                now += 40;
                double t = i / 60.0, u = 1 - t, a = 3 * t * u * u, b = t * t * (3 * u + t);
                game.kernel().events().post(new ParticleSent("minecraft:happy_villager",
                        eye.add(a * 4 + b * (target.x() - eye.x()), a * 3 + b * (target.y() - eye.y()),
                                b * (target.z() - eye.z())), new Vec3(0, 0, 0), 1, 0, false, now));
            }
            game.ticks(2);
        });
    }

    /** What a pig left in sight: the others read the world as well. */
    private SeenEntity[] pigs = {};

    private Guide pig() {
        return guide("world.shiny_pigs", "ShinyPigs", Rank.TIMED, 0xF0C541, () -> {
            var at = feet.add(3, 0, 0);
            var body = new SeenEntity(41, SeenEntity.MOB, null, at.x(), at.y(), at.z(), .9, .9);
            var name = new SeenEntity(42, SeenEntity.NAME_TAG, "SHINY PIG", at.x(), at.y() + 1, at.z(), 0, 0);
            hand.set(item("SHINY_ORB"));
            read(body, name);
            game.kernel().events().post(new EntityUsed(41, at, List.of(), now));
            now += 100;
            pigs = new SeenEntity[] {body, name,
                    new SeenEntity(43, SeenEntity.HEAD, "SHINY_ORB", at.x(), at.y(), at.z(), .5, 2, "", 1L)};
            read(pigs);
            hand.set(item("FISHING_ROD"));
        });
    }

    @Test
    void theHub() {
        // During Hoppity's Hunt.
        now = SkyblockCalendar.EPOCH_SECOND * 1000 + 700_000;
        warp("hub", new Vec3(54.5, 68, -21.5));
        var guides = List.of(byHand(), souls(), hotspot(new Vec3(40.5, 68.492, -52.5)), newPlayer(), quest(), egg(), pig());
        pairs(guides);
        breaksAndWarps(guides.get(2), guides.get(1));
    }

    /** The line after a refused warp was not asked for: it waits for what the player began, and a place they name goes first again. */
    @Test
    void aRefusedWarp() {
        warp("hub", new Vec3(54.5, 68, -21.5));
        var own = byHand();
        var souls = souls();
        var both = List.of(own, souls);
        var active = ValueKey.of("world.guide_line_active", Boolean.class);
        souls.begin.run();
        game.ticks(20);
        assertEquals(List.of(souls), drawn(both));
        game.services().textInputs().hint(new io.github.maltenn.skyblockultimate.api.text.TextInputs.Input(
                io.github.maltenn.skyblockultimate.api.text.TextInputs.Kind.CHAT, "/warp end", List.of(), -1));
        chat("You haven't unlocked this fast travel destination!");
        game.ticks(20);
        assertTrue(game.session().values().get(active).orElse(false), "the way to the pad is there");
        assertEquals(List.of(souls), drawn(both), "TASK waits for STARTED");
        souls.end.run();
        game.ticks(20);
        assertEquals(List.of(own), drawn(both), "and is drawn when the hunt ends");
        souls.begin.run();
        game.ticks(20);
        assertEquals(List.of(souls), drawn(both), "a hunt they begin takes it");
        own.begin.run();
        game.ticks(20);
        assertEquals(List.of(own), drawn(both), "ASKED: a place they named");
        own.end.run();
        souls.end.run();
        game.ticks(1);
        assertEquals(List.of(), drawn(both));
        assertEquals(List.of(), game.errors());
    }

    @Test
    void thePark() {
        warp("foraging_1", new Vec3(-350.5, 94, 32.5));
        var guides = List.of(byHand(), souls(), park());
        pairs(guides);
        breaksAndWarps(guides.get(0), guides.get(2));
    }

    private Guide critters() { return critters(0xE0AF68); }

    /** @param color of the kind of critter */
    private Guide critters(int color) {
        return new Guide("foraging.critters", "Critters", Rank.CHOSEN, color, () -> settings.set(Critters.SPOT_BEAM, true),
                () -> settings.set(Critters.SPOT_BEAM, false));
    }

    private Guide hives() {
        return guide("foraging.honeyhive", "Honeyhives", Rank.STARTED, 0xAAAAAA, () -> {
            now += 1000;
            game.kernel().events().post(new BlockUsed("minecraft:bee_nest", feet.add(2, 2, 0), now));
            chat("You stick your hand into the honeyhive and feel around...");
        });
    }

    @Test
    void torrhusCanyon() {
        settings.set(Setting.text("foraging.critters.spots_data", ""), "torrhus_canyon|hideonsun|-550,97,184|1|5\n"
                + "torrhus_canyon|hideonsun|-671,121,268|1|5\ntorrhus_canyon|hideonsun|-620,131,176|1|5");
        warp("foraging_3", new Vec3(-621.5, 122, 277.5));
        var guides = List.of(byHand(), critters(), hives());
        pairs(guides);
        breaksAndWarps(guides.get(2), guides.get(1));
    }

    /** A Fig Tree that the player cut down, with others around. */
    private Guide nextTree() {
        return guide("foraging.tree_regrow", "TreeRegrow", Rank.STARTED, 0x8FD694, () -> {
            now += 1000;
            for (int y = 115; y < 125; y++) game.kernel().events().post(new BlockMined("minecraft:stripped_spruce_wood", new Vec3(-756, y, -35), now));
            chat("You helped cut 100% of the Fig Tree.");
        });
    }

    @Test
    void galatea() {
        game.services().setBlockChanges(new BlockChanges() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
        });
        settings.set(Setting.text("foraging.critters.spots_data", ""), "galatea|hideonleaf|-699,112,-68|1|5\n"
                + "galatea|hideonleaf|-719,96,25|1|5");
        warp("foraging_2", new Vec3(-753.5, 115, -34.5));
        var guides = List.of(byHand(), critters(0x9ECE6A), nextTree());
        pairs(guides);
        breaksAndWarps(guides.get(2), guides.get(1));
    }

    @Test
    void theSafari() {
        warp("safari", new Vec3(-49.5, 68, 22.5));
        var guides = List.of(byHand(),
                guide("foraging.safari", "SafariHelper", Rank.SEARCH, 0x75CFFF, () -> chat("[MOB] Hideyho: No peeking!")),
                guide("foraging.floor_drops", "FloorDrops", Rank.STARTED, 0xFFB454,
                        () -> chat("FLOOR DROP! You found Mossybit Shard on the ground!")));
        pairs(guides);
        breaksAndWarps(guides.get(1), guides.get(2));
    }

    /** The round over bee nests on the Safari. Its feature also has the Hideyho line, so it stands apart. */
    @Test
    void theNestsOfTheSafari() {
        Vec3 first = new Vec3(-52, 70, 24), second = new Vec3(2, 67, 30);
        var seen = Stream.of(first, second).map(at -> new SightedBlock("minecraft:bee_nest", at, "minecraft:air", OptionalInt.of(0))).toList();
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Survey survey(Set<String> ids, int range) {
                return new Survey() {
                    @Override public List<SightedBlock> sighted() { return seen; }
                    @Override public void close() {}
                };
            }
        });
        warp("safari", new Vec3(-49.5, 68, 22.5));
        area("Forest Biome");
        var guides = List.of(byHand(),
                guide("foraging.safari", "SafariHelper", Rank.STARTED, 0xFFC04D, () -> {
                    area("Forest Biome");
                    read();
                    game.kernel().events().post(new BlockUsed("minecraft:bee_nest", first, now));
                }),
                guide("foraging.floor_drops", "FloorDrops", Rank.STARTED, 0xFFB454,
                        () -> chat("FLOOR DROP! You found Mossybit Shard on the ground!")));
        pairs(guides);
        breaksAndWarps(guides.get(0), guides.get(1));
    }

    @Test
    void theDwarvenMines() {
        warp("mining_3", new Vec3(5.5, 128, 308.5));
        area("Glacite Tunnels");
        var route = commission();
        var gem = new Guide("mining.tunnel_gems", "TunnelGems", Rank.CHOSEN, 0xFF9047,
                () -> settings.set(TunnelGems.GEM, "amber"), () -> settings.set(TunnelGems.GEM, "none"));
        var guides = List.of(byHand(), souls(), route, gem);
        pairs(guides);
        area("Glacite Tunnels");
        gem.begin.run();
        route.begin.run();
        game.ticks(20);
        fail(gem.feature);
        game.ticks(1);
        assertEquals(List.of(route), drawn(guides));
    }

    /** Beside the mines' warp: no mapped way leads from the Glacite Tunnels to Gwendolyn. */
    @Test
    void theWayToGwendolyn() {
        warp("mining_3", new Vec3(-48.5, 200, -121.5));
        var pass = guide("mining.hollows_pass", "HollowsPass", Rank.SEARCH, 0x9BE28F,
                () -> chat("You do not have an active Crystal Hollows pass!"));
        var guides = List.of(byHand(), souls(), pass);
        pairs(guides);
        breaksAndWarps(pass, guides.get(1));
    }

    private Guide commission() {
        return new Guide("mining.commission_route", "CommissionRoute", Rank.TASK, 0x7FB2FF,
                () -> tab("Info", "Area: Dwarven Mines", "Commissions:",
                        " Peridot Gemstone Collector: 10%", " Royal Mines Titanium: 10%"),
                () -> tab("Info", "Area: Dwarven Mines", "Commissions:"));
    }

    @Test
    void aSoulHuntGoesBeforeAnOpenCommissionUntilItRests() {
        warp("mining_3", new Vec3(5.5, 128, 308.5));
        area("Glacite Tunnels");
        var route = commission();
        var souls = souls();
        var both = List.of(route, souls);
        var always = Setting.toggle("world.fairy_souls.hunting_only", true);
        for (boolean huntFirst : List.of(true, false)) for (boolean onlyHunting : List.of(true, false)) {
            String why = "hunt first " + huntFirst + ", hunting only " + onlyHunting;
            settings.set(always, onlyHunting);
            for (var guide : huntFirst ? List.of(souls, route) : both) {
                guide.begin.run();
                game.ticks(20);
            }
            assertEquals(List.of(souls), drawn(both), why);
            int before = asked.getOrDefault(route.name, 0);
            game.ticks(60);
            assertEquals(before, asked.getOrDefault(route.name, 0), why);
            // Half an hour without a sign of the hunt.
            now += 31 * 60_000;
            for (int i = 0; i < 20; i++) {
                game.ticks(1);
                assertEquals(1, drawn(both).size(), "no gap and no second line, " + why);
            }
            assertEquals(List.of(route), drawn(both), why);
            before = asked.getOrDefault(souls.name, 0);
            game.ticks(60);
            assertEquals(List.of(route), drawn(both), why);
            assertEquals(before, asked.getOrDefault(souls.name, 0), why);
            route.end.run();
            assertEquals(onlyHunting ? List.of() : List.of(souls), drawn(both), why);
            // Back on, and the hunt begins again beside it.
            route.begin.run();
            game.ticks(20);
            assertEquals(List.of(route), drawn(both), why);
            menu("Fairy Souls Guide", "Hub", "Fairy Souls: 0/81");
            assertEquals(List.of(souls), drawn(both), "at once, " + why);
            route.end.run();
            now += 31 * 60_000;
            game.ticks(20);
            souls.end.run();
        }
        assertEquals(List.of(), game.errors());
    }

    /** Two hunts: whichever leads goes on. */
    @Test
    void theSpidersDen() {
        warp("combat_1", new Vec3(-237.5, 50, -239.5));
        var guides = List.of(byHand(), souls(), guide("world.relics", "Relics", Rank.STARTED, 0xFF9F6B,
                () -> chat("+10,000 Coins! (1/28 Relics)")));
        pairs(guides);
    }

    /** Outside SkyBlock no other guide runs: the presents get the line when they begin and leave none behind. */
    @Test
    void theLobby() {
        warp("hub", new Vec3(54.5, 68, -21.5));
        var guides = List.of(souls(), guide("world.lobby_hunt", "LobbyHunt", Rank.STARTED, 0xFF7A7A,
                () -> chat("You found a present! (1/40)")));
        guides.getFirst().begin.run();
        game.ticks(20);
        assertEquals(List.of(guides.getFirst()), drawn(guides));
        now = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli();
        game.accept(new Facts.Connection(true)).accept(new Facts.Location("dynamiclobby1A", "MAIN", "lobby5", null, null));
        game.ticks(20);
        assertEquals(List.of(), drawn(guides));
        guides.getLast().begin.run();
        game.ticks(20);
        assertEquals(List.of(guides.getLast()), drawn(guides));
        warp("hub", new Vec3(54.5, 68, -21.5));
        assertFalse(drawn(guides).contains(guides.getLast()));
        assertEquals(List.of(), game.errors());
    }

    private Guide enigma() {
        return guide("world.enigma_souls", "EnigmaSouls", Rank.STARTED, 0xBB9AF7,
                () -> menu("Wyld Woods ➜ Enigma Souls", "Enigma: Fleespook", "✖ Not completed yet!"));
    }

    @Test
    void theRift() {
        warp("rift", new Vec3(-44.5, 122, 69.5));
        var enigma = enigma();
        var guides = List.of(byHand(), enigma, guide("world.montezuma", "Montezuma", Rank.STARTED, 0x8FB6FF,
                () -> chat("You have already found this Montezuma soul piece!")));
        pairs(guides);
        breaksAndWarps(guides.get(0), enigma);
        // Half an hour later nobody looks for souls, unless the player wants them always.
        line("off");
        enigma.begin.run();
        now += 31 * 60_000;
        game.ticks(20);
        assertEquals(List.of(), drawn(guides));
        settings.set(Setting.toggle("world.enigma_souls.hunting_only", true), false);
        game.ticks(20);
        assertEquals(List.of(enigma), drawn(guides));
        enigma.begin.run();
        game.ticks(20);
        assertEquals(List.of(enigma), drawn(guides), "a hunt takes over its own line");
        now += 31 * 60_000;
        game.ticks(20);
        assertEquals(List.of(enigma), drawn(guides));
    }

    @Test
    void theWestVillage() {
        warp("rift", new Vec3(-79.5, 70, -101.5));
        var guides = List.of(byHand(), enigma(), buttons());
        pairs(guides);
        breaksAndWarps(guides.get(2), guides.get(1));
    }

    private Guide buttons() {
        return guide("world.rift_buttons", "RiftButtons", Rank.SEARCH, 0xFFD166,
                () -> chat("You have hit 1/56 of the wooden buttons!"));
    }

    /** After ten minutes without a button the line goes over to the soul the Guide showed as missing. */
    @Test
    void theButtonsGiveTheLineBack() {
        warp("rift", new Vec3(-79.5, 70, -101.5));
        var guides = List.of(byHand(), enigma(), buttons());
        for (var guide : guides) guide.end.run();
        guides.get(1).begin.run();
        guides.get(2).begin.run();
        game.ticks(20);
        assertEquals(List.of(guides.get(2)), drawn(guides));
        now += 10 * 60_000;
        game.ticks(40);
        assertEquals(List.of(guides.get(1)), drawn(guides));
        assertTrue(game.session().values().get(ValueKey.of("world.buttons_hit", Long.class)).isEmpty());
    }

    /** A pillar is only looked for in the Rift, and leaving it takes its dangers along. */
    @Test
    void theTemporalPillarStaysInTheRift() {
        var told = new ArrayList<List<WalkedPaths.Avoided>>();
        dangers = told::add;
        warp("hub", new Vec3(54.5, 68, -21.5));
        var pillar = new SeenEntity[] {new SeenEntity(7, SeenEntity.MOB, "minecraft:enderman", 60.5, 68, -21.5, .6, 2.9),
                new SeenEntity(8, SeenEntity.NAME_TAG, "Temporal Pillar", 60.5, 71, -21.5, 0, 0)};
        read(pillar);
        game.ticks(40);
        assertEquals(List.of(), told, "nothing is told outside the Rift");
        warp("rift", new Vec3(54.5, 68, -21.5));
        read(pillar);
        game.ticks(1);
        assertEquals(1, told.getLast().size());
        int before = told.size();
        warp("hub", new Vec3(54.5, 68, -21.5));
        assertTrue(closed);
        read(pillar);
        game.ticks(40);
        assertEquals(before, told.size());
    }

    private Guide quest(boolean ready) {
        return guide("combat.crimson_quests", "CrimsonQuests", ready ? Rank.TIMED : Rank.STARTED, 0xE8B84A, () -> {
            tab("Info", "Mage Reputation:", " 3,000", "Faction Quests:", " ✖ Force Rank A", " ✖ Slugfish x1");
            if (ready) chat("You completed your Dojo quest! Visit the Town Board to claim the rewards.");
            else {
                area("Dragontail");
                menu("Dojo", "Dojo", "");
            }
        });
    }

    private Guide rescue(boolean briefed) {
        return guide("combat.rescue", "Rescue", briefed ? Rank.GUARDED : Rank.TIMED, 0xFF8A94, () -> {
            tab("Info", "Barbarian Reputation:");
            chat("[NPC] Rescue Recruiter: You want to help us rescue a hostage from those filthy brutes over there?");
            if (!briefed) return;
            menu("Rescue", "Ⓒ Rescue Mission", "");
            chat("[NPC] Undercover Agent: Here's what you need to do.");
        });
    }

    @Test
    void theCrimsonIsle() {
        warp("crimson_isle", new Vec3(-411.5, 79, -440.5));
        var radar = hotspot(new Vec3(-415.5, 45, -441.5));
        for (var guides : List.of(List.of(byHand(), souls(), radar, quest(true), rescue(false)),
                List.of(byHand(), souls(), radar, quest(false), rescue(true)))) pairs(guides);
        breaksAndWarps(rescue(true), byHand());
    }

    /** On the stops of a mission there is no ground line, and what can wait does not bring one either. */
    @Test
    void noSoulBesideARescueRoute() {
        warp("crimson_isle", new Vec3(-581.5, 100, -690.5));
        var souls = souls();
        var line = byHand();
        settings.set(Setting.text("combat.rescue.learned", ""), "barbarian_C=-582,100,-691;-560,100,-691;-540,100,-691");
        var rescue = rescue(true);
        souls.begin.run();
        rescue.begin.run();
        game.ticks(40);
        assertEquals(List.of(), drawn(List.of(souls)));
        line.begin.run();
        assertEquals(List.of(line), drawn(List.of(souls, line)), "no guard is near a line of ours now");
        line.end.run();
        rescue.end.run();
        assertEquals(List.of(souls), drawn(List.of(souls, line)));
    }

    @Test
    void theWayOutOfTheBellyGoesBeforeTheLineAskedFor() {
        Vec3 pile = new Vec3(-546.5, 26, -883.5);
        warp("crimson_isle", pile.add(1, 0, 0));
        var line = byHand();
        var values = game.session().values();
        var active = ValueKey.of("world.guide_line_active", Boolean.class);
        line.begin.run();
        assertEquals(List.of(line), drawn(List.of(line)));
        area("Belly of the Beast");
        var seen = new SeenEntity[2];
        for (int i = 0; i < 2; i++) seen[i] = new SeenEntity(10 + i, SeenEntity.HEAD, "HEAVY_PEARL",
                pile.x(), pile.y() + 1.2 + i, pile.z(), 1, 2, "hash", 1L);
        read(seen);
        game.ticks(20);
        assertEquals(List.of(), drawn(List.of(line)));
        assertTrue(values.get(active).orElseThrow(), "it is still set");
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Beam b
                && (b.argb() & 0xFFFFFF) == line.color), "and marked");
        int before = asked.get("GuideLine");
        game.ticks(40);
        assertEquals(before, asked.get("GuideLine"));
        area("Matriarch's Lair");
        assertEquals(List.of(line), drawn(List.of(line)), "back at once");
        assertEquals(List.of(), game.errors());
    }

    @AfterEach
    void onlyWhatATestBroke() {
        assertTrue(game.errors().stream().allMatch(e -> e.contains("broken") || e.contains("a test")), "" + game.errors());
    }
}
