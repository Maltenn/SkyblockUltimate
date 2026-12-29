package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.CardSample;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.studio.Names;
import io.github.maltenn.skyblockultimate.core.studio.StudioPage;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The player's own widgets and rules ({@code /sbu widget edit}, {@code /sbu rule edit}). A thin bridge like
 * the sound picker: the page lives in {@code core.studio} and is tested there.
 */
public final class StudioScreen extends PageScreen<StudioPage> {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final String NAMES = "/assets/skyblockultimate/studio/names.tsv";
    /** How long the view stays clear for what a rule shows; the longest text stands three seconds. */
    private static final long DEMO_NANOS = 3_200_000_000L;
    private static final int REFRESH_TICKS = 10;
    /** Where the player was, for the next time in this session. */
    private static final StudioPage.Memory MEMORY = new StudioPage.Memory();

    private final Bridge bridge;
    private int ticks;

    /**
     * @param rules whether it opens on the rules, or null for where it was
     * @param back the screen to return to, or null for the game
     */
    public StudioScreen(HudHost host, CustomContent content, Values values, SettingsStore settings, AlertCenter alerts,
                        Boolean rules, Supplier<Screen> back) {
        this(host, content, values, new Bridge(host, settings, alerts), rules, back);
    }

    private StudioScreen(HudHost host, CustomContent content, Values values, Bridge bridge, Boolean rules, Supplier<Screen> back) {
        super("Widgets and rules", host, new StudioPage(content, values, names(), bridge, MEMORY, rules), back);
        this.bridge = bridge;
        bridge.screen = this;
    }

    /** The names of every value and event, from the list the build made. */
    static Names names() {
        List<String> lines = List.of();
        try (var in = StudioScreen.class.getResourceAsStream(NAMES)) {
            if (in == null) LOG.warn("Skyblock Ultimate has no list of value names");
            else lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList();
        } catch (IOException e) {
            LOG.warn("Skyblock Ultimate could not read its value names", e);
        }
        return new Names(lines, feature -> {
            String key = "skyblockultimate.feature." + feature;
            String name = Words.of(key);
            return name.equals(key) ? "" : name;
        });
    }

    /** The same screen with what a code holds, asking whether to add it. */
    public StudioScreen with(String code) {
        page().paste(code);
        return this;
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().first();
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) page().tick();
    }

    @Override
    void keep() {
        page().commit();
    }

    @Override
    public void removed() {
        bridge.alerts.stopPreview();
        super.removed();
    }

    // While a rule is tried the game shows, with the alert where it really appears. Any click or key ends that.

    private boolean demo() {
        return bridge.demoUntil != 0 && System.nanoTime() - bridge.demoUntil < 0;
    }

    private boolean endDemo() {
        boolean was = demo();
        bridge.demoUntil = 0;
        return was;
    }

    @Override
    public boolean clearsCards() {
        return !demo();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (!demo()) super.extractBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (!demo()) super.extractRenderState(graphics);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return endDemo() || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return endDemo() || super.keyPressed(event);
    }

    private static final class Bridge implements StudioPage.Host {
        private final HudHost host;
        private final SettingsStore settings;
        private final AlertCenter alerts;
        private final Map<Id, Object> samples = new HashMap<>();
        private StudioScreen screen;
        private long demoUntil;

        Bridge(HudHost host, SettingsStore settings, AlertCenter alerts) {
            this.host = host;
            this.settings = settings;
            this.alerts = alerts;
            // The cards of the mod have example values for the HUD editor. Ours can show the same.
            for (Id widget : host.runtime().widgets()) host.runtime().widget(widget).previewValues().forEach((key, value) -> samples.putIfAbsent(key.id(), value));
        }

        @Override
        public Optional<Object> sample(Id value) {
            return Optional.ofNullable(samples.get(value));
        }

        @Override
        public Size card(Element card, DrawList out) {
            return CardSample.record((Element.Box) card, Id.of("custom.preview"), CardLook.of(settings.get(Appearance.CARD_LOOK)),
                    settings.get(Appearance.DROP_SHADOW).intValue(),
                    host.runtime().theme(), new MinecraftTextMeasurer(), out);
        }

        @Override
        public void pickSound(String rule, Supplier<String> spec, Consumer<String> save) {
            open(SoundPickerScreen.forRule(host, settings, alerts, rule, spec, save, () -> screen));
        }

        @Override
        public void openHud() {
            open(new HudEditorScreen(host, () -> screen));
        }

        private static void open(Screen next) {
            Minecraft.getInstance().gui.setScreen(next);
        }

        @Override
        public void demo(Runnable effect) {
            if (Minecraft.getInstance().level != null) demoUntil = System.nanoTime() + DEMO_NANOS;
            effect.run();
        }

        @Override
        public void play(SoundChoice choice) {
            SoundPickerScreen.play(alerts, choice);
        }

        @Override
        public String soundNote() {
            return SoundPickerScreen.note(settings);
        }
    }
}
