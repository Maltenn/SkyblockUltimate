package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.BlockWipe;
import io.github.maltenn.skyblockultimate.domain.command.WarpPlace;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The block wipe between islands ({@link BlockWipe}). It draws over the screens the game shows while it loads, and for
 * another half second over the running game as the last part of the HUD. It opens, holds and closes nothing: a warp takes
 * exactly as long as without it, and every key and click reaches the game the moment it is there.
 */
public final class WarpWipe {
    private static final Logger LOG = LoggerFactory.getLogger("Skyblock Ultimate");
    /** How long a warp command says where the next loading screen leads. */
    private static final long COMMAND_NANOS = 10_000_000_000L;

    /** A wait this long is no warp any more: the game's own screen says what it waits for, and has a way out. */
    private static final double LONG_WAIT_MS = 5000;

    private static final BlockWipe WIPE = new BlockWipe();
    private static final MinecraftPainter PAINTER = new MinecraftPainter();
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();
    private static HudHost host;
    private static GameSession session;
    private static boolean on;
    /** The player was in a world of this server, so the next loading screen is a change and not a first join. */
    private static boolean inWorld;
    private static WarpPlace target;
    private static long targetAt;
    /** What {@link GameSession#location} said when the change began: only another answer is the new place. */
    private static Object before;
    private static int failures;
    /** For the game test, whose world is not Hypixel. */
    public static boolean anywhere;

    private WarpWipe() {
    }

    static void setOn(boolean value) {
        on = value;
    }

    public static void install(HudHost hud, GameSession game) {
        host = hud;
        session = game;
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (covers(screen)) {
                begin();
                ScreenEvents.afterExtract(screen).register((shown, graphics) -> draw(graphics, true));
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skyblockultimate", "warp_wipe"), graphics -> {
            if (WIPE.active() && !covers(Minecraft.getInstance().gui.screen())) {
                draw(graphics, false);
            }
        });
        ClientSendMessageEvents.COMMAND.register(WarpWipe::sent);
        ClientTickEvents.END_CLIENT_TICK.register(WarpWipe::tick);
    }

    /** The screens of the game that hide the world while the next one loads. */
    private static boolean covers(Screen screen) {
        return screen instanceof LevelLoadingScreen || screen instanceof ServerReconfigScreen;
    }

    /** A command the player sends: a warp says where the next loading screen leads. */
    public static void sent(String command) {
        Optional<WarpPlace> place = WarpPlace.of(command);
        if (place.isPresent()) {
            target = place.get();
            targetAt = System.nanoTime();
        }
    }

    private static void tick(Minecraft client) {
        Screen screen = client.gui.screen();
        if (client.level != null && client.player != null && !covers(screen)) {
            inWorld |= anywhere || session.context().onHypixel();
        } else if (client.level == null && client.getConnection() == null && screen != null && !covers(screen)) {
            inWorld = false; // the title screen, the server list, a lost connection
            WIPE.stop();
        }
    }

    private static void begin() {
        if (!on || !inWorld || failures > 2 || HudHost.calm()) {
            return;
        }
        if (!WIPE.covering()) {
            host.advanceClocks();
            double now = host.clock().now();
            if (!WIPE.active()) {
                before = session.location().orElse(null);
                if (target != null && System.nanoTime() - targetAt > COMMAND_NANOS) {
                    target = null;
                }
                place(now);
            }
            WIPE.cover(now);
        }
    }

    private static void place(double now) {
        var location = session.location().orElse(null);
        Optional<WarpPlace> place = location == null || location == before ? Optional.ofNullable(target)
                : location.mode() == null ? Optional.empty() : WarpPlace.at(location.mode());
        WIPE.place(place.map(WarpPlace::rgb).orElse(host.runtime().theme().color(ThemeTokens.ACCENT) & 0xFFFFFF),
                place.map(WarpPlace::name).orElse(""), now);
    }

    private static void draw(GuiGraphicsExtractor graphics, boolean covered) {
        if (!WIPE.active()) {
            return;
        }
        if (HudHost.calm() || !on) {
            WIPE.stop();
            return;
        }
        try {
            host.advanceClocks();
            double now = host.clock().now();
            if (!covered || WIPE.covered(now) > LONG_WAIT_MS) {
                WIPE.clear(now);
            }
            place(now);
            WIPE.paint(PAINTER.begin(graphics), MEASURE, graphics.guiWidth(), graphics.guiHeight(), now, covered && WIPE.covering());
            if (!WIPE.active()) {
                target = null;
            }
        } catch (RuntimeException | LinkageError e) {
            WIPE.stop();
            if (failures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the way between two islands", e);
            }
        } finally {
            PAINTER.end();
        }
    }

    /** For the game test: whether anything of it is on screen. */
    public static boolean active() {
        return WIPE.active();
    }
}
