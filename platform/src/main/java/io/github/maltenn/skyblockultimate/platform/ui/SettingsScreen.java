package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.hud.CardSwitches;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPage;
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
import java.util.ArrayList;
import java.util.List;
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
 * The settings screen ({@code /sbu settings [search]}, design-language.md 9.12): a centred sheet
 * with a sidebar of areas, the area's rows and, on wide screens, a preview of the feature's HUD
 * card, over the blurred world with the scrim, 4 % grain and two slow aurora glows in the margin.
 * The screen itself is a thin bridge: the page and its components live in {@code core} and are
 * tested there. Reopening restores the last area, open feature and scroll position.
 */
public final class SettingsScreen extends net.minecraft.client.gui.screens.Screen {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    /** Where the player was when the screen last closed (9.12, memory). */
    private static SettingsPage.Memory memory;

    private static java.util.function.Consumer<java.util.function.Supplier<net.minecraft.client.gui.screens.Screen>> sounds;

    private static java.util.function.Consumer<java.util.function.Supplier<net.minecraft.client.gui.screens.Screen>> keys;

    /** The player's own lists, each saved in one setting. */
    public interface Lists {
        boolean has(String setting);

        void open(String setting, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back);
    }

    private static Lists lists;

    /** What Edit opens for a setting that holds a list. */
    public static void installLists(Lists value) {
        lists = value;
    }

    /** What opens the command key editor; it gets the screen to go back to. */
    public static void installKeys(java.util.function.Consumer<java.util.function.Supplier<net.minecraft.client.gui.screens.Screen>> opener) {
        keys = opener;
    }

    /** What opens the sound picker; it gets the screen to go back to. */
    public static void installSounds(java.util.function.Consumer<java.util.function.Supplier<net.minecraft.client.gui.screens.Screen>> opener) {
        sounds = opener;
    }

    /** What opens the player's own widgets and rules; it gets the screen to go back to. */
    public static void installStudio(java.util.function.Consumer<java.util.function.Supplier<net.minecraft.client.gui.screens.Screen>> opener) {
        studio = opener;
    }

    private static java.util.function.Consumer<java.util.function.Supplier<net.minecraft.client.gui.screens.Screen>> studio;

    private final HudHost host;
    private final SettingsPage page;
    private final UiRoot root;
    private final AnimationClock clock = new AnimationClock();
    private int drawFailures;
    private boolean blurBroken;
    /** The text path the page was last measured with. */
    private boolean measuredSmooth = UiFonts.smooth();

    public SettingsScreen(Kernel kernel, HudHost host, String query) {
        this(kernel, host, query, List.of());
    }

