package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Objects;
import java.util.Optional;

/**
 * Prepares one small errand for the player, such as taking an item out of the sacks. A feature can only offer:
 * nothing here sends, and no rule, timer or event can either. The player accepts with the Help key or by clicking the
 * offer's own chat line, and the platform then sends that one command through the same gate as command keys. A
 * feature never supplies a command, only one of the errands below. All calls are on the client thread.
 */
@Experimental
public interface HelpOffers {
    /** What the key would do now. Absent while nothing is offered; its key is empty while none is bound. */
    ValueKey<Next> NEXT = ValueKey.of("help.next", Next.class);

    /** Opens this feature's one place for an offer. Hand it to {@code context.own(...)}: closing it withdraws it. */
    Handle open(Id owner);

    @Experimental
    interface Handle extends Subscription {
        /**
         * Replaces this feature's offer and restarts its lifetime. An errand that was already done is ignored until
         * {@link #clear}.
         *
         * @param line a chat line that ends in a button for it, or empty to offer it on the key alone
         * @param lifetimeMillis from one second to ten minutes
         * @return false when the errand cannot be sent; the previous offer is gone too
         */
        boolean set(Errand errand, String line, long lifetimeMillis);

        /** Withdraws the offer, and lets the same errand be offered again. */
        void clear();

        /** Name of the key that does this offer right now, or empty when a press would not. */
        Optional<String> key();
    }

    /** The only things a press can do. */
    @Experimental
    sealed interface Errand {
        /** The words on the button: {@code Fetch 3}. */
        String button();
    }

    /** Takes items out of the player's sacks. */
    @Experimental
    record Fetch(String itemId, long count) implements Errand {
        public Fetch {
            Objects.requireNonNull(itemId);
            if (count < 1) throw new IllegalArgumentException("fetch at least one, not " + count);
        }

        @Override
        public String button() {
            return "Fetch " + count;
        }
    }

    /** Opens a product's page at the Bazaar, by its plain name. The player still buys it there. */
    @Experimental
    record Bazaar(String product) implements Errand {
        public Bazaar {
            Objects.requireNonNull(product);
        }

        @Override
        public String button() {
            return "Bazaar";
        }
    }

    /** Calls a contact on the player's phone. */
    @Experimental
    record Call(Contact contact) implements Errand {
        public Call {
            Objects.requireNonNull(contact);
        }

        @Override
        public String button() {
            return "Call " + contact.display;
        }
    }

    @Experimental
    enum Contact {
        MADDOX("Maddox");

        private final String display;

        Contact(String display) {
            this.display = display;
        }
    }

    /** Warps to one of the places below. */
    @Experimental
    record Warp(Place place) implements Errand {
        public Warp {
            Objects.requireNonNull(place);
        }

        @Override
        public String button() {
            return "Warp to " + place.display;
        }
    }

    @Experimental
    enum Place {
        /** Richard at the Trade Center in the Hub. */
        STONKS("Stonks"),
        FORGE("Forge"),
        GARDEN("Garden"),
        DUNGEON_HUB("Dungeon Hub"),
        /** Elizabeth and the Community Shop in the Hub. */
        ELIZABETH("Elizabeth"),
        HUB("Hub"),
        /** The player's own island. */
        HOME("your island"),
        PARK("the Park"),
        GALATEA("Galatea"),
        TORRHUS("Torrhus Canyon");

        private final String display;

        Place(String display) {
            this.display = display;
        }
    }

    /** The errand as the player sees it. */
    @Experimental
    record Next(Id owner, String button, String key) {}
}
