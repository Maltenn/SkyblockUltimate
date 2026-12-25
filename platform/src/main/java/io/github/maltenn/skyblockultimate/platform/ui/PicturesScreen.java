package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.pictures.PictureEdit;
import io.github.maltenn.skyblockultimate.core.pictures.PictureEdit.Area;
import io.github.maltenn.skyblockultimate.core.pictures.PictureFolder;
import io.github.maltenn.skyblockultimate.core.pictures.PictureFolder.Picture;
import io.github.maltenn.skyblockultimate.core.pictures.PicturesPage;
import io.github.maltenn.skyblockultimate.core.render.ScreenshotQueue;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureResources;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The player's screenshots ({@code /sbu screenshots}). Files are read, scaled and written on one worker that ends
 * with the screen. Nothing is uploaded, and only Delete touches a file that was there before.
 */
public final class PicturesScreen extends PageScreen<PicturesPage> {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int SMALL = 320, LARGE = 1920, KEPT = 80;

    /** A picture on the graphics card, or a file that is no picture ({@code texture} null). */
    private record Shown(TextureResources texture, int width, int height) {
        void close() {
            if (texture != null) texture.close();
        }
    }

    private final ScreenshotQueue.Sink clipboard;
    private final Path folder;
    private final boolean newest;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("sbu-pictures").factory());
    /** Least recently drawn first. */
    private final Map<Path, Shown> small = new LinkedHashMap<>(16, 0.75f, true);
    private final Set<Path> asked = new HashSet<>();
    private Path largeFile;
    private Shown large;
    private boolean opened;
    private boolean started;
    private volatile boolean closed;

    /**
     * @param clock how times of day are written ({@link io.github.maltenn.skyblockultimate.api.time.ClockFormat})
     * @param clipboard how a picture gets into the clipboard, or null where it cannot
     * @param newest whether to start with the newest picture large
     * @param back the screen to return to, or null for the game
     */
    public PicturesScreen(HudHost host, String clock, ScreenshotQueue.Sink clipboard, boolean newest, Supplier<Screen> back) {
        this(host, clock, new Actions(), clipboard, newest, back);
    }

    private PicturesScreen(HudHost host, String clock, Actions actions, ScreenshotQueue.Sink clipboard, boolean newest,
            Supplier<Screen> back) {
        super("Screenshots", host, new PicturesPage(actions, clock), back);
        actions.screen = this;
        this.clipboard = clipboard;
        this.newest = newest;
        folder = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots").toAbsolutePath().normalize();
    }

    /** The page is made before the screen it belongs to. */
    private static final class Actions implements PicturesPage.Host {
        private PicturesScreen screen;

        @Override
        public void copy(Picture picture) {
            screen.work("Not copied", () -> {
                if (screen.clipboard == null) return "This computer has no clipboard for pictures";
                for (int attempt = 0; attempt < 4; attempt++) {
                    if (attempt > 0) Thread.sleep(40L * attempt);
                    if (screen.clipboard.copy(picture.file())) return "Copied";
                }
                return "Not copied, the clipboard is busy";
            });
        }

        @Override
        public void save(Picture picture, PictureEdit edit) {
            screen.work("Not saved", () -> {
                Path made = PictureFolder.editOf(picture.file());
                try (NativeImage from = read(picture.file())) {
                    var pixels = edit.apply(new PictureEdit.Pixels(from.getWidth(), from.getHeight(), from.getPixels()));
                    try (NativeImage to = new NativeImage(pixels.width(), pixels.height(), false)) {
                        for (int y = 0; y < pixels.height(); y++) {
                            for (int x = 0; x < pixels.width(); x++) to.setPixel(x, y, pixels.argb()[y * pixels.width() + x]);
                        }
                        to.writeToFile(made);
                    }
                }
                screen.list(made);
                return "Saved as " + made.getFileName();
            });
        }

        @Override
        public void delete(Picture picture) {
            screen.work("Not deleted", () -> {
                Files.delete(picture.file());
                screen.onClient(() -> screen.forget(picture.file()));
                screen.list(null);
                return "Deleted";
            });
        }

        @Override
        public void folder() {
            screen.work("The folder does not open", () -> {
                Files.createDirectories(screen.folder);
                Minecraft.getInstance().execute(() -> Blaze3D.openPath(screen.folder));
                return "";
            });
        }
    }

    private interface Task {
        /** What to tell the player afterwards. */
        String run() throws Exception;
    }

    private void work(String failure, Task task) {
        if (closed) return;
        worker.execute(() -> {
            String said;
            try {
                said = task.run();
            } catch (Exception | LinkageError | OutOfMemoryError e) {
                if (closed) return;
                LOG.warn("Skyblock Ultimate: {}", failure, e);
                said = failure;
            }
            String text = said;
            onClient(() -> page().say(text));
        });
    }

    private void onClient(Runnable task) {
        Minecraft.getInstance().execute(() -> {
            if (!closed) task.run();
        });
    }

    /** On the worker: reads the folder again and shows it, with {@code open} large. */
    private void list(Path open) throws IOException {
        var pictures = PictureFolder.list(folder);
        onClient(() -> {
            page().show(pictures);
            if (open != null) page().open(open);
            else if (newest && !started && !pictures.isEmpty()) page().open(pictures.getFirst().file());
            started = true;
        });
    }

    @Override
    protected void init() {
        super.init();
        if (opened) return;
        opened = true;
        work("The folder cannot be read", () -> {
            list(null);
            return "";
        });
    }

    private static NativeImage read(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return NativeImage.read(in);
        }
    }

    /** On the worker: the file no wider than {@code width}. The caller closes it. */
    private static NativeImage scaled(Path file, int width) throws IOException {
        NativeImage full = read(file);
        if (full.getWidth() <= width) return full;
        try (full) {
            int height = Math.max(1, Math.round((float) full.getHeight() * width / full.getWidth()));
            NativeImage scaled = new NativeImage(width, height, false);
            try {
                full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), scaled);
                return scaled;
            } catch (RuntimeException | Error e) {
                scaled.close();
                throw e;
            }
        }
    }

    private interface Taker {
        void take(Shown shown);
    }

    /** An edited copy made later can get the same name again. */
    private void forget(Path file) {
        asked.remove(file);
        Shown old = small.remove(file);
        if (old != null) old.close();
    }

    private void load(Path file, int width, Taker taker) {
        if (closed) return; // the worker takes nothing more
        worker.execute(() -> {
            if (closed) return;
            NativeImage image = null;
            try {
                image = scaled(file, width);
            } catch (IOException | RuntimeException | OutOfMemoryError unreadable) {
                // Shown as an empty frame. A half written or foreign file must not stop the others.
            }
            NativeImage ready = image;
            Minecraft.getInstance().execute(() -> {
                try (ready) {
                    if (closed) return;
                    taker.take(ready == null ? new Shown(null, 16, 9)
                            : new Shown(TextureResources.from2dImage(() -> "sbu screenshot", ready), ready.getWidth(), ready.getHeight()));
                } catch (RuntimeException e) {
                    LOG.warn("Skyblock Ultimate could not show a screenshot", e);
                }
            });
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        // The last frame is drawn, so nothing uses what is let go here.
        prepare();
        super.extractRenderState(graphics);
        for (var tile : page().tiles()) {
            Shown shown = small.get(tile.picture().file());
            if (shown == null) {
                if (asked.add(tile.picture().file())) {
                    load(tile.picture().file(), SMALL, made -> {
                        Shown old = small.put(tile.picture().file(), made);
                        if (old != null) old.close();
                    });
                }
            } else {
                Rect room = tile.rect();
                float scale = Math.min(room.width() / shown.width(), room.height() / shown.height());
                float w = shown.width() * scale, h = shown.height() * scale;
                draw(graphics, shown, new Rect(room.x() + (room.width() - w) / 2, room.y() + (room.height() - h) / 2, w, h));
            }
        }
        if (page().large() == null || large == null || page().largeRect().width() <= 1) return;
        Rect at = page().largeRect();
        draw(graphics, large, at);
        if (page().editing() != null) edits(graphics, at);
    }

    private void prepare() {
        // Letting go of one that is in sight would load it again and again.
        int kept = Math.max(KEPT, page().tiles().size());
        for (Iterator<Map.Entry<Path, Shown>> it = small.entrySet().iterator(); small.size() > kept && it.hasNext(); ) {
            var oldest = it.next();
            asked.remove(oldest.getKey());
            oldest.getValue().close();
            it.remove();
        }
        Path wanted = page().large() == null ? null : page().large().file();
        if (Objects.equals(wanted, largeFile)) return;
        if (large != null) large.close();
        large = null;
        largeFile = wanted;
        page().size(0, 0);
        if (wanted == null) return;
        load(wanted, LARGE, made -> {
            // The player may have gone on to another picture meanwhile.
            if (!wanted.equals(largeFile)) {
                made.close();
                return;
            }
            large = made;
            page().size(made.width(), made.height());
            if (made.texture() == null) page().say("This file cannot be shown");
        });
    }

    private static void draw(GuiGraphicsExtractor graphics, Shown shown, Rect at) {
        if (shown.texture() == null) return;
        graphics.blit(shown.texture().textureView(), shown.texture().sampler(), Math.round(at.x()), Math.round(at.y()),
                Math.round(at.x() + at.width()), Math.round(at.y() + at.height()), 0, 1, 0, 1);
    }

    private void edits(GuiGraphicsExtractor graphics, Rect at) {
        var edit = page().editing();
        for (Area hidden : edit.hidden()) fill(graphics, at, hidden, PictureEdit.COVER);
        Area crop = edit.crop(), drag = page().drag();
        boolean cropping = drag != null && page().tool() == PictureEdit.Tool.CROP;
        if (cropping) crop = drag;
        int shade = 0xA0000000;
        fill(graphics, at, new Area(0, 0, 1, crop.top()), shade);
        fill(graphics, at, new Area(0, crop.bottom(), 1, 1), shade);
        fill(graphics, at, new Area(0, crop.top(), crop.left(), crop.bottom()), shade);
        fill(graphics, at, new Area(crop.right(), crop.top(), 1, crop.bottom()), shade);
        if (drag != null && !cropping) fill(graphics, at, drag, PictureEdit.COVER);
    }

    private static void fill(GuiGraphicsExtractor graphics, Rect at, Area area, int argb) {
        int x0 = (int) Math.round(at.x() + area.left() * at.width()), x1 = (int) Math.round(at.x() + area.right() * at.width());
        int y0 = (int) Math.round(at.y() + area.top() * at.height()), y1 = (int) Math.round(at.y() + area.bottom() * at.height());
        if (x1 > x0 && y1 > y0) graphics.fill(x0, y0, x1, y1, argb);
    }

    @Override
    public void removed() {
        super.removed();
        if (closed) return;
        closed = true;
        // A copy or an edit that was asked for still finishes; reading more pictures does not.
        worker.shutdown();
        small.values().forEach(Shown::close);
        small.clear();
        if (large != null) large.close();
        large = null;
    }
}
