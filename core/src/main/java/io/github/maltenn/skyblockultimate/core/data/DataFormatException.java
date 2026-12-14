package io.github.maltenn.skyblockultimate.core.data;

/** Remote or cached data that is damaged, unsigned, too large or does not follow its schema. */
public final class DataFormatException extends Exception {
    private static final long serialVersionUID = 1L;

    public DataFormatException(String message) {
        super(message);
    }

    public DataFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
