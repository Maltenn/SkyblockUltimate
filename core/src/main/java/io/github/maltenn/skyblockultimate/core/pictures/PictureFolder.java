package io.github.maltenn.skyblockultimate.core.pictures;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The game's own screenshot folder. Reads the names only. Not for the client thread. */
public final class PictureFolder {
    /** @param time when it was taken, in milliseconds */
    public record Picture(Path file, long time) {
        public String name() {
            return file.getFileName().toString();
        }
    }

    private PictureFolder() {}

    /** Newest first; empty without a folder. A file that goes away meanwhile is left out. */
    public static List<Picture> list(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) return List.of();
        var pictures = new ArrayList<Picture>();
        try (var files = Files.list(folder)) {
            files.forEach(file -> {
                if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) return;
                try {
                    if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                        pictures.add(new Picture(file, Files.getLastModifiedTime(file).toMillis()));
                } catch (IOException gone) {
                    // Deleted or not readable: not a picture to show.
                }
            });
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
        pictures.sort(Comparator.comparingLong(Picture::time).reversed().thenComparing(Picture::name, Comparator.reverseOrder()));
        return List.copyOf(pictures);
    }

    /** A free name beside the picture for its edited copy: {@code x_edit.png}, {@code x_edit2.png} and so on. */
    public static Path editOf(Path file) {
        String name = file.getFileName().toString();
        String base = name.substring(0, name.lastIndexOf('.')).replaceFirst("_edit\\d*$", "");
        for (int i = 1; ; i++) {
            Path free = file.resolveSibling(base + "_edit" + (i == 1 ? "" : i) + ".png");
            if (!Files.exists(free)) return free;
        }
    }
}
