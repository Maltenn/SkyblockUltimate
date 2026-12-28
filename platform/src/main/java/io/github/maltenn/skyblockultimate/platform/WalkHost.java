package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.walk.WalkFile;
import io.github.maltenn.skyblockultimate.core.walk.WalkTape;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulPatterns;
import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/**
 * Records how the player walks from one Fairy Soul of the Hub to the next ({@code /sbu walk}, docs/guides/record-a-route.md),
 * so that a guide can show the way to others. It only watches: the player walks, jumps and clicks. The file stays on this
 * computer and holds places and looks, no name and no time of day.
 */
final class WalkHost implements ModCommands.Command {
    private static final Id OWNER = Id.of("sbu.walk");
    private static final String ISLAND = "hub";
    private static final ValueKey<String> STATE = ValueKey.of("sbu.walk.state", String.class);
    private static final int COLOR = 0xFFE08CFF;
    /** Whoever follows the guide for the first time has 100. Potions and sprinting do not count here. */
    private static final int SLOW = 150;

    private final Kernel kernel;
    private final Values values;
    private final Path file;
    private final Executor io;
    private final String version;
    private final ValuePublisher<String> state;
    private WalkTape tape;
    private Subscription running;
    private WorldShapes.Handle marks;
    private GuideLines.Line line;
    private WalkedPaths.Trail trail;
    private Object drawn;
    private boolean fast;
    private int ticks;

    WalkHost(Kernel kernel, Values values, Path folder, Executor io, String version) {
        this.kernel = kernel;
        this.values = values;
        this.file = folder.resolve(ISLAND + ".json");
        this.io = io;
        this.version = version;
        state = values.publish(STATE);
    }

