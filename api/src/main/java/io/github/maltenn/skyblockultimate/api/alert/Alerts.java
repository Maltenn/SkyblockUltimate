package io.github.maltenn.skyblockultimate.api.alert;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;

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
     * <p>These cards are off until the player turns small notices on. The news is then one quiet line in chat, and
     * nothing at all when chat already says it: a line of the server, or one this feature writes in the same tick.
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

    /**
     * News in a few words. Local only. While small notices are off, as they are until the player turns them on, it is one
     * quiet line in chat, like a {@link #notice}, and nothing at all when chat already says it. With them on it is a
     * movable line above the action bar for {@code seconds}. There is room for one: a line that comes while another has not been there long enough to read is shown after it, and dropped
     * when it had to wait too long.
     */
    @Experimental
    default void line(String text, double seconds) {
        chat(text);
    }

    /**
     * The same line above the action bar, also while small notices are off. Only for what the player set up or turned on
     * by name: their own timer, goal or rule, or a setting of its own that is off by default, also in every preset.
     */
    @Experimental
    default void asked(String text, double seconds) {
        line(text, seconds);
    }

    /**
     * The card of {@link #notice}, also while small notices are off, for the same cases as {@link #asked(String, double)}:
     * the player's own timer, goal or watch list, or a setting of its own that is off by default, also in every preset.
     */
    @Experimental
    default void asked(String itemId, String text, double seconds) {
        notice(itemId, text, seconds);
    }

    /**
     * The same line, at once and in place of any other, also while small notices are off. Only for these: a boss's move or another thing to react to
     * within seconds, a countdown of seconds, danger to the player, and the answer to a key the player just pressed.
     */
    @Experimental
    default void urgent(String text, double seconds) {
        line(text, seconds);
    }

    /**
     * News that the player can do nothing about in a run or a boss fight ({@link
     * io.github.maltenn.skyblockultimate.api.skyblock.InFight}). True while one is on: the news is then kept, also
     * across warps, and told on one card with the others when it is over. False outside: the feature tells it itself.
     *
     * @param key what it is about. News with the same key replaces the one before. A key can have parts, "sold/Hyperion"
     * @param words a few words for the card, such as "Outbid on Hyperion", without a time that runs
     * @param sound whether the card may play a sound because of it
     */
    @Experimental
    default boolean hold(String key, String words, boolean sound) {
        return false;
    }

    /** The news kept under this key, or under keys that begin with it and a slash, has settled itself: it is not told. */
    @Experimental
    default void settled(String key) {
    }

    /**
     * Local only. Shows a stacking card for {@code seconds}, falling back to a chat line. Only for a card the player
     * asked for by name, such as a chat line sent there: it shows also while small notices are off. News is a
     * {@link #notice}.
     */
    @Experimental
    default void toast(String title, String text, double seconds) {
        chat(title.isEmpty() ? text : title + ": " + text);
    }

    /**
     * {@link #toast(String, String, double)} with a picture, for the result of something the player just finished.
     *
     * @param itemId the picture, or empty for the feature's own
     * @param text what happened, one or two short lines with a line break between them
     * @param best a new best: the card says so in the colour of a gain
     */
    @Experimental
    default void toast(String itemId, String title, String text, boolean best, double seconds) {
        toast(title, text.replace("\n", ", "), seconds);
    }

    /** Plays a sound to the player only. */
    void sound(Sound sound);

    /** One switch for every {@link #attention()}. It stands with the alert sounds. */
    @Experimental
    Setting<Boolean> FLASH = Setting.toggle("everyday.sounds.flash", false);

    /**
     * Flashes the game's icon in the taskbar until the player comes back, for something that waits for them while they
     * are in another window. Does nothing while the game is in front, nor before the player turned on {@link #FLASH}.
     * For news the player waits for, such as a full party. Never for anything that could tell someone away from the
     * game when to act in it, such as a mob or a full inventory (docs/research/hypixel-rules.md).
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
