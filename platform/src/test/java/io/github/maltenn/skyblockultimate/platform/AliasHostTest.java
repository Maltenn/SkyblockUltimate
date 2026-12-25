package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases.Use;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.command.CommandAliasRegistry;
import io.github.maltenn.skyblockultimate.platform.chat.AliasHost;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AliasHostTest {
    @Test void guardsPrecedeProvidersAndOnlyOneAnswerIsUsed() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new CommandAliasRegistry(thread, (_, _, e) -> fail(e));
        var owner = Id.of("test.alias");
        var calls = new ArrayList<String>();
        var uses = new ArrayList<Use>();
        registry.add(owner, (name, rest) -> {
            calls.add(name + rest);
            return Optional.of("warp garden");
        });
        registry.onUsed(owner, uses::add);
        assertEquals("zz", AliasHost.decide("zz", false, _ -> fail(), registry));
        assertEquals("time", AliasHost.decide("time", true, "time"::equals, registry));
        assertEquals("Help", AliasHost.decide("Help", true, "help"::equals, registry));
        assertEquals("crypt", AliasHost.decide("crypt", true, _ -> {
            throw new IllegalStateException("command tree unavailable");
        }, registry));
        assertEquals("sbu status", AliasHost.decide("sbu status", true, _ -> false, registry));
        assertTrue(calls.isEmpty());
        assertEquals("warp garden", AliasHost.decide("ZZ", true, _ -> false, registry));
        assertEquals(List.of("zz"), calls);
        assertEquals(List.of(new Use("ZZ", "warp garden")), uses);
    }

    /** What is typed for a part passes the same checks as the rest, and still gives one command. */
    @Test void aTypedPartCannotSmuggleInAnotherCommand() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new CommandAliasRegistry(thread, (_, _, e) -> fail(e));
        registry.add(Id.of("test.alias"), (name, rest) -> Optional.of("party " + rest.strip()));
        assertEquals("party list", AliasHost.decide("x list", true, _ -> false, registry));
        for (String typed : List.of("x a;b", "x a && b", "x kick Steve", "x chat hi", "x " + "a".repeat(256))) {
            assertEquals(typed, AliasHost.decide(typed, true, _ -> false, registry));
        }
    }

    @Test void registryFailureKeepsInput() {
        var unbound = new CommandAliasRegistry(new ClientThread(), (_, _, _) -> {});
        assertEquals("crypt", AliasHost.decide("crypt", true, _ -> false, unbound));
    }
}
