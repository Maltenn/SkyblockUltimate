package io.github.maltenn.skyblockultimate.api.online;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The party finder of the online backend (docs/backend.md section 7), live while somebody looks. On the client
 * thread; every answer comes later, on the client thread too.
 *
 * <p>Nothing here sends a game command. The leader's own press sends {@code /party invite <name>}, and
 * {@link #invited} then tells the backend.
 */
@Experimental
public interface PartyFinder {
    /** Everything there is to show. Absent while online features are off or closed ({@link #link}). */
    ValueKey<Board> BOARD = ValueKey.of("party.board", Board.class);

    /** What a listing can be for. Dungeons and Kuudra stay with Hypixel's own Party Finder. */
    Set<String> ACTIVITIES = Set.of("slayer", "diana", "fishing", "mining", "garden", "foraging", "combat", "rift",
            "events", "carries", "other");

    /** The preset tags of a listing; at most four on one. */
    Set<String> TAGS = Set.of("chill", "fast", "learning", "experienced", "new_players", "voice", "no_mic_ok", "afk_ok");

    /** Why a listing can be reported. */
    Set<String> REPORT_REASONS = Set.of("bad_language", "contact_details", "unsafe_adult", "bullying", "scam",
            "bad_name", "voice", "other");

    /** How things stand with the service. */
    @Experimental
    enum Link {
        /** There is no service yet. */
        NOT_OPEN,
        /** The player has not switched it on, or it is paused. */
        OFF,
        /** Switched on, but nothing is sent before the player agrees to {@link #terms}. */
        ASK,
        /** Agreed, and nobody looks. */
        IDLE,
        CONNECTING,
        /** Changes come by themselves. */
        LIVE,
        /** No live connection; the list is fetched now and then. */
        SLOW,
        /** The service does not answer. */
        AWAY,
        /** This account is blocked. */
        BLOCKED
    }

    /** Now, whether or not {@link #BOARD} is there. */
    Link link();

    /** What the player agrees to, one sentence each. Empty while there is no service. */
    List<String> terms();

    /** Switches online features on and agrees to {@link #terms}. Only from a button that stands under them. */
    void agree();

    /**
     * Keeps {@link #BOARD} up to date until closed. While the player has an open listing it stays so on its own.
     * A first call after a failure tries again at once.
     */
    Subscription open();

    /** Opens the player's one listing. */
    void post(Draft draft, Consumer<Outcome> then);

    /** Changes the open listing, and keeps it for another half hour. A full party closes it. */
    void change(Change change, Consumer<Outcome> then);

    /** Closes the player's listing. */
    void close(Consumer<Outcome> then);

    /** Asks the leader of a listing to be invited. */
    void ask(Listing listing, Consumer<Outcome> then);

    void takeBack(Listing listing, Consumer<Outcome> then);

    /** The player's own {@code /party invite} for this request went out. */
    void invited(UUID player, Consumer<Outcome> then);

    /** @param reason one of {@link #REPORT_REASONS} */
    void report(Listing listing, String reason, Consumer<Outcome> then);

    /**
     * @param listings of all activities, oldest first, the player's own included
     * @param mine the player's own open listing
     * @param asked ids of the listings the player waits for
     * @param accepted ids of the listings whose leader invited the player
     * @param at when the list last changed
     */
    @Experimental
    record Board(Link link, List<Listing> listings, Optional<Mine> mine, Set<String> asked, Set<String> accepted, Instant at) {
        public Board {
            Objects.requireNonNull(link);
            listings = List.copyOf(listings);
            Objects.requireNonNull(mine);
            asked = Set.copyOf(asked);
            accepted = Set.copyOf(accepted);
            Objects.requireNonNull(at);
        }
    }

    /** @param requests who asks to join, oldest first */
    @Experimental
    record Mine(Listing listing, List<Request> requests) {
        public Mine {
            Objects.requireNonNull(listing);
            requests = List.copyOf(requests);
        }
    }

    @Experimental
    record Request(UUID player, String name, Instant at, boolean invited) {}

    /**
     * @param activity one of {@link #ACTIVITIES}, or a word of a newer service, to show as "other"
     * @param tier what exactly, such as "Voidgloom IV"
     * @param requirements what the leader asks for, such as {@code skyblock.level} to 200: a hint, never proof
     * @param voice whether it has a voice channel
     * @param voiceInvite the Discord invite of that channel: only for the leader and players they invited
     */
    @Experimental
    record Listing(String id, String activity, UUID leader, String leaderName, String tier, int slotsMax, int slotsFilled,
            List<String> tags, Map<String, Double> requirements, String note, boolean voice, Optional<String> voiceInvite,
            Instant created, Instant expires) {
        public Listing {
            tags = List.copyOf(tags);
            requirements = Map.copyOf(requirements);
        }
    }

    /**
     * @param tier up to 24 letters, digits, spaces and {@code _ . -}
     * @param note up to 80 characters; the backend refuses links and contact details
     * @param voice whether to ask for one of our voice channels
     */
    @Experimental
    record Draft(String activity, String tier, int slotsMax, int slotsFilled, List<String> tags,
            Map<String, Double> requirements, String note, boolean voice) {
        public Draft {
            Objects.requireNonNull(activity);
            Objects.requireNonNull(tier);
            tags = List.copyOf(tags);
            requirements = Map.copyOf(requirements);
            Objects.requireNonNull(note);
        }
    }

    /** Only what is there is changed; with nothing the listing is just kept. */
    @Experimental
    record Change(Optional<Integer> slotsFilled, Optional<String> note, Optional<List<String>> tags) {
        public static final Change NONE = new Change(Optional.empty(), Optional.empty(), Optional.empty());

        public static Change filled(int slots) {
            return new Change(Optional.of(slots), Optional.empty(), Optional.empty());
        }
    }

    /** @param problem one sentence for the player, empty when it worked */
    @Experimental
    record Outcome(String problem) {
        public static final Outcome DONE = new Outcome("");

        public boolean ok() {
            return problem.isEmpty();
        }
    }
}
