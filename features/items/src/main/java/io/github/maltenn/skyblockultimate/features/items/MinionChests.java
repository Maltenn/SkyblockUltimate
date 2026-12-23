package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** What was in the storage chests opened on this island, and which one stands beside a minion. */
final class MinionChests {
    static final long KEEP = 20 * 60_000;
    private static final long CLICK = 5_000;
    private static final int LIMIT = 64;

    /** Source: SkyHanni MinionFeatures.kt (minion.title, a menu without Collect All); chest name UNVERIFIED */
    static final TextPattern TITLE = TextPattern.of("menu.minion_storage.chest",
            "(?!.*➜)(?!.*Crafted Minions).*\\bMinion [^➜].*", "Minion Chest", "Minion Storage");

    record Chest(Map<String, Long> stored, long total, int free, long at) {}

    private final Map<Vec3, Chest> chests = new LinkedHashMap<>();
    private EntityUsed minion;
    private BlockUsed block;
    private boolean beside;

    void clear() {
        chests.clear();
        minion = null;
        block = null;
        beside = false;
    }

    void use(EntityUsed click) { minion = click; }

    void use(BlockUsed click) { block = click; }

    /**
     * A minion's menu opened.
     *
     * @param follows whether another menu was open just before, as on the way back from one of its own pages
     */
    void minionOpened(long now, boolean follows) {
        if (follows && (minion == null || now - minion.atMillis() > CLICK)) return;
        if (minion != null && now - minion.atMillis() > CLICK) minion = null;
        beside = minion != null && minion.beside().stream().anyMatch(MinionChests::chest);
    }

    private static boolean chest(String id) { return id.equals("minecraft:chest") || id.equals("minecraft:trapped_chest"); }

    /** Reads a chest the player just opened. Empty for any other menu. */
    Optional<Chest> read(Menu menu, long now) {
        if (menu.known() || block == null || !chest(block.block())
                || !TITLE.compiled().matcher(menu.title()).matches()) return Optional.empty();
        var stored = new HashMap<String, Long>();
        long total = 0;
        for (var item : menu.items()) {
            if (item.skyblockId().filter(id -> !id.isBlank()).isEmpty()) continue;
            stored.merge(item.skyblockId().get(), (long) item.count(), Long::sum);
            total += item.count();
        }
        var chest = new Chest(Map.copyOf(stored), total, menu.slots() - menu.items().size(), now);
        chests.remove(block.position());
        chests.put(block.position(), chest);
        if (chests.size() > LIMIT) chests.remove(chests.keySet().iterator().next());
        return Optional.of(chest);
    }

    /** The chest beside the clicked minion, if it was opened lately. */
    Optional<Chest> own(long now) {
        return position().map(chests::get).filter(chest -> now - chest.at() < KEEP);
    }

    /** A chest stands beside the minion but nobody looked inside lately. */
    boolean unread(long now) { return beside && own(now).isEmpty(); }

    /** Collect All takes the chest's items too. */
    void collected() { position().ifPresent(chests::remove); }

    private Optional<Vec3> position() {
        if (minion == null) return Optional.empty();
        double x = Math.floor(minion.position().x());
        double y = Math.floor(minion.position().y() + 0.01);
        double z = Math.floor(minion.position().z());
        return chests.keySet().stream().filter(p -> p.y() == y
                && Math.abs(p.x() - x) + Math.abs(p.z() - z) == 1).findFirst();
    }
}
