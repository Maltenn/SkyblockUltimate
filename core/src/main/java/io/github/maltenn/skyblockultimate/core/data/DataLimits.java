package io.github.maltenn.skyblockultimate.core.data;

/**
 * Hard limits on remote data, the same as the data repository's tools enforce. They bound the
 * memory and time a damaged or hostile bundle could cost.
 */
public final class DataLimits {
    /** Largest compressed bundle the client downloads. */
    public static final int MAX_BUNDLE_DOWNLOAD = 2 * 1024 * 1024;
    /** Largest bundle after decompression. */
    public static final int MAX_BUNDLE_BYTES = 4 * 1024 * 1024;
    /** Largest index or signature file. */
    public static final int MAX_INDEX_BYTES = 16 * 1024;
    /** Longest text shown to a player (notice text, kill switch reason). */
    public static final int MAX_TEXT = 300;

    private DataLimits() {
    }
}
