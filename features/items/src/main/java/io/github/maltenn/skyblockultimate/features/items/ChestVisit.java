package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

/**
 * One open chest, from the click until it closes. It tells whether the contents were there in full, and whether something
 * besides a person fills or empties this chest. In doubt the answer is that nothing can be said.
 */
final class ChestVisit {
    /** Contents that still arrive after the first ones come within this time. */
    static final int SETTLE = 4;
    /** How long the blocks around it may take to be read. */
    private static final int PATIENCE = 60;
    private static final String HOPPER = "minecraft:hopper";

    private final Mobs mobs;
    /** As it was when the player closed it last, or null when that is not known in full. */
    final Chest before;
    private Subscription need, area;
    private Vec3 corner;
    private Menu first;
    private boolean settled, touched;
    private int waited;

    ChestVisit(Mobs mobs, Chest before) {
        this.mobs = mobs;
        this.before = before;
        if (before == null || !mobs.areasAvailable()) return;
        corner = before.min().add(-1, -1, -1);
        area = mobs.watchArea(corner, before.max().add(1, 1, 1));
        need = mobs.need();
    }

    /** @return whether these are the first contents */
    boolean contents(Menu menu) {
        boolean opening = first == null;
        // Fewer items than a moment ago: the player takes something out already.
        if (!settled && !opening && total(menu) < total(first)) touched = true;
        if (!settled) first = menu;
        return opening;
    }

    private static long total(Menu menu) {
        return menu.items().stream().mapToLong(item -> item.count()).sum();
    }

    /** The contents as they were on opening, for good. */
    Menu settle() {
        settled = true;
        return first;
    }

    /** Whether the player saw all of it. A chest closed at once may have been half read. */
    boolean whole() { return settled; }

    boolean comparable() { return settled && !touched && before != null; }

    /** Whether to ask {@link #alone} once more, {@code ticks} later. */
    boolean waits(int ticks) {
        waited += ticks;
        return area != null && waited <= PATIENCE && around() == null;
    }

    private BlockArea around() {
        return area == null ? null : mobs.areas().stream().filter(a -> a.min().equals(corner) && a.ids().size() > 1)
                .findFirst().orElse(null);
    }

    /** No hopper touches it and no minion stands beside it. False while that is not known. */
    boolean alone() {
        var around = around();
        if (around == null || around.ids().contains(HOPPER)) return false;
        return mobs.heads().stream().noneMatch(head -> MinionChests.beside(head.position(), before.min())
                || MinionChests.beside(head.position(), before.max()));
    }

    void close() {
        if (area != null) area.close();
        if (need != null) need.close();
        area = need = null;
    }
}
