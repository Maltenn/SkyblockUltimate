package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemNeed;
import io.github.maltenn.skyblockultimate.api.skyblock.CollectionProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Something the player must have reached, and how far they are.
 *
 * @param text what it is, {@code Cobblestone VIII}
 * @param progress {@code 12.4k of 25k}, or where to look while nobody knows
 * @param share from 0 to 1, -1 when it cannot be counted
 */
record AccessoryNeed(String text, State state, String progress, double share) {
    enum State { MET, MISSING, UNKNOWN }

    private static final String TIER = " (?:[IVXL]+|\\d+)$";

    private static final Map<String, String> SLAYERS = Map.of("zombie", "Zombie", "spider", "Spider", "wolf", "Wolf",
            "enderman", "Enderman", "blaze", "Blaze", "vampire", "Vampire");

    /** @param collection name, category page, tier and amount */
    static AccessoryNeed collection(AccessoryChains.Unlock need, PlayerProgress progress) {
        String text = need.collection() + " " + CollectionProgress.roman(need.tier());
        var now = progress.collection(need.collection(), need.category());
        if (now.isEmpty()) return new AccessoryNeed(text, State.UNKNOWN, "Open " + need.category() + " Collections", -1);
        // The menu's tier decides: a co-op's rounded amounts can be a little short of a tier it already has.
        if (now.get().tier() >= need.tier() || now.get().amount() >= need.amount()) return new AccessoryNeed(text, State.MET, "", 1);
        return new AccessoryNeed(text, State.MISSING, Format.shortNumber(now.get().amount()) + " of " + Format.shortNumber(need.amount()),
                Math.clamp((double) now.get().amount() / need.amount(), 0, 1));
    }

    static AccessoryNeed mountain(int tier, OptionalLong now) {
        String text = "Heart of the Mountain " + tier;
        if (now.isEmpty()) return new AccessoryNeed(text, State.UNKNOWN, "Open /hotm", -1);
        return now.getAsLong() >= tier ? new AccessoryNeed(text, State.MET, "", 1)
                : new AccessoryNeed(text, State.MISSING, "You have " + now.getAsLong(), -1);
    }

    /** What the item list asks of whoever uses it. */
    static AccessoryNeed use(ItemNeed need, PlayerProgress progress, OptionalLong mountain) {
        switch (need.type()) {
            case "SLAYER" -> {
                String word = SLAYERS.getOrDefault(need.what().toLowerCase(Locale.ROOT), need.what());
                String text = word + " Slayer " + need.level();
                var now = progress.slayer(word);
                if (now.isEmpty()) return new AccessoryNeed(text, State.UNKNOWN, "Open Maddox's menu", -1);
                return now.getAsInt() >= need.level() ? new AccessoryNeed(text, State.MET, "", 1)
                        : new AccessoryNeed(text, State.MISSING, "You have " + now.getAsInt(), -1);
            }
            case "HEART_OF_THE_MOUNTAIN" -> {
                return mountain(need.level(), mountain);
            }
            case "TROPHY_FISHING" -> {
                boolean frogs = need.what().startsWith("FROG");
                String rank = need.what().substring(need.what().indexOf(' ') + 1);
                return new AccessoryNeed(rank.charAt(0) + rank.substring(1).toLowerCase(Locale.ROOT)
                        + (frogs ? " Trophy Frogs" : " Trophy Fish"), State.UNKNOWN, "", -1);
            }
            case "MELODY_HAIR" -> {
                return new AccessoryNeed("90% on Melody's first 11 songs", State.UNKNOWN, "", -1);
            }
            default -> {
                return new AccessoryNeed(need.type().charAt(0) + need.type().substring(1).toLowerCase(Locale.ROOT).replace('_', ' ')
                        + (need.level() > 0 ? " " + need.level() : ""), State.UNKNOWN, "", -1);
            }
        }
    }

    /** One need per collection, slayer or level: the highest tier of each says it all. */
    static List<AccessoryNeed> highest(List<AccessoryNeed> needs) {
        var highest = new LinkedHashMap<String, AccessoryNeed>();
        for (var need : needs) highest.merge(need.text().replaceFirst(TIER, ""), need, (a, b) -> b.tier() > a.tier() ? b : a);
        return List.copyOf(highest.values());
    }

    private int tier() {
        String last = text.substring(text.lastIndexOf(' ') + 1);
        if (last.matches("\\d{1,4}")) return Integer.parseInt(last);
        for (int tier = 1; tier <= 50; tier++) if (last.equals(CollectionProgress.roman(tier))) return tier;
        return 0;
    }

    static State worst(List<AccessoryNeed> needs) {
        State worst = State.MET;
        for (var need : needs) {
            if (need.state() == State.MISSING) return State.MISSING;
            if (need.state() == State.UNKNOWN) worst = State.UNKNOWN;
        }
        return worst;
    }
}
