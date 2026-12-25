package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Gear that turns trophies off, and whether this player is after trophies at all. */
final class TrophyBlock {
    static final long HUNT = 3 * 3_600_000L;
    static final long AGAIN = 12 * 3_600_000L;
    // Item texts in Skysoft items.json: "Only allows you to catch items and Treasure." on the hook,
    // "You can no longer catch Trophies while wearing this Necklace." on the necklace.
    static final String HOOK = "Treasure Hook";
    static final String NECKLACE_ID = "TERA_SHELL_NECKLACE";
    static final String NECKLACE = "Tera Shell Necklace";
    private static final List<String> HUNTER = List.of("BRONZE_HUNTER_", "SILVER_HUNTER_", "GOLD_HUNTER_", "DIAMOND_HUNTER_");

    private final BaitSackState.Store store;

    TrophyBlock(BaitSackState.Store store) {
        this.store = store;
    }

    /** Trophy fish bite in the Crimson Isle's lava, trophy frogs on Lotus Atoll. */
    static boolean here(String islandId, String liquid) {
        return islandId.equals("crimson_isle") && liquid.equals("lava") || islandId.equals("lotus_atoll");
    }

    /** What to do about these blockers. A hook costs coins to take off a rod, so another rod comes first. */
    static String fix(List<String> blockers) {
        return blockers.stream().map(what -> what.equals(HOOK) ? "Use a rod with another hook" : "Take the " + what + " off")
                .collect(Collectors.joining("\n"));
    }

    /** What the player has on that stops trophies. The necklace id is empty while unknown. */
    List<String> blockers(Optional<SkyblockItem> rod, Optional<String> necklace) {
        var found = new ArrayList<String>();
        rod.flatMap(RodParts::read).flatMap(r -> r.parts().get(RodParts.Slot.HOOK))
                .filter(part -> part.name().equals(HOOK)).ifPresent(part -> found.add(HOOK));
        if (necklace.filter(NECKLACE_ID::equals).isPresent() && !store.get("trophy_necklace").equals(Optional.of("wrong"))) {
            found.add(NECKLACE);
        }
        return found;
    }

    /** A trophy came up, so a necklace we still think is worn must be an old reading. */
    void caught(long now, Optional<String> necklace) {
        store.set("trophy_at", Long.toString(now));
        if (necklace.filter(NECKLACE_ID::equals).isPresent()) store.set("trophy_necklace", "wrong");
    }

    void necklace(String id) {
        if (!id.equals(NECKLACE_ID) && store.get("trophy_necklace").isPresent()) store.set("trophy_necklace", "");
    }

    boolean hunting(List<SkyblockItem> worn, long now) {
        long pieces = worn.stream().filter(item -> HUNTER.stream()
                .anyMatch(item.id()::startsWith)).count();
        return pieces >= 2 || time("trophy_at").filter(at -> now - at < HUNT).isPresent();
    }

    /** Once, then again only after a trophy proved the gear had been changed, or on another day. */
    boolean tell(List<String> blockers, long now) {
        String what = String.join(",", blockers);
        var told = time("trophy_told_at");
        if (told.isPresent() && store.get("trophy_told").equals(Optional.of(what)) && now - told.get() < AGAIN
                && time("trophy_at").orElse(0L) <= told.get()) return false;
        store.set("trophy_told", what);
        store.set("trophy_told_at", Long.toString(now));
        return true;
    }

    private Optional<Long> time(String key) {
        return store.get(key).flatMap(SavedNumbers::whole);
    }
}
