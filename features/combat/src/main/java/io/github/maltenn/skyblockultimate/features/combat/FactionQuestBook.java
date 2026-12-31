package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FactionQuest.Category.*;
import static io.github.maltenn.skyblockultimate.features.combat.FactionQuest.State.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import java.util.*;
import java.util.function.Consumer;

/** One profile. No clocks, game services or notifications. */
final class FactionQuestBook {
    final Map<KeyFaction, Long> reputation = new EnumMap<>(KeyFaction.class);
    final Set<KeyTier> runs = EnumSet.noneOf(KeyTier.class);
    final Set<CrimsonBoss> kills = EnumSet.noneOf(CrimsonBoss.class);
    final Map<String, FactionQuest> quests = new LinkedHashMap<>();
    private final Set<String> confirmedAmounts = new HashSet<>();
    private final Set<String> unchecked = new HashSet<>();
    private final LineMatcher quest = new LineMatcher(FactionQuestPatterns.QUEST);
    KeyFaction faction;
    long today;
    /** Pomtair, a Barbarian, takes one Enchanted Bone Meal a day. */
    static final long POMTAIR = 50;
    boolean pomtair;

    boolean pomtairLeft() { return faction == KeyFaction.BARBARIAN && !pomtair; }

    Long rep() { return reputation.get(faction); }
    long best() {
        long best = Long.MIN_VALUE;
        for (long rep : reputation.values()) best = Math.max(best, rep);
        return reputation.isEmpty() ? 0 : best;
    }
    String side() { return faction == KeyFaction.MAGE ? "Mage" : "Barbarian"; }

    List<KeyTier> remaining() {
        long high = best();
        var left = new ArrayList<KeyTier>(5);
        for (var tier : KeyTier.values()) if (tier.gate <= high && !runs.contains(tier)) left.add(tier);
        return left;
    }

    long count(FactionQuest.State state) {
        long count = 0;
        for (var quest : quests.values()) if (quest.state() == state) count++;
        return count;
    }

