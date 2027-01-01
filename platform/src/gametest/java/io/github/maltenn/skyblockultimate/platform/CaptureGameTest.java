package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.zip.GZIPInputStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;

/** A silent recording (docs/guides/capture.md) of a chat line, a drop, a dungeon map, a clicked menu, a few steps, a command and an alert. */
final class CaptureGameTest {
    private CaptureGameTest() {
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        Path folder = context.computeOnClient(c -> c.gameDirectory.toPath().resolve("skyblockultimate/captures"));
        delete(folder);
        var guard = new AtomicReference<Subscription>();
        context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "dungeon", "Dungeon")));
        try {
            context.waitTicks(5);
            check.accept("nothing is captured before the player asks", !Files.exists(folder));
            String said = context.computeOnClient(c -> mod.liveCapture().run("on"));
            check.accept("capture says it is on and stays here: " + said, said.contains("stays on this PC"));
            context.waitTicks(3);
            check.accept("it shows nothing while it runs", context.computeOnClient(c -> mod.hud().runtime().drawnRects().keySet().stream()
                    .noneMatch(id -> id.value().contains("record") || id.value().contains("guide"))));
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.STICK, 2));
                player.getInventory().setItem(8, MapItem.create(player.level(), 0, 0, (byte) 0, true, false));
            });
            context.waitTicks(20);
            context.runOnClient(c -> c.gameMode.dropItem(c.player, false));
            guard.set(context.computeOnClient(c -> mod.services().itemGuard().add(Id.of("items.capture_test"), (item, action) ->
                    action == ItemGuard.Action.USE || action == ItemGuard.Action.CLOSE ? Optional.of("test") : Optional.empty())));
            context.runOnClient(c -> {
                var probe = new ItemStack(Items.FEATHER);
                var data = new CompoundTag();
                data.putString("id", "SBU_PROBE");
                probe.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
                var before = c.player.getMainHandItem();
                c.player.setItemInHand(InteractionHand.MAIN_HAND, probe);
                c.gameMode.useItem(c.player, InteractionHand.MAIN_HAND);
                c.player.setItemInHand(InteractionHand.MAIN_HAND, before);
            });
            world.getServer().runCommand("tellraw @a \"SBU capture probe\"");
            // Something the recording guide still asks for: once it is in a capture, nobody has to record it again.
            var wanted = context.computeOnClient(c -> {
                var open = mod.guide().guide().remaining().stream().map(RecordingGuide.Item::key).toList();
                return mod.session().patterns().entries().stream().map(PatternCatalog.Entry::declared)
                        .filter(p -> p.key().value().startsWith("chat.mining.") && open.contains(p.key())).findFirst().orElseThrow();
            });
            String line = CleanText.clean(wanted.examples().getFirst());
            world.getServer().runCommand("tellraw @a " + new com.google.gson.JsonPrimitive(line));
            world.getServer().runCommand("tellraw @a \"Party > [MVP+] Somebody: a secret\"");
            world.getServer().runCommand("execute as @a at @s run tp @s ~0.5 ~ ~");
            context.runOnClient(c -> mod.services().alerts().forFeature(Id.of("garden.pests")).title("Pests in plot 4", 1));
            context.waitTicks(5);
            context.runOnClient(c -> c.player.connection.sendCommand("msg Somebody a secret"));
            world.getServer().runOnServer(server -> {
                var chest = new SimpleContainer(27);
                chest.setItem(11, new ItemStack(Items.PAPER)); // the click takes this one
                chest.setItem(12, new ItemStack(Items.FEATHER));
                server.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider(
                        (id, inventory, p) -> ChestMenu.threeRows(id, inventory, chest), Component.literal("Commissions")));
            });
            context.waitTicks(10);
            context.runOnClient(c -> c.gameMode.handleContainerInput(c.player.containerMenu.containerId, 11, 0,
                    ContainerInput.PICKUP, c.player));
            context.waitTicks(5);
            context.runOnClient(c -> ItemGuardHook.mayClose((AbstractContainerScreen<?>) c.gui.screen()));
            context.runOnClient(c -> mod.liveCapture().run("off"));
            check.accept("the recording guide counts " + wanted.key(), context.computeOnClient(c -> mod.guide().guide().items().stream()
                    .anyMatch(item -> item.key().equals(wanted.key()) && item.done())));
            check.accept("and says nothing about it", context.computeOnClient(c -> ((ChatStyle.View) c.gui.hud.getChat()).sbu$messages()
                    .stream().noneMatch(m -> m.content().getString().contains("Captured: "))));
            List<TimedFact> facts = read(context, folder);
            check.accept("the capture has facts (" + facts.size() + ")", !facts.isEmpty());
            check.accept("each has its time", facts.stream().allMatch(f -> f.at() != null));
            has(check, facts, "a chat line", f -> f instanceof Facts.Chat c && c.text().plain().equals("SBU capture probe"));
            has(check, facts, "where the player stands", f -> f instanceof Facts.Pose);
            has(check, facts, "the alert and who gave it", f -> f instanceof Facts.Shown s
                    && s.id().equals("garden.pests") && s.text().contains("Pests in plot 4"));
            has(check, facts, "the menu", f -> f instanceof Facts.MenuContents m && m.items().size() == 2);
            has(check, facts, "the click", f -> f.equals(new Facts.MenuClick(11, 0)));
            has(check, facts, "what the player holds", f -> f instanceof Facts.Held h && h.item().equals("minecraft:stick"));
            has(check, facts, "the drop", f -> f instanceof Facts.ItemTry t && t.how().equals("drop") && t.sent()
                    && t.item().equals("minecraft:stick"));
            has(check, facts, "the stopped right click", f -> f.equals(new Facts.ItemTry("use", -1, "SBU_PROBE", "Feather", false)));
            has(check, facts, "the menu that stayed open", f -> f instanceof Facts.ItemTry t && t.how().equals("close")
                    && t.slot() == 12 && !t.sent());
            has(check, facts, "the dungeon map", f -> f instanceof Facts.DungeonMap m && m.colors() != null);
            has(check, facts, "the command's first word", f -> f.equals(new Facts.Command("msg")));
            check.accept("what players write is not in it", facts.stream().noneMatch(f ->
                    f.fact() instanceof Facts.Chat c && c.text().plain().startsWith("Party >")
                            || f.fact() instanceof Facts.Command sent && sent.text().contains("secret")));
            check.accept("off is off after a restart too", !Files.exists(folder.resolve("on")));
        } finally {
            context.runOnClient(c -> {
                if (guard.get() != null) guard.get().close();
                mod.liveCapture().run("off");
                c.player.closeContainer();
            });
            context.waitTicks(5);
            delete(folder);
        }
    }

    private static void has(BiConsumer<String, Boolean> check, List<TimedFact> facts, String what, Predicate<Fact> wanted) {
        check.accept("the capture has " + what, facts.stream().map(TimedFact::fact).anyMatch(wanted));
    }

    /** The end is written on another thread: a file that is not whole yet is read again. */
    private static List<TimedFact> read(ClientGameTestContext context, Path folder) {
        for (int i = 0; i < 100; i++) {
            context.waitTicks(1);
            try (var files = Files.list(folder)) {
                Path file = files.filter(f -> f.toString().endsWith(".gz")).findFirst().orElseThrow();
                try (var in = new GZIPInputStream(Files.newInputStream(file))) {
                    return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().map(FactCodec::decode).toList();
                }
            } catch (IOException | java.util.NoSuchElementException notYet) {
                // once more
            }
        }
        return List.of();
    }

    private static void delete(Path folder) {
        if (!Files.isDirectory(folder)) return;
        try (var files = Files.list(folder)) {
            for (Path file : files.toList()) Files.delete(file);
            Files.delete(folder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
