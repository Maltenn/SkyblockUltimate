package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Objects;
import java.util.Optional;

/**
 * Commands the player can send with one press of their own key: accepting a party invite, inviting, and the
 * command the server just refused because it came too early. A feature says who invited or that the
 * refused command may be tried again. It never supplies a command and never sends: the key does, once
 * per press, and only while the feature's HUD card is on screen. All calls are on the client thread.
 */
@Experimental
public interface CommandOffers {
    /** The keys as the player reads them. */
    ValueKey<Keys> KEYS = ValueKey.of("command_offer.keys", Keys.class);

    @Experimental
    enum Kind {
        /** The subject is the player who invited. The press sends {@code /party accept <player>}. */
        ACCEPT_INVITE,
        /** The subject is the player to invite. The press sends {@code /party invite <player>}, by the key that accepts. */
        INVITE,
        /** The subject is {@link #lastSent()}, exactly. The press sends that command once more. */
        SEND_AGAIN
    }

    /**
     * Opens this feature's place for one kind of offer. Hand it to {@code context.own(...)}.
     *
     * @param owner the feature, whose HUD card of the same id must be on screen for the key to work
     * @param sent told after the offered command left, by the key or typed
     */
    Handle open(Id owner, Kind kind, Runnable sent);

    /** The last command that left the client on this server, typed or by a key. */
    Optional<Sent> lastSent();

    @Experimental
    interface Handle extends Subscription {
        /**
         * Replaces what the key would do.
         *
         * @param readyAt when a press starts to count, in epoch milliseconds
         * @param until when the offer ends
         * @return false when the subject is not one this kind can offer
         */
        boolean offer(String subject, long readyAt, long until);

        void clear();
    }

    /** @param command without its slash */
    @Experimental
    record Sent(String command, long atMillis) {
        public Sent {
            Objects.requireNonNull(command);
        }
    }

    /**
     * @param accept name of the key that accepts an invite or sends one, or empty while it is not bound
     * @param again name of the key that sends the refused command again, or empty
     */
    @Experimental
    record Keys(String accept, String again) {
        public Keys {
            Objects.requireNonNull(accept);
            Objects.requireNonNull(again);
        }
    }
}