    boolean tab(List<String> lines, Consumer<String> unknown) {
        var next = new LinkedHashMap<String, FactionQuest>();
        var open = new HashSet<String>();
        for (String line : lines) {
            var match = quest.match(line);
            if (match == null) continue;
            String name = match.group("name");
            String amount = match.group("amount");
            var category = FactionQuest.classify(name, amount != null);
            if (category == null) {
                unknown.accept(name);
                continue;
            }
            int target;
            try {
                target = amount == null ? 1 : Integer.parseInt(amount.replace(",", ""));
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (target < 1) continue;
            var old = quests.get(name);
            boolean checked = match.group("status").equals("✔");
            if (category == Miniboss && old != null && (amount == null || confirmedAmounts.contains(name)))
                target = old.amount();
            if (category == Miniboss && amount != null) confirmedAmounts.add(name);
            var state = checked ? READY : TODO;
            // Another row can change before Tab catches up with a local completion.
            if (!checked) {
                open.add(name);
                if (old != null && unchecked.contains(name) && old.state() == READY && old.amount() == target)
                    state = READY;
            }
            if (old != null && old.state() == CLAIMED) state = CLAIMED;
            next.put(name, new FactionQuest(category, name, target, old == null ? 0 : old.progress(), state));
        }
        if (next.isEmpty()) return false;
        // Rescue Mission has the same name every day, so one kept name does not mean the same day.
        // A half-loaded tab only loses names or only gains them.
        boolean reset = !next.keySet().containsAll(quests.keySet()) && !quests.keySet().containsAll(next.keySet());
        if (reset) {
            runs.clear();
            kills.clear();
            today = 0;
            pomtair = false;
            quests.clear();
            unchecked.clear();
            confirmedAmounts.clear();
            tab(lines, ignored -> {});
            return true;
        }
        confirmedAmounts.retainAll(next.keySet());
        unchecked.clear();
        unchecked.addAll(open);
        quests.clear();
        quests.putAll(next);
        return reset;
    }

    /** Whether a Fetch quest still waits for items. */
    boolean fetching() {
        for (var quest : quests.values()) if (quest.open(Fetch)) return true;
        return false;
    }

    /** Items of this Fetch quest that still have to be in the inventory, or 0 when they were handed in. */
    long toCarry(FactionQuest quest, long held) {
        return quest.category() == Fetch && quest.state() == READY && unchecked.contains(quest.name())
                ? Math.max(0, quest.amount() - held) : 0;
    }

    void fetch(Map<String, Long> inventory, SackStock sacks) {
        quests.replaceAll((name, q) -> {
            if (!q.open(Fetch)) return q;
            long stock = sacks.forName(name).map(SackStock.Entry::amount).orElse(0L);
            return q.advance(inventory.getOrDefault(name, 0L) + stock, q.amount());
        });
    }

    void caught(String fish) {
        int space = fish.lastIndexOf(' ');
        String species = space > 0 && Set.of("BRONZE", "SILVER", "GOLD", "DIAMOND").contains(fish.substring(space + 1))
                ? fish.substring(0, space) : fish;
        quests.replaceAll((name, q) -> q.category() == Fishing && species.equals(name)
                ? q.advance(q.progress() + 1L, q.amount()) : q);
    }

    void kill(CrimsonBoss boss) {
        kills.add(boss);
        quests.replaceAll((name, q) -> {
            if (q.category() != Miniboss || !boss.displayName().equalsIgnoreCase(name)) return q;
            int target = confirmedAmounts.contains(name) ? q.amount() : 2;
            return q.advance(q.progress() + 1L, target);
        });
    }

    /** A quest takes every higher tier as well (docs/game/guides/crimson-isle.md). */
    void finish(KeyTier tier) {
        runs.add(tier);
        quests.replaceAll((name, q) -> q.category() == Kuudra && tier.compareTo(q.tier()) >= 0 ? q.advance(1, q.amount()) : q);
    }

    void completed(String type) {
        quests.replaceAll((name, q) -> (q.category() == Rescue || q.category() == Dojo)
                && q.category().name().equalsIgnoreCase(type) && q.state() == TODO ? q.with(READY) : q);
    }

    /** Whether this is the page of one of today's quests. */
    boolean page(String title) {
        var page = FactionQuestPatterns.PAGE.compiled().matcher(title);
        if (!page.matches()) return false;
        for (var q : quests.values()) if (q.category().name().equalsIgnoreCase(page.group("category"))) return true;
        return false;
    }

    boolean board(String title, List<String> lore) {
        var page = FactionQuestPatterns.PAGE.compiled().matcher(title);
        if (!page.matches()) return false;
        String category = page.group("category");
        boolean complete = false;
        int amount = 0;
        for (String line : lore) {
            if (FactionQuestPatterns.COMPLETE.compiled().matcher(line).matches()) complete = true;
            var m = FactionQuestPatterns.MINIBOSS.compiled().matcher(line);
            if (category.equalsIgnoreCase(Miniboss.name()) && m.matches()) amount = Integer.parseInt(m.group("amount"));
        }
        if (!complete && amount == 0) return false;
        for (var q : quests.values()) {
            if (!q.category().name().equalsIgnoreCase(category)) continue;
            if (amount > 0) {
                confirmedAmounts.add(q.name());
                q = new FactionQuest(Miniboss, q.name(), amount, q.progress(), q.state());
                q = q.advance(q.progress(), amount);
            }
            quests.put(q.name(), complete ? q.with(CLAIMED) : q);
            return true;
        }
        return false;
    }

    // Enum tokens and numbers only, except the final field of a quest row (the plain tab name).
    String encode() {
        var out = new StringBuilder(384).append("v1 ").append(today).append(' ').append(faction);
        reputation.forEach((side, value) -> out.append("\nrep ").append(side).append(' ').append(value.longValue()));
        for (var tier : runs) out.append("\nrun ").append(tier);
        for (var boss : kills) out.append("\nkill ").append(boss);
        if (pomtair) out.append("\nerrand POMTAIR");
        for (var q : quests.values()) {
            out.append("\nquest ").append(q.category()).append(' ').append(q.amount()).append(' ').append(q.progress())
                    .append(' ').append(q.state()).append(' ').append(confirmedAmounts.contains(q.name()))
                    .append(' ').append(q.name());
        }
        return out.toString();
    }

    static FactionQuestBook decode(String label) {
        var book = new FactionQuestBook();
        if (!label.startsWith("v1 ")) return book;
        try {
            for (String row : label.lines().toList()) {
                String[] p = row.split(" ", 7);
                switch (p[0]) {
                    case "v1" -> {
                        book.today = Long.parseLong(p[1]);
                        book.faction = KeyFaction.fromName(p[2]);
                    }
                    case "rep" -> book.reputation.put(KeyFaction.valueOf(p[1]), Long.valueOf(p[2]));
                    case "run" -> book.runs.add(KeyTier.valueOf(p[1]));
                    case "kill" -> book.kills.add(CrimsonBoss.valueOf(p[1]));
                    case "errand" -> book.pomtair |= p[1].equals("POMTAIR");
                    case "quest" -> {
                        var q = new FactionQuest(FactionQuest.Category.valueOf(p[1]), p[6], Integer.parseInt(p[2]),
                                Integer.parseInt(p[3]), FactionQuest.State.valueOf(p[4]));
                        if (q.category() == Kuudra && q.tier() == null) continue;
                        book.quests.put(q.name(), q);
                        if (Boolean.parseBoolean(p[5])) book.confirmedAmounts.add(q.name());
                    }
                    default -> { return new FactionQuestBook(); }
                }
            }
            return book;
        } catch (IllegalArgumentException | IndexOutOfBoundsException malformed) {
            return new FactionQuestBook();
        }
    }
}
