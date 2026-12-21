package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/** Each packet contributes one observation regardless of the random spray it requests. */
final class NodeWatch {
    static final String PORTAL = "minecraft:portal";
    static final String WITCH = "minecraft:witch";
    static final int WINDOW_MS = 3000;
    static final int MIN_PORTAL = 5;
    static final int MIN_WITCH = 5;
    private static final int MAX_BLOCKS = 256;
    private static final int MAX_TIMES = 64;

    record Node(Vec3 corner, Set<NodeFace.Face> faces, long lastConfirmation) {}

    private static final class Candidate {
        final ArrayDeque<Long> portals = new ArrayDeque<>();
        final ArrayDeque<Long> witches = new ArrayDeque<>();
        final EnumSet<NodeFace.Face> faces = EnumSet.noneOf(NodeFace.Face.class);
        Node node;

        boolean expired(long now, long hold) {
            while (!portals.isEmpty() && now - portals.getFirst() > WINDOW_MS) portals.removeFirst();
            while (!witches.isEmpty() && now - witches.getFirst() > WINDOW_MS) witches.removeFirst();
            return node == null ? portals.isEmpty() && witches.isEmpty() : now - node.lastConfirmation >= hold;
        }
    }

    private final LinkedHashMap<Vec3, Candidate> blocks = new LinkedHashMap<>();
    private long hold = 5000;

    void holdMillis(long millis) { hold = millis; }

    /** True only on the transition to confirmed. A timer tick can never renew a node. */
    boolean particle(String type, NodeFace.Hit hit, long now) {
        if (!PORTAL.equals(type) && !WITCH.equals(type)) return false;
        Vec3 key = hit.corner();
        Candidate block = blocks.get(key);
        if (block == null || block.expired(now, hold)) {
            blocks.remove(key);
            if (blocks.size() >= MAX_BLOCKS) blocks.pollFirstEntry();
            block = new Candidate();
            blocks.put(key, block);
        }
        block.faces.add(hit.face());
        var times = PORTAL.equals(type) ? block.portals : block.witches;
        if (times.size() == MAX_TIMES) times.removeFirst();
        times.addLast(now);
        if (block.portals.size() < MIN_PORTAL || block.witches.size() < MIN_WITCH) return false;
        boolean fresh = block.node == null;
        block.node = new Node(key, Set.copyOf(block.faces), now);
        return fresh;
    }

    List<Node> confirmed(long now) {
        prune(now);
        return blocks.values().stream().filter(b -> b.node != null).map(b -> b.node).toList();
    }

    void prune(long now) { blocks.values().removeIf(b -> b.expired(now, hold)); }
    boolean remove(Vec3 corner) { return blocks.remove(corner) != null; }
    void clear() { blocks.clear(); }
}
