package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.render.ScreenshotQueue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** No toolkit initialization, shell, or clipboard text fallback. */
final class ImageClipboard {
    private static final String MAC_SCRIPT = """
            on run argv
                set the clipboard to (read (POSIX file (item 1 of argv)) as «class PNGf»)
            end run
            """;

    private ImageClipboard() {}

    static ScreenshotQueue.Sink detect() {
        String os = System.getProperty("os.name", "");
        if (os.startsWith("Windows") && "64".equals(System.getProperty("sun.arch.data.model"))) {
            return WindowsPictures::copy;
        }
        if (os.startsWith("Mac") && Files.isExecutable(Path.of("/usr/bin/osascript"))) {
            return file -> run(new ProcessBuilder("/usr/bin/osascript", "-e", MAC_SCRIPT, "--",
                    file.toAbsolutePath().toString()));
        }
        if (os.startsWith("Linux")) {
            if (local("WAYLAND_DISPLAY") && Files.isExecutable(Path.of("/usr/bin/wl-copy"))) {
                return file -> run(new ProcessBuilder("/usr/bin/wl-copy", "--type", "image/png")
                        .redirectInput(file.toFile()));
            }
            String display = System.getenv("DISPLAY");
            if (display != null && display.startsWith(":") && Files.isExecutable(Path.of("/usr/bin/xclip"))) {
                return file -> run(new ProcessBuilder("/usr/bin/xclip", "-selection", "clipboard", "-t", "image/png")
                        .redirectInput(file.toFile()));
            }
        }
        return null;
    }

    private static boolean local(String variable) {
        String value = System.getenv(variable);
        return value != null && !value.isBlank();
    }

    private static boolean run(ProcessBuilder command) throws IOException, InterruptedException {
        Process process = command.redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            if (!process.waitFor(3, TimeUnit.SECONDS)) throw new IOException();
            return process.exitValue() == 0;
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }
}
