package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.alert.AlertLog;
import io.github.maltenn.skyblockultimate.core.world.GuideLineOrder;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.fact.CaptureFile;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import io.github.maltenn.skyblockultimate.platform.item.ItemTries;
import io.github.maltenn.skyblockultimate.platform.world.GameIds;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.DeflaterOutputStream;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.item.ItemStack;

/**
 * Silent recording (docs/guides/capture.md): once the player types {@code /sbu record silent}, or {@code /sbu capture on}, every visit to SkyBlock is
 * recorded until they type {@code off}, also after a restart. Beside what the game sent, a capture holds what the player
 * did (clicks, drops, commands, where they walked), what the players around them did, the dungeon map, and what the mod showed, each with its time, so that
 * {@code tools/capture/analyze.py} can tell where the mod waits longer than it has to.
 *
 * <p>It shows nothing while it runs. It only watches and writes to this computer. What players write to each other is left out.
 */
final class CaptureHost implements ModCommands.Command {
    private static final Id OWNER = Id.of("sbu.capture");
    /** All captures together. The oldest go first. */
    private static final long LIMIT_BYTES = 2L << 30;
    /** A file ends at the first warp after this long, so that what it says can be read while the game goes on. */
    private static final long ROLL_MILLIS = 20 * 60_000;
    /** Without a warp it ends here. */
    private static final long LONGEST_MILLIS = 60 * 60_000;
    /** Off SkyBlock for this long ends the file. A warp takes a few seconds. */
    private static final int AWAY_TICKS = 30 * 20;
    private static final int POSE_TICKS = 4;
    private static final int SHOWN_TICKS = 2;
    private static final int PEOPLE_TICKS = 10;
    /** The nearest ones: a full Hub has more than anybody will look at. */
    private static final int MOST_PEOPLE = 30;
    private static final int PARTICLE_TICKS = 10;
    private static final double PARTICLE_BLOCKS = 6;
    /** Colors that fade would make a kind of each step. */
    private static final int MOST_KINDS = 24;
    private static final Set<String> WITH_PLACE = Set.of("warp");
    private static final Pattern DIGITS = Pattern.compile("[0-9][0-9.,:]*");

    private final SkyblockUltimateClient mod;
    private final CaptureFile file;
    /** Exists while capturing is on. */
    private final Path mark;
    private final ChatClassifier chat;
    private boolean on;
    private int away;
    private Subscription watching;
    private long heard;
    private Map<String, String> cards = new HashMap<>();
    private Facts.Pose pose;
    private Facts.Guide guide;
    private ItemStack stack;
    private Facts.Held held;
    private Facts.People people;
    private MapPicture map;
    private final Map<String, Integer> particles = new HashMap<>();

    CaptureHost(SkyblockUltimateClient mod, Path folder) {
        this.mod = mod;
        file = new CaptureFile(folder, LIMIT_BYTES, InstantSource.system());
        mark = folder.resolve("on");
        chat = new ChatClassifier(mod.session().patterns());
        on = Files.exists(mark);
        ClientSendMessageEvents.COMMAND.register(this::commanded);
    }

    /** Whether it records every visit, also while no file is open. */
    boolean isOn() {
        return on;
    }

    boolean capturing() {
        return file.isOpen();
    }

    // ---- The command ----------------------------------------------------------------------------

    @Override
    public List<String> suggest(String typed) {
        return List.of("on", "off");
    }

    @Override
    public String run(String input) {
        switch (input.strip().toLowerCase(Locale.ROOT)) {
            case "" -> {
                return on ? "Silent recording is on, in " + file.folder() + ". /sbu record stop ends it"
                        : "Silent recording is off. /sbu record silent turns it on";
            }
            case "on" -> {
                try {
                    Files.createDirectories(mark.getParent());
                    if (!Files.exists(mark)) Files.createFile(mark);
                } catch (IOException e) {
                    throw new IllegalArgumentException("Silent recording could not start: " + e.getMessage());
                }
                on = true;
                return "Silent recording is on, also after a restart. It shows nothing and stays on this PC. /sbu record stop ends it";
            }
            case "off" -> {
                on = false;
                end();
                try {
                    Files.deleteIfExists(mark);
                } catch (IOException e) {
                    throw new IllegalArgumentException("Silent recording is off until you restart the game: " + e.getMessage());
                }
                return "Silent recording is off. The files are in " + file.folder();
            }
            default -> throw new IllegalArgumentException("Type /sbu capture on or /sbu capture off");
        }
    }

    // ---- What goes in ---------------------------------------------------------------------------

