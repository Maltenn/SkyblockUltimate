package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.WelcomeScreen;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/**
 * How the menus move (round 8): each motion is stepped frame by frame on a held UI clock, so every
 * run shoots the same moments, and the frames are laid out on one contact sheet
 * ({@code sbu-r8-motion-<name>.png}) to judge the movement from.
 */
final class MotionSheets {
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    MotionSheets(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    /** Every sheet, in Overhaul and Lite; {@code openChest} opens a SkyBlock menu. Leaves Overhaul on. */
    void run(Runnable openChest, Runnable closeChest) {
        for (String look : List.of("overhaul", "lite")) {
            context.computeOnClient(client -> {
                Looks.choose(mod.kernel().settings(), look);
                return null;
            });
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(5);
            settings(look);
            tour(look);
            chest(look, openChest, closeChest);
        }
        context.computeOnClient(client -> {
            Looks.choose(mod.kernel().settings(), "overhaul");
            return null;
        });
        context.waitTicks(3);
        pause();
    }

    private void settings(String look) {
        context.setScreen(() -> {
            SettingsScreen screen = new SettingsScreen(mod.hud().kernel(), mod.hud(), "Garden");
            screen.page().toggleArea("garden");
            screen.page().list().scrollTo(0);
            screen.root().context().clock().hold(true);
            return screen;
        });
        Function<Minecraft, AnimationClock> clock = client -> settingsOf(client).root().context().clock();
        sheet(look + "-menu-open", clock, null, 0, 40, 40, 40, 40, 40, 60);

        Rect garden = context.computeOnClient(client -> settingsOf(client).page().areaRow("garden").bounds());
        click(garden.x() + 60, garden.centerY());
        check.accept(look + ": the area is open in the first frame", context.computeOnClient(client ->
                "garden".equals(settingsOf(client).page().area())));
        Rect list = context.computeOnClient(client -> settingsOf(client).page().sheetBounds());
        sheet(look + "-list-expand", clock, list, 0, 30, 30, 30, 30, 50, 80);

        // One switch, close up: it must have flipped before its knob has moved.
        Toggle toggle = context.computeOnClient(client -> {
            for (Component c : settingsOf(client).root().focusOrder()) {
                if (c instanceof Toggle t && t.bounds().y() > garden.bottom() && t.bounds().width() > 0) {
                    return t;
                }
            }
            return null;
        });
        check.accept(look + ": a switch to film", toggle != null);
        if (toggle != null) {
            boolean before = context.computeOnClient(client -> toggle.isOn());
            Rect b = context.computeOnClient(client -> toggle.bounds());
            click(b.centerX(), b.centerY());
            check.accept(look + ": the switch flips at once", context.computeOnClient(client -> toggle.isOn()) != before);
            sheet(look + "-switch", clock, new Rect(b.x() - 12, b.y() - 4, b.width() + 24, b.height() + 8),
                    0, 20, 20, 20, 30, 40, 60, 60);
            click(b.centerX(), b.centerY());
        }
        context.computeOnClient(client -> {
            clock.apply(client).hold(false);
            return null;
        });
        close();
    }

    /** The tour's Next button: hovered, pressed, sprung back, while the page slides. */
    private void tour(String look) {
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        hold(true);
        context.setScreen(() -> new WelcomeScreen(mod.hud(), null));
        context.waitTicks(2);
        step(clock, 100);
        step(clock, 100);
        step(clock, 100);
        Rect next = context.computeOnClient(client -> ((WelcomeScreen) client.gui.screen()).hitRect("Customize"));
        check.accept(look + ": the tour has its Customize button", next != Rect.EMPTY);
        Rect near = new Rect(next.x() - 14, next.y() - 10, next.width() + 28, next.height() + 20);
        double scale = scale();
        List<BufferedImage> frames = new ArrayList<>();
        frames.add(shot(near));
        point(next.centerX(), next.centerY());
        step(clock, 0);
        step(clock, 60);
        frames.add(shot(near));
        step(clock, 80);
        frames.add(shot(near));
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        check.accept(look + ": a press turns the page at once", context.computeOnClient(client ->
                ((WelcomeScreen) client.gui.screen()).step() == 1));
        frames.add(shot(near));
        step(clock, 50);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        for (int i = 0; i < 6; i++) {
            frames.add(shot(near));
            step(clock, 30);
        }
        compose(look + "-button-press", frames);
        // The page slide, from a fresh turn.
        context.computeOnClient(client -> {
            ((WelcomeScreen) client.gui.screen()).go(2);
            return null;
        });
        sheet(look + "-page-slide", clock, null, 0, 30, 30, 40, 50, 60);
        check.accept("gui scale known", scale > 0);
        hold(false);
        close();
    }

    private void chest(String look, Runnable open, Runnable close) {
        hold(true);
        open.run();
        sheet(look + "-chest-open", client -> mod.hud().clock(), null, 0, 30, 30, 30, 60);
        hold(false);
        close.run();
        context.waitTicks(3);
    }

    private void pause() {
        hold(true);
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(2);
        sheet("overhaul-pause-open", client -> mod.hud().clock(), null, 0, 40, 40, 40, 40, 80);
        hold(false);
        close();
    }

    // ---- frames ---------------------------------------------------------------------------------

    private static SettingsScreen settingsOf(Minecraft client) {
        return (SettingsScreen) client.gui.screen();
    }

    private void hold(boolean on) {
        context.computeOnClient(client -> {
            mod.hud().clock().hold(on);
            return null;
        });
    }

    private void close() {
        context.setScreen(() -> null);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(3);
    }

    private double scale() {
        return context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
    }

    private void point(float x, float y) {
        double scale = scale();
        // Two moves: the game ignores the first pointer move after a screen opens.
        context.getInput().setCursorPos((x - 2) * scale, y * scale);
        context.waitTicks(1);
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(1);
    }

    private void click(float x, float y) {
        point(x, y);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
    }

    private void step(Function<Minecraft, AnimationClock> clock, double ms) {
        context.computeOnClient(client -> {
            clock.apply(client).advanceMillis(ms);
            return null;
        });
        context.waitTicks(1);
    }

    /** Shoots a frame after each of {@code steps} (milliseconds since the one before). */
    private void sheet(String name, Function<Minecraft, AnimationClock> clock, Rect area, double... steps) {
        List<BufferedImage> frames = new ArrayList<>();
        for (double ms : steps) {
            step(clock, ms);
            frames.add(shot(area));
        }
        compose(name, frames);
    }

    /** One frame, cropped to {@code area} in GUI pixels (all of it when null). */
    private BufferedImage shot(Rect area) {
        Path file = context.takeScreenshot("sbu-r8-frame");
        try {
            BufferedImage image = ImageIO.read(file.toFile());
            Files.deleteIfExists(file);
            if (area == null) {
                return image;
            }
            double s = scale();
            int x = (int) Math.max(0, area.x() * s);
            int y = (int) Math.max(0, area.y() * s);
            int w = (int) Math.min(image.getWidth() - x, area.width() * s);
            int h = (int) Math.min(image.getHeight() - y, area.height() * s);
            return image.getSubimage(x, y, w, h);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void compose(String name, List<BufferedImage> frames) {
        int w = frames.getFirst().getWidth();
        int h = frames.getFirst().getHeight();
        int columns = w > h * 3 / 2 && w > 600 ? 2 : Math.min(4, frames.size());
        double zoom = Math.max(1, Math.min(4, Math.floor(1800.0 / columns / w)));
        if (w * columns > 1920) {
            zoom = 1920.0 / columns / w;
        }
        int cw = (int) (w * zoom);
        int ch = (int) (h * zoom);
        int rows = (frames.size() + columns - 1) / columns;
        BufferedImage out = new BufferedImage(columns * (cw + 6) + 6, rows * (ch + 6) + 6, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x202020));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, zoom >= 1
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < frames.size(); i++) {
            g.drawImage(frames.get(i), 6 + i % columns * (cw + 6), 6 + i / columns * (ch + 6), cw, ch, null);
        }
        g.dispose();
        try {
            Path folder = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots");
            Files.createDirectories(folder);
            ImageIO.write(out, "png", folder.resolve("sbu-r8-motion-" + name + ".png").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
