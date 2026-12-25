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

    // The settings that older ids moved to (SettingMoves), with the defaults of the real ones.
    public static final Setting<Boolean> AIR = Setting.toggle("fishing.air.enabled", true);
    public static final Setting<Long> AIR_SECONDS = Setting.wholeNumber("fishing.air.seconds", 4, 1, 15);
    public static final Setting<Boolean> AIR_SOUND = Setting.toggle("fishing.air.sound", true);
    public static final Setting<Boolean> TRACKER = Setting.toggle("fishing.tracker.enabled", true);
    public static final Setting<Boolean> CATCH = Setting.toggle("fishing.trophy_collection.catch_alert", true);
    public static final Setting<Boolean> GOLD = Setting.toggle("fishing.trophy_collection.gold_alert", false);
    public static final Setting<Boolean> BREAKER = Setting.toggle("dungeons.breaker_slots.enabled", true);
    /** Made up: the real one has none. What an old id leads to can be guarded like anything else. */
    public static final Setting<Boolean> BREAKER_GUARD = Setting.toggle("dungeons.breaker_slots.guard", false);
    public static final Setting<String> SACK = Setting.choice("items.sack_watch.alert", "toast", "toast", "line", "chat", "off");
    public static final Setting<String> SHAPE = Setting.choice("everyday.inventory_hud.look", "slots", "slots", "card", "count");
    public static final Setting<String> PRESET = Setting.choice("performance.preset", "off", "off", "light", "strong", "custom");
    public static final Setting<Boolean> FAR = Setting.toggle("performance.distance.enabled", false);
    public static final Setting<String> FAR_WHERE = Setting.choice("performance.distance.where", "busy", "busy", "everywhere");
    public static final Setting<Long> FAR_PLAYERS = Setting.wholeNumber("performance.distance.players", 32, 0, 256);
    public static final Setting<Long> FAR_MOBS = Setting.wholeNumber("performance.distance.mobs", 40, 0, 128);
    public static final Setting<Long> FAR_STANDS = Setting.wholeNumber("performance.distance.stands", 32, 0, 256);
    public static final Setting<Long> FAR_FRAMES = Setting.wholeNumber("performance.distance.frames", 24, 0, 256);
    public static final Setting<Long> FAR_ITEMS = Setting.wholeNumber("performance.distance.items", 16, 0, 256);
    public static final Setting<Long> FAR_NAMES = Setting.wholeNumber("performance.distance.name_tags", 0, 0, 256);
    public static final Setting<String> FAR_KEEP = Setting.text("performance.distance.keep_names", "");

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
                module("online", feature("online.account", false)), module("everyday", feature("everyday.streamer_mode", false)),
                new ModuleDescriptor(Id.of("moved"), Set.of(), List.of(feature("fishing.air", true, AIR_SECONDS, AIR_SOUND),
                        feature("fishing.tracker", true), feature("fishing.trophy_collection", true, CATCH, GOLD),
                        feature("dungeons.breaker_slots", true, BREAKER_GUARD), feature("items.sack_watch", true, SACK),
                        feature("everyday.inventory_hud", false, SHAPE), feature("performance.limits", true, PRESET),
                        feature("performance.distance", false, FAR_WHERE, FAR_PLAYERS, FAR_MOBS, FAR_STANDS, FAR_FRAMES, FAR_ITEMS,
                                FAR_NAMES, FAR_KEEP)))),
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
