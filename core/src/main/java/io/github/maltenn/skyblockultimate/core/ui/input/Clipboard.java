package io.github.maltenn.skyblockultimate.core.ui.input;

/** The system clipboard, provided by the platform. */
public interface Clipboard {
    String get();

    void set(String text);

    /** An in-memory clipboard for tests. */
    final class Memory implements Clipboard {
        private String text = "";

        @Override
        public String get() {
            return text;
        }

        @Override
        public void set(String value) {
            text = value;
        }
    }
}
