package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.world.Box;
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
    /** Apply only after vanilla permits an icon. The expiry boundary itself is visible. */
    public static boolean showIcon(boolean hideListed, boolean keepListed, boolean beneficial,
            boolean infinite, int ticksLeft, StatusIcons rule) {
        if (!rule.active() || keepListed) return true;
        if (hideListed) return false;
        if (!beneficial && rule.keepHarmful()) return true;
        return rule.lastingSeconds() == 0 || (!infinite && ticksLeft <= rule.lastingSeconds() * 20L);
    }

    /** Digits with Hypixel's damage decorations around them ({@code ✧12,345✧}, {@code 1,234}). */
    private static final Pattern DAMAGE = Pattern.compile("^[^\\p{L}\\d]*[\\d][\\d,.]*[kKmMbB]?[^\\p{L}\\d]*$");

    public static boolean damageNumber(String plain) {
        return DAMAGE.matcher(plain.strip()).matches();
    }

    /** Source: SkyHanni ChumBucketHider.kt (armor stand names and the head item); OBSERVED */
    private static final TextPattern TITLE = TextPattern.of("fishing.chum.title",
            ".*'s Chum(cap)? Bucket", "Alex's Chum Bucket", "Sam's Chumcap Bucket");
    private static final TextPattern COUNT = TextPattern.of("fishing.chum.count", ".*/10 Chums.*", "3/10 Chums");
    private static final TextPattern BUCKET = TextPattern.of("fishing.chum.bucket",
            "Empty Chum(cap)? Bucket", "Empty Chum Bucket", "Empty Chumcap Bucket");
    /**
     * A pet's name tag: level, name, and a star for a skin. A mob's tag goes on with its health or hits, or has
     * icons before the name. It does not say whose pet it is. Source: SkyHanni PetNametag.kt; OBSERVED
     */
    private static final TextPattern PET = TextPattern.of("render.pet_tag", "\\[Lv\\d+] (?<name>[\\w\\s-]+?)(?: ✦)?",
            "[Lv99] Ammonite", "[Lv100] Endermite ✦");
    /** How near its owner a pet is taken to stay, how near you every pet stays drawn, and how far its body is from its name. */
    private static final double PET_OWNER = 5, PET_YOURS = 4, PET_BODY = 1, PET_HEIGHT = 2.5;
    private static final Pattern COLOR = Pattern.compile("\u00a7.");

    private RenderPlan() {
    }

    /** What the platform sees of one entity. */
    public enum Kind {
        ARMOR_STAND, ITEM, PLAYER, FISHING_HOOK, OTHER, MOB, ITEM_FRAME
    }

    /**
     * One loaded entity.
     *
     * @param id the client's entity id
     * @param name the custom name, lower-case player or hook owner, or empty
     * @param nameVisible whether the custom name floats above it
     * @param wearsSomething armor stands: anything in an equipment slot
     * @param realPlayer players: a real player rather than an NPC, and not the local player. For hooks, foreign or unknown owner
     * @param distance blocks from the local player
     * @param x horizontal position
     * @param z horizontal position
     * @param equipment hover names of head and hand items
     * @param y feet height
     */
    public record Seen(int id, Kind kind, boolean invisible, String name, boolean nameVisible, boolean wearsSomething,
            boolean realPlayer, double distance, double x, double z, List<String> equipment, double y) {
        public Seen {
            equipment = List.copyOf(equipment);
        }

        public Seen(int id, Kind kind, boolean invisible, String name, boolean nameVisible, boolean wearsSomething,
                boolean realPlayer, double distance, double x, double z, List<String> equipment) {
            this(id, kind, invisible, name, nameVisible, wearsSomething, realPlayer, distance, x, z, equipment, 0);
        }

        public Seen(int id, Kind kind, boolean invisible, String name, boolean nameVisible, boolean wearsSomething,
                boolean realPlayer, double distance) {
            this(id, kind, invisible, name, nameVisible, wearsSomething, realPlayer, distance, 0, 0, List.of());
        }
    }

    /** What an entity is for the limits. */
    public enum Role {
        DECORATIVE, NAME_TAG, DAMAGE_NUMBER, GROUND_ITEM, OTHER_PLAYER, OTHER_BOBBER, CHUM, OTHER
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
                yield damageNumber(e.name()) ? Role.DAMAGE_NUMBER : Role.NAME_TAG;
            }
            case FISHING_HOOK -> e.realPlayer() ? Role.OTHER_BOBBER : Role.OTHER;
            case ITEM -> Role.GROUND_ITEM;
            case PLAYER -> e.realPlayer() ? Role.OTHER_PLAYER : Role.OTHER;
            case MOB, ITEM_FRAME, OTHER -> Role.OTHER;
        };
    }

    /** Categories with independent drawing distances. */
    public enum Far {
        PLAYER, MOB, STAND, FRAME, ITEM, NONE
    }

    public static Far far(Seen e) {
        return far(e, role(e));
    }

    private static Far far(Seen e, Role role) {
        return switch (e.kind()) {
            case PLAYER -> e.realPlayer() ? Far.PLAYER : Far.NONE;
            case MOB -> Far.MOB;
            case ARMOR_STAND -> role == Role.OTHER ? Far.STAND : Far.NONE;
            case ITEM_FRAME -> Far.FRAME;
            case ITEM -> Far.ITEM;
            case FISHING_HOOK, OTHER -> Far.NONE;
        };
    }

    private static boolean tooFar(Seen e, Role role, Distances distances) {
        Far category = far(e, role);
        int limit = switch (category) {
            case PLAYER -> distances.players();
            case MOB -> distances.mobs();
            case STAND -> distances.stands();
            case FRAME -> distances.frames();
            case ITEM -> distances.items();
            case NONE -> 0;
        };
        return limit > 0 && e.distance() > limit && !distances.keepIds().contains(e.id())
                && !(category == Far.PLAYER && !e.name().isEmpty()
                        && distances.keepPlayers().contains(e.name().toLowerCase(Locale.ROOT)));
    }

    /** The ids not to draw under these limits. */
    public static Set<Integer> hidden(List<Seen> entities, Limits limits) {
        return hidden(entities, limits, "");
    }

    public static Set<Integer> hidden(List<Seen> entities, Limits limits, String self) {
        Set<Integer> hidden = new HashSet<>();
        if (limits.none()) {
            return hidden;
        }
        Map<Role, List<Seen>> byRole = new EnumMap<>(Role.class);
        Set<Integer> chum = limits.hideChum() || limits.fishingFocus().hideOwnChum()
                ? chumIds(entities, self, limits.hideChum(), limits.fishingFocus().hideOwnChum()) : Set.of();
        boolean distanceRules = limits.distances().active();
        for (Seen e : entities) {
            Role role = chum.contains(e.id()) ? Role.CHUM : role(e);
            if (distanceRules && tooFar(e, role, limits.distances())) {
                hidden.add(e.id());
            }
            byRole.computeIfAbsent(role, r -> new ArrayList<>()).add(e);
        }
        if (limits.hideOtherBobbers()) {
            for (Seen hook : byRole.getOrDefault(Role.OTHER_BOBBER, List.of())) {
                if (hook.name().isEmpty() || !limits.otherHooks().keepOwners().contains(hook.name())) {
                    hidden.add(hook.id());
                }
            }
        }
        byRole.getOrDefault(Role.CHUM, List.of()).forEach(e -> hidden.add(e.id()));
        if (limits.hideDecorativeStands()) {
            byRole.getOrDefault(Role.DECORATIVE, List.of()).forEach(e -> hidden.add(e.id()));
        }
        if (limits.hideOtherPlayers()) {
            byRole.getOrDefault(Role.OTHER_PLAYER, List.of()).forEach(e -> hidden.add(e.id()));
        }
        var local = limits.local();
        if (!local.players().isEmpty()) {
            for (Seen e : byRole.getOrDefault(Role.OTHER_PLAYER, List.of())) {
                if (!local.keepPlayers().contains(e.name().toLowerCase(Locale.ROOT))
                        && inside(local.players(), e.x(), e.y(), e.z())) hidden.add(e.id());
            }
        }
        pets(entities, byRole.getOrDefault(Role.OTHER_PLAYER, List.of()), hidden);
        List<Seen> tags = new ArrayList<>();
        for (Seen e : byRole.getOrDefault(Role.NAME_TAG, List.of())) {
            if (hidden.contains(e.id()) || kept(e, limits)) {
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

    /**
     * A pet goes with its owner: when the player nearest to it is not drawn, neither is the pet. The game never says
     * whose it is, so in doubt it stays: within {@value #PET_YOURS} blocks of you, or nearer to you than to them.
     */
    private static void pets(List<Seen> entities, List<Seen> players, Set<Integer> hidden) {
        boolean any = false;
        for (Seen player : players) any |= hidden.contains(player.id());
        if (!any) return;
        List<Seen> bodies = null;
        for (Seen tag : entities) {
            if (tag.kind() != Kind.ARMOR_STAND || !tag.nameVisible() || tag.distance() <= PET_YOURS
                    || petName(tag.name()) == null) continue;
            Seen owner = nearest(tag, players, PET_OWNER, PET_OWNER);
            if (owner == null || !hidden.contains(owner.id()) || apart(tag, owner) >= tag.distance()) continue;
            hidden.add(tag.id());
            if (tag.wearsSomething()) continue;
            if (bodies == null) {
                bodies = new ArrayList<>();
                for (Seen e : entities) {
                    if (e.kind() == Kind.ARMOR_STAND && e.invisible() && e.wearsSomething() && !e.nameVisible()) bodies.add(e);
                }
            }
            Seen body = nearest(tag, bodies, PET_BODY, PET_HEIGHT);
            if (body != null) hidden.add(body.id());
        }
    }

    private static Seen nearest(Seen from, List<Seen> among, double sideways, double height) {
        Seen best = null;
        double least = Double.POSITIVE_INFINITY;
        for (Seen e : among) {
            double dx = e.x() - from.x(), dz = e.z() - from.z();
            if (dx * dx + dz * dz > sideways * sideways || Math.abs(e.y() - from.y()) > height) continue;
            double apart = apart(from, e);
            if (apart < least) {
                least = apart;
                best = e;
            }
        }
        return best;
    }

    private static double apart(Seen a, Seen b) {
        double dx = a.x() - b.x(), dy = a.y() - b.y(), dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** The pet's own name, or null when the tag is not a pet's. */
    static String petName(String name) {
        if (name.indexOf("[Lv") < 0 && name.indexOf('\u00a7') < 0) return null;
        var match = PET.compiled().matcher(plain(name).strip());
        return match.matches() ? match.group("name") : null;
    }

    private static boolean inside(Set<Box> boxes, double x, double y, double z) {
        for (Box b : boxes) {
            if (x >= b.min().x() && x <= b.max().x() && y >= b.min().y() && y <= b.max().y()
                    && z >= b.min().z() && z <= b.max().z()) return true;
        }
        return false;
    }

    /** Whether a mark near this particle already says what it means. */
    public static boolean nearSpot(Spot[] spots, String type, double x, double y, double z) {
        return nearSpot(spots, type, -1, x, y, z);
    }

    /** @param color RGB of a dust particle, -1 when it has none: a spot that asks for a colour leaves those alone */
    public static boolean nearSpot(Spot[] spots, String type, int color, double x, double y, double z) {
        for (Spot s : spots) {
            if (s.color() >= 0 && s.color() != color) continue;
            double dx = x - s.center().x(), dy = y - s.center().y(), dz = z - s.center().z();
            double horizontal = dx * dx + dz * dz;
            if (s.ringRadius() > 0) {
                if (Math.abs(dy) > s.radius() || !s.types().isEmpty() && !s.types().contains(type)) continue;
                double edge = Math.sqrt(horizontal) - s.ringRadius();
                if (edge * edge + dy * dy <= s.radius() * s.radius()) return true;
            } else if (horizontal + dy * dy <= s.radius() * s.radius()
                    && (s.types().isEmpty() || s.types().contains(type))) return true;
        }
        return false;
    }

    /** Hides a title only when every line on screen is one a card already shows. */
    public static boolean hidesTitle(List<Pattern> shown, String title, String subtitle) {
        boolean head = title.isBlank(), sub = subtitle.isBlank();
        if (head && sub) return false;
        for (Pattern p : shown) {
            if (!head && p.matcher(title).matches()) head = true;
            if (!sub && p.matcher(subtitle).matches()) sub = true;
        }
        return head && sub;
    }

    private static Set<Integer> chumIds(List<Seen> entities, String self, boolean hideOthers, boolean hideOwn) {
        List<Seen> shown = new ArrayList<>();
        List<Seen> gone = new ArrayList<>();
        List<Seen> parts = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (Seen e : entities) {
            if (e.kind() != Kind.ARMOR_STAND) {
                continue;
            }
            String name = plain(e.name());
            if (e.nameVisible() && TITLE.compiled().matcher(name).matches()) {
                boolean own = !self.isEmpty() && name.contains(self);
                if (own ? hideOwn : hideOthers) {
                    gone.add(e);
                    ids.add(e.id());
                } else {
                    shown.add(e);
                }
            } else if ((e.nameVisible() && COUNT.compiled().matcher(name).matches())
                    || (e.wearsSomething() && e.equipment().stream().anyMatch(RenderPlan::bucket))) {
                parts.add(e);
            }
        }
        // Protect ambiguous parts when two buckets overlap.
        for (Seen part : parts) {
            if (nearTitle(part, gone) && !nearTitle(part, shown)) {
                ids.add(part.id());
            }
        }
        return ids;
    }

    private static boolean bucket(String name) {
        return BUCKET.compiled().matcher(plain(name)).matches();
    }

    private static String plain(String name) {
        return name.indexOf('\u00a7') < 0 ? name : COLOR.matcher(name).replaceAll("");
    }

    private static boolean nearTitle(Seen part, List<Seen> titles) {
        for (Seen title : titles) {
            if (Math.abs(title.x() - part.x()) <= 0.5 && Math.abs(title.z() - part.z()) <= 0.5) {
                return true;
            }
        }
        return false;
    }

    public static int otherHooksNear(List<Seen> seen, double radius) {
        int count = 0;
        for (Seen e : seen) {
            if (e.kind() == Kind.FISHING_HOOK && e.realPlayer() && e.distance() <= radius) {
                count++;
            }
        }
        return count;
    }

    public static boolean dropHookParticle(String type, double toHiddenHook, double toOwnHook, Limits limits) {
        var rule = limits.otherHooks();
        return rule.particleRadius() > 0 && toHiddenHook <= rule.particleRadius()
                && toHiddenHook < toOwnHook && rule.particles().contains(type);
    }

    public static boolean drawFishingParticle(String type, double distanceToOwnBobber, Limits limits) {
        var focus = limits.fishingFocus();
        return focus.radius() == 0 || distanceToOwnBobber <= focus.radius() || !focus.particles().contains(type);
    }

    /** Long.MIN_VALUE denotes no previous play. */
    public static boolean playSound(String id, long nowMs, long lastSameMs, boolean ownBobberNear, Limits limits) {
        var focus = limits.fishingFocus();
        return ownBobberNear || focus.radius() == 0 || !focus.sounds().contains(id)
                || (focus.soundGapMs() > 0 && (lastSameMs == Long.MIN_VALUE || nowMs - lastSameMs >= focus.soundGapMs()));
    }

    private static boolean kept(Seen e, Limits limits) {
        if (limits.keepNames().isEmpty()) {
            return false;
        }
        // The level keeps mobs, not every pet of a crowded Hub. A pet is kept by its own name.
        String pet = petName(e.name());
        String name = (pet == null ? e.name() : pet).toLowerCase(Locale.ROOT);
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

    public static boolean drawBlockBurst(double near, Limits limits) {
        return switch (limits.particles().blockBursts()) {
            case KEEP -> true;
            case OTHERS -> near <= limits.particles().keepNear();
            case ALL -> false;
        };
    }

    public static boolean drawCrack(Limits limits) {
        return !limits.particles().hideCracks();
    }

    /** Without a position, only type and share rules apply. */
    public static boolean drawParticle(String type, Limits limits, double random) {
        return drawParticle(type, Double.NaN, limits, random);
    }

    /** Both shares use the same draw so the smaller wins without compounding. */
    public static boolean drawParticle(String type, double near, Limits limits, double random) {
        var rules = limits.particles();
        if (rules.neverHide().contains(type)) return true;
        if (!(rules.keepNear() > 0 && near <= rules.keepNear())) {
            if (rules.farDistance() > 0 && near > rules.farDistance()) return false;
            Integer share = rules.percent().get(type);
            if (share != null && (share == 0 || random * 100 >= share)) return false;
        }
        if (limits.hiddenParticles().contains(type)) {
            return false;
        }
        return limits.particlePercent() >= 100 || random * 100 < limits.particlePercent();
    }
}
