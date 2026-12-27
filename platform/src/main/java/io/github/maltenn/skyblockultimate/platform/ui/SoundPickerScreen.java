package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.Blaze3D;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage.Entry;
import io.github.maltenn.skyblockultimate.core.sound.SoundPickerPage.Target;
import io.github.maltenn.skyblockultimate.features.everyday.SoundBoard;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The sound picker ({@code /sbu sound}, or Sounds in the settings screen). A thin bridge like the
 * collection log: the page lives in {@code core.sound} and is tested there.
 */
public final class SoundPickerScreen extends PageScreen<SoundPickerPage> {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private final AlertCenter alerts;

    /** @param back the screen to return to, or null for the game */
    public SoundPickerScreen(HudHost host, SettingsStore settings, AlertCenter alerts, String query, Supplier<Screen> back) {
        this(host, page(settings, alerts), alerts, query, back);
    }

    private SoundPickerScreen(HudHost host, SoundPickerPage page, AlertCenter alerts, String query, Supplier<Screen> back) {
        super("Sounds", host, page, back);
        this.alerts = alerts;
        page.setEntries(entries());
        if (!query.isBlank()) page.search().setText(query.strip());
        // New files in the folder show up by themselves a moment later.
        alerts.rescan(() -> page.setEntries(entries()));
    }

    /** For the sound of one of the player's rules. Picking one goes back. */
    static SoundPickerScreen forRule(HudHost host, SettingsStore settings, AlertCenter alerts, String rule, Supplier<String> spec,
                                     Consumer<String> save, Supplier<Screen> back) {
        var page = new SoundPickerPage(List.of(new Target(rule.isBlank() ? "Rule" : rule, spec, save, "No sound")),
                choice -> play(alerts, choice), () -> note(settings), () -> openFolder(alerts));
        var screen = new SoundPickerScreen(host, page, alerts, "", back);
        page.onUse(screen::onClose);
        return screen;
    }

    private static SoundPickerPage page(SettingsStore settings, AlertCenter alerts) {
        return new SoundPickerPage(List.of(target(settings, "Ping", SoundBoard.PING), target(settings, "Level up", SoundBoard.LEVEL_UP),
                target(settings, "Bell", SoundBoard.BELL), target(settings, "Rare drop", SoundBoard.RARE),
                target(settings, "Huge drop", SoundBoard.HUGE), target(settings, "Mob", SoundBoard.MOB),
                target(settings, "Coins", SoundBoard.COINS), target(settings, "Warning", SoundBoard.WARNING)),
                choice -> play(alerts, choice), () -> note(settings), () -> openFolder(alerts));
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().search();
    }

    @Override
    public void removed() {
        alerts.stopPreview();
        super.removed();
    }

    private static Target target(SettingsStore settings, String name, Setting<String> setting) {
        return new Target(name, () -> settings.get(setting), spec -> settings.set(setting, spec));
    }

    /** Why alerts would not play the choice, although the picker does. */
    static String note(SettingsStore settings) {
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

    static void play(AlertCenter alerts, SoundChoice choice) {
        alerts.preview(choice, () -> alerts.urgent("Cannot play " + choice.name(), 2));
    }

    private static void openFolder(AlertCenter alerts) {
        if (alerts.folder().isEmpty()) return;
        try {
            Path folder = Path.of(alerts.folder());
            Files.createDirectories(folder);
            Blaze3D.openPath(folder);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Skyblock Ultimate could not open the sound folder", e);
        }
    }
}
