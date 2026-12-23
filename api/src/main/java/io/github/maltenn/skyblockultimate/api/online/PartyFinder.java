package io.github.maltenn.skyblockultimate.api.online;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Open party finder listings from the online backend (docs/backend.md section 7). On the client thread. */
@Experimental
public interface PartyFinder {
    /** The listings of the activity loaded last; absent before the first answer and while online features are off. */
    ValueKey<Listings> LISTINGS = ValueKey.of("party.listings", Listings.class);

    /** What a listing can be for. Dungeons and Kuudra stay with Hypixel's own Party Finder. */
    Set<String> ACTIVITIES = Set.of("slayer", "diana", "fishing", "mining", "garden", "rift", "carries", "other");

    /**
     * Asks once for the open listings of {@code activity}; the answer appears as {@link #LISTINGS}.
     *
     * @return false when nothing was sent: online features are off, one is under way, or too soon after the last
     */
    boolean load(String activity);

    /** @param loaded when the answer came; a listing may have closed since */
    @Experimental
    record Listings(String activity, List<Listing> listings, Instant loaded) {
        public Listings {
            listings = List.copyOf(listings);
        }
    }

    /**
     * @param requirements what the leader asks for, such as {@code skill.combat} to 40: a hint, never proof
     * @param voiceInvite the Discord invite of the listing's voice channel
     */
    @Experimental
    record Listing(String id, UUID leader, String leaderName, String tier, int slotsMax, int slotsFilled,
            List<String> tags, Map<String, Double> requirements, String note, Optional<String> voiceInvite,
            Instant created, Instant expires) {
        public Listing {
            tags = List.copyOf(tags);
            requirements = Map.copyOf(requirements);
        }
    }
}
