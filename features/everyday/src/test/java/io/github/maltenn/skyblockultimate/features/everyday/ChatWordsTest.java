package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay.Line;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatWordsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.chat_words.enabled", false);
    private Instant now = Instant.ofEpochSecond(1000);
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setParty(new Party() {
            @Override public Optional<String> localName() { return Optional.of("Marcus"); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { return false; }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String player) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = game.kernel().settings();
    }

    @AfterEach
    void noErrors() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void enable() {
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
    }

    private Decision look(String line) {
        return game.services().chatDisplay().decorate(new Line(line, 0, 0));
    }

    /** What the line sounded like when it came in. */
    private List<String> hear(String line) {
        game.forgetWhatWasSaid();
        game.services().chatFilter().decide(line);
        return List.copyOf(game.alerts());
    }

    private String run(String input) {
        var reply = game.services().modCommands().run("words " + input);
        if (!reply.done()) throw new IllegalArgumentException(reply.text());
        return reply.text();
    }

    @Test
    void offByDefaultThenYourOwnNameWorksAtOnce() {
        assertTrue(hear("Party > Bob: Marcus come").isEmpty());
        assertSame(Decision.KEEP, look("Party > Bob: Marcus come"));
        enable();
        assertEquals(List.of(Inline.color(13, 19, ChatWord.COLOUR)), look("Party > Bob: marcus come").inline());
        assertEquals(1, hear("Party > Bob: marcus come").size());
        // Not your own lines, not a name or rank, not the server, not inside another word.
        for (String line : List.of("Party > [MVP+] Marcus: Marcus here", "To Bob: I am Marcus", "Guild > Marcus2: hi",
                "Marcus joined the lobby!", "[NPC] Jacob: Hello Marcus", "Party > Bob: Marcus2 left")) {
            now = now.plusSeconds(60);
            assertSame(Decision.KEEP, look(line), line);
            assertTrue(hear(line).isEmpty(), line);
        }
    }

    @Test
    void ringsOncePerCooldownAndPerLine() {
        enable();
        assertEquals(1, hear("Party > Bob: Marcus").size());
        assertEquals(0, hear("Party > Bob: Marcus!").size());
        assertFalse(look("Party > Bob: Marcus!").keeps()); // still coloured
        now = now.plusSeconds(10);
        assertEquals(1, hear("Party > Bob: Marcus").size());
        // Two words in one line make one sound.
        run("add carry");
        run("add trade");
        now = now.plusSeconds(10);
        assertEquals(1, hear("Party > Bob: Marcus carry trade").size());
        settings.set(ChatWords.SOUND, false);
        now = now.plusSeconds(60);
        assertEquals(0, hear("Party > Bob: Marcus").size());
    }

    @Test
    void aLineAFilterHidStaysSilent() {
        enable();
        game.services().chatFilter().add(io.github.maltenn.skyblockultimate.api.Id.of("test.hide"), line -> Decision.HIDE);
        assertEquals(0, hear("Party > Bob: Marcus").size());
    }

    @Test
    void longestWordWinsWithoutOverlap() {
        var book = new ChatWordBook();
        for (String word : List.of("red", "red apple", "apple pie", "!w", "a.b")) book.add(ChatWord.of(word));
        assertEquals(List.of("red apple", "red", "!w", "a.b"),
                book.find("Red Apple pie, RED !w a.b axb redder", "public", "").stream().map(h -> h.word().text()).toList());
        assertTrue(book.find("", "public", "").isEmpty());
        // An unknown own name never matches everything.
        var own = new ChatWordBook();
        own.add(ChatWord.of(ChatWord.OWN));
        assertTrue(own.find("anything", "public", "").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> book.add(ChatWord.of("RED")));
    }

    @Test
    void theEditorChangesOneField() {
        var played = new java.util.ArrayList<String>();
        var list = new ChatWordList(settings, List.of("my horn.ogg"), choice -> played.add(choice.spec()));
        assertEquals("Your name", list.entries().getFirst().name());
        assertEquals("1", list.add(Map.of("text", "carry")));
        list.set("1", "chats", "party, guild");
        list.set("1", "whole", "false");
        list.set("1", "colour", "55FF55");
        for (String pasted : List.of("#55FF55", "FF55FF55")) {
            list.set("1", "colour", pasted);
            assertEquals("55FF55", list.entries().get(1).fields().get(1).value());
        }
        list.set("1", "sound", "bell");
        list.set("1", "volume", "40");
        assertEquals(List.of("bell", "bell 0.4"), played, "what was chosen is heard");
        var word = ChatWordBook.parse(settings.get(ChatWords.WORDS)).words().get(1);
        assertEquals(new ChatWord("carry", 0x55FF55, ChatWord.chats("party guild"), false, "bell", 40, true), word);
        enable();
        assertFalse(look("Guild > Bob: carrying").keeps());
        assertTrue(look("From Bob: carrying").keeps());
        list.set("1", "sound", "file:\"my horn.ogg\"");
        assertEquals("file:\"my horn.ogg\" 0.4", played.getLast());
        list.set("1", "sound", ChatWord.SILENT);
        assertEquals(3, played.size());
        assertThrows(IllegalArgumentException.class, () -> list.set("1", "sound", "trumpet"));
        list.set("1", "on", "false");
        assertTrue(look("Guild > Bob: carrying").keeps());
        assertThrows(IllegalArgumentException.class, () -> list.set("1", "chats", "shouting"));
        assertThrows(IllegalArgumentException.class, () -> list.set("1", "text", " "));
        list.remove("0");
        assertEquals(1, list.entries().size());
        list.remove("7");
        for (String damaged : List.of("\t\t\t\t\t\t", "x\tzz\tall\t1\tping\t100\t1", "\n\n")) {
            settings.set(ChatWords.WORDS, damaged);
            assertTrue(list.entries().isEmpty());
        }
    }

    @Test
    void commands() {
        enable();
        assertEquals("You will notice carry", run("add carry"));
        assertThrows(IllegalArgumentException.class, () -> run("add carry"));
        assertTrue(run("list").contains("Your name · all\ncarry · all"));
        // There is no sound engine here, so nothing is played.
        settings.set(SoundBoard.MODE, "off");
        assertEquals("carry now plays game:minecraft:entity.cat.ambient", run("sound game:entity.cat.ambient carry"));
        assertEquals("game:minecraft:entity.cat.ambient", ChatWordBook.parse(settings.get(ChatWords.WORDS)).words().get(1).sound());
        assertTrue(new ChatWordList(settings, List.of(), _ -> {}).entries().get(1).fields().stream()
                .filter(f -> f.id().equals("sound")).findFirst().orElseThrow().options().stream()
                .anyMatch(o -> o.name().equals("Cat ambient")));
        assertEquals("Your name now plays file:\"a b.ogg\"", run("sound file:\"a b.ogg\" your name"));
        assertThrows(IllegalArgumentException.class, () -> run("sound bell"));
        assertThrows(IllegalArgumentException.class, () -> run("sound bell nothing"));
        assertEquals("Removed your name", run("remove your name"));
        assertThrows(IllegalArgumentException.class, () -> run("remove nothing"));
        assertThrows(IllegalArgumentException.class, () -> run("what"));
    }
}
