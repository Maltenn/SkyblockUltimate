package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Boxes around the mobs you name (roadmap area 9): for example
 * {@code /sbu set combat.mob_highlight.names Voidling Extremist, Shadow Assassin}. Names are matched
 * case-insensitively as part of the mob's name, or as the whole name when they are in quotes, which is
 * how {@link Bestiary} adds the mobs picked there ({@link HighlightNames}). Drawn only where you can see the mob, never through
 * walls, and at most {@link #MAX} at a time. Off until you name a mob.
 */
@RegisterFeature(id = "combat.mob_highlight")
public final class MobHighlight implements Feature {
    public static final Setting<String> NAMES = Setting.text("combat.mob_highlight.names", "");
    public static final Setting<String> COLOR = Setting.color("combat.mob_highlight.color", "FF55FF55");
    /** The rare bosses that walk an area for whoever finds them. */
    public static final Setting<Boolean> RARE = Setting.toggle("combat.mob_highlight.rare", true);
    static final int MAX = 30;
    private static final int GOLD = 0xFFFFC857;
    /** By island. Source: SkyHanni AreaMiniBossFeatures.kt and MobHighlight.kt, two also in live recordings; OBSERVED */
    private static final Map<String, Set<String>> ROAMERS = Map.of(
            "hub", Set.of("Golden Ghoul", "Old Wolf"),
            "the_park", Set.of("Soul of the Alpha"),
            "the_end", Set.of("Voidling Extremist"),
            "crimson_isle", Set.of("Millennia-Aged Blaze"),
            "crystal_hollows", Set.of("Boss Corleone"));

    static boolean roamer(String name) {
        for (var names : ROAMERS.values()) {
            if (names.contains(name)) return true;
        }
        return false;
    }

    private Set<String> rare = Set.of();
    private Wanted wanted = Wanted.NONE;
    /** A crowd repeats a few names, so each is judged once while it shows. */
    private final TextMemo<Boolean> known = new TextMemo<>(name -> wanted.matches(name));

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        Mobs mobs = context.service(Mobs.class);
        WorldShapes.Handle boxes = context.own(context.service(WorldShapes.class).add(List.of()));
        // Reading entities costs time: only while there is a name to look for.
        Subscription[] need = {null};
        Runnable refresh = () -> {
            wanted = Wanted.of(settings.get(NAMES));
            rare = settings.get(RARE) ? ROAMERS.getOrDefault(Islands.id(
                    values.get(SkyblockValues.ISLAND).orElse("")), Set.of()) : Set.of();
            boolean idle = wanted.isEmpty() && rare.isEmpty();
            if (!idle && need[0] == null) {
                need[0] = mobs.need();
            } else if (idle && need[0] != null) {
                need[0].close();
                need[0] = null;
                boxes.set(List.of());
            }
        };
        refresh.run();
        // The next look at the mobs, a moment later, draws what is still wanted.
        for (var setting : List.of(NAMES, RARE)) {
            context.own(settings.onChange(setting, v -> {
                boxes.set(List.of());
                refresh.run();
            }));
        }
        context.own(values.observe(SkyblockValues.ISLAND, v -> refresh.run()));
        context.own((Subscription) () -> {
            if (need[0] != null) {
                need[0].close();
            }
        });
        context.on(MobsUpdated.class, e -> {
            if (need[0] == null) return;
            known.begin(wanted, SpecialPatterns.CORRUPTED.compiled(), HighlightPatterns.MODIFIER.compiled(),
                    HighlightPatterns.ATTRIBUTE.compiled());
            int color = ColorCode.of(settings.get(COLOR), COLOR);
            List<Shape> shapes = new ArrayList<>();
            for (Mob mob : e.mobs()) {
                if (shapes.size() >= MAX) {
                    break;
                }
                if (mob.box().isEmpty()) continue;
                boolean named = !wanted.isEmpty() && known.get(mob.name());
                if (named || rare.contains(mob.name())) {
                    shapes.add(new Shape.Outline(mob.box().get(), named ? color : GOLD, false, false));
                }
            }
            boxes.set(shapes);
        });
    }

    /** The setting, ready to compare: texts to find in a name, and whole names, all in lower case. */
    record Wanted(List<String> parts, Set<String> names) {
        static final Wanted NONE = new Wanted(List.of(), Set.of());

        static Wanted of(String setting) {
            var parts = new ArrayList<String>();
            var names = new HashSet<String>();
            for (var entry : HighlightNames.read(setting)) {
                for (String name : entry.names()) (entry.exact() ? names : parts).add(HighlightNames.lower(name));
            }
            return new Wanted(List.copyOf(parts), Set.copyOf(names));
        }

        boolean isEmpty() {
            return parts.isEmpty() && names.isEmpty();
        }

        boolean matches(String mob) {
            String name = HighlightNames.lower(mob);
            for (String part : parts) {
                if (name.contains(part)) return true;
            }
            if (names.isEmpty()) return false;
            if (names.contains(name)) return true;
            // A corrupted or empowered mob, or a dungeon mob with an attribute, counts for the same Bestiary family.
            for (TextPattern pattern : List.of(SpecialPatterns.CORRUPTED, HighlightPatterns.MODIFIER,
                    HighlightPatterns.ATTRIBUTE)) {
                var match = pattern.compiled().matcher(mob);
                if (match.matches() && names.contains(HighlightNames.lower(match.group("name")))) return true;
            }
            return false;
        }
    }
}
