package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;

final class PairBoard {
    enum Phase { FIRST, SECOND, INSTANT }

    private final SuperpairsTier tier;
    private final Set<Integer> slots = new TreeSet<>();
    private final Map<Integer, Card> memory = new LinkedHashMap<>();
    /** The remembered cards as the menu showed them, for their pictures. */
    private final Map<Integer, MenuItem> faces = new HashMap<>();
    private final Map<CardKey, String> letters = new HashMap<>();
    private final Set<Integer> hidden = new HashSet<>();
    private final Set<Integer> collected = new HashSet<>();
    private final Map<Integer, Integer> partners = new LinkedHashMap<>();
    private OptionalLong clicks = OptionalLong.empty();
    private Phase phase = Phase.FIRST;
    private Card open;
    private Card ready;
    private boolean frozen;
    private long sequence;

    PairBoard(SuperpairsTier tier) {
        this.tier = tier;
        reset();
    }

    void reset() {
        slots.clear();
        slots.addAll(tier.grid());
        memory.clear();
        faces.clear();
        letters.clear();
        hidden.clear();
        collected.clear();
        partners.clear();
        clicks = OptionalLong.empty();
        phase = Phase.FIRST;
        open = null;
        ready = null;
        frozen = false;
        sequence = 0;
    }

    void observe(Menu menu, long seq) {
        if (SuperpairsPatterns.OVER.compiled().matcher(menu.title()).matches()) {
            frozen = true;
            return;
        }
        if (frozen) {
            // Only confirm pairs of previously identified rewards. Never learn the final reveal.
            for (var item : menu.items()) {
                Card card = memory.get(item.slot());
                if (card != null && CardKey.of(item).filter(card.key()::equals).isPresent()) {
                    hidden.remove(item.slot());
                }
            }
            classify(false, false);
            return;
        }
        sequence = seq;
        boolean second = false;
        boolean instant = false;
        int counter = -1;
        for (var item : menu.items()) {
            String name = item.name();
            var count = SuperpairsPatterns.CLICKS.compiled().matcher(name);
            if (count.matches()) {
                counter = item.slot();
                try {
                    clicks = OptionalLong.of(Long.parseLong(count.group("clicks")));
                } catch (NumberFormatException ignored) {
                    clicks = OptionalLong.empty();
                }
            } else if (CardKey.hidden(name)) {
                slots.add(item.slot());
                second |= SuperpairsPatterns.SECOND.compiled().matcher(name).matches();
                instant |= SuperpairsPatterns.INSTANT.compiled().matcher(name).matches();
            }
        }
        for (int slot : slots) {
            if (slot == counter) continue;
            var item = menu.item(slot);
            boolean wasHidden = hidden.remove(slot);
            if (item.isEmpty()) continue; // An emptied reward remains collected.
            var key = CardKey.of(item.get());
            if (key.isEmpty()) {
                hidden.add(slot);
            } else if (wasHidden || !memory.containsKey(slot) || !memory.get(slot).key().equals(key.get())) {
                Card card = key.get().card(slot, seq);
                memory.put(slot, card);
                faces.put(slot, item.get());
                if (!card.powerup()) letters.computeIfAbsent(card.key(), ignored -> nextLetter());
            }
        }
        frozen = clicks.orElse(-1) == 0;
        classify(second, instant);
    }

    private String nextLetter() {
        int index = letters.size();
        String prefix = index < 26 ? "" : Character.toString('A' + index / 26 - 1);
        return prefix + (char) ('A' + index % 26);
    }

    private void classify(boolean second, boolean instant) {
        collected.clear();
        partners.clear();
        open = null;
        var up = new HashMap<CardKey, List<Card>>();
        var down = new LinkedHashMap<CardKey, List<Card>>();
        for (Card card : memory.values()) {
            if (card.powerup()) continue;
            var groups = hidden.contains(card.slot()) ? down : up;
            groups.computeIfAbsent(card.key(), ignored -> new ArrayList<>()).add(card);
        }
        for (var group : up.values()) {
            group.sort(Comparator.comparingLong(Card::seenAt));
            if (group.size() % 2 != 0) {
                Card odd = group.removeLast();
                if (open == null || odd.seenAt() >= open.seenAt()) open = odd;
            }
            for (Card card : group) collected.add(card.slot());
        }
        phase = instant ? Phase.INSTANT : second || open != null ? Phase.SECOND : Phase.FIRST;
        if (instant || frozen) open = null;
        ready = open != null && down.containsKey(open.key()) ? down.get(open.key()).getFirst() : null;
        for (var group : down.values()) {
            for (int i = 1; i < group.size(); i += 2) {
                int a = group.get(i - 1).slot();
                int b = group.get(i).slot();
                partners.put(a, b);
                partners.put(b, a);
            }
        }
    }

    Optional<Card> matchReady() {
        return Optional.ofNullable(ready);
    }

    Optional<Integer> partner(int slot) {
        if (ready != null && ready.slot() == slot) return Optional.of(open.slot());
        return Optional.ofNullable(partners.get(slot));
    }

    String letter(int slot) {
        Card card = memory.get(slot);
        return card == null ? "" : letters.getOrDefault(card.key(), "");
    }

    List<Card> pairs() {
        return partners.entrySet().stream().filter(e -> e.getKey() < e.getValue())
                .map(e -> memory.get(e.getKey())).limit(6).toList();
    }

    Collection<Card> cards() { return Collections.unmodifiableCollection(memory.values()); }
    Card card(int slot) { return memory.get(slot); }
    MenuItem face(int slot) { return faces.get(slot); }
    Card open() { return open; }
    Phase phase() { return phase; }
    SuperpairsTier tier() { return tier; }
    long sequence() { return sequence; }
    boolean hidden(int slot) { return hidden.contains(slot); }
    boolean collected(int slot) { return collected.contains(slot); }
    int collected() { return collected.size() / 2; }
    int knownPairs() { return partners.size() / 2; }
    int unseen() { return slots.size() - memory.size(); }
    long powerups() { return cards().stream().filter(Card::powerup).count(); }
    long seenOnce() {
        return cards().stream().filter(c -> hidden(c.slot()) && !c.powerup() && partner(c.slot()).isEmpty()).count();
    }
    OptionalLong clicksLeft() { return clicks; }
}
