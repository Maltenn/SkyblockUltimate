package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What each chest of a run at Croesus pays when a key opens it, at the prices of the moment its list was open. A run
 * has no id, so it is known by its place (the newest is first) and by the lines of its icon that never change.
 */
final class CroesusKeys {
    private static final int PAGE = 28;
    /** A list that opens later than this was not opened by the click. */
    private static final long ANSWER_MILLIS = 3000;
    /** Lines that change while the run stays the same. */
    private static final List<TextPattern> CHANGING = List.of(CroesusLore.OPENED, CroesusLore.UNOPENED, CroesusLore.DONE,
            CroesusLore.EXPIRY, CroesusLore.COMPLETED);

    /** @param profit after coins and the key; the least it can be while not {@code complete} */
    record Offer(String tier, long profit, boolean complete, boolean opened) {}

    /** @param moved whether newer runs pushed it down since, so that its place is only counted */
    private record Seen(String print, List<Offer> offers, boolean moved) {}
    private record Click(int place, String print, String label, long atMillis) {}

    private final Map<Integer, Seen> runs = new HashMap<>();
    private Click clicked;
    private Click open;

    /** The run's place in the whole list. */
    static int place(int page, int slot) {
        return (page - 1) * PAGE + (slot / 9 - 1) * 7 + slot % 9 - 1;
    }

    static String print(MenuItem icon) {
        var text = new StringBuilder(icon.name().strip());
        for (String line : icon.lore()) {
            if (CHANGING.stream().noneMatch(p -> ChestProfitReader.matches(p, line))) text.append('\n').append(line.strip());
        }
        return text.toString();
    }

    boolean isEmpty() {
        return runs.isEmpty();
    }

    void click(int place, MenuItem icon, String label, long now) {
        clicked = new Click(place, print(icon), label, now);
    }

    /** The list of runs is back on screen. */
    void back() {
        open = null;
    }

    /** A run's chest list: the one just clicked, or the same one again after a look into a chest. */
    void list(String floor, Collection<Offer> offers, long now) {
        if (clicked != null) open = now - clicked.atMillis <= ANSWER_MILLIS ? clicked : null;
        clicked = null;
        // A long title is cut before the floor.
        if (open == null || offers.isEmpty() || !floor.isEmpty() && !floor.equals(open.label)) return;
        runs.put(open.place, new Seen(open.print, List.copyOf(offers), false));
    }

    /** A new run goes to the front of the list. */
    void finished() {
        clicked = open = null;
        var before = Map.copyOf(runs);
        runs.clear();
        before.forEach((place, seen) -> {
            if (place + 1 < CroesusPages.LIMIT) runs.put(place + 1, new Seen(seen.print, seen.offers, true));
        });
    }

    /**
     * The slots of opened runs in which no chest left is worth a key. A run that was not seen, or whose chests are
     * not all known, is never among them.
     */
    Set<Integer> poor(int page, Map<Integer, MenuItem> icons, Set<Integer> opened, long margin) {
        var prints = new HashMap<Integer, String>();
        var count = new HashMap<String, Integer>();
        icons.forEach((slot, icon) -> {
            String print = print(icon);
            prints.put(slot, print);
            count.merge(print, 1, Integer::sum);
        });
        var poor = new HashSet<Integer>();
        for (int slot : opened) {
            int place = place(page, slot);
            Seen seen = runs.get(place);
            if (seen == null) continue;
            String print = prints.get(slot);
            if (!seen.print.equals(print)) {
                runs.remove(place); // Another run stands here: the place was wrong.
            } else if (!(seen.moved && count.get(print) > 1) // Two runs of the same party: only a counted place tells them apart.
                    && pays(seen.offers, icons.get(slot).lore(), margin).filter(pays -> !pays).isPresent()) {
                poor.add(slot);
            }
        }
        return poor;
    }

    /** Whether a key pays in an opened run; empty when that is not known. */
    static Optional<Boolean> pays(List<Offer> offers, List<String> lore, long margin) {
        var gone = new HashSet<String>();
        for (Offer offer : offers) if (offer.opened) gone.add(offer.tier);
        for (String line : lore) {
            if (!ChestProfitReader.matches(CroesusLore.OPENED, line)) continue;
            String chests = line.substring(line.indexOf(':') + 1);
            for (String tier : ChestProfitPatterns.TIERS) if (chests.contains(tier)) gone.add(tier);
        }
        var left = offers.stream().filter(o -> !gone.contains(o.tier)).toList();
        if (gone.isEmpty() || left.isEmpty()) return Optional.empty();
        if (left.stream().anyMatch(o -> o.profit > 0 && o.profit >= margin)) return Optional.of(true);
        return left.stream().allMatch(Offer::complete) ? Optional.of(false) : Optional.empty();
    }
}
