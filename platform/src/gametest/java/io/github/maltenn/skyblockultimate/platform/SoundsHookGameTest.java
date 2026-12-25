package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import javax.sound.sampled.LineUnavailableException;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.phys.Vec3;

/**
 * What reaches the game's sound engine: a sound a feature quiets does not, every other one does. Then our own sounds on
 * signs and slots, and the player's own sound files. The engine reports a play before it needs a sound device.
 */
final class SoundsHookGameTest {
    private static final String FLAP = "minecraft:entity.phantom.flap";
    private static final String CRY = "minecraft:entity.phantom.ambient";
    private static final String HARP = "minecraft:block.note_block.harp";
    private static final Id OWNER = Id.of("test.sounds");
    /** Listens to every sound, so these checks could not tell whether their own watch is closed. */
    private static final Setting<Boolean> MUTE_LIST = Setting.toggle("everyday.mute_sounds.enabled", true);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final List<String> played = new CopyOnWriteArrayList<>();

    SoundsHookGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        muteList(false);
        context.waitTicks(2);
        SoundEventListener engine = (sound, events, range, _) -> played.add(sound.getIdentifier().toString());
        context.runOnClient(c -> c.getSoundManager().addListener(engine));
        try {
            context.runOnClient(c -> {
                Sounds sounds = mod.kernel().services().get(Sounds.class);
                check.accept("the sound hook is in place", sounds.available() && sounds.quietAvailable() && sounds.quietWornAvailable());
                quiet(sounds);
                watch(sounds);
                throwing(sounds);
                worn(sounds);
                check.accept("the sound hook is still in place", sounds.available() && sounds.quietAvailable() && sounds.quietWornAvailable());
            });
            sign();
            slots();
            files();
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> c.getSoundManager().removeListener(engine));
            muteList(true);
        }
    }

    /** A switch counts from the next refresh on, which may be a while after it was set. */
    private void muteList(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().set(MUTE_LIST, on);
            mod.kernel().features().refresh();
        });
    }

    /** Whether the engine got the sound. */
    private boolean plays(SoundEvent event, Vec3 at) {
        var client = Minecraft.getInstance();
        int before = played.size();
        client.getSoundManager().play(new SimpleSoundInstance(event, SoundSource.HOSTILE, 1, 1, client.player.getRandom(), at.x, at.y, at.z));
        return played.subList(before, played.size()).contains(event.location().toString());
    }

    private boolean interfacePlays(SoundEvent event) {
        int before = played.size();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(event), 1, 1));
        return played.subList(before, played.size()).contains(event.location().toString());
    }

    private static Vec3 here() {
        return Minecraft.getInstance().player.position();
    }

    private void quiet(Sounds sounds) {
        check.accept("without a rule both play", plays(SoundEvents.PHANTOM_FLAP, here()) && plays(SoundEvents.PHANTOM_AMBIENT, here()));
        var mute = sounds.quiet(Map.of("entity.phantom.flap", 0));
        var thin = sounds.quiet(Map.of(FLAP, 1000, CRY, 60_000));
        long before = sounds.quieted(Set.of(FLAP));
        check.accept("a quieted sound does not play", !plays(SoundEvents.PHANTOM_FLAP, here()) && sounds.quieted(Set.of(FLAP)) == before + 1);
        check.accept("a thinned one plays once", plays(SoundEvents.PHANTOM_AMBIENT, here()) && !plays(SoundEvents.PHANTOM_AMBIENT, here()));
        check.accept("another sound plays", plays(SoundEvents.PHANTOM_BITE, here()));
        check.accept("the same sound as part of a menu plays", interfacePlays(SoundEvents.PHANTOM_FLAP));
        mute.close();
        check.accept("with the mute gone the gap of the other rule holds", plays(SoundEvents.PHANTOM_FLAP, here())
                && !plays(SoundEvents.PHANTOM_FLAP, here()));
        thin.close();
        mute.close();
        check.accept("with every rule gone all play", plays(SoundEvents.PHANTOM_FLAP, here()) && plays(SoundEvents.PHANTOM_FLAP, here())
                && plays(SoundEvents.PHANTOM_AMBIENT, here()));
    }

    private void watch(Sounds sounds) {
        var heard = new ArrayList<SoundHeard>();
        var last = new SoundHeard[1];
        var listener = mod.kernel().events().subscribe(OWNER, SoundHeard.class, EventPriority.NORMAL, sound -> {
            heard.add(sound);
            if (sound.id().equals(FLAP) && sound.position().x() > here().x + 5) sounds.quietCurrent(sound);
            if (last[0] != null) sounds.quietCurrent(last[0]); // an old one: does nothing
            last[0] = sound;
        });
        var watch = sounds.watchAll();
        try {
            var far = here().add(9, 0, 0);
            check.accept("every sound is observed", plays(SoundEvents.PHANTOM_BITE, here()) && heard.size() == 1
                    && heard.getFirst().id().equals("minecraft:entity.phantom.bite") && !heard.getFirst().relative()
                    && heard.getFirst().position().distanceTo(new io.github.maltenn.skyblockultimate.api.world.Vec3(
                            here().x, here().y, here().z)) < .01);
            check.accept("one play is stopped by what it is and where", !plays(SoundEvents.PHANTOM_FLAP, far));
            check.accept("the same sound elsewhere plays", plays(SoundEvents.PHANTOM_FLAP, here()));
            check.accept("the next one is not stopped with it", plays(SoundEvents.PHANTOM_AMBIENT, far));
            check.accept("a menu sound is observed and never stopped", interfacePlays(SoundEvents.PHANTOM_FLAP)
                    && heard.getLast().relative());
        } finally {
            watch.close();
            watch.close();
        }
        int before = heard.size();
        check.accept("closed, nothing is observed", plays(SoundEvents.PHANTOM_FLAP, here().add(9, 0, 0)) && heard.size() == before);
        listener.close();
    }

    private void throwing(Sounds sounds) {
        var heard = new ArrayList<String>();
        var first = mod.kernel().events().subscribe(OWNER, SoundHeard.class, EventPriority.EARLY, sound -> {
            sounds.quietCurrent(sound);
            throw new IllegalStateException("thrown by the game test, on purpose");
        });
        var second = mod.kernel().events().subscribe(OWNER, SoundHeard.class, EventPriority.LATE, sound -> {
            heard.add(sound.id());
            // A listener may play a cue of its own.
            if (sound.id().equals(FLAP)) check.accept("a cue from a listener is decided on its own", plays(SoundEvents.PHANTOM_BITE, here()));
        });
        var watch = sounds.watch(Set.of(FLAP));
        try {
            check.accept("what a listener decided before it threw still counts", !plays(SoundEvents.PHANTOM_FLAP, here()));
            check.accept("the next listener heard it too", heard.equals(List.of(FLAP)));
            check.accept("sounds are still observed after a throw", sounds.available());
            first.close();
            check.accept("without the listener that threw it plays", plays(SoundEvents.PHANTOM_FLAP, here()));
        } finally {
            first.close();
            second.close();
            watch.close();
        }
    }

    private void worn(Sounds sounds) {
        var player = Minecraft.getInstance().player;
        var before = player.getItemBySlot(EquipmentSlot.LEGS);
        var center = Vec3.atCenterOf(player.blockPosition());
        var harp = SoundEvents.NOTE_BLOCK_HARP.value();
        try {
            player.setItemSlot(EquipmentSlot.LEGS, SbuClientGameTest.skyblockItem(Items.LEATHER_LEGGINGS, "SBU_TEST_PANTS", "Test Pants"));
            var others = sounds.quietWorn(new Sounds.WornSource(Set.of(HARP), "SBU_TEST_PANTS", 5, true, false));
            check.accept("others' pants do not quiet one's own", plays(harp, center));
            others.close();
            var own = sounds.quietWorn(new Sounds.WornSource(Set.of(HARP), "SBU_TEST_PANTS", 5, false, true));
            check.accept("the pants' own notes do not play", !plays(harp, center));
            check.accept("a note block further away does", plays(harp, center.add(8, 0, 0)));
            check.accept("and any other sound", plays(SoundEvents.PHANTOM_BITE, center));
            own.close();
            check.accept("closed, the notes play again", plays(harp, center));
        } finally {
            player.setItemSlot(EquipmentSlot.LEGS, before);
        }
    }

    private long count(String prefix) {
        return played.stream().filter(id -> id.startsWith("skyblockultimate:ui." + prefix)).count();
    }

    private void sign() {
        var settings = mod.kernel().settings();
        context.runOnClient(c -> settings.override(MenuSounds.TYPING, true));
        context.setScreen(() -> {
            var client = Minecraft.getInstance();
            var sign = new SignBlockEntity(client.player.blockPosition(), Blocks.OAK_SIGN.defaultBlockState());
            sign.setLevel(client.level);
            return new SignEditScreen(sign, SignTextSlot.FRONT, false);
        });
        try {
            context.waitTicks(4);
            long keys = count("key"), spaces = count("space"), deleted = count("delete");
            context.getInput().typeChars("ab");
            context.waitTicks(2);
            check.accept("typing on a sign is heard, once a letter", count("key") == keys + 2 && count("space") == spaces);
            context.getInput().typeChars(" ");
            context.waitTicks(2);
            check.accept("a space has its own sound", count("space") == spaces + 1 && count("key") == keys + 2);
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
            context.waitTicks(2);
            check.accept("and deleting too", count("delete") == deleted + 1 && count("key") == keys + 2);
            context.runOnClient(c -> settings.override(MenuSounds.TYPING, false));
            context.getInput().typeChars("c ");
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
            context.waitTicks(2);
            check.accept("switched off a sign is silent", count("key") == keys + 2 && count("space") == spaces + 1
                    && count("delete") == deleted + 1);
        } finally {
            context.runOnClient(c -> settings.clearOverride(MenuSounds.TYPING));
            context.setScreen(() -> null);
            context.waitTicks(2);
        }
    }

    private void slots() {
        var settings = mod.kernel().settings();
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("item replace entity @a inventory.4 with minecraft:cobblestone 3");
        world.getServer().runCommand("item replace entity @a inventory.5 with minecraft:air");
        context.waitFor(c -> !c.player.isCreative() && c.player.getInventory().getItem(13).is(Items.COBBLESTONE), 100);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        try {
            context.waitTicks(4);
            long up = count("pick_up"), down = count("put_down"), click = count("click");
            click(14, true);
            check.accept("an empty hand on an empty slot is silent", count("pick_up") == up && count("put_down") == down);
            click(13, true);
            check.accept("picking up is heard", count("pick_up") == up + 1 && count("put_down") == down);
            context.waitTicks(10); // else it is a double click
            click(14, true);
            check.accept("putting down is heard", count("pick_up") == up + 1 && count("put_down") == down + 1);
            check.accept("neither sounds like a button", count("click") == click);
            context.runOnClient(c -> settings.override(MenuSounds.ITEMS, false));
            context.waitTicks(10);
            click(14, true);
            check.accept("switched off it is silent", count("pick_up") == up + 1
                    && context.computeOnClient(c -> c.player.inventoryMenu.getCarried().is(Items.COBBLESTONE)));
            click(14, true);
            context.runOnClient(c -> settings.clearOverride(MenuSounds.ITEMS));
            context.setScreen(() -> null);
            context.waitTicks(3);

            var menu = new SimpleContainer(27);
            menu.setItem(13, new ItemStack(Items.PAPER));
            menu.getItem(13).set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Settings"));
            SbuClientGameTest.open(context, world, menu, 3, "SkyBlock Menu");
            context.waitFor(c -> mod.session().values().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.MENU)
                    .filter("skyblock_menu"::equals).isPresent(), 100);
            long clicks = count("click");
            up = count("pick_up");
            click(13, false);
            check.accept("a button of a SkyBlock menu clicks", count("click") == clicks + 1 && count("pick_up") == up);
        } finally {
            context.runOnClient(c -> settings.clearOverride(MenuSounds.ITEMS));
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.setScreen(() -> null);
            context.waitTicks(3);
            world.getServer().runCommand("item replace entity @a inventory.4 with minecraft:air");
            world.getServer().runCommand("item replace entity @a inventory.5 with minecraft:air");
            world.getServer().runCommand("clear @a minecraft:paper");
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(3);
        }
    }

    private void click(int slot, boolean own) {
        double[] at = SbuClientGameTest.slotCentre(context, slot, own);
        if (at == null) throw new AssertionError("slot " + slot + " is not on screen");
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    /** A stand-in for the sound card that keeps what it was given. */
    private static final class Speaker {
        final List<byte[]> samples = new CopyOnWriteArrayList<>();
        final List<AudioFormat> formats = new CopyOnWriteArrayList<>();
        final List<Runnable> stops = new CopyOnWriteArrayList<>();
        final List<Clip> closed = new CopyOnWriteArrayList<>();

        Clip clip() {
            var listeners = new ArrayList<LineListener>();
            return (Clip) Proxy.newProxyInstance(Speaker.class.getClassLoader(), new Class<?>[] {Clip.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "open" -> {
                        if (((AudioFormat) args[0]).getSampleRate() <= 0) throw new LineUnavailableException("format");
                        formats.add((AudioFormat) args[0]);
                        samples.add((byte[]) args[1]);
                    }
                    case "addLineListener" -> listeners.add((LineListener) args[0]);
                    case "start" -> stops.add(((Clip) proxy)::stop);
                    case "stop" -> {
                        var told = List.copyOf(listeners);
                        listeners.clear(); // a clip stops once
                        told.forEach(l -> l.update(new LineEvent((Clip) proxy, LineEvent.Type.STOP, 0)));
                    }
                    case "close" -> closed.add((Clip) proxy);
                    case "hashCode" -> {
                        return System.identityHashCode(proxy);
                    }
                    case "equals" -> {
                        return proxy == args[0];
                    }
                    default -> { }
                }
                return null;
            });
        }
    }

    private void files() {
        Path folder = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize().resolve("sbu-test-sounds");
        var speaker = new Speaker();
        var player = new FilePlayer(folder, task -> Minecraft.getInstance().execute(task), speaker::clip);
        try {
            folder = Files.createDirectories(folder);
            Path wav = wav(folder.resolve("good.wav"), 1000, 400);
            Path ogg = folder.resolve("good.OGG");
            try (var in = Minecraft.class.getResourceAsStream("/assets/skyblockultimate/sounds/ui/click.ogg")) {
                Files.write(ogg, in.readAllBytes());
            }
            check.accept("a WAV plays", ends(player, wav, .5, 2).equals("started"));
            check.accept("at half the volume and twice the speed", speaker.samples.getLast().length == 800
                    && speaker.samples.getLast()[0] == (byte) 500 && speaker.samples.getLast()[1] == (byte) (500 >> 8)
                    && speaker.formats.getLast().getSampleRate() == 88_200);
            check.accept("an OGG plays", ends(player, ogg, 1, 1).equals("started") && speaker.samples.getLast().length > 1000
                    && speaker.formats.getLast().getSampleSizeInBits() == 16);
            check.accept("again, from memory, at full volume", ends(player, wav, 1, 1).equals("started")
                    && speaker.samples.getLast()[0] == (byte) 1000);
            wav(wav, 2000, 100);
            Files.setLastModifiedTime(wav, java.nio.file.attribute.FileTime.fromMillis(1_000_000));
            check.accept("a changed file is read again", ends(player, wav, 1, 1).equals("started")
                    && speaker.samples.getLast().length == 200);
            speaker.stops.forEach(Runnable::run);
            check.accept("an ended sound is closed", speaker.closed.size() == speaker.stops.size());

            byte[] whole = Files.readAllBytes(ogg);
            var broken = List.of(
                    Files.writeString(folder.resolve("text.wav"), "RIFF but no sound at all, only words"),
                    Files.write(folder.resolve("empty.wav"), new byte[0]),
                    wav(folder.resolve("silent.wav"), 1000, 0),
                    Files.writeString(folder.resolve("text.ogg"), "OggS but no sound at all, only words"),
                    Files.write(folder.resolve("empty.ogg"), new byte[0]),
                    Files.write(folder.resolve("header.ogg"), java.util.Arrays.copyOf(whole, 60)),
                    Files.write(folder.resolve("wav-inside.ogg"), Files.readAllBytes(wav)),
                    Files.write(folder.resolve("huge.wav"), new byte[4 * 1024 * 1024 + 1]),
                    Files.createDirectories(folder.resolve("folder.wav")),
                    folder.resolve("gone.wav"));
            for (Path file : broken) {
                int opened = speaker.samples.size();
                String end = ends(player, file, 1, 1);
                check.accept(file.getFileName() + " fails quietly (" + end + ")", end.equals("failed") && speaker.samples.size() == opened);
            }
            check.accept("and the good one still plays", player.available() && ends(player, wav, 1, 1).equals("started"));
            check.accept("a file outside the folder is refused", ends(player, folder.resolve("../options.txt"), 1, 1).equals("refused")
                    && ends(player, null, 1, 1).equals("refused"));

            speaker.stops.forEach(Runnable::run);
            crowd(player, speaker, wav);
            preview(player, speaker, wav);
            var none = new FilePlayer(folder, task -> Minecraft.getInstance().execute(task), () -> {
                throw new LineUnavailableException("no device");
            });
            check.accept("without a sound device it fails once and stops trying", ends(none, wav, 1, 1).equals("failed")
                    && !none.available() && ends(none, wav, 1, 1).equals("refused"));
        } catch (IOException e) {
            throw new AssertionError(e);
        } finally {
            delete(folder);
        }
    }

    /** At most four at once; one that ends makes room. */
    private void crowd(FilePlayer player, Speaker speaker, Path wav) {
        speaker.stops.clear();
        for (int i = 0; i < 4; i++) ends(player, wav, 1, 1);
        check.accept("four play at once", speaker.stops.size() == 4);
        player.play(wav, 1, 1, () -> { }, () -> { });
        context.waitTicks(20);
        check.accept("a fifth does not", speaker.stops.size() == 4);
        speaker.stops.getFirst().run();
        check.accept("one that ended makes room", ends(player, wav, 1, 1).equals("started") && speaker.stops.size() == 5);
        speaker.stops.stream().skip(1).forEach(Runnable::run);
        speaker.stops.clear();
    }

    private void preview(FilePlayer player, Speaker speaker, Path wav) {
        int closed = speaker.closed.size();
        player.preview(wav, 1, 1, () -> { });
        check.accept("a preview plays", until(() -> speaker.stops.size() == 1));
        // The clip is known only after its start: wait for the worker to be through.
        context.waitTicks(5);
        player.stopPreview();
        check.accept("and stops on request", until(() -> speaker.closed.size() == closed + 1));
        player.stopPreview();
        check.accept("muted needs no file at all", player.play(wav, 0, 1, () -> { }, () -> { }) && speaker.stops.size() == 1);
        speaker.stops.clear();
    }

    /** {@code started} or {@code failed} as reported on the client thread, {@code refused} when nothing was tried. */
    private String ends(FilePlayer player, Path file, double volume, double pitch) {
        var said = new CopyOnWriteArrayList<String>();
        boolean taken = context.computeOnClient(c -> player.play(file, volume, pitch, () -> said.add("started" + thread()),
                () -> said.add("failed" + thread())));
        if (!taken) return "refused";
        return until(() -> !said.isEmpty()) ? said.getFirst() : "nothing";
    }

    private static String thread() {
        return Minecraft.getInstance().isSameThread() ? "" : " on another thread";
    }

    private boolean until(java.util.function.BooleanSupplier state) {
        for (long end = System.nanoTime() + 20_000_000_000L; System.nanoTime() < end;) {
            if (context.computeOnClient(c -> state.getAsBoolean())) return true;
            context.waitTick();
        }
        return false;
    }

    /** Mono, 16 bit, {@code frames} samples of the same height. */
    private static Path wav(Path file, int height, int frames) throws IOException {
        byte[] data = new byte[frames * 2];
        for (int i = 0; i < data.length; i += 2) {
            data[i] = (byte) height;
            data[i + 1] = (byte) (height >> 8);
        }
        var format = new AudioFormat(44_100, 16, 1, true, false);
        try (var stream = new AudioInputStream(new ByteArrayInputStream(data), format, frames)) {
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, file.toFile());
        }
        return file;
    }

    private static void delete(Path folder) {
        try (var files = Files.walk(folder)) {
            for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(file);
        } catch (IOException left) {
            // Only the test's own folder.
        }
    }
}
