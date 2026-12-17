package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class CommandLineTest {
    private static CommandLine parse(String input) {
        return CommandLine.parse(input, input.length()).orElseThrow();
    }

    @Test
    void offsetsAndCursor() {
        assertEquals(new CommandLine("warp", 0, 6, "ga", List.of()), parse("/WaRP ga"));
        assertEquals(parse("/warp ga"), CommandLine.parse("/warp garden", 8).orElseThrow());
        assertEquals(new CommandLine("p", 1, 10, "No", List.of("invite")), parse("/p invite No"));
        assertTrue(CommandLine.parse("hello", 5).isEmpty());
        assertTrue(CommandLine.parse("/", 1).isEmpty());
    }

    @Test
    void greedyUntilAmount() {
        assertEquals("Enchanted Dia", parse("/gfs Enchanted Dia").prefix());
        assertEquals("Enchanted Dia", parse("/bazaar Enchanted Dia").prefix());
        assertEquals(new CommandLine("gfs", 1, 23, "6", List.of("Enchanted Diamond")),
                parse("/gfs Enchanted Diamond 6"));
        assertEquals(1, parse("/getfromsacks Diamond ").argIndex());
    }
}
