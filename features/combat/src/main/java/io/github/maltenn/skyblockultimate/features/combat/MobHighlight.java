package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Boxes around the mobs you name (roadmap area 9): for example
 * {@code /sbu set combat.mob_highlight.names Voidling Extremist, Shadow Assassin}. Names are matched
 * case-insensitively as part of the mob's name. Drawn only where you can see the mob, never through
 * walls, and at most {@link #MAX} at a time. Off until you name a mob.
 */
@RegisterFeature(id = "combat.mob_highlight")
public final class MobHighlight implements Feature {
    public static final Setting<String> NAMES = Setting.text("combat.mob_highlight.names", "");
    public static final Setting<String> COLOR = Setting.text("combat.mob_highlight.color", "FF55FF55");
    static final int MAX = 30;

    private List<String> wanted = List.of();

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Mobs mobs = context.service(Mobs.class);
        WorldShapes.Handle boxes = context.own(context.service(WorldShapes.class).add(List.of()));
        // Reading entities costs time: only while there is a name to look for.
        Subscription[] need = {null};
        Runnable refresh = () -> {
            wanted = names(settings.get(NAMES));
            if (!wanted.isEmpty() && need[0] == null) {
                need[0] = mobs.need();
            } else if (wanted.isEmpty() && need[0] != null) {
                need[0].close();
                need[0] = null;
                boxes.set(List.of());
            }
        };
        refresh.run();
        context.own(settings.onChange(NAMES, v -> refresh.run()));
        context.own((Subscription) () -> {
            if (need[0] != null) {
                need[0].close();
            }
        });
        context.on(MobsUpdated.class, e -> {
            if (wanted.isEmpty()) return;
            int color = BossHighlight.color(settings.get(COLOR));
            List<Shape> shapes = new ArrayList<>();
            for (Mob mob : e.mobs()) {
                if (shapes.size() >= MAX) {
                    break;
                }
                if (mob.box().isPresent() && matches(mob, wanted)) {
                    shapes.add(new Shape.Outline(mob.box().get(), color, false, false));
                }
            }
            boxes.set(shapes);
        });
    }

    static List<String> names(String setting) {
        return Arrays.stream(setting.split(",")).map(s -> s.strip().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty())
                .toList();
    }

    static boolean matches(Mob mob, List<String> wanted) {
        String name = mob.name().toLowerCase(Locale.ROOT);
        for (String part : wanted) {
            if (name.contains(part)) return true;
        }
        return false;
    }
}
