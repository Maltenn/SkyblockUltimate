package io.github.maltenn.skyblockultimate.core.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * The small, signed file that says which bundle is current ({@code index.json}).
 *
 * @param sequence grows with every release; an index older than the data in use is refused
 * @param bundleName file name of the bundle in the same release
 * @param bundleSha256 lower-case hex SHA-256 of the bundle
 */
public record DataIndex(long sequence, String commit, String bundleName, String bundleSha256, long bundleSize) {
    private static final Pattern NAME = Pattern.compile("[a-z0-9.-]{1,64}");
    private static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");

    public static DataIndex parse(byte[] bytes) throws DataFormatException {
        if (bytes.length > DataLimits.MAX_INDEX_BYTES) {
            throw new DataFormatException("index is too large");
        }
        try {
            JsonObject o = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            if (o.get("format").getAsInt() != 1) {
                throw new DataFormatException("unknown index format " + o.get("format"));
            }
            JsonObject bundle = o.getAsJsonObject("bundle");
            DataIndex index = new DataIndex(o.get("sequence").getAsLong(), o.get("commit").getAsString(),
                    bundle.get("name").getAsString(), bundle.get("sha256").getAsString(), bundle.get("size").getAsLong());
            if (index.sequence < 1 || !NAME.matcher(index.bundleName).matches()
                    || !SHA.matcher(index.bundleSha256).matches() || index.bundleSize < 1
                    || index.bundleSize > DataLimits.MAX_BUNDLE_DOWNLOAD) {
                throw new DataFormatException("index has invalid values");
            }
            return index;
        } catch (RuntimeException e) {
            throw new DataFormatException("index does not parse: " + e.getMessage(), e);
        }
    }
}
