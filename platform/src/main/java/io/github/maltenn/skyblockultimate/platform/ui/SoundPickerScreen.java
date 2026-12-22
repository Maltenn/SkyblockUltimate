package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.Blaze3D;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage.Entry;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage.Target;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.features.everyday.SoundBoard;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The sound picker ({@code /sbu sound}, or Sounds in the settings screen). A thin bridge like the
 * collection log: the page lives in {@code core.sound} and is tested there.
 */
public final class SoundPickerScreen extends Screen {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private final HudHost host;
    private final AlertCenter alerts;
    private final Supplier<Screen> back;
    private final SoundPickerPage page;
    private final UiRoot root;
    private final AnimationClock clock = new AnimationClock();
    private int drawFailures;

    /** @param back the screen to return to, or null for the game */
    public SoundPickerScreen(HudHost host, SettingsStore settings, AlertCenter alerts, String query, Supplier<Screen> back) {
        super(Component.literal("Sounds"));
        this.host = host;
        this.alerts = alerts;
        this.back = back;
        page = new SoundPickerPage(List.of(target(settings, "Ping", SoundBoard.PING), target(settings, "Level up", SoundBoard.LEVEL_UP),
                target(settings, "Bell", SoundBoard.BELL), target(settings, "Rare drop", SoundBoard.RARE),
                target(settings, "Huge drop", SoundBoard.HUGE), target(settings, "Mob", SoundBoard.MOB),
                target(settings, "Coins", SoundBoard.COINS), target(settings, "Warning", SoundBoard.WARNING)),
                this::play, () -> note(settings), this::openFolder);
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
        page.setEntries(entries());
        if (!query.isBlank()) page.search().setText(query.strip());
        // New files in the folder show up by themselves a moment later.
        alerts.rescan(() -> page.setEntries(entries()));
    }

    private static Target target(SettingsStore settings, String name, Setting<String> setting) {
        return new Target(name, () -> settings.get(setting), spec -> settings.set(setting, spec));
    }

    /** Why alerts would not play the choice, although the picker does. */
    private static String note(SettingsStore settings) {
        if (!settings.get(Setting.toggle("everyday.sounds.enabled", true))) return "Sounds feature is off";
        return switch (settings.get(SoundBoard.MODE)) {
            case "off" -> "Alert sounds are off";
            case "built_in" -> "Only built-in sounds are on";
            default -> settings.get(SoundBoard.VOLUME) == 0 ? "Alert volume is 0" : "";
        };
    }

    private List<Entry> entries() {
        var all = new ArrayList<Entry>();
        all.add(new Entry("No sound", "Silent", new SoundChoice(SoundChoice.Kind.NONE, "none", 1, 1)));
        for (String file : alerts.files()) {
            all.add(new Entry(file, "My sound", new SoundChoice(SoundChoice.Kind.FILE, file, 1, 1)));
        }
        for (Alerts.Sound cue : Alerts.Sound.values()) {
            String name = cue.name().toLowerCase(Locale.ROOT).replace('_', ' ');
            all.add(new Entry(Character.toUpperCase(name.charAt(0)) + name.substring(1), "Built-in", SoundChoice.of(cue)));
        }
        var sounds = Minecraft.getInstance().getSoundManager();
        BuiltInRegistries.SOUND_EVENT.keySet().stream().sorted().forEach(id -> {
            var known = sounds.getSoundEvent(id);
            if (known == null) return;
            String subtitle = known.getSubtitle() == null ? "" : known.getSubtitle().getString();
            all.add(new Entry(shortId(id), subtitle, new SoundChoice(SoundChoice.Kind.GAME, id.toString(), 1, 1)));
        });
        return all;
    }

    private static String shortId(Identifier id) {
        return id.getNamespace().equals("minecraft") ? id.getPath() : id.toString();
    }

    private void play(SoundChoice choice) {
        alerts.preview(choice, () -> alerts.line("Cannot play " + choice.name(), 2));
    }

    private void openFolder() {
        if (alerts.folder().isEmpty()) return;
        try {
            Path folder = Path.of(alerts.folder());
            Files.createDirectories(folder);
            Blaze3D.openPath(folder);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Skyblock Ultimate could not open the sound folder", e);
        }
    }

    private Theme theme() {
        return Themes.blocky(host.runtime().theme());
    }

    /** The page, for the game test. */
    public SoundPickerPage page() {
        return page;
    }

    @Override
    protected void init() {
        root.resize(new Rect(0, 0, width, height));
        if (root.focused() == null) root.focus(page.search());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.gui.setScreen(back.get());
    }

    @Override
    public void removed() {
        alerts.stopPreview();
        super.removed();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, theme().color(ThemeTokens.SCRIM_OPAQUE));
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
            if (drawFailures++ < 3) LOG.error("Skyblock Ultimate could not draw the sound picker", e);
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
