package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Prepares one chat line for the player's Share key. A feature can only offer: nothing here sends, and
 * no rule, timer or event can either. The platform sends the line shown on the Share card once, when
 * the player presses the key, through the same gate as command keys. All calls are on the client thread.
 */
@Experimental
public interface ShareOffers {
    /** What the key would send now. Absent while no key is bound or nothing can be sent. */
    ValueKey<Next> NEXT = ValueKey.of("share.next", Next.class);

    /**
     * Opens this feature's one place for an offer. Hand it to {@code context.own(...)}: closing it
     * withdraws the offer.
     *
     * @param sent told after the player sent an offer
     */
    Handle open(Id owner, Consumer<Offer> sent);

    /**
     * Asked when the player presses the key while nothing waits, so a feature can offer what is worth sharing
     * right then. The first one that sets an offer wins. The player sees the line first and sends it with the
     * next press.
     *
     * @param ask sets an offer if it has one, and answers whether the player chose to send it with this same press
     */
    default Subscription whenIdle(Id owner, BooleanSupplier ask) {
        return () -> { };
    }

    @Experimental
    interface Handle extends Subscription {
        /**
         * Replaces this feature's offer and restarts its lifetime. The same key keeps its place behind
         * newer offers of other features, and is ignored once the player has sent it.
         *
         * @return false when the text cannot be sent as one chat line; the previous offer is gone too
         */
        boolean set(Offer offer);

        void clear();

        /** Name of the key that sends this offer right now, or empty when a press would not send it. */
        Optional<String> key();
    }

    /**
     * @param key names the subject (one mob, one catch), so an update of it is not a new offer
     * @param label a few words for the player, such as {@code Vanquisher}
     * @param text the message without a command: one line, no formatting codes
     * @param lifetimeMillis from one second to five minutes
     * @param thisWorld whether changing server ends it, as it does for coordinates
     */
    @Experimental
    record Offer(String key, String label, Channel channel, String text, long lifetimeMillis, boolean thisWorld) {
        public Offer {
            Objects.requireNonNull(key);
            Objects.requireNonNull(label);
            Objects.requireNonNull(channel);
            Objects.requireNonNull(text);
            if (lifetimeMillis < 1_000 || lifetimeMillis > 300_000) {
                throw new IllegalArgumentException("an offer lasts 1 s to 5 min, not " + lifetimeMillis + " ms");
            }
        }
    }

    /** The next line as the player sees it, with the name of the key that sends it. */
    @Experimental
    record Next(Id owner, String label, Channel channel, String text, String key) {}

    /** The only places a line can go. The game's current channel is missing on purpose: nobody can see which it is. */
    @Experimental
    enum Channel {
        PARTY("party", "party"), GUILD("guild", "guild"), ALL("all", "all chat"), COOP("co-op", "co-op");

        private final String id, place;

        Channel(String id, String place) {
            this.id = id;
            this.place = place;
        }

        /** The name the player reads: {@code all chat}. */
        public String place() {
            return place;
        }

        /** The word used in settings and triggers. */
        public String id() {
            return id;
        }

        public static Optional<Channel> of(String id) {
            for (Channel channel : values()) {
                if (channel.id.equals(id)) return Optional.of(channel);
            }
            return Optional.empty();
        }
    }
}
