package io.github.maltenn.skyblockultimate.core.setting;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A style the player picked in the launcher, waiting in {@code style-request.json} for the game to
 * start: {@code {"version": 1, "id": "...", "code": "SBU1-..."}} (docs/style-builder.md section 4).
 *
 * @param id names this one request, so it is applied once even when the file cannot be deleted
 */
public record StyleRequest(String id, String code) {
    private static final int MOST_BYTES = 8192;

    /** Reads the request and takes the file away, whatever is in it. */
    public static Optional<StyleRequest> take(Path file, Consumer<String> problems) {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            if (Files.size(file) > MOST_BYTES) {
                throw new IOException("the file is too large");
            }
            JsonObject json = JsonParser.parseString(Files.readString(file, UTF_8)).getAsJsonObject();
            if (json.get("version").getAsInt() != 1) {
                throw new IOException("made by a newer launcher");
            }
            String id = json.get("id").getAsString();
            if (id.isEmpty() || id.length() > 64) {
                throw new IOException("no usable id");
            }
            return Optional.of(new StyleRequest(id, json.get("code").getAsString()));
        } catch (IOException | RuntimeException e) {
            problems.accept("The launcher's style was not readable: " + e.getMessage());
            return Optional.empty();
        } finally {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                problems.accept("Cannot delete the launcher's style file: " + e);
            }
        }
    }
}
