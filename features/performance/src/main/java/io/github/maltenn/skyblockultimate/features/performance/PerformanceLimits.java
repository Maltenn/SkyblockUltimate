package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The performance pack (roadmap area 14, architecture §18.2): limits on what the game draws,
 * chosen by a preset or one by one. Rendering only; nothing leaves the world or reaches the server.
 *
 * <p>Presets ({@code performance.preset}): {@code off} (default until measured), {@code light}
 * (hide decorative armor stands, cap damage numbers and ground items), {@code strong} (also limit
 * name tags, thin particles, more on busy islands and not in Dungeons and Kuudra; never hides players),
 * {@code custom} (the settings below). Busy islands (hub, Dungeon Hub, Crimson Isle, Dwarven Mines) can have a
 * preset of their own. Re-applied whenever a setting or the island changes.
 */
@RegisterFeature(id = "performance.limits")
public final class PerformanceLimits implements Feature {
    public static final Setting<String> PRESET = Setting.choice("performance.preset", "off", "off", "light", "strong",
            "custom");
    /** The Hub can need more than the rest. {@code same}: the preset above. */
    public static final Setting<String> PRESET_BUSY = Setting.choice("performance.preset_busy", "same", "same", "off",
            "light", "strong", "custom");
    public static final Setting<Boolean> DECORATIVE = Setting.toggle("performance.decorative_stands", true).more();
    public static final Setting<Long> NAME_TAG_DISTANCE = Setting.wholeNumber("performance.name_tag_distance", 0, 0, 256);
    public static final Setting<Long> MAX_NAME_TAGS = Setting.wholeNumber("performance.max_name_tags", 0, 0, 1000);
    public static final Setting<String> KEEP_NAMES = Setting.text("performance.keep_names", "");
    public static final Setting<Long> MAX_DAMAGE = Setting.wholeNumber("performance.max_damage_numbers", 30, 0, 500);
    public static final Setting<Long> MAX_ITEMS = Setting.wholeNumber("performance.max_items", 0, 0, 1000);
    public static final Setting<String> HIDE_PLAYERS = Setting.choice("performance.hide_players", "off", "off", "busy",
            "everywhere").main();
    public static final Setting<String> HIDDEN_PARTICLES = Setting.text("performance.hidden_particles", "");
    public static final Setting<Long> PARTICLE_PERCENT = Setting.wholeNumber("performance.particle_percent", 100, 0, 100);

    static final Set<String> BUSY = Set.of("hub", "dungeon_hub", "crimson_isle", "dwarven_mines");

    /** Names that stay visible under every preset: what players look for in a crowd. */
    static final List<String> ALWAYS_KEEP = List.of("✯", "\uE01A", "[lv", "slayer", "spawned by");

    private static final List<Setting<?>> ALL = List.of(PRESET, PRESET_BUSY, DECORATIVE, NAME_TAG_DISTANCE, MAX_NAME_TAGS,
            KEEP_NAMES, MAX_DAMAGE, MAX_ITEMS, HIDE_PLAYERS, HIDDEN_PARTICLES, PARTICLE_PERCENT);

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        ValueKey<String> island = SkyblockValues.ISLAND;
        RenderLimits.Handle handle = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        // Keep the one-second island check. Setting changes always read the latest island immediately.
        class Preset {
            private String lastIsland;
            private Limits applied = Limits.NONE;

            void refresh() {
                lastIsland = values.get(island).orElse("");
                Limits next = limits(settings, lastIsland);
                if (!next.equals(applied)) {
                    handle.set(next);
                    applied = next;
                }
            }

            void checkIsland() {
                if (!values.get(island).orElse("").equals(lastIsland)) refresh();
            }
        }
        Preset preset = new Preset();
        for (Setting<?> setting : ALL) {
            context.own(settings.onChange(setting, v -> preset.refresh()));
        }
        context.scheduler().every(20, preset::checkIsland);
        preset.refresh();
    }

    static Limits limits(Settings s, String island) {
        boolean busy = BUSY.contains(Islands.id(island));
        // The player's own explicit choice, so it works under every preset. No preset hides other players: in
        // the playtest it made the whole hub look empty (2026-12-17).
        boolean noPlayers = switch (s.get(HIDE_PLAYERS)) {
            case "everywhere" -> true;
            case "busy" -> busy;
            default -> false;
        };
        String here = busy && !s.get(PRESET_BUSY).equals("same") ? s.get(PRESET_BUSY) : s.get(PRESET);
        // Boss warnings are particles too, so a fight keeps all of them.
        int particles = busy ? 50 : IslandRules.protectBossEffects(island) ? 100 : 75;
        return switch (here) {
            case "light" -> new Limits(true, 0, 0, ALWAYS_KEEP, 30, 150, noPlayers, Set.of(), 100);
            case "strong" -> new Limits(true, 48, 80, ALWAYS_KEEP, 15, 60, noPlayers, Set.of(), particles);
            case "custom" -> new Limits(s.get(DECORATIVE), (int) (long) s.get(NAME_TAG_DISTANCE),
                    (int) (long) s.get(MAX_NAME_TAGS), keep(s.get(KEEP_NAMES)), (int) (long) s.get(MAX_DAMAGE),
                    (int) (long) s.get(MAX_ITEMS), noPlayers, particles(s.get(HIDDEN_PARTICLES)),
                    (int) (long) s.get(PARTICLE_PERCENT));
            default -> noPlayers ? new Limits(false, 0, 0, List.of(), 0, 0, true, Set.of(), 100) : Limits.NONE;
        };
    }

    private static List<String> keep(String text) {
        List<String> mine = Arrays.stream(text.split(",")).map(String::strip).filter(t -> !t.isEmpty()).toList();
        return java.util.stream.Stream.concat(ALWAYS_KEEP.stream(), mine.stream()).toList();
    }

    /** {@code crit, minecraft:enchanted_hit} as full ids. */
    static Set<String> particles(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split(",")).map(String::strip).filter(t -> !t.isEmpty())
                .map(t -> t.contains(":") ? t : "minecraft:" + t).collect(Collectors.toSet());
    }
}
