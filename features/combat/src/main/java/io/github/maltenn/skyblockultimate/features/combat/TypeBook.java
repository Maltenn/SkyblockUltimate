package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Which mob types are open at Ike and which wait to be claimed, once his list was read. That gray dye stands for an open
 * type is known from one picture on the wiki, so a list is believed only when something proven agrees with it: the number
 * of types SkyBlock Leveling counts, or a line on a coloured icon that says it was collected.
 */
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
    /** A whole list nothing has proven yet, until the count comes or the player leaves. */
    private Set<MobType> unprovenOpen;
    private Set<MobType> unprovenWaiting;

    boolean known() { return known; }
    /** Whether a list waits for its proof that has something in it for the player. */
    boolean unproven() {
        return !known && unprovenOpen != null && !(unprovenOpen.isEmpty() && unprovenWaiting.isEmpty());
    }
    /** Whether kills matter: a type is open, or a list waits to be believed. */
    boolean watching() { return known ? !open.isEmpty() : unprovenOpen != null && !unprovenOpen.isEmpty(); }
    Set<MobType> open() { return open; }

    /** @param collected how many types SkyBlock Leveling counts at least */
    int waiting(int collected) {
        return Math.max(0, Math.min(waiting.size(), ALL - open.size() - collected));
    }

    void forget() {
        open = EnumSet.noneOf(MobType.class);
        waiting = EnumSet.noneOf(MobType.class);
        known = false;
        unprovenOpen = null;
        unprovenWaiting = null;
    }

    /**
     * Takes the list, or forgets the old one when this one cannot be right.
     *
     * @param collected how many types SkyBlock Leveling counts for this profile, empty while it never said
     * @param proven whether an earlier list of this profile showed what gray dye means
     * @return whether that is shown now
     */
    boolean read(Menu menu, OptionalInt collected, Optional<Long> level, boolean proven) {
        var seen = EnumSet.noneOf(MobType.class);
        var free = EnumSet.noneOf(MobType.class);
        var ready = EnumSet.noneOf(MobType.class);
        boolean colouredDone = false;
        boolean grayDone = false;
        for (MenuItem item : menu.items()) {
            var match = icon.match(item.name().strip());
            var type = match == null ? Optional.<MobType>empty() : MobType.named(match.group("type"));
            if (type.isEmpty() || !seen.add(type.get())) continue;
            boolean gray = item.itemId().equals("minecraft:gray_dye");
            boolean said = collectedLine.any(item.lore());
            if (claim.any(item.lore())) ready.add(type.get());
            else if (gray && !said) free.add(type.get());
            else if (gray) grayDone = true;
            else if (said) colouredDone = true;
        }
        // Slot by slot: the rest may still come.
        if (seen.size() < ENOUGH && menu.items().size() < ALL) return proven;
        forget();
        if (seen.size() < ENOUGH || free.size() + ready.size() > ALL - collected.orElse(0)
                || free.size() == seen.size() && level.filter(l -> l >= VETERAN).isPresent()) return proven;
        if (!proven && !(colouredDone && !grayDone) && !(seen.size() == ALL && counted(free, ready, collected))) {
            if (seen.size() == ALL) {
                unprovenOpen = free;
                unprovenWaiting = ready;
            }
            return false;
        }
        open = free;
        waiting = ready;
        known = true;
        return true;
    }

    /** The count came, or grew: a list that waited for it is believed when the two agree. */
    boolean confirm(OptionalInt collected) {
        if (known || unprovenOpen == null || !counted(unprovenOpen, unprovenWaiting, collected)) return false;
        open = unprovenOpen;
        waiting = unprovenWaiting;
        unprovenOpen = null;
        unprovenWaiting = null;
        known = true;
        return true;
    }

    /**
     * Whether the count fits a whole list read our way and does not fit it read the other way round, with gray for
     * done. Whether a type counts from the kill or from the claim is not known, so both fit.
     */
    private static boolean counted(Set<MobType> free, Set<MobType> ready, OptionalInt collected) {
        if (collected.isEmpty()) return false;
        int count = collected.getAsInt();
        int done = ALL - free.size() - ready.size();
        boolean ours = count == done || count == done + ready.size();
        boolean swapped = count == free.size() || count == free.size() + ready.size();
        return ours && !swapped;
    }

    /** The open types among these now wait to be claimed. Empty when there was none, and while the list is not believed. */
    Set<MobType> killed(Collection<MobType> types) {
        var from = known ? open : unprovenOpen;
        var fresh = EnumSet.noneOf(MobType.class);
        if (from == null) return fresh;
        for (MobType type : types) if (from.contains(type)) fresh.add(type);
        from.removeAll(fresh);
        (known ? waiting : unprovenWaiting).addAll(fresh);
        return known ? fresh : EnumSet.noneOf(MobType.class);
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
