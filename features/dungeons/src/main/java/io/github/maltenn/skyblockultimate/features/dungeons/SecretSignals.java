package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** One run. Resolve deadlines before interpreting a later packet, even between scheduler ticks. */
final class SecretSignals {
    static final int CONFIRM_MS = 1500, SETTLE_MS = 2000, GAP_MS = 150;
    static final int BAT_RANGE = 8, SECRET_BAT_HEALTH = 100;
    private static final Set<String> SECRET_ITEMS = Set.of("SPIRIT_LEAP", "DUNGEON_DECOY", "INFLATABLE_JERRY",
            "DUNGEON_TRAP", "TRAINING_WEIGHTS", "DEFUSE_KIT", "DUNGEON_CHEST_KEY", "TREASURE_TALISMAN",
            "CANDYCOMB", "ARCHITECT_FIRST_DRAFT", "DYE_SECRET", "POTION", "REVIVE_STONE");

    /** Source: Odin EventDispatcher.kt dungeonItemDrops, Skyblocker SecretWaypoint.java SECRET_ITEMS; OBSERVED */
    static final TextPattern POTION = TextPattern.of("item.dungeon.healing_potion",
            "^(?:Healing(?: Potion)? (?:VIII|8)|Health Potion VIII) Splash Potion$",
            "Healing VIII Splash Potion", "Healing 8 Splash Potion", "Health Potion VIII Splash Potion",
            "Healing Potion VIII Splash Potion", "Healing Potion 8 Splash Potion");

    /** Source: SkyHanni GetFromSackApi.kt and OwnInventoryData.kt, Feesh InventoryItemPickupPublisher.kt; OBSERVED */
    static final TextPattern REFILL = TextPattern.anchored("chat.dungeon.sack_refill", "from your Sacks",
            "^Moved [\\d,]+ (?<item>.+) from your Sacks to your inventory\\.$",
            "Moved 10 Wheat from your Sacks to your inventory.",
            "Moved 3,900 Enchanted Sea Lumies from your Sacks to your inventory.");
    static final int REFILL_MS = 500;

    record Chime(String kind, boolean confirmed, Vec3 position) {}
    private record Click(String kind, Vec3 pos, long time, long deadline) {}
    private final List<Click> pending = new ArrayList<>();
    private final Set<Vec3> chests = new HashSet<>(), heads = new HashSet<>(), levers = new HashSet<>();
    private final Map<Vec3, Long> deaths = new HashMap<>();
    private final long ready;
    private String mode = "opened";
    private int hold = 350;
    private long nextSound;
    private String refill = "";
    private long refilledAt;
    private Set<Vec3> single = Set.of();

    SecretSignals(long start) {
        ready = start + SETTLE_MS;
    }

    static int holdMillis(List<Long> pings) {
        if (pings.isEmpty()) return 350;
        var sorted = pings.stream().sorted().toList();
        int mid = sorted.size() / 2;
        double median = sorted.get(mid) * .5 + sorted.get((sorted.size() - 1) / 2) * .5;
        return Math.clamp(Math.round(1.5 * median + 100), 200, 800);
    }

    void configure(int millis, String leverMode) {
        hold = millis;
        if (!mode.equals(leverMode)) pending.removeIf(c -> c.kind.equals("lever"));
        mode = leverMode;
    }

    /** Chests known as secrets of their own, so two side by side are not one double chest. */
    void single(Set<Vec3> chests) { single = chests; }

    void discardPending() {
        pending.clear();
    }

    boolean audible(long now) {
        if (now < nextSound) return false;
        nextSound = now + GAP_MS;
        return true;
    }

    private boolean sameChest(Vec3 a, Vec3 b) {
        return a.equals(b) || a.y() == b.y() && a.distanceTo(b) <= 1 && !(single.contains(a) && single.contains(b));
    }

