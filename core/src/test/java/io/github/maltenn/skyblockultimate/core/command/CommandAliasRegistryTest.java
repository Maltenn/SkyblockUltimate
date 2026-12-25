package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases.Provider;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases.Use;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CommandAliasRegistryTest {
    private final Id owner = Id.of("test.alias");
    private final ClientThread thread = new ClientThread();
    private final List<Id> errors = new ArrayList<>();
    private final CommandAliasRegistry registry = new CommandAliasRegistry(thread, (id, _, _) -> errors.add(id));

    CommandAliasRegistryTest() { thread.bindToCurrentThread(); }

    private Provider provider(String command) {
        return new Provider() {
            @Override public Optional<String> replace(String name, String rest) { return Optional.of(command); }
            @Override public Map<String, String> names() { return Map.of("a", command); }
        };
    }

    @Test void firstWinsUntilClosed() {
        var first = registry.add(owner, provider("warp garden"));
        var second = registry.add(owner, provider("warp crypt"));
        assertEquals("warp garden", registry.names().get("a"));
        assertEquals("warp garden", registry.replace("a", "").orElseThrow());
        first.close();
        assertEquals("warp crypt", registry.names().get("a"));
        assertEquals("warp crypt", registry.replace("a", "").orElseThrow());
        second.close();
        assertTrue(registry.names().isEmpty());
        assertTrue(registry.replace("a", "").isEmpty());
    }

    @Test void validatesFirstAnswer() {
        registry.add(owner, (_, rest) -> Optional.of(rest));
        registry.add(owner, provider("fallback"));
        for (String bad : List.of("", " ", "a".repeat(257), "§", "a\nb", "//test", "a;b", "a&&b",
                "a\tb", "a\u2028b", "trade someone", "party kick someone")) {
            assertTrue(registry.replace("a", bad).isEmpty(), bad);
        }
        assertEquals("a".repeat(256), registry.replace("a", "/" + "a".repeat(256)).orElseThrow());
    }

    @Test void onlyThePartyCommandsMayKickOrHandOver() {
        var answers = Map.of("pk", "party kick Steve", "pt", "party transfer Steve", "pd", "party disband",
                "rpt", "party transfer Alex", "x", "party kick Steve", "pw", "party chat hi");
        Provider all = (name, _) -> Optional.ofNullable(answers.get(name));
        var other = registry.add(owner, all);
        for (String name : answers.keySet()) assertTrue(registry.replace(name, " Steve").isEmpty(), name);
        other.close();
        registry.add(Id.of("everyday.party_commands"), all);
        assertEquals("party kick Steve", registry.replace("pk", " Steve").orElseThrow());
        assertEquals("party transfer Steve", registry.replace("pt", " Steve ").orElseThrow());
        assertEquals("party disband", registry.replace("pd", "").orElseThrow());
        assertEquals("party transfer Alex", registry.replace("rpt", "").orElseThrow());
        assertTrue(registry.replace("pk", " Bob").isEmpty(), "never another player than the one typed");
        assertTrue(registry.replace("pt", "").isEmpty());
        assertTrue(registry.replace("pd", " now").isEmpty());
        assertTrue(registry.replace("x", " Steve").isEmpty());
        assertTrue(registry.replace("pw", "").isEmpty());
    }

    @Test void failureKeepsOriginalAndRemovesProvider() {
        registry.add(owner, (_, _) -> { throw new IllegalStateException(); });
        registry.add(owner, provider("next"));
        assertTrue(registry.replace("a", "").isEmpty());
        assertEquals("next", registry.replace("a", "").orElseThrow());
        assertEquals(List.of(owner), errors);
    }

    @Test void listenersAreOwnedAndIsolated() {
        var uses = new ArrayList<Use>();
        registry.onUsed(owner, _ -> { throw new IllegalStateException(); });
        var sub = registry.onUsed(owner, uses::add);
        var use = new Use("a", "warp crypt");
        registry.used(use);
        sub.close();
        registry.used(use);
        assertEquals(List.of(use), uses);
        assertEquals(List.of(owner, owner), errors);
    }
}
