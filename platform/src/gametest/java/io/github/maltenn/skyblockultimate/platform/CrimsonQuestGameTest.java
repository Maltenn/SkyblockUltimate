package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

/** From the Town Board to a faction quest and along a rescue route, on ground laid under the ways the mod knows. */
final class CrimsonQuestGameTest {
    private static final ValueKey<Object> NEXT = ValueKey.of("combat.crimson_quests_next", Object.class);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    CrimsonQuestGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        var back = client(() -> Minecraft.getInstance().player.position());
        var before = client(() -> mod.session().location());
        run("time set 13000");
        try {
            board();
            rescue();
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            context.setScreen(() -> null);
            run("time set noon");
            run("tp @a " + back.x + " " + back.y + " " + back.z);
            context.runOnClient(c -> {
                mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of()));
                mod.session().accept(before.orElse(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
                mod.kernel().features().refresh();
            });
            context.waitTicks(20);
        }
    }

    private void board() {
        run("tp @a -121.5 92 -754.5 90 4");
        context.waitTicks(20);
        run("fill -134 91 -766 -112 91 -744 crimson_nylium");
        run("tp @a -121.5 92 -754.5 90 4");
        isle("Mage", " ✖ Stamina Rank F", " ✖ Mana Ray x2", " ✖ Kada Lead x3", " ✖ Ashfang", " ✖ Rescue Mission");
        check.accept("nothing before the board", client(this::shapes).isEmpty());
        var menu = new SimpleContainer(54);
        for (int slot = 0; slot < 54; slot++)
            menu.setItem(slot, SbuClientGameTest.skyblockItem(Items.GLASS_PANE, "", " "));
        menu.setItem(22, SbuClientGameTest.skyblockItem(Items.BOOK, "", "§aⒸ Mana Ray §8x2", "§7Fish up §b2x Mana Ray§7.", "",
                "§7Rewards:", " §8+§d50 Mage Reputation"));
        menu.setItem(49, SbuClientGameTest.skyblockItem(Items.BARRIER, "", "§cClose"));
        SbuClientGameTest.open(context, world, menu, 6, "Fishing");
        context.waitTicks(20);
        SbuClientGameTest.clearToasts(context);
        SbuClientGameTest.frameShot(context, "sbu-quest-board");
        context.setScreen(() -> null);
        until(() -> lines(shapes()).size() > 10);
        check.accept("the way begins", client(() -> lines(shapes())).size() > 10);
        check.accept("and the card", !client(this::next).isEmpty());
        picture("sbu-quest-way");
        say("faction mana ray");
        until(() -> next().contains("Mana Ray"));
        picture("sbu-quest-fish");
        say("faction ashfang");
        until(() -> next().contains("Ashfang"));
        picture("sbu-quest-boss");
        say("faction stop");
        context.waitTicks(3);
        check.accept("and nothing when stopped", client(this::shapes).isEmpty());
    }

    private void rescue() {
        run("tp @a -677.5 124 -977.5 125 12");
        context.waitTicks(20);
        run("fill -686 123 -986 -670 123 -970 blackstone");
        run("tp @a -677.5 124 -977.5 125 12");
        isle("Mage", " ✖ Rescue Mission");
        chat("[NPC] Rescue Recruiter: You want to help us rescue a hostage from those filthy brutes over there?");
        context.runOnClient(c -> {
            mod.session().accept(new Facts.MenuOpened(98, GameText.of("Rescue"), 54));
            mod.session().accept(new Facts.MenuContents(98, List.of(new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(
                    22, "minecraft:book", null, 1, GameText.of("Ⓐ Rescue Mission"), List.of()))));
            mod.session().accept(new Facts.MenuClosed(98));
        });
        chat("[NPC] Undercover Agent: Here's what you need to do.");
        until(() -> lines(shapes()).size() > 10);
        check.accept("a trail along the stops", client(() -> lines(shapes())).size() > 10);
        // Past the first stops, to a straight stretch.
        for (var stop : List.of("-677 124 -978", "-679 125 -980", "-682 127 -980", "-683 128 -983", "-683 127 -985",
                "-683 126 -989", "-685 127 -993", "-684 128 -997", "-684 128 -1004", "-688 129 -1005")) {
            var at = stop.split(" ");
            run("fill " + at[0] + " " + (Integer.parseInt(at[1]) - 1) + " " + at[2] + " " + at[0] + " " + (Integer.parseInt(at[1]) - 1)
                    + " " + at[2] + " blackstone");
            run("tp @a " + (Integer.parseInt(at[0]) + .5) + " " + at[1] + " " + (Integer.parseInt(at[2]) + .5) + " 90 14");
            context.waitTicks(12);
        }
        picture("sbu-quest-rescue");
        chat("You completed your rescue quest! Visit the Town Board to claim the rewards.");
        context.waitTicks(5);
        say("faction stop");
    }

    /** Lays ground under the way first: the island itself is not there. */
    private void picture(String name) {
        for (int i = 0; i < 2; i++) {
            for (var line : client(() -> lines(shapes()))) {
                var to = line.to();
                if (Math.abs(to.x() - line.from().x()) > 30) continue;
                for (double at = 0; at <= 1; at += .25) {
                    int x = (int) Math.floor(line.from().x() + (to.x() - line.from().x()) * at);
                    int y = (int) Math.floor(line.from().y() - .6 + (to.y() - line.from().y()) * at) - 1;
                    int z = (int) Math.floor(line.from().z() + (to.z() - line.from().z()) * at);
                    run("fill " + (x - 2) + " " + y + " " + (z - 2) + " " + (x + 2) + " " + y + " " + (z + 2)
                            + " crimson_nylium replace air");
                }
            }
            context.waitTicks(20);
        }
        SbuClientGameTest.clearToasts(context);
        SbuClientGameTest.frameShot(context, name);
    }

    private static List<Shape.Line> lines(List<Shape> shapes) {
        return shapes.stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
    }

    private List<Shape> shapes() {
        return mod.services().worldShapes().shapes();
    }

    private String next() {
        return mod.session().values().get(NEXT).map(Object::toString).orElse("");
    }

    private void isle(String side, String... quests) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "crimson_isle", null));
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                    List.of(GameText.of("12/22/26 m12B"), GameText.of(" ⏣ Community Center"))));
            mod.kernel().features().refresh();
        });
        context.waitTicks(20);
        context.runOnClient(c -> mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.concat(
                Stream.of("Info", side + " Reputation:", " 3,265", "Faction Quests:"), Stream.of(quests)).map(GameText::of).toList())));
        context.waitTicks(10);
    }

    private void chat(String line) {
        context.runOnClient(c -> mod.session().accept(new Facts.Chat(GameText.of(line), false)));
        context.waitTicks(3);
    }

    private void say(String command) {
        context.runOnClient(c -> mod.services().modCommands().run(command));
        context.waitTicks(3);
    }

    private void until(BooleanSupplier done) {
        long end = System.nanoTime() + 30_000_000_000L;
        while (!client(done::getAsBoolean) && System.nanoTime() < end) context.waitTicks(2);
    }

    private <T> T client(Supplier<T> read) { return context.computeOnClient(c -> read.get()); }

    private void run(String command) { world.getServer().runCommand(command); }
}
