package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.note.NoteDraft;
import io.github.maltenn.skyblockultimate.core.note.NotePage;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The note box ({@link NotePage}) over the game, which stays sharp behind it. Afterwards the menu it
 * was opened over comes back, if the server has not closed it. When the game replaces the box (a menu
 * opens, the world changes), a text already typed is saved rather than lost.
 */
public final class NoteScreen extends Screen {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private final HudHost host;
    private final Screen parent;
    private final NotePage page;
    private final UiRoot root;
    private final AnimationClock clock = new AnimationClock();
    private final Runnable discard;
    private boolean settled;
    /** The game is already switching screens: switching again from inside that breaks the connection. */
    private boolean replaced;
    private int drawFailures;

    /**
     * @param save gets the text and the ids the player pointed at, once
     * @param discard runs instead when the note is dropped
     */
    public NoteScreen(HudHost host, Screen parent, List<NoteDraft.Topic> topics,
                      BiConsumer<String, List<String>> save, Runnable discard) {
        super(Component.literal("Note"));
        this.host = host;
        this.parent = parent;
        this.discard = discard;
        this.page = new NotePage(topics, (text, about) -> {
            if (!settled) {
                settled = true;
                save.accept(text, about);
                leave();
            }
        });
        Clipboard clipboard = new Clipboard() {
            @Override
            public String get() {
                return Minecraft.getInstance().keyboardHandler.getClipboard();
            }

            @Override
            public void set(String text) {
                Minecraft.getInstance().keyboardHandler.setClipboard(text);
            }
        };
        this.root = new UiRoot(page, new UiContext(new MinecraftTextMeasurer(), theme(), clock, clipboard));
        root.onSound(MenuSounds::screen);
    }

    private Theme theme() {
        return Themes.blocky(host.runtime().theme());
    }

    public NotePage page() {
        return page;
    }

    @Override
    protected void init() {
        root.resize(new Rect(0, 0, width, height));
        if (root.focused() == null) {
            root.focus(page.field());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Escape: the note is dropped. */
    @Override
    public void onClose() {
        if (!settled) {
            settled = true;
            discard.run();
        }
        leave();
    }

    /** Something else took the screen: keep what was typed. */
    @Override
    public void removed() {
        replaced = true;
        if (!settled) {
            page.submit();
            if (!settled) {
                settled = true;
                discard.run();
            }
        }
        super.removed();
    }

    private void leave() {
        var client = Minecraft.getInstance();
        if (replaced || client.gui.screen() != this) {
            return;
        }
        boolean gone = parent instanceof AbstractContainerScreen<?> menu
                && (client.player == null || client.player.containerMenu != menu.getMenu());
        client.gui.setScreen(gone ? null : parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Nothing: the note is about what is on screen.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        clock.advanceTo(System.nanoTime());
        clock.setReducedMotion(host.clock().reducedMotion());
        if (root.context().theme() != theme()) {
            UiContext old = root.context();
            root.setContext(new UiContext(old.measurer(), theme(), old.clock(), old.clipboard()));
        }
        try {
            root.render(host.painter().begin(graphics));
        } catch (RuntimeException e) {
            if (drawFailures++ < 3) LOG.error("Skyblock Ultimate could not draw the note box", e);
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
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        Key key = HudEditorScreen.key(event);
        if (root.key(new KeyEvent(key, HudEditorScreen.modifiers(event)))) return true;
        if (key == Key.ESCAPE) {
            onClose();
            return true;
        }
        int typed = KeyText.typed(event);
        if (typed != 0) {
            root.typed(typed);
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return true;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
    }

    private static PointerEvent pointer(MouseButtonEvent event) {
        return new PointerEvent((float) event.x(), (float) event.y(), MouseButtons.toolkit(event), HudEditorScreen.modifiers(event));
    }
}
