package io.github.maltenn.skyblockultimate.core.preset;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.pack.PackPolicy;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The preset the player picked, for everything and for single areas, laid under what they set themselves
 * (docs/settings-presets.md). It changes what a setting is at and which cards are there until the player says
 * otherwise, and never what they chose.
 *
 * <p>Until {@link #begin} everything is as in Balanced: the defaults of the code.
 */
public final class Presets {
    public static final String OFF = "off";
    public static final String MINIMAL = "minimal";
    public static final String BALANCED = "balanced";
    public static final String EVERYTHING = "everything";
    /** An area that goes with {@link #GLOBAL}. */
    public static final String FOLLOW = "follow";
    public static final List<String> LEVELS = List.of(MINIMAL, BALANCED, EVERYTHING);
    public static final List<String> AREA_LEVELS = List.of(OFF, MINIMAL, BALANCED, EVERYTHING);

    /** Balanced where nothing is stored, so that nobody's screen changes because of a file that says nothing. */
    public static final Setting<String> GLOBAL = Setting.choice("preset.global", BALANCED, MINIMAL, BALANCED, EVERYTHING);

    private final SettingsStore settings;
    private final List<ModuleDescriptor> modules;
    private final Runnable switched;
    private final Map<String, Setting<String>> areas = new LinkedHashMap<>();
    private PresetCatalog catalog = PresetCatalog.NONE;
    private HudLayout layout;
    private Map<Id, Boolean> cards = Map.of();
    private boolean begun;

    /** @param switched runs after another preset was laid under the settings: features start and stop */
    public Presets(SettingsStore settings, List<ModuleDescriptor> modules, Runnable switched) {
        this.settings = Objects.requireNonNull(settings);
        this.modules = List.copyOf(modules);
        this.switched = Objects.requireNonNull(switched);
        for (String area : PresetCatalog.AREAS) {
            areas.put(area, Setting.choice("preset.area." + area, FOLLOW, FOLLOW, OFF, MINIMAL, BALANCED, EVERYTHING));
        }
    }

    /**
     * Lays the player's preset under their settings. Once at the start, after the settings were loaded and before the
     * first feature starts.
     *
     * @param newPlayer nothing was ever saved here. They start on Everything. Anybody else without a preset has a
     *     file from before there were any and keeps exactly what they see: that is Balanced
     */
    public void begin(boolean newPlayer, Consumer<String> problems) {
        begin(newPlayer, PresetCatalog.builtIn(problems));
    }

    void begin(boolean newPlayer, PresetCatalog from) {
        if (begun) throw new IllegalStateException("The presets are on already");
        begun = true;
        catalog = from;
        if (!settings.isStored(GLOBAL)) settings.set(GLOBAL, newPlayer ? EVERYTHING : BALANCED);
        settings.onChange(GLOBAL, level -> relay());
        areas.values().forEach(area -> settings.onChange(area, level -> relay()));
        lay(); // no feature starts yet: what they need may not be there
    }

    /** The HUD that shows the preset's cards. */
    public void setLayout(HudLayout value) {
        layout = Objects.requireNonNull(value);
        layout.preset(cards);
    }

    public String global() {
        return settings.own(GLOBAL);
    }

    /** What applies in an area, whether picked there or for everything. */
    public String level(String area) {
        String own = settings.own(areaSetting(area));
        return own.equals(FOLLOW) ? global() : own;
    }

    /** Whether the player picked this area's preset on its own. */
    public boolean apart(String area) {
        return !settings.own(areaSetting(area)).equals(FOLLOW);
    }

    public void pick(String level) {
        settings.set(GLOBAL, level);
    }

    /** What is the same as everywhere goes with it from then on. */
    public void pick(String area, String level) {
        settings.set(areaSetting(area), level.equals(global()) ? FOLLOW : level);
    }

    /** @throws IllegalArgumentException for an area without presets */
    public Setting<String> areaSetting(String area) {
        Setting<String> setting = areas.get(area);
        if (setting == null) throw new IllegalArgumentException("No presets for " + area);
        return setting;
    }

    public boolean has(String area) {
        return areas.containsKey(area);
    }

    private void lay() {
        var values = new HashMap<Id, JsonElement>();
        var shown = new HashMap<Id, Boolean>();
        for (String area : PresetCatalog.AREAS) {
            String level = level(area);
            if (level.equals(OFF)) {
                off(area, values);
                continue;
            }
            var entries = catalog.entries(area, level);
            values.putAll(entries.settings());
            shown.putAll(entries.cards());
        }
        cards = Map.copyOf(shown);
        if (layout != null) layout.preset(cards);
        settings.preset(values);
    }

    private void relay() {
        lay();
        switched.run();
    }

    /** Every feature of the area but those that guard the player's items: what no pack may switch either. */
    private void off(String area, Map<Id, JsonElement> values) {
        for (ModuleDescriptor module : modules) {
            if (!module.id().value().equals(area)) continue;
            module.features().forEach(feature -> {
                Setting<Boolean> toggle = Setting.toggle(feature.id().value() + ".enabled", feature.enabledByDefault());
                if (PackPolicy.mayTurnOff(toggle, feature.settings().get())) values.put(toggle.id(), new JsonPrimitive(false));
            });
        }
    }
}
