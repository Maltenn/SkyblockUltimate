package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;

/** What only the platform can do for an alert: write to the player's own chat and play a sound. */
public interface ClientOutput {
    void chat(String text);

    /** A local line with optional plain-text detail on hover. */
    default void chat(String text, String hover) {
        chat(text);
    }

    void sound(Alerts.Sound sound);

    /** Output that goes nowhere, for tests and before the game is ready. */
    ClientOutput NONE = new ClientOutput() {
        @Override
        public void chat(String text) {
        }

        @Override
        public void sound(Alerts.Sound sound) {
        }
    };
}
