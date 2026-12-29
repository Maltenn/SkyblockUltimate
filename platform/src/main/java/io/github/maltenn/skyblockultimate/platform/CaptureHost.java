package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.alert.AlertLog;
import io.github.maltenn.skyblockultimate.core.world.GuideLineOrder;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.fact.CaptureFile;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;

/**
 * Live captures (docs/guides/capture.md): once the player types {@code /sbu capture on}, every visit to SkyBlock is
 * recorded until they type {@code off}, also after a restart. Beside what the game sent, a capture holds what the player
 * did (clicks, commands, where they walked) and what the mod showed, each with its time, so that
 * {@code tools/capture/analyze.py} can tell where the mod waits longer than it has to.
 *
 * <p>It only watches and writes to this computer. What players write to each other is left out.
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
    private static final Set<String> WITH_PLACE = Set.of("warp");
    private static final Pattern DIGITS = Pattern.compile("[0-9][0-9.,:]*");

    private final SkyblockUltimateClient mod;
    private final CaptureFile file;
    /** Exists while capturing is on. */
    private final Path mark;
    private final ChatClassifier chat;
    private boolean on;
    private boolean said;
    private int away;
    private Subscription watching;
    private long heard;
    private Map<String, String> cards = new HashMap<>();
    private Facts.Pose pose;
    private Facts.Guide guide;

    CaptureHost(SkyblockUltimateClient mod, Path folder) {
        this.mod = mod;
        file = new CaptureFile(folder, LIMIT_BYTES, InstantSource.system());
        mark = folder.resolve("on");
        chat = new ChatClassifier(mod.session().patterns());
        on = Files.exists(mark);
        ClientSendMessageEvents.COMMAND.register(this::commanded);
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
                return on ? "Capture is on, in " + file.folder() + ". /sbu capture off ends it"
                        : "Capture is off. /sbu capture on records what the game sends while you play SkyBlock";
            }
            case "on" -> {
                try {
                    Files.createDirectories(mark.getParent());
                    if (!Files.exists(mark)) Files.createFile(mark);
                } catch (IOException e) {
                    throw new IllegalArgumentException("Capture could not start: " + e.getMessage());
                }
                on = true;
                said = true;
                return "Capture is on, also after a restart. It stays on this PC. /sbu capture off ends it";
            }
            case "off" -> {
                on = false;
                end();
                try {
                    Files.deleteIfExists(mark);
                } catch (IOException e) {
                    throw new IllegalArgumentException("Capture is off until you restart the game: " + e.getMessage());
                }
                return "Capture is off. The files are in " + file.folder();
            }
            default -> throw new IllegalArgumentException("Type /sbu capture on or /sbu capture off");
        }
    }

    // ---- What goes in ---------------------------------------------------------------------------

    /** Every fact from the game, before anything reacts to it. */
    void fact(long tick, Fact fact) {
        if (!file.isOpen()) return;
        if (fact instanceof Facts.Connection(boolean connected) && connected && file.age() > ROLL_MILLIS) file.start();
        if (fact instanceof Facts.Chat line && !line.actionBar() && chat.classify(line.text().plain()).people()) return;
        file.add(tick, fact);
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
            OwnChat.mod("Capture stopped: " + problem);
            return;
        }
        if (file.age() > LONGEST_MILLIS) file.start();
        if (!here) return;
        long tick = mod.ticks();
        if (tick % POSE_TICKS == 0) pose(client, tick);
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
        var clicks = mod.kernel().events().subscribe(OWNER, MenuClick.class, EventPriority.NORMAL,
                click -> file.add(mod.ticks(), new Facts.MenuClick(click.slot(), click.button())));
        var mobs = mod.session().mobs().need();
        watching = () -> {
            clicks.close();
            mobs.close();
        };
        if (!said) {
            said = true;
            OwnChat.mod("Capture is on. /sbu capture off ends it");
        }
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
