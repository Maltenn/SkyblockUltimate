package io.github.maltenn.skyblockultimate.core.pack;

import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.core.world.WaypointStore;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** One player's game: everything a pack is made of. Tests use two of them. */
public final class PackHome {
    public static final Setting<Boolean> PESTS = Setting.toggle("garden.pests.enabled", true);
    public static final Setting<Boolean> TITLE = Setting.toggle("garden.pests.title", false);
    public static final Setting<Long> AT = Setting.wholeNumber("garden.pests.at", 4, 1, 8);
    public static final Setting<String> COLOR = Setting.color("garden.pests.color", "FF55FF55");
    public static final Setting<String> NAMES = Setting.text("garden.pests.names", "");
    public static final Setting<String> FORGET = Setting.choice("garden.pests.forget", "off", "off", "all");
    /** Stops a wrong click, as in items.chocolate_shop. */
    public static final Setting<Boolean> GUARD = Setting.toggle("garden.pests.guard", false);
    public static final Setting<Boolean> ONLINE = Setting.toggle("online.account.enabled", false);
    public static final Setting<Boolean> STREAMER = Setting.toggle("everyday.streamer_mode.enabled", false);

    public final SettingsStore settings;
    public final HudLayout hud = new HudLayout();
    public final CustomContent custom;
    public final WaypointStore waypoints;
    public final Packs packs;
    public final Path backups;
    public final List<String> problems = new ArrayList<>();
    public String look = "SBU1-mine";
    /** What of the look its code does not hold: the game's own chat sliders. Wearing a look takes them over. */
    public String rest = "sliders at 70%";
    /** The looks kept as "Last mix". */
    public final List<String> kept = new ArrayList<>();
    public boolean lookFails;
    public int changes;

    private static final Alerts QUIET = new Alerts() {
        @Override
        public void title(String text, double seconds) {
        }

        @Override
        public void chat(String text) {
        }

        @Override
        public void line(String text, double seconds) {
        }

        @Override
        public void toast(String title, String text, double seconds) {
        }

        @Override
        public void sound(Sound sound) {
        }
    };

    public PackHome(Path folder) {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
        custom = new CustomContent(thread, new ValueRegistry(thread), QUIET, InstantSource.system(), (owner, during, error) -> fail(error),
                folder.resolve("custom.json"), Runnable::run, problems::add);
        waypoints = new WaypointStore(thread, folder.resolve("waypoints.json"), Runnable::run, problems::add);
        backups = folder.resolve("backups");
        var catalog = new SettingsCatalog(List.of(module("garden", feature("garden.pests", true, TITLE, AT, COLOR, NAMES, FORGET, GUARD)),
                module("online", feature("online.account", false)), module("everyday", feature("everyday.streamer_mode", false))),
                (key, fallback) -> fallback);
        packs = new Packs(settings, () -> catalog, hud, custom, waypoints, new Packs.Look() {
            @Override
            public String code() {
                return look;
            }

            @Override
            public Optional<String> name(String code) {
                return code.startsWith("SBU1-") ? Optional.of("Lite") : Optional.empty();
            }

            @Override
            public void wear(String code) {
                if (lookFails && !code.equals("SBU1-mine")) throw new IllegalStateException("broken");
                look = code;
                rest = "taken over";
            }

            @Override
            public String rest() {
                return rest;
            }

            @Override
            public void rest(String before) {
                rest = before;
            }

            @Override
            public void replaced(String code) {
                kept.add(code);
            }
        }, backups, () -> changes++, problems::add);
    }

    private static ModuleDescriptor module(String id, FeatureDescriptor feature) {
        return new ModuleDescriptor(Id.of(id), Set.of(), List.of(feature));
    }

    private static FeatureDescriptor feature(String id, boolean on, Setting<?>... settings) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, on, () -> ctx -> { }, () -> List.of(settings));
    }

    /** Everything a pack could change, to compare before and after. */
    public String all() {
        return settings.toJson() + look + rest + io.github.maltenn.skyblockultimate.core.hud.LayoutCodec.write(hud) + custom.toJson() + waypoints.all();
    }
}
