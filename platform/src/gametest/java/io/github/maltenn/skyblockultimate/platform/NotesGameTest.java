package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.NoteScreen;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;

/**
 * In-game notes with the real keys (docs/guides/notes.md): the note key after an alert is gone, the
 * box over a chest and back, a menu opening while a note is being typed, and {@code /sbu note} in chat.
 */
final class NotesGameTest {
    private static final Facts.Location HUB = new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub");

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    NotesGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                  BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        delete();
        context.runOnClient(c -> {
            mod.notes().fact(mod.ticks(), HUB);
            mod.session().accept(HUB);
        });
        world.getServer().runCommand("tellraw @a \"SBU note probe\"");
        context.waitTicks(5);
        try {
            key();
            overAMenu();
            aMenuOpensMeanwhile();
            chat();
        } finally {
            context.setScreen(() -> null);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(3);
            delete();
        }
    }

    private boolean boxOpen() {
        return context.computeOnClient(c -> c.gui.screen() instanceof NoteScreen);
    }

    private void type(int... keys) {
        for (int key : keys) {
            context.getInput().pressKey(key);
            context.waitTicks(1);
        }
    }

    /** The note key a while after a banner: the box offers the banner's feature, one click picks it. */
    private void key() {
        context.runOnClient(c -> mod.services().alerts().forFeature(Id.of("garden.pests")).title("Pests in plot 4", 1));
        context.waitTicks(40);
        context.getInput().pressKey(InputConstants.KEY_BACKSLASH);
        context.waitTicks(12);
        check.accept("the note key opens the note box", boxOpen());
        if (!boxOpen()) return;
        type(InputConstants.KEY_W, InputConstants.KEY_H, InputConstants.KEY_Y);
        double[] chip = context.computeOnClient(c -> ((NoteScreen) c.gui.screen()).page().children().stream()
                .filter(child -> child.label().equals("Pests in plot 4")).findFirst().map(child -> new double[] {
                        child.bounds().centerX() * c.getWindow().getGuiScale(),
                        child.bounds().centerY() * c.getWindow().getGuiScale()}).orElse(null));
        check.accept("a banner that is gone is still offered", chip != null);
        if (chip != null) {
            context.getInput().setCursorPos(chip[0], chip[1]);
            context.waitTicks(1);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(1);
        }
        context.takeScreenshot("sbu-note-box");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        check.accept("Enter closes the note box", context.computeOnClient(c -> c.gui.screen() == null));
        JsonObject note = newest(1);
        if (note == null) return;
        check.accept("the note has the typed words", note.get("text").getAsString().equals("why"));
        check.accept("the note points at the feature " + note.get("about"),
                note.get("about").toString().equals("[\"garden.pests\"]"));
        check.accept("the note knows the island",
                "hub".equals(note.getAsJsonObject("where").get("island").getAsString()));
        check.accept("the note has the diagnostics report", note.getAsJsonArray("diagnostics").size() > 10);
        Path json = notes().getFirst();
        String base = json.toString().replaceFirst("\\.json$", "");
        try {
            try (var image = NativeImage.read(Files.readAllBytes(Path.of(base + ".png")))) {
                int width = context.computeOnClient(c -> c.getWindow().getWidth());
                check.accept("the picture is the whole screen (" + image.getWidth() + " of " + width + ")",
                        image.getWidth() == width);
            }
            var facts = Files.readAllLines(Path.of(base + ".jsonl")).stream().map(FactCodec::decode).toList();
            check.accept("the last minute is replayable (" + facts.size() + " facts)", facts.stream().anyMatch(f ->
                    f.fact() instanceof Facts.Chat said && said.text().plain().contains("SBU note probe"))
                    && facts.stream().anyMatch(f -> f.fact().equals(HUB)));
            Files.copy(Path.of(base + ".png"), context.computeOnClient(c -> c.gameDirectory.toPath())
                    .resolve("screenshots/sbu-note-saved-picture.png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void openChest(String title) {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, new SimpleContainer(27)),
                        Component.literal(title))));
        context.waitTicks(10);
    }

    /** Escape drops the note and gives the menu back. */
    private void overAMenu() {
        openChest("Note chest");
        context.getInput().pressKey(InputConstants.KEY_BACKSLASH);
        context.waitTicks(3);
        check.accept("the note key works over a menu", boxOpen());
        type(InputConstants.KEY_A);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        check.accept("Escape brings the menu back", context.computeOnClient(c ->
                c.gui.screen() instanceof ContainerScreen screen && c.player.containerMenu == screen.getMenu()));
        context.waitTicks(20);
        check.accept("Escape saves nothing", notes().size() == 1);
    }

    /** The server opens another menu while the player types: the words are kept as a note. */
    private void aMenuOpensMeanwhile() {
        context.getInput().pressKey(InputConstants.KEY_BACKSLASH);
        context.waitTicks(3);
        type(InputConstants.KEY_H, InputConstants.KEY_I);
        openChest("Another chest");
        JsonObject note = newest(2);
        if (note == null) return;
        check.accept("a note cut off by a menu is kept", note.get("text").getAsString().equals("hi"));
        check.accept("and knows the menu it was about " + note.get("screen"),
                note.has("screen") && note.getAsJsonObject("screen").get("title").getAsString().equals("Note chest"));
        check.accept("the new menu stays open", context.computeOnClient(c -> c.gui.screen() instanceof ContainerScreen));
        context.runOnClient(c -> c.player.closeContainer());
        context.waitTicks(3);
    }

    private void chat() {
        context.setScreen(() -> new ChatScreen("/sbu note", false));
        context.waitTicks(4);
        context.setScreen(() -> null);
        context.waitTicks(20);
        check.accept("a chat closed without sending saves nothing", notes().size() == 2);
        context.setScreen(() -> new ChatScreen("/sbu note the clock is too big", false));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        JsonObject note = newest(3);
        check.accept("/sbu note saves its text", note != null
                && note.get("text").getAsString().equals("the clock is too big"));
        context.setScreen(() -> new ChatScreen("/sbu note", false));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(5);
        check.accept("/sbu note alone opens the box", boxOpen());
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    /** Waits for the {@code count}th note and reads it, or fails the check. */
    private JsonObject newest(int count) {
        for (int i = 0; i < 200 && notes().size() < count; i++) {
            context.waitTicks(1);
        }
        List<Path> all = notes();
        check.accept("note " + count + " is saved", all.size() == count);
        try {
            return all.size() == count ? JsonParser.parseString(Files.readString(all.getLast())).getAsJsonObject() : null;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Oldest first: the names are times, and one test never writes two in the same second. */
    private List<Path> notes() {
        Path folder = mod.notes().folder();
        if (!Files.isDirectory(folder)) return List.of();
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> f.toString().endsWith(".json")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void delete() {
        Path folder = mod.notes().folder();
        if (!Files.isDirectory(folder)) return;
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) Files.delete(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