    /** With extra modules listed after the installed ones (the game test adds one of every control kind). */
    public SettingsScreen(Kernel kernel, HudHost host, String query, List<ModuleDescriptor> extra) {
        super(Component.translatable("skyblockultimate.settings.title"));
        this.host = host;
        List<ModuleDescriptor> modules = new ArrayList<>(kernel.modules());
        modules.addAll(extra);
        kernel.features().introduce(); // so "Show card" is true for islands not visited yet
        CardSwitches settings = new CardSwitches(kernel.settings(), host.runtime(), host::save);
        SettingsCatalog catalog = new SettingsCatalog(modules, (key, fallback) -> {
            String full = "skyblockultimate." + key;
            String text = Words.of(full);
            return text.equals(full) ? fallback : text;
        }, settings::options);
        this.page = new SettingsPage(catalog, settings, () -> kernel.features().refresh(), query, memory);
        page.setPreviews(host.runtime());
        page.onClose(this::onClose);
        page.setHudEditor(() -> {
            memory = page.memory();
            String asked = page.query();
            Minecraft.getInstance().gui.setScreen(new HudEditorScreen(host,
                    () -> new SettingsScreen(kernel, host, asked, extra)));
        });
        page.setTour(() -> Minecraft.getInstance().gui.setScreen(new WelcomeScreen(host, this)));
        if (sounds != null) page.setSounds(() -> {
            memory = page.memory();
            // Made again on the way back, so its fields show what was picked.
            sounds.accept(() -> new SettingsScreen(kernel, host, "", extra));
        });
        if (keys != null) page.setKeys(() -> {
            memory = page.memory();
            keys.accept(() -> new SettingsScreen(kernel, host, "", extra));
        });
        if (studio != null) page.setStudio(() -> {
            memory = page.memory();
            studio.accept(() -> new SettingsScreen(kernel, host, "", extra));
        });
        if (lists != null) page.setLists(lists::has, setting -> {
            memory = page.memory();
            lists.open(setting, () -> new SettingsScreen(kernel, host, "", extra));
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
        this.root = new UiRoot(page.root(), new UiContext(new MinecraftTextMeasurer(), theme(), clock,
                clipboard));
        root.onSound(MenuSounds::screen);
    }

    /** Our own screens are blocky in every look, Classic included (round 8). */
    private Theme theme() {
        return Themes.blocky(host.runtime().theme());
    }

    /** The component tree, for the game test. */
    public UiRoot root() {
        return root;
    }

    /** The page, for the game test. */
    public SettingsPage page() {
        return page;
    }

    @Override
    protected void init() {
        root.resize(new Rect(0, 0, width, height));
        if (root.focused() == null && page.initialFocus() != null) {
            root.focus(page.initialFocus());
        }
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

    /**
     * Section 8: the game's own blur at the player's setting with {@code scrim} over it, or
     * {@code scrim_opaque} when blur is off; then 4 % grain and the aurora (7.1) in the margin.
     */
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
        MinecraftPainter painter = host.painter().begin(graphics);
        try {
            aurora(painter, theme);
            painter.grain(0, 0, width, height, 0, theme.number(ThemeTokens.GRAIN_BACKDROP, 0) / 1000f);
        } catch (RuntimeException e) {
            if (drawFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the settings backdrop", e);
            }
        } finally {
            painter.end();
        }
    }

    /**
     * Two soft glows (blue, violet) in the visible margin around the sheet, on slow Lissajous paths
     * of 23 s and 31 s on the shared ambient clock; still when ambient motion is off.
     */
    private void aurora(MinecraftPainter painter, Theme theme) {
        double t = host.ambient().running() ? host.ambient().time() : 0;
        float travel = theme.number(ThemeTokens.AURORA_TRAVEL, 0) / 100f * width;
        double pa = Math.max(1, theme.number(ThemeTokens.AURORA_PERIOD_A, 23000));
        double pb = Math.max(1, theme.number(ThemeTokens.AURORA_PERIOD_B, 31000));
        double a = 2 * Math.PI * t / pa;
        double b = 2 * Math.PI * t / pb;
        glow(painter, theme.color(ThemeTokens.AURORA_A), width * 0.18f + travel * (float) Math.sin(a),
                height * 0.08f + travel * 0.6f * (float) Math.sin(2 * a + 1), height * 0.30f);
        glow(painter, theme.color(ThemeTokens.AURORA_B), width * 0.91f + travel * (float) Math.sin(b + 2),
                height * 0.80f + travel * 0.6f * (float) Math.cos(2 * b), height * 0.25f);
    }

    private static void glow(MinecraftPainter painter, int argb, float cx, float cy, float radius) {
        if (argb >>> 24 == 0) {
            return;
        }
        painter.shadow(cx - 1, cy - 1, 2, 2, 1, radius, 0, argb);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        clock.advanceTo(System.nanoTime());
        clock.setReducedMotion(host.clock().reducedMotion());
        // Follow the live theme and font, so an Appearance change shows here at once (the default
        // theme is one shared instance, so a font switch alone must also re-measure the page).
        boolean smooth = UiFonts.smooth();
        if (root.context().theme() != theme() || smooth != measuredSmooth) {
            measuredSmooth = smooth;
            UiContext old = root.context();
            root.setContext(new UiContext(old.measurer(), theme(), old.clock(), old.clipboard()));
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
        // Escape closes the innermost layer first: a popup, then the search, then an open feature.
        if (root.key(new KeyEvent(key, HudEditorScreen.modifiers(event)))) {
            return true;
        }
        if (key == Key.ESCAPE) {
            onClose();
            return true;
        }
        // Minecraft 26.4 (SDL3) sends character events only to vanilla text boxes, so the search
        // types from the key press (KeyText); the key never reaches a key binding either.
        int typed = KeyText.typed(event);
        if (typed != 0) {
            root.typed(typed);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return true; // typed from the key press above; swallowed so it never reaches the chat
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        var focused = root.focused();
        if (focused != null) {
            // "Pest alert, toggle, on", then the line under it, and last how to move.
            Narration.describe(focused, output);
            String line = page.focusedLine();
            if (!line.isEmpty()) {
                output.add(NarratedElementType.HINT, Component.literal(line));
            }
        }
        output.add(NarratedElementType.USAGE, Component.translatable("skyblockultimate.settings.usage"));
    }

    private static PointerEvent pointer(MouseButtonEvent event) {
        return new PointerEvent((float) event.x(), (float) event.y(), MouseButtons.toolkit(event), HudEditorScreen.modifiers(event));
    }
}
