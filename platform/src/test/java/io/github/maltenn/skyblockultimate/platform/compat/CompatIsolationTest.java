package io.github.maltenn.skyblockultimate.platform.compat;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class CompatIsolationTest {
    @Test
    void viewerReferencesStayInOptionalPackages() throws IOException {
        var root = Path.of("src/main/java/io/github/maltenn/skyblockultimate/platform");
        try (var files = Files.walk(root.getParent())) {
            for (var file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file);
                if (!file.startsWith(root.resolve("compat/rei")))
                    assertFalse(text.contains("me.shedaniel.") || text.contains("dev.architectury."), file.toString());
                if (!file.startsWith(root.resolve("compat/jei")))
                    assertFalse(text.contains("mezz.jei."), file.toString());
            }
        }
    }
}