    /**
     * Every fact from the game, before anything reacts to it.
     *
     * @return whether it is in the capture: what players write to each other is not
     */
    boolean fact(long tick, Fact fact) {
        if (!file.isOpen()) return false;
        if (fact instanceof Facts.Connection(boolean connected) && connected && file.age() > ROLL_MILLIS) file.start();
        if (fact instanceof Facts.Chat line && !line.actionBar() && chat.classify(line.text().plain()).people()) return false;
        file.add(tick, fact);
        return true;
    }

    private void commanded(String command) {
        if (!file.isOpen()) return;
        String[] words = command.strip().split(" +", 3);
        // The rest may be a message to somebody.
        file.add(mod.ticks(), new Facts.Command(words.length > 1 && WITH_PLACE.contains(words[0])
                ? words[0] + " " + words[1] : words[0]));
    }

    /** After the features had their turn, so that what they show stands in the tick they show it. */
    void tick(Minecraft client) {
        boolean here = on && client.player != null && mod.session().context().onSkyblock();
        if (here && !file.isOpen()) begin();
        away = here ? 0 : away + 1;
        if (!file.isOpen()) return;
        if (away > AWAY_TICKS) {
            end();
            return;
        }
        String problem = file.takeProblem();
        if (problem != null) {
            on = false; // until the next start, so that a full disk does not say so every second
            end();
            OwnChat.mod("Silent recording stopped: " + problem);
            return;
        }
        if (file.age() > LONGEST_MILLIS) file.start();
        if (!here) return;
        long tick = mod.ticks();
        if (tick % POSE_TICKS == 0) {
            pose(client, tick);
            held(client, tick);
        }
        if (tick % PEOPLE_TICKS == 0) {
            people(client, tick);
            map(tick);
        }
        if (tick % PARTICLE_TICKS == 0 && !particles.isEmpty()) {
            file.add(tick, new Facts.ParticlesNear(particles));
            particles.clear();
        }
        if (tick % SHOWN_TICKS == 0) {
            alerts(tick);
            cards(tick);
            guide(tick);
        }
    }

    private void begin() {
        file.start();
        heard = System.currentTimeMillis();
        cards = new HashMap<>();
        pose = null;
        guide = null;
        stack = null;
        held = null;
        people = null;
        map = null;
        particles.clear();
        WorldSignals.listenPackets(this::particle);
        var clicks = mod.kernel().events().subscribe(OWNER, MenuClick.class, EventPriority.NORMAL,
                click -> file.add(mod.ticks(), new Facts.MenuClick(click.slot(), click.button())));
        var broken = mod.kernel().events().subscribe(OWNER, BlockMined.class, EventPriority.NORMAL,
                block -> file.add(mod.ticks(), new Facts.Broke(block.block(), (int) Math.floor(block.position().x()),
                        (int) Math.floor(block.position().y()), (int) Math.floor(block.position().z()))));
        ItemTries.listen((how, slot, item, sent) ->
                file.add(mod.ticks(), new Facts.ItemTry(how, slot, id(item), ItemBridge.plain(item).name(), sent)));
        var maps = mod.kernel().services().get(DungeonMaps.class).watch();
        var mobs = mod.session().mobs().need();
        watching = () -> {
            clicks.close();
            broken.close();
            ItemTries.listen(null);
            WorldSignals.listenPackets(null);
            maps.close();
            mobs.close();
        };
    }

    private void end() {
        if (watching != null) watching.close();
        watching = null;
        file.stop();
    }

    void shutdown() throws InterruptedException {
        end();
        file.shutdown();
    }

    private void pose(Minecraft client, long tick) {
        var player = client.player;
        var now = new Facts.Pose(round(player.getX()), round(player.getY()), round(player.getZ()),
                Math.round(player.getYRot()), Math.round(player.getXRot()), player.onGround());
        if (now.equals(pose)) return;
        pose = now;
        file.add(tick, now);
    }

    private void held(Minecraft client, long tick) {
        int slot = client.player.getInventory().getSelectedSlot();
        ItemStack now = client.player.getMainHandItem();
        if (now == stack && held != null && held.slot() == slot) return;
        stack = now;
        var words = now.isEmpty() ? new ItemBridge.Plain("", List.of()) : ItemBridge.plain(now);
        var fact = new Facts.Held(slot, id(now), words.name(), words.lore());
        if (fact.equals(held)) return;
        held = fact;
        file.add(tick, fact);
    }

    private static String id(ItemStack item) {
        if (item.isEmpty()) return "";
        var data = item.get(DataComponents.CUSTOM_DATA);
        String own = data == null ? "" : data.copyTag().getStringOr("id", "");
        return own.isEmpty() ? BuiltInRegistries.ITEM.getKey(item.getItem()).toString() : own;
    }

