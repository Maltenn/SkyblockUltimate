package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A screen that shows one page of {@code core} and hands it the input. The page is tested there. */
public abstract class PageScreen<P extends io.github.maltenn.skyblockultimate.core.ui.widget.Component> extends Screen implements ClearsCards {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private final HudHost host;
    private final Supplier<Screen> back;
    private final P page;
    private final UiRoot root;
    private final AnimationClock clock = new AnimationClock();
    private final Arrival arrival = new Arrival();
    private final Entrance entrance = new Entrance();
    private final AlphaPainter fader = new AlphaPainter();
    private int drawFailures;

    /** @param back the screen to return to, or null for the game */
    PageScreen(String title, HudHost host, P page, Supplier<Screen> back) {
        super(Component.literal(title));
        this.host = host;
        this.page = page;
        this.back = back;
        root = new UiRoot(page, new UiContext(new MinecraftTextMeasurer(), theme(), clock, new Clipboard() {
            @Override
            public String get() {
                return Minecraft.getInstance().keyboardHandler.getClipboard();
            }

            @Override
            public void set(String text) {
                Minecraft.getInstance().keyboardHandler.setClipboard(text);
            }
        }));
        root.onSound(MenuSounds::screen);
        if (page instanceof CloseButton.Host sheet) sheet.closeButton().onClose(this::leave);
    }

    /** What has the focus when the screen opens, or null. */
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return null;
    }

    private Theme theme() {
        return Themes.blocky(host.runtime().theme());
    }

    /** What comes into place: the page's sheet, or all of it when it has none. */
    private Rect sheet() {
        Rect sheet = page instanceof CloseButton.Host own ? own.sheetBounds() : Rect.EMPTY;
        return sheet.height() > 0 ? sheet : new Rect(0, 0, width, height);
    }

    /** The page, for the game test. */
    public P page() {
        return page;
    }

    @Override
    protected void init() {
        root.resize(new Rect(0, 0, width, height));
        if (root.focused() == null && first() != null) root.focus(first());
    }

    /** Keeps what is still being typed. When the screen goes, and when the game quits with it open. */
    void keep() {
    }

    /** For the start of quitting: the game closes the open screen only after everything was saved. */
    public static void keepOpen(Screen open) {
        if (open instanceof PageScreen<?> page) page.keep();
    }

    @Override
    public void removed() {
        keep();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Where closing leads. */
    final Screen next() {
        return back.get();
    }

    /** What the cross does: closes, unless the page still has something to say first. */
    void leave() {
        onClose();
    }

    @Override
    public void onClose() {
        if (minecraft == null) return;
        Screen next = next();
        if (next == null) host.leaving().take(host, root, sheet());
        minecraft.gui.setScreen(next);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        Backdrop.draw(host, theme(), graphics, width, height, false, this::extractBlurredBackground);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        clock.advanceTo(System.nanoTime());
        clock.follow(host.clock());
        if (root.context().theme() != theme()) {
            UiContext old = root.context();
            root.setContext(new UiContext(old.measurer(), theme(), old.clock(), old.clipboard()));
        }
        try {
            Painter painter = host.painter().begin(graphics);
            // The page comes into place as it opens, like the settings; it can be used at once.
            float there = arrival.time(clock, Motion.OPEN_MS);
            if (there >= 1) {
                root.render(painter);
            } else {
                entrance.open(painter, clock.style(), there, Easing.EASE_OUT, Motion.SLIDE_PANEL, -1, sheet(),
                        Surfaces.pixel(theme()));
                root.render(entrance.solid() >= 1 ? painter : fader.wrap(painter, entrance.solid()));
                entrance.end(painter, theme());
            }
        } catch (RuntimeException e) {
            if (drawFailures++ < 3) LOG.error("Skyblock Ultimate could not draw {}", title.getString(), e);
        } finally {
            host.painter().end();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return root.pointerDown(pointer(event));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        root.pointerUp(pointer(event));
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        root.pointerMove(new PointerEvent((float) x, (float) y, -1, 0));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return root.scroll((float) x, (float) y, (float) vertical);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        Key key = HudEditorScreen.key(event);
        if (event.repeat() && root.heldPress(key)) return true;
        if (root.key(new KeyEvent(key, HudEditorScreen.modifiers(event)))) return true;
        if (key == Key.ESCAPE) {
            onClose();
            return true;
        }
        // As in the settings screen: 26.4 sends characters only to vanilla text boxes.
        int typed = KeyText.typed(event);
        if (typed != 0) {
            root.typed(typed);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return true;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        Narration.screen(this, page.label(), root.focused(), output);
    }

    private static PointerEvent pointer(MouseButtonEvent event) {
        return new PointerEvent((float) event.x(), (float) event.y(), MouseButtons.toolkit(event), HudEditorScreen.modifiers(event));
    }
}
