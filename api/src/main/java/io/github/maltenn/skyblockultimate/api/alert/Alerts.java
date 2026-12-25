package io.github.maltenn.skyblockultimate.api.alert;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * The reviewed ways a feature or a user rule may tell the player something (docs/architecture.md
 * section 8.1, Actions). Everything here is local to the player's own client: nothing is sent to
 * the server.
 */
@Experimental
public interface Alerts {
    /** Big text in the middle of the screen for {@code seconds}, movable in the HUD editor. */
    void title(String text, double seconds);

    /**
     * News that needs no reaction right now ("Inventory full", "Outbid on Hyperion"): a card with a
     * picture at the edge of the screen for {@code seconds}, so it never covers the crosshair. Use
     * {@link #title} for something the player must act on this second.
     *
     * @param itemId the picture, such as {@code minecraft:chest}
     * @param text what happened; a part after {@code " · "} becomes the card's second line
     */
    @Experimental
    default void notice(String itemId, String text, double seconds) {
        title(text, seconds);
    }

    /** A line in the player's own chat, marked as coming from the mod. */
    void chat(String text);

    /** A local line with optional plain-text detail on hover. */
    default void chat(String text, String hover) {
        chat(text);
    }

    /** Local only. Shows a movable line above the action bar for {@code seconds}, falling back to chat. */
    @Experimental
    default void line(String text, double seconds) {
        chat(text);
    }

    /** Local only. Shows a stacking card for {@code seconds}, falling back to a chat line. */
    @Experimental
    default void toast(String title, String text, double seconds) {
        chat(title.isEmpty() ? text : title + ": " + text);
    }

    /** Plays a sound to the player only. */
    void sound(Sound sound);

    /**
     * Flashes the game's icon in the taskbar until the player comes back, for something that waits for them while they
     * are in another window. Does nothing while the game is in front. Only behind a setting that is off by default.
     */
    @Experimental
    default void attention() { }

    @Experimental
    default void play(SoundChoice choice) {
        if (choice.kind() != SoundChoice.Kind.NONE) sound(choice.cue().orElse(Sound.PING));
    }

    /** The sounds an alert may play. */
    @Experimental
    enum Sound {
        /** A short, high note. */
        PING,
        /** A level-up chime. */
        LEVEL_UP,
        /** Something you waited for is ready or needs a look; two soft notes. */
        BELL,
        /** A rare drop: quick, but not a normal pickup. */
        RARE,
        /** A warning: act now. */
        WARNING,
        /** The drops you tell friends about; the biggest sound there is. */
        HUGE,
        /** Something rare is near you: a rare mob, a rare sea creature, a portal. */
        MOB,
        /** Coins came in: a sale or a profit. */
        COINS
    }
}