    /** What the client has loaded anyway. NPCs are players to the game too, but not version 4 ones. */
    private void people(Minecraft client, long tick) {
        var self = client.player;
        var seen = client.level.players().stream()
                .filter(p -> p != self && p.getUUID().version() == 4 && !p.isInvisible())
                .sorted(Comparator.comparingDouble(p -> p.distanceToSqr(self))).limit(MOST_PEOPLE)
                .map(p -> new Facts.People.Person(p.getGameProfile().name(), tenth(p.getX()), tenth(p.getY()), tenth(p.getZ()),
                        Math.round(p.getYRot()), id(p.getMainHandItem())))
                .sorted(Comparator.comparing(Facts.People.Person::name)).toList();
        var now = new Facts.People(seen);
        if (now.equals(people) || people == null && seen.isEmpty()) return;
        people = now;
        file.add(tick, now);
    }

    private void particle(ClientboundLevelParticlesPacket packet) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.getEyePosition().distanceToSqr(packet.x(), packet.y(), packet.z())
                > PARTICLE_BLOCKS * PARTICLE_BLOCKS) return;
        String kind = GameIds.of(packet.particle().getType());
        int color = WorldSignals.dustColor(packet.particle());
        if (color >= 0) kind += String.format(Locale.ROOT, "#%06x", color);
        if (particles.size() < MOST_KINDS || particles.containsKey(kind)) particles.merge(kind, 1, Integer::sum);
    }

    private static double tenth(double at) {
        return Math.round(at * 10) / 10.0;
    }

    private void map(long tick) {
        if (mod.session().context().island().filter("dungeon"::equals).isEmpty()) return;
        MapPicture now = mod.kernel().services().get(DungeonMaps.class).latest().orElse(null);
        if (now == null || now.equals(map)) return;
        String colors = map != null && now.sameColors(map) ? null : deflated(now.colors());
        map = now;
        file.add(tick, new Facts.DungeonMap(now.mapId(), colors, now.markers().stream()
                .map(m -> new Facts.DungeonMap.Mark(m.type(), m.x(), m.y(), m.rotation(), m.name().orElse(""))).toList()));
    }

    private static String deflated(byte[] colors) {
        var out = new ByteArrayOutputStream();
        try (var deflate = new DeflaterOutputStream(out)) {
            deflate.write(colors);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private static double round(double at) {
        return Math.round(at * 100) / 100.0;
    }

    private void alerts(long tick) {
        List<AlertLog.Entry> fresh = mod.services().alerts().log().since(heard + 1);
        for (AlertLog.Entry entry : fresh.reversed()) {
            heard = Math.max(heard, entry.atMillis());
            file.add(tick, new Facts.Shown(entry.kind(), entry.feature(), entry.text()));
        }
    }

    /** A card whose numbers alone went on is no news: a clock would fill the file. */
    private void cards(long tick) {
        var hud = mod.hud().runtime();
        var now = new HashMap<String, String>();
        for (Id id : hud.drawnRects().keySet()) {
            String text = hud.text(id);
            String words = DIGITS.matcher(text).replaceAll("#");
            now.put(id.value(), words);
            if (!words.equals(cards.get(id.value()))) file.add(tick, new Facts.Shown("card", id.value(), text));
        }
        for (String gone : cards.keySet()) {
            if (!now.containsKey(gone)) file.add(tick, new Facts.Shown("card", gone, ""));
        }
        cards = now;
    }

    private void guide(long tick) {
        String owner = mod.kernel().services().get(GuideLines.class) instanceof GuideLineOrder order
                ? order.leading().map(Id::value).orElse("") : "";
        int steps = 0;
        Vec3 end = null;
        for (Shape shape : mod.services().worldShapes().shapes()) {
            if (shape instanceof Shape.Line line && line.ground() != null) {
                steps++;
                end = line.to();
            }
        }
        var now = end == null ? new Facts.Guide(owner, 0, 0, 0, 0)
                : new Facts.Guide(owner, steps, round(end.x()), round(end.y()), round(end.z()));
        // The way gets shorter with every step: only another guide, another place or a line that came or went is news.
        if (guide != null && guide.owner().equals(owner) && (guide.steps() == 0) == (now.steps() == 0)
                && Math.abs(guide.x() - now.x()) < 1 && Math.abs(guide.y() - now.y()) < 1 && Math.abs(guide.z() - now.z()) < 1) {
            return;
        }
        guide = now;
        file.add(tick, now);
    }
}