    void register(HudRuntime hud) {
        hud.add(HudWidget.builder("sbu.walk").system().show(Show.ALWAYS).rows(2)
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 4))
                .content(v -> v.get(STATE).map(WalkHost::card).orElse(Element.EMPTY))
                .preview(STATE, "12\n81\n1\n14")
                .build());
    }

    private static Element card(String state) {
        String[] s = state.split("\n");
        boolean rolling = !s[2].equals("0");
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.line(rolling ? "Recording · " + s[3] + "s" : "Go to where it begins"));
        rows.add(Ui.hint(rolling ? "Walk to the marked soul and click it" : "It starts by itself there"));
        rows.add(Ui.hint("Went wrong? /sbu walk redo"));
        return Ui.card(Ui.header("Way " + s[0] + " of " + s[1]), rows);
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("start", "redo", "stop");
    }

    @Override
    public String run(String input) {
        String[] words = input.toLowerCase(Locale.ROOT).split(" +", 2);
        switch (words[0]) {
            case "" -> {
                return status();
            }
            case "start" -> {
                int number = 0;
                if (words.length > 1) {
                    if (!words[1].matches("[0-9]{1,3}")) throw new IllegalArgumentException("Type a number, such as /sbu walk start 12");
                    number = Integer.parseInt(words[1]);
                    if (number == 0) throw new IllegalArgumentException("Pick a number from 1 to " + tape().length());
                }
                return start(number);
            }
            case "redo" -> {
                if (running == null) throw new IllegalArgumentException("Nothing is being recorded. /sbu walk start 12 records way 12 again");
                tape.cut();
                show();
                return "Way " + tape.next() + " again. Go back to where it begins";
            }
            case "stop" -> {
                if (running == null) return "Nothing is being recorded";
                stop();
                return status() + ". File: " + file;
            }
            default -> throw new IllegalArgumentException("Try /sbu walk start, redo or stop");
        }
    }

    private String status() {
        return tape().done().size() + " of " + tape.length() + " ways recorded"
                + (running == null ? tape.done().size() < tape.length() ? ". Go on with /sbu walk start" : "" : ", now way " + tape.next());
    }

    private WalkTape tape() {
        if (tape != null) return tape;
        try {
            var before = AtomicFiles.read(file, content -> {
                try {
                    WalkFile.read(content);
                    return true;
                } catch (RuntimeException broken) {
                    return false;
                }
            }).map(WalkFile::read).orElse(List.of());
            return tape = new WalkTape(WalkFile.stops(ISLAND), before);
        } catch (IOException e) {
            LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID).warn("Could not read {}", file, e);
            throw new IllegalArgumentException("Could not read " + file);
        }
    }

    private String start(int number) {
        if (!onIsland()) throw new IllegalArgumentException("Go to the Hub first");
        if (!tape().start(number)) return "All " + tape.length() + " ways are recorded. To do one again: /sbu walk start 12";
        if (running == null) listen();
        fast = false;
        show();
        return "Way " + tape.next() + " of " + tape.length() + ". Go to the mark: it starts by itself there";
    }

    private void listen() {
        var services = kernel.services();
        var chat = services.get(ChatPatterns.class);
        var fresh = chat.on(OWNER, FairySoulPatterns.NEW, ignored -> clicked());
        var again = chat.on(OWNER, FairySoulPatterns.ALREADY, ignored -> clicked());
        marks = services.get(WorldShapes.class).add(List.of());
        trail = services.get(WalkedPaths.class).trail();
        line = services.get(GuideLines.class).join(OWNER, GuideLines.Rank.ASKED, () -> drawn = null);
        running = () -> {
            fresh.close();
            again.close();
            marks.close();
            line.close();
        };
    }

    private void stop() {
        tape.stop();
        running.close();
        running = null;
        drawn = null;
        state.clear();
    }

    private boolean onIsland() {
        return values.get(SkyblockValues.ISLAND).filter(ISLAND::equals).isPresent();
    }

    /** Once per client tick. */
    void tick() {
        if (running == null) return;
        if (!onIsland()) {
            if (tape.rolling()) {
                tape.cut();
                say("You left the Hub. Way " + tape.next() + " starts again when you are back");
            }
            marks.set(List.of());
            line.rest();
            drawn = null;
            show();
            return;
        }
        var position = kernel.services().get(PlayerPosition.class);
        var feet = position.feet().orElse(null);
        var look = position.look().orElse(null);
        var player = Minecraft.getInstance().player;
        if (feet == null || look == null || player == null) return;
        if (tape.rolling() && (player.getAbilities().flying || player.isFallFlying() || player.isPassenger())) {
            tape.cut();
            say("Only on foot, please. Go back to where way " + tape.next() + " begins");
        }
        int speed = (int) Math.round(position.walkSpeed().orElse(0));
        switch (tape.tick(feet, look, flags(position), speed)) {
            case TELEPORTED -> say("That was a teleport. Go back to where way " + tape.next() + " begins");
            case TOO_LONG -> say("Way " + tape.next() + " took over five minutes. Go back to where it begins");
            case BEGAN -> warn(speed);
            case NONE -> { }
        }
        if (ticks++ % 10 == 0) draw(feet);
        show();
    }

    private void warn(int speed) {
        if (speed <= SLOW || fast) return;
        fast = true;
        say("Your Speed is " + speed + ". New players have 100, so take your armor off and put your pet away");
    }

    private static int flags(PlayerPosition position) {
        return (position.onGround() ? WalkTape.GROUND : 0) | (position.sneaking() ? WalkTape.SNEAKING : 0)
                | (position.inWater() ? WalkTape.WATER : 0) | below();
    }

    private static int below() {
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        boolean deep = !player.onGround() && player.level().noCollision(player, player.getBoundingBox().expandTowards(0, -3, 0));
        return (deep ? WalkTape.DEEP : 0) | (player.onClimbable() ? WalkTape.CLIMBING : 0);
    }

    private void clicked() {
        if (running == null || !onIsland()) return;
        var position = kernel.services().get(PlayerPosition.class);
        var feet = position.feet();
        var look = position.look();
        if (feet.isEmpty() || look.isEmpty()) return;
        tape.clicked(feet.get(), look.get(), flags(position)).ifPresent(way -> {
            save();
            say("Way " + way.number() + " saved, " + tape.done().size() + " of " + tape.length()
                    + (tape.next() == 0 ? ". That was the last one, thank you! File: " + file : ""));
            if (tape.next() == 0) stop();
            else {
                draw(feet.get());
                show();
            }
        });
    }

    private void save() {
        byte[] content = WalkFile.write(ISLAND, SharedConstants.getCurrentVersion().name(), version, tape.done().values());
        io.execute(() -> {
            try {
                AtomicFiles.write(file, content);
            } catch (IOException e) {
                LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID).warn("Could not write {}", file, e);
                Minecraft.getInstance().execute(() -> say("Could not save the recording: " + e.getMessage()));
            }
        });
    }

    private void draw(Vec3 feet) {
        Vec3 target = tape.target().orElse(null);
        if (target == null) return;
        var way = line.waits() ? WalkedPaths.Route.NONE : trail.to(feet, target);
        boolean leads = line.lead(!way.isEmpty()) && !way.isEmpty();
        var now = List.of(target, leads ? way : WalkedPaths.Route.NONE, tape.rolling());
        if (now.equals(drawn)) return;
        drawn = now;
        List<Shape> shapes = new ArrayList<>();
        shapes.add(new Shape.Label(target.add(0, 1, 0), tape.rolling() ? "Click this soul" : "Way " + tape.next() + " begins here",
                COLOR, true, true));
        shapes.add(new Shape.Beam(target.add(0, .5, 0), COLOR));
        if (leads) shapes.addAll(LeadLine.shapes(way, COLOR));
        marks.set(shapes);
    }

    private void show() {
        String now = tape.next() + "\n" + tape.length() + "\n" + (tape.rolling() ? 1 : 0) + "\n" + tape.ticks() / 20;
        if (!values.get(STATE).filter(now::equals).isPresent()) state.set(now);
    }

    private static void say(String text) {
        OwnChat.mod(text);
    }
}
