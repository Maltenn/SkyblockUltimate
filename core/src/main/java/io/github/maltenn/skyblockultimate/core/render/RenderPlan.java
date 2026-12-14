package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Decides which entities not to draw. {@code platform} describes the loaded entities a few times a
 * second; drawing then only asks whether an id is in {@link #hidden(List, Limits)}'s set, so the
 * frame pays one hash lookup per entity (architecture §18.2 rule 4).
 */
public final class RenderPlan {
    /** Digits with Hypixel's damage decorations around them ({@code ✧12,345✧}, {@code 1,234}). */
    private static final Pattern DAMAGE = Pattern.compile("^[^\\p{L}\\d]*[\\d][\\d,.]*[kKmMbB]?[^\\p{L}\\d]*$");

    private RenderPlan() {
    }

    /** What the platform sees of one entity. */
    public enum Kind {
        ARMOR_STAND, ITEM, PLAYER, OTHER
    }

    /**
     * One loaded entity.
     *
     * @param id the client's entity id
     * @param name the custom name, or empty
     * @param nameVisible whether the custom name floats above it
     * @param wearsSomething armor stands: anything in an equipment slot
     * @param realPlayer players: a real player rather than an NPC, and not the local player
     * @param distance blocks from the camera
     */
    public record Seen(int id, Kind kind, boolean invisible, String name, boolean nameVisible, boolean wearsSomething,
            boolean realPlayer, double distance) {
    }

    /** What an entity is for the limits. */
    public enum Role {
        DECORATIVE, NAME_TAG, DAMAGE_NUMBER, GROUND_ITEM, OTHER_PLAYER, OTHER
    }

    public static Role role(Seen e) {
        return switch (e.kind()) {
            case ARMOR_STAND -> {
                if (!e.invisible() || e.wearsSomething()) {
                    yield Role.OTHER;
                }
                if (!e.nameVisible() || e.name().isBlank()) {
                    yield Role.DECORATIVE;
                }
                yield DAMAGE.matcher(e.name().strip()).matches() ? Role.DAMAGE_NUMBER : Role.NAME_TAG;
            }
            case ITEM -> Role.GROUND_ITEM;
            case PLAYER -> e.realPlayer() ? Role.OTHER_PLAYER : Role.OTHER;
            case OTHER -> Role.OTHER;
        };
    }

    /** The ids not to draw under these limits. */
    public static Set<Integer> hidden(List<Seen> entities, Limits limits) {
        Set<Integer> hidden = new HashSet<>();
        if (limits.none()) {
            return hidden;
        }
        Map<Role, List<Seen>> byRole = new EnumMap<>(Role.class);
        for (Seen e : entities) {
            byRole.computeIfAbsent(role(e), r -> new ArrayList<>()).add(e);
        }
        if (limits.hideDecorativeStands()) {
            byRole.getOrDefault(Role.DECORATIVE, List.of()).forEach(e -> hidden.add(e.id()));
        }
        if (limits.hideOtherPlayers()) {
            byRole.getOrDefault(Role.OTHER_PLAYER, List.of()).forEach(e -> hidden.add(e.id()));
        }
        List<Seen> tags = new ArrayList<>();
        for (Seen e : byRole.getOrDefault(Role.NAME_TAG, List.of())) {
            if (kept(e, limits)) {
                continue;
            }
            if (limits.nameTagDistance() > 0 && e.distance() > limits.nameTagDistance()) {
                hidden.add(e.id());
            } else {
                tags.add(e);
            }
        }
        cap(tags, limits.maxNameTags(), hidden);
        cap(byRole.getOrDefault(Role.DAMAGE_NUMBER, List.of()), limits.maxDamageNumbers(), hidden);
        cap(byRole.getOrDefault(Role.GROUND_ITEM, List.of()), limits.maxItems(), hidden);
        return hidden;
    }

    private static boolean kept(Seen e, Limits limits) {
        if (limits.keepNames().isEmpty()) {
            return false;
        }
        String name = e.name().toLowerCase(Locale.ROOT);
        return limits.keepNames().stream().anyMatch(name::contains);
    }

    /** Keeps the nearest {@code max}, hides the rest; 0 keeps all. */
    private static void cap(List<Seen> list, int max, Set<Integer> hidden) {
        if (max <= 0 || list.size() <= max) {
            return;
        }
        List<Seen> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingDouble(Seen::distance));
        for (int i = max; i < sorted.size(); i++) {
            hidden.add(sorted.get(i).id());
        }
    }

    /** Whether to draw a particle: hidden types never, the rest at {@code particlePercent}. */
    public static boolean drawParticle(String type, Limits limits, double random) {
        if (limits.hiddenParticles().contains(type)) {
            return false;
        }
        return limits.particlePercent() >= 100 || random * 100 < limits.particlePercent();
    }
}
