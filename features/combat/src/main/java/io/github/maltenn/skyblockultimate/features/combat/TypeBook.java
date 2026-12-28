package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Which mob types are open at Ike and which wait to be claimed, once his list was read. */
final class TypeBook {
    static final int ALL = 25;
    /** Fewer names than this and the menu is not the one we expect. */
    private static final int ENOUGH = 20;
    /** Nobody gets this far without one new mob type, so a list with all of them open was misread. */
    private static final long VETERAN = 15;

    private final LineMatcher icon = new LineMatcher(NewMobTypePatterns.ICON);
    private final LineMatcher collectedLine = new LineMatcher(NewMobTypePatterns.COLLECTED);
    private final LineMatcher claim = new LineMatcher(RewardPatterns.CLAIMABLE);
    private Set<MobType> open = EnumSet.noneOf(MobType.class);
    private Set<MobType> waiting = EnumSet.noneOf(MobType.class);
    private boolean known;

    boolean known() { return known; }
    Set<MobType> open() { return open; }

    /** @param collected how many types SkyBlock Leveling counts at least */
    int waiting(int collected) {
        return Math.max(0, Math.min(waiting.size(), ALL - open.size() - collected));
    }

    void forget() {
        open = EnumSet.noneOf(MobType.class);
        waiting = EnumSet.noneOf(MobType.class);
        known = false;
    }

    /** Takes the list, or forgets the old one when this one cannot be right. */
    void read(Menu menu, int collected, Optional<Long> level) {
        var seen = EnumSet.noneOf(MobType.class);
        var free = EnumSet.noneOf(MobType.class);
        var ready = EnumSet.noneOf(MobType.class);
        for (MenuItem item : menu.items()) {
            var match = icon.match(item.name().strip());
            var type = match == null ? Optional.<MobType>empty() : MobType.named(match.group("type"));
            if (type.isEmpty() || !seen.add(type.get())) continue;
            if (claim.any(item.lore())) ready.add(type.get());
            else if (item.itemId().equals("minecraft:gray_dye") && !collectedLine.any(item.lore())) free.add(type.get());
        }
        // Slot by slot: the rest may still come.
        if (seen.size() < ENOUGH && menu.items().size() < ALL) return;
        forget();
        if (seen.size() < ENOUGH || free.size() + ready.size() > ALL - collected
                || free.size() == seen.size() && level.filter(l -> l >= VETERAN).isPresent()) return;
        open = free;
        waiting = ready;
        known = true;
    }

    /** The open types among these now wait to be claimed. Empty when there was none. */
    Set<MobType> killed(Collection<MobType> types) {
        var fresh = EnumSet.noneOf(MobType.class);
        for (MobType type : types) if (open.contains(type)) fresh.add(type);
        open.removeAll(fresh);
        waiting.addAll(fresh);
        return fresh;
    }

    String save() {
        return known ? ids(open) + ";" + ids(waiting) : "";
    }

    void load(String saved) {
        forget();
        String[] parts = saved.split(";", -1);
        if (parts.length != 2) return;
        open = types(parts[0]);
        waiting = types(parts[1]);
        waiting.removeAll(open);
        known = true;
    }

    static String ids(Collection<MobType> types) {
        return types.stream().map(MobType::id).collect(Collectors.joining(","));
    }

    static Set<MobType> types(String ids) {
        return Arrays.stream(ids.split(",")).flatMap(id -> MobType.named(id).stream())
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(MobType.class)));
    }
}
