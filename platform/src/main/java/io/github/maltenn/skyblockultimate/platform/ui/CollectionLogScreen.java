package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.collection.CollectionLogPage;
import io.github.maltenn.skyblockultimate.core.collection.LogIcons;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionLog;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionView;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The collection log ({@code /sbu log [search]}, docs/collection-log.md). A thin bridge like the
 * settings screen: the page lives in {@code core.collection} and is tested there; this screen
 * blurs the world, forwards input and follows the live log while it is open.
 */
public final class CollectionLogScreen extends net.minecraft.client.gui.screens.Screen {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static CollectionLogPage.Memory memory;

    private final HudHost host;
    private final Values values;
    private final CollectionLogPage page;
    private final UiRoot root;
    private final AnimationClock clock = new AnimationClock();
    private CollectionView last;
    private int drawFailures;
    private boolean blurBroken;

    public CollectionLogScreen(HudHost host, Values values, String query) {
        super(Component.literal("Collection log"));
        this.host = host;
        this.values = values;
        this.page = new CollectionLogPage(() -> model(values.get(CollectionView.VIEW).orElse(null)), memory);
        if (query != null && !query.isBlank()) page.setQuery(query.strip());
        page.onPin(slot -> host.kernel().services().get(Triggers.class).fire(CollectionLog.EDIT,
                java.util.Map.of("action", "pin", "slot", slot)));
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
        last = values.get(CollectionView.VIEW).orElse(null);
    }

    /** The feature's view as the page's model; icons for books fall back to the book itself. */
    static CollectionLogPage.Model model(CollectionView view) {
        if (view == null) return CollectionLogPage.Model.EMPTY;
        var tabs = new ArrayList<CollectionLogPage.Tab>();
        for (var tab : view.tabs()) {
            var sources = new ArrayList<CollectionLogPage.Source>();
            for (var source : tab.sources()) {
                var slots = new ArrayList<CollectionLogPage.Slot>();
                for (var item : source.items()) {
                    slots.add(new CollectionLogPage.Slot(LogIcons.icon(item.id(), item.name()), item.name(), item.count(),
                            item.firstMs(), item.firstKc(), item.lastKc(), item.oneIn().orElse(0L),
                            source.id().equals("discovered") ? "" : source.id() + "/" + item.id(),
                            view.pins().contains(source.id() + "/" + item.id())));
                }
                sources.add(new CollectionLogPage.Source(source.name(), source.kcLabel(), source.kc(), slots));
            }
            tabs.add(new CollectionLogPage.Tab(tab.name(), sources));
        }
        return new CollectionLogPage.Model(tabs, view.filled(), view.size());
    }

    private Theme theme() {
        return Themes.blocky(host.runtime().theme());
    }

    public CollectionLogPage page() {
        return page;
    }

    @Override
    protected void init() {
        root.resize(new Rect(0, 0, width, height));
        root.focus(page);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        memory = page.memory();
        super.onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        Theme theme = theme();
        boolean blurred = false;
        if (!blurBroken && minecraft != null && minecraft.level != null
                && minecraft.options.menuBackgroundBlurriness().get() > 0) {
            try {
                extractBlurredBackground(graphics);
                blurred = true;
            } catch (RuntimeException e) {
                blurBroken = true;
                LOG.warn("Skyblock Ultimate: the menu blur is unavailable, using the opaque scrim", e);
            }
        }
        graphics.fill(0, 0, width, height, theme.color(blurred ? ThemeTokens.SCRIM : ThemeTokens.SCRIM_OPAQUE));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        clock.advanceTo(System.nanoTime());
        clock.setReducedMotion(host.clock().reducedMotion());
        try {
            var now = values.get(CollectionView.VIEW).orElse(null);
            if (now != last) {
                // A drop while the log is open shows up at once.
                last = now;
                page.refresh();
            }
            if (root.context().theme() != theme()) {
                UiContext old = root.context();
                root.setContext(new UiContext(old.measurer(), theme(), old.clock(), old.clipboard()));
            }
            root.render(host.painter().begin(graphics));
        } catch (RuntimeException | LinkageError | AssertionError e) {
            if (drawFailures++ < 3) LOG.error("Skyblock Ultimate could not draw the collection log", e);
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
        output.add(NarratedElementType.TITLE, getTitle());
        output.add(NarratedElementType.HINT, Component.literal(page.label()));
    }

    private static PointerEvent pointer(MouseButtonEvent event) {
        return new PointerEvent((float) event.x(), (float) event.y(), MouseButtons.toolkit(event), HudEditorScreen.modifiers(event));
    }
}
