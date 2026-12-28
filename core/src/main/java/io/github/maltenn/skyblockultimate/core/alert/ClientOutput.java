package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;

/** What only the platform can do for an alert: write to the player's own chat and play a sound. */
public interface ClientOutput {
    void chat(String text);

    /** Writes one line. The platform also shows who wrote it; the plain ways below only say the words. */
    default void write(ChatLine line) {
        if (!line.button().isEmpty()) button(line.plain(), line.button(), line.command());
        else if (!line.hover().isEmpty()) chat(line.plain(), line.hover());
        else chat(line.plain());
    }

    /** A local line with optional plain-text detail on hover. */
    default void chat(String text, String hover) {
        chat(text);
    }

    /** A local line that ends in a button for one of the mod's own client commands. */
    default void button(String text, String button, String command) {
        chat(text + " [" + button + "]");
    }

    void sound(Alerts.Sound sound);

    default boolean play(SoundChoice choice, double volume, java.nio.file.Path file) {
        return false;
    }

    /** An accepted file can still fail while decoding. Callback runs on the client thread. */
    default boolean play(SoundChoice choice, double volume, java.nio.file.Path file,
                         Runnable started, Runnable failed) {
        boolean accepted = play(choice, volume, file);
        if (accepted) started.run();
        return accepted;
    }

    /** Plays one sound of the sound picker, instead of the one it played before. */
    default boolean preview(SoundChoice choice, double volume, java.nio.file.Path file, Runnable failed) {
        return play(choice, volume, file, () -> { }, failed);
    }

    default void stopPreview() {
    }

    default boolean filesAvailable() { return true; }

    /** Output that goes nowhere, for tests and before the game is ready. */
    ClientOutput NONE = new ClientOutput() {
        @Override
        public void chat(String text) {
        }

        @Override
        public void sound(Alerts.Sound sound) {
        }
    };

    /** Flashes the taskbar icon while the game is in the background. */
    default void attention() {
    }

    /** News in place of its card, while small notices are off: a line that stays out of the way. */
    default void news(ChatLine line) {
        write(line);
    }

    /** News was raised, whichever way the player reads it. The replay harness listens. */
    default void notice(String text) {
    }

    /** Reads a message out that shows on the HUD, for a player who uses the narrator. Chat lines the game reads itself. */
    default void say(String text) {
    }
}
