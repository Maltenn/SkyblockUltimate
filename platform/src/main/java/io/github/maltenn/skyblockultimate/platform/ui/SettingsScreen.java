package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPage;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The settings screen ({@code /sbu settings [search]}): every module, feature switch and feature
 * setting in one searchable list, drawn with our own toolkit in the HUD's theme. Changes are stored
 * at once; a feature switch starts or stops the feature right away. The screen itself is a thin
 * bridge: the page and its components live in {@code core} and are tested there.
 */
public final class SettingsScreen extends net.minecraft.client.gui.screens.Screen {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private final HudHost host;
    private final SettingsPage page;
    private final UiRoot root;
    private final AnimationClock clock = new AnimationClock();
    private int drawFailures;

    public SettingsScreen(Kernel kernel, HudHost host, String query) {
        super(Component.translatable("skyblockultimate.settings.title"));
        this.host = host;
        SettingsCatalog catalog = new SettingsCatalog(kernel.modules(), (key, fallback) -> {
            String full = "skyblockultimate." + key;
            String text = I18n.get(full);
            return text.equals(full) ? fallback : text;
        });
        this.page = new SettingsPage(catalog, kernel.settings(), () -> kernel.features().refresh(), query);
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
        this.root = new UiRoot(page.root(), new UiContext(new MinecraftTextMeasurer(), host.runtime().theme(), clock,
                clipboard));
    }

    /** The component tree, for the game test. */
    public UiRoot root() {
        return root;
    }

    @Override
    protected void init() {
        root.resize(new Rect(0, 0, width, height));
        root.focus(page.searchField());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, host.runtime().theme().color(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.SCRIM));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        clock.advanceTo(System.nanoTime());
        clock.setReducedMotion(host.clock().reducedMotion());
        // Follow the live theme, so an Appearance change shows here at once.
        if (root.context().theme() != host.runtime().theme()) {
            UiContext old = root.context();
            root.setContext(new UiContext(old.measurer(), host.runtime().theme(), old.clock(), old.clipboard()));
        }
        try {
            root.render(host.painter().begin(graphics));
        } catch (RuntimeException e) {
            if (drawFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the settings screen", e);
            }
        } finally {
            host.painter().end();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return root.pointerDown(pointer(event));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        root.pointerMove(pointer(event));
        return true;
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
        // Wheel up is positive; the list scrolls by rows, three per notch.
        return root.scroll((float) x, (float) y, (float) vertical * 3);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        Key key = HudEditorScreen.key(event);
        if (key == Key.ESCAPE) {
            onClose();
            return true;
        }
        if (root.key(new KeyEvent(key, HudEditorScreen.modifiers(event)))) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        root.typed(event.codepoint());
        return true; // never let typing reach the chat or a key binding
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        var focused = root.focused();
        if (focused != null) {
            output.add(NarratedElementType.HINT, Component.literal(focused.label() + " " + focused.valueText()));
        }
    }

    private static PointerEvent pointer(MouseButtonEvent event) {
        return new PointerEvent((float) event.x(), (float) event.y(), MouseButtons.toolkit(event), HudEditorScreen.modifiers(event));
    }
}
