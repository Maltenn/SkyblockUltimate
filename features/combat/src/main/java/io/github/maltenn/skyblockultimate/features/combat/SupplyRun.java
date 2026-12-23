package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class SupplyRun {
    /** Supply Giants hold a head (Odin KuudraUtils.kt: the held item's name ends in "Head"). */
    static final Set<String> PILE_BLOCKS = Set.of("minecraft:chest", "minecraft:player_head");
    /** The Giants stand under the lava (Skyblocker KuudraWaypoints.java: below y 67) and hold the crate up to about y 75. */
    private static final int GIANT_BELOW = 67;
    private static final int CRATE_Y = 75;

    enum Phase {
        ARRIVAL, SUPPLIES, BUILD, FUEL, BOSS, DONE;

        final String id = name().toLowerCase(Locale.ROOT);

        boolean hauling() {
            return this == SUPPLIES || this == FUEL;
        }
    }

    static final class Arena {
        private final Map<Vec3, Boolean> open = new LinkedHashMap<>();
        private Vec3 ballista;
        /** The spots still open, or null once one of them changed. */
        private List<Vec3> openSpots;
        private final TagMemo<KuudraPatterns.Drop> drops = KuudraPatterns.drops();
        private final TagMemo<Boolean> builds = new TagMemo<>(new LineMatcher(KuudraPatterns.BUILD)::matches);

        private void learn(List<NameTag> tags) {
            drops.begin(KuudraPatterns.DONE.compiled(), KuudraPatterns.OPEN.compiled());
            builds.begin(KuudraPatterns.BUILD.compiled(), null);
            for (int i = 0; i < tags.size(); i++) learn(tags.get(i));
        }

        private void all(boolean isOpen) {
            open.replaceAll((spot, was) -> isOpen);
            openSpots = null;
        }

        private List<Vec3> openSpots() {
            if (openSpots == null) {
                openSpots = open.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList();
            }
            return openSpots;
        }

        private void learn(NameTag tag) {
            Vec3 p = tag.position();
            String text = tag.text();
            if (ballista == null && builds.get(text)) {
                ballista = rounded(p);
            }
            var drop = drops.get(text);
            if (drop == KuudraPatterns.Drop.OTHER) return;
            boolean filled = drop == KuudraPatterns.Drop.FILLED;
            Vec3 key = rounded(p);
            for (var known : open.entrySet()) {
                if (known.getKey().distanceTo(key) <= 2) {
                    if (known.setValue(!filled) == filled) openSpots = null;
                    return;
                }
            }
            if (open.size() < 12) {
                open.put(key, !filled);
                openSpots = null;
            }
        }

        private static Vec3 rounded(Vec3 p) {
            return new Vec3(Math.round(p.x()), Math.round(p.y()), Math.round(p.z()));
        }
    }

    record Snapshot(Phase phase, long delivered, long total, boolean carrying,
                    List<Vec3> piles, List<Vec3> open, Optional<Vec3> ballista) {}

    private final Arena arena;
    private Phase phase = Phase.ARRIVAL;
    private long delivered;
    private long total = 6;
    private Instant expires;
    private Map<Integer, Vec3> piles = Map.of();
    private Vec3 previousPlayer;
    private Snapshot last;
    /** What {@link #last} was made from. */
    private Map<Integer, Vec3> lastPiles;

    SupplyRun(Arena arena) {
        this.arena = arena;
        arena.all(true);
    }

    /** The same object as long as nothing changed. */
    Snapshot snapshot() {
        var open = arena.openSpots();
        if (last == null || last.phase != phase || last.delivered != delivered || last.total != total
                || last.carrying != (expires != null) || lastPiles != piles || last.open != open
                || last.ballista.orElse(null) != arena.ballista) {
            last = new Snapshot(phase, delivered, total, expires != null, List.copyOf(piles.values()),
                    open, Optional.ofNullable(arena.ballista));
            lastPiles = piles;
        }
        return last;
    }

    private void advance(Phase next) {
        if (phase.ordinal() >= next.ordinal()) return;
        phase = next;
        expires = null;
        piles = Map.of();
        previousPlayer = null;
    }

    void finish() {
        advance(Phase.DONE);
    }

    void elle(String line) {
        elle(line, 0);
    }

    void elle(String line, long tier) {
        if (KuudraPatterns.CLEARED.compiled().matcher(line).matches()) {
            advance(tier == 5 ? Phase.BOSS : Phase.DONE);
            return;
        }
        if (KuudraPatterns.LAIR.compiled().matcher(line).matches()) advance(Phase.BOSS);
        else if (KuudraPatterns.END.compiled().matcher(line).matches()) advance(Phase.DONE);
        else if (KuudraPatterns.READY.compiled().matcher(line).matches()) advance(Phase.FUEL);
        else if (KuudraPatterns.COLLECTED.compiled().matcher(line).matches()) collected();
        else if (KuudraPatterns.SUPPLIES.compiled().matcher(line).matches()) advance(Phase.SUPPLIES);
    }

    /** Elle thanks the party once every supply is in, even if a recovered line was missed. */
    private void collected() {
        if (phase.ordinal() >= Phase.BUILD.ordinal()) return;
        delivered = total;
        arena.all(false);
        advance(Phase.BUILD);
    }

    void picked(Instant now) {
        if (phase == Phase.ARRIVAL) advance(Phase.SUPPLIES);
        if (phase.hauling()) expires = now.plusSeconds(60);
    }

    boolean recovered(String player, long count, long outOf, String self) {
        boolean mine = player.equalsIgnoreCase(self);
        if (phase == Phase.ARRIVAL) advance(Phase.SUPPLIES);
        if (mine) {
            expires = null;
            previousPlayer = null;
        }
        if (phase == Phase.SUPPLIES && count >= delivered && count <= outOf) {
            delivered = count;
            total = outOf;
            if (delivered == total) {
                arena.all(false);
                advance(Phase.BUILD);
            }
        }
        return mine;
    }

    private static Vec3 crate(Vec3 giant, Vec3 player) {
        return giant.y() < GIANT_BELOW && player.y() >= GIANT_BELOW + 3
                ? new Vec3(giant.x(), CRATE_Y, giant.z()) : giant;
    }

    void scan(List<BlockSeen> blocks, List<NameTag> tags, Vec3 player, Instant now) {
        if (phase == Phase.BOSS || phase == Phase.DONE) return;
        arena.learn(tags);
        if (delivered == total && !arena.openSpots().isEmpty()) arena.all(false);
        Map<Integer, Vec3> seen = Map.of();
        for (int i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);
            if (block.holder() == BlockSeen.Holder.CARRIED && block.entity().isPresent()
                    && PILE_BLOCKS.contains(block.block())) {
                if (seen.isEmpty()) seen = new LinkedHashMap<>();
                seen.putIfAbsent(block.entity().getAsInt(), crate(block.position(), player));
            }
        }
        if (!seen.isEmpty()) {
            if (phase == Phase.ARRIVAL) advance(Phase.SUPPLIES);
            else if (phase == Phase.BUILD) advance(Phase.FUEL);
        }
        if (expires != null && !now.isBefore(expires)) expires = null;
        if (previousPlayer != null && expires == null && !piles.isEmpty()) {
            for (var old : piles.entrySet()) {
                if (!seen.containsKey(old.getKey()) && old.getValue().distanceTo(previousPlayer) <= 4) {
                    picked(now);
                    break;
                }
            }
        }
        piles = seen;
        previousPlayer = player;
    }
}
