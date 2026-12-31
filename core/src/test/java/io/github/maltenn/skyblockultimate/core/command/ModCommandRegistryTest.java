package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands.Command;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ModCommandRegistryTest {
    private static final Id OWNER = Id.of("test.owner");
    private final List<Id> errors = new ArrayList<>();
    private ModCommandRegistry registry;

    @Test
    void clipboardIsScopedToTheCommandEvenWhenItFails() {
        var clipboard = registry.clipboard();
        var clip = new java.util.concurrent.atomic.AtomicReference<>("start");
        registry.add(OWNER, "clip", new Command() {
            @Override public String run(String input) {
                String before = clipboard.read().orElse("empty");
                if (!clipboard.write(input)) return "unavailable";
                if (input.equals("fail")) throw new IllegalArgumentException("failed");
                return before;
            }
            @Override public List<String> suggest(String typed) {
                return List.of(clipboard.read().orElse("empty") + clipboard.write("bad"));
            }
        });
        assertEquals("unavailable", registry.run("clip").text());
        registry.installClipboard(clip::get, clip::set);
        assertTrue(clipboard.read().isEmpty());
        assertFalse(clipboard.write("bad"));
        assertEquals(List.of("clip emptyfalse"), registry.suggest("clip "));
        assertEquals("start", registry.run("clip changed").text());
        assertEquals("changed", clip.get());
        registry.add(OWNER, "whole", input -> clipboard.read(Integer.MAX_VALUE).map(s -> "" + s.length()).orElse("empty"));
        clip.set("é".repeat(1024 * 1024));
        assertEquals("" + 1024 * 1024, registry.run("whole").text());
        clip.set("é".repeat(1024 * 1024 + 1));
        assertEquals("empty", registry.run("whole").text(), "2 MiB at most, whatever is asked");
        assertTrue(clipboard.read(9).isEmpty());
        clip.set("é".repeat(32769));
        assertEquals("empty", registry.run("clip next").text());
        assertFalse(registry.run("clip fail").done());
        assertTrue(clipboard.read().isEmpty());
        assertFalse(clipboard.write("bad"));
        assertTrue(errors.isEmpty());
    }

    @BeforeEach
    void setup() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        registry = new ModCommandRegistry(thread, (id, where, error) -> errors.add(id));
    }

    @Test
    void passesTheRestAndKeepsItsCase() {
        registry.add(OWNER, "echo", input -> "[" + input + "]");
        assertEquals("[]", registry.run("echo").text());
        assertEquals("[Gem  Run]", registry.run(" ECHO  Gem  Run ").text());
        assertTrue(registry.run("echo").done());
    }

    @Test
    void aFeatureOffersOnlyItsOwnCommands() {
        var offers = new java.util.ArrayList<ModCommandRegistry.Offer>();
        registry.installOffers(offers::add);
        registry.add(OWNER, "echo", input -> { throw new AssertionError("nobody clicked"); });
        registry.offer(OWNER, "Hear this", "Listen", "echo", "");
        registry.offer(OWNER, "Hear this", "Listen", "echo", "twice");
        assertEquals(List.of("/sbu echo", "/sbu echo twice"), offers.stream().map(ModCommandRegistry.Offer::command).toList());
        assertThrows(IllegalArgumentException.class, () -> registry.offer(Id.of("test.other"), "", "Listen", "echo", ""));
        assertThrows(IllegalArgumentException.class, () -> registry.offer(OWNER, "", "Listen", "warp", ""));
        assertEquals(2, offers.size());
    }

    @Test
    void wrongInputIsAReplyAndABugIsReported() {
        registry.add(OWNER, "bad", input -> { throw new IllegalArgumentException("Use a number"); });
        registry.add(OWNER, "broken", input -> { throw new IllegalStateException("secret"); });
        assertEquals(new ModCommandRegistry.Reply(false, "Use a number"), registry.run("bad"));
        assertTrue(errors.isEmpty());
        assertEquals(new ModCommandRegistry.Reply(false,
                "/sbu broken stopped with an error. See /sbu diagnostics", "/sbu diagnostics"), registry.run("broken"));
        assertEquals(List.of(OWNER), errors);
    }

    @Test
    void wordsAreOwnedAndNamedAfterwards() {
        var first = registry.add(OWNER, "echo", input -> "one");
        assertThrows(IllegalArgumentException.class, () -> registry.add(Id.of("test.other"), "echo", input -> "two"));
        assertThrows(IllegalArgumentException.class, () -> registry.add(OWNER, "Two words", input -> ""));
        first.close();
        assertEquals("test.owner is off. Turn it on in /sbu settings test.owner", registry.run("echo x").text());
        assertEquals("No command /sbu xyzzy. See /sbu help", registry.run("xyzzy").text());
        registry.add(OWNER, "echo", input -> "two");
        first.close();
        assertEquals("two", registry.run("echo").text());
    }

    @Test
    void suggestsWordsThenTheCommandsOwnLines() {
        registry.add(OWNER, "route", new Command() {
            @Override public String run(String input) { return ""; }
            @Override public List<String> suggest(String typed) { return List.of("next", "use Gem run"); }
        });
        registry.add(OWNER, "radio", input -> "");
        assertEquals(List.of("radio", "route"), registry.suggest("r"));
        assertEquals(List.of("route next", "route use Gem run"), registry.suggest("route "));
        assertEquals(List.of("route use Gem run"), registry.suggest("route USE g"));
        assertEquals(List.of(), registry.suggest("other "));
    }

    @Test
    void ourOwnFeatureWordsAreKnownBeforeTheyEverRan() {
        assertEquals("world.ordered_route is off. Turn it on in /sbu settings world.ordered_route", registry.run("route next").text());
        assertEquals("/sbu timer 4m", registry.run("tiemr 4m").fill());
    }

    @Test
    void theUsualVerbsReachTheFeatureAndAreCompleted() {
        registry.add(OWNER, "profit", new Command() {
            @Override public String run(String input) { return input; }
            @Override public List<String> suggest(String typed) {
                return typed.contains(" ") ? List.of("delete My Farm", "copy My Farm") : List.of("delete", "copy");
            }
        });
        assertEquals("delete My Farm", registry.run("profit remove My Farm").text());
        assertEquals("delete My Farm", registry.run("profit delete My Farm").text());
        assertEquals(List.of("profit remove "), registry.suggest("profit rem"));
        assertEquals(List.of("profit remove My Farm"), registry.suggest("profit remove "));
        assertEquals(List.of("profit remove My Farm"), registry.suggest("profit remove my"));
    }

    @Test
    void aCommandWithoutSuggestionsOffersItsFixedWords() {
        registry.add(OWNER, "find", input -> input);
        assertEquals(List.of("find clear", "find forget all", "find forget gone"), registry.suggest("find "));
        assertEquals(List.of("find forget all", "find forget gone"), registry.suggest("find for"));
    }
}
