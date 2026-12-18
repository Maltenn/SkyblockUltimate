package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** One scan at a time. Only the client thread consumes completed snapshots. */
final class SoundFolder {
    record Scan(List<String> files, List<String> skipped, boolean readable) {}

    final Path directory;
    private final Executor io;
    private volatile Scan completed;
    private boolean scanning;
    private boolean again;

    SoundFolder(Path config, Executor io) {
        directory = config.resolve("sounds");
        this.io = io;
    }

    void request() {
        if (scanning) {
            again = true;
            return;
        }
        scanning = true;
        io.execute(() -> completed = scan());
    }

    boolean pending() { return scanning; }

    Scan poll() {
        Scan result = completed;
        if (result != null) {
            completed = null;
            scanning = false;
            if (again) {
                again = false;
                request();
            }
        }
        return result;
    }

    Scan scan() {
        List<String> files = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        try {
            Files.createDirectories(directory);
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsafe folder");
            try (var entries = Files.list(directory)) {
                for (Path path : entries.sorted().toList()) {
                    String name = path.getFileName().toString();
                    String reason = reason(path, name);
                    if (reason == null && files.size() >= 200) reason = "200 file limit";
                    if (reason == null) files.add(name);
                    else skipped.add(name + " (" + reason + ")");
                }
            }
            return new Scan(files.stream().sorted().toList(), List.copyOf(skipped), true);
        } catch (IOException | RuntimeException failure) {
            return new Scan(List.of(), List.of("Cannot read sounds folder"), false);
        }
    }

    private static String reason(Path path, String name) {
        try {
            var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()) return "not a regular file";
            if (attributes.size() > 4 * 1024 * 1024) return "over 4 MiB";
            if (!new SoundChoice(SoundChoice.Kind.FILE, name, 1, 1).name().equals(name)) return "missing extension";
            return null;
        } catch (IllegalArgumentException invalid) {
            return "invalid name or extension";
        } catch (IOException | SecurityException unreadable) {
            return "unreadable";
        }
    }
}
