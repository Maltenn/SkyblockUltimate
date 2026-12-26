package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Shards the Hunters of one visit offer for an item. The shard and its price come as two lines. */
final class SafariTrades {
    /** How long an offer stays on the card while the player does not have the item. */
    private static final long NEWS_MS = 60_000;

    record Offer(String npc, String critter, String item, Vec3 place, long at) {
        /** The same when the Hunter says it again. */
        String key() { return npc + "|" + text(); }

        String text() { return critter + " Shard for " + item; }
    }

    private final Map<String, String> named = new HashMap<>();
    private final Map<String, Offer> open = new java.util.LinkedHashMap<>();

    boolean none() { return open.isEmpty(); }

    void named(String npc, String critter) { named.put(npc, critter); }

    /** The whole offer, also one heard before, or null without its shard. */
    Offer priced(String npc, String item, Vec3 place, long now) {
        String critter = named.remove(npc);
        if (critter == null) return null;
        var offer = new Offer(npc, critter, item, place, now);
        open.put(npc, offer);
        return offer;
    }

    /** @return whether an offer went with it */
    boolean taken(String critter) { return open.values().removeIf(offer -> offer.critter().equalsIgnoreCase(critter)); }

    /** @param has whether the player carries an item of this name */
    List<Offer> payable(Predicate<String> has) {
        var found = new ArrayList<Offer>();
        for (var offer : open.values()) if (has.test(offer.item())) found.add(offer);
        return found;
    }

    /** The one to show now: one the player can pay, else the latest while it is news. */
    Offer shown(Predicate<String> has, long now) {
        var payable = payable(has);
        if (!payable.isEmpty()) return payable.getFirst();
        return open.values().stream().filter(offer -> now - offer.at() < NEWS_MS)
                .max(java.util.Comparator.comparingLong(Offer::at)).orElse(null);
    }
}