    List<Chime> click(String block, Vec3 pos, long now) {
        if (now < ready) return List.of();
        var out = resolve(now);
        switch (block) {
            case "minecraft:player_head", "minecraft:player_wall_head" -> {
                if (heads.add(pos)) out.add(new Chime("essence", false, pos));
            }
            case "minecraft:lever" -> {
                if (!mode.equals("off") && !levers.contains(pos)
                        && pending.stream().noneMatch(c -> c.pos.equals(pos))) {
                    pending.add(new Click("lever", pos, now, now + hold));
                }
            }
            case "minecraft:chest", "minecraft:trapped_chest" -> {
                if (chests.stream().noneMatch(p -> sameChest(pos, p))
                        && pending.stream().noneMatch(c -> !c.kind.equals("lever") && sameChest(pos, c.pos))) {
                    pending.add(new Click(block.substring("minecraft:".length()), pos, now, now + hold));
                }
            }
            default -> { }
        }
        return out;
    }

    List<Chime> line(String kind, long now) {
        var out = resolve(now);
        boolean lever = kind.startsWith("lever_");
        for (var c : pending.reversed()) {
            if (lever != c.kind.equals("lever") || (!lever && chests.contains(c.pos))) continue;
            if (kind.equals("lever_opened") && levers.add(c.pos)) out.add(new Chime("lever", false, c.pos));
            pending.remove(c);
            break;
        }
        return out;
    }

    List<Chime> gained(String id, long now) {
        return gained(id, "", now);
    }

    List<Chime> gained(String id, String name, long now) {
        if (name.equalsIgnoreCase(refill) && !name.isEmpty() && now - refilledAt <= REFILL_MS) return List.of();
        if (now < ready || !SECRET_ITEMS.contains(id)
                || (id.equals("POTION") && !POTION.compiled().matcher(name).matches())) return List.of();
        return confirm(null, !id.equals("REVIVE_STONE"), now);
    }

    /** An item taken out of the sacks is no find. */
    void refilled(String item, long now) {
        refill = item;
        refilledAt = now;
    }

    List<Chime> harp(Vec3 pos, long now) {
        return confirm(pos, false, now);
    }

    private List<Chime> confirm(Vec3 note, boolean standalone, long now) {
        var out = resolve(now);
        for (var c : pending.reversed()) {
            if (c.kind.equals("lever") || (note != null && c.pos.add(.5, .5, .5).distanceTo(note) > 2)) continue;
            if (chests.add(c.pos)) out.add(new Chime(c.kind, true, c.pos));
            // After a harp or timeout, consume one delayed inventory gain without a second decision.
            if (note == null) pending.remove(c);
            return out;
        }
        if (standalone) out.add(new Chime("item", false, null));
        return out;
    }

    List<Chime> batDeath(Vec3 pos, float volume, Vec3 feet, Optional<List<BodySeen>> bodies, long now) {
        if (now < ready || feet.distanceTo(pos) > BAT_RANGE) return List.of();
        boolean secret = bodies.map(list -> list.stream().anyMatch(b -> b.type().equals("minecraft:bat")
                && b.position().distanceTo(pos) <= 3 && secretHealth(b.maxHealth().orElse(0))))
                .orElse(volume <= .2f);
        if (!secret) return List.of();
        deaths.values().removeIf(time -> now - time >= 500);
        if (deaths.putIfAbsent(pos, now) != null) return List.of();
        return List.of(new Chime("bat", false, pos));
    }

    private static boolean secretHealth(double health) {
        return health == SECRET_BAT_HEALTH || health == SECRET_BAT_HEALTH * 2;
    }

    List<Chime> tick(long now) {
        return pending.isEmpty() ? List.of() : resolve(now);
    }

    private List<Chime> resolve(long now) {
        var out = new ArrayList<Chime>();
        pending.removeIf(c -> {
            if (c.kind.equals("lever")) {
                if (mode.equals("opened")) return now - c.time > CONFIRM_MS;
                if (now < c.deadline) return false;
                if (levers.add(c.pos)) out.add(new Chime("lever", false, c.pos));
                return true;
            }
            if (now >= c.deadline && chests.add(c.pos)) out.add(new Chime(c.kind, false, c.pos));
            return now - c.time > CONFIRM_MS;
        });
        return out;
    }
}
