package io.github.maltenn.skyblockultimate.core.custom;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** No widget or rule and no field of one may be lost, whatever happens to {@code custom.json}. */
class CustomFileTest {
    @TempDir
    Path folder;

    private final ClientThread thread = new ClientThread();
    private final List<String> problems = new ArrayList<>();
    private Path file;

    @BeforeEach
    void start() {
        thread.bindToCurrentThread();
        file = folder.resolve("custom.json");
    }

    private CustomContent content(Executor io) {
        Alerts silent = new Alerts() {
            @Override
            public void title(String text, double seconds) {
            }

            @Override
            public void chat(String text) {
            }

            @Override
            public void line(String text, double seconds) {
            }

            @Override
            public void toast(String title, String text, double seconds) {
            }

            @Override
            public void sound(Sound sound) {
            }
        };
        return new CustomContent(thread, new ValueRegistry(thread), silent, () -> Instant.EPOCH, (owner, during, error) -> fail(error),
                file, io, problems::add);
    }

    /** As the game does it at a start. */
    private CustomContent loaded() {
        var content = content(Runnable::run);
        content.load();
        return content;
    }

    private CustomContent loaded(String json) throws Exception {
        Files.writeString(file, json);
        return loaded();
    }

    private static CustomWidget widget(String id, String line) {
        return new CustomWidget(id, List.of(Template.parse(line)), Optional.empty());
    }

    private static CustomContent.Rule rule(String name, String spec) {
        return RuleSpec.parse(name, spec);
    }

    private static List<String> names(CustomContent content) {
        return content.rules().stream().map(CustomContent.Rule::name).toList();
    }

    private JsonObject saved() throws Exception {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private String beside(String name) throws Exception {
        return Files.readString(folder.resolve(name));
    }

    private static final String GOOD = "{\"version\":1,\"widgets\":[{\"id\":\"a\",\"lines\":[\"x\"]}],"
            + "\"rules\":[{\"name\":\"r\",\"chatContains\":\"x\",\"title\":\"t\"}]}";

    @Test
    void anOlderFileKeepsItsShortForm() throws Exception {
        var content = loaded(GOOD);
        assertTrue(content.rules().getFirst().enabled());
        content.putWidget(widget("b", "new"));
        content.flush();
        var was = JsonParser.parseString(GOOD).getAsJsonObject();
        assertEquals(was.get("rules"), saved().get("rules"));
        assertEquals(was.getAsJsonArray("widgets").get(0), saved().getAsJsonArray("widgets").get(0));
    }

    @Test
    void aNewerFileKeepsWhatWeDoNotKnowAlsoEmptyFields() throws Exception {
        String newer = "{\"version\":9,\"folders\":{\"a\":null,\"n\":1.50},\"widgets\":[{\"id\":\"a\",\"lines\":[\"x\"],\"theme\":null}],"
                + "\"rules\":[{\"name\":\"r\",\"chatContains\":\"x\",\"title\":\"t\",\"firework\":{\"size\":null,\"n\":12345678901234567890}},"
                + "{\"name\":\"only new\",\"chatContains\":\"x\",\"firework\":true},{\"name\":\"new start\",\"key\":\"k\",\"title\":\"t\"},null]}";
        var content = loaded(newer);
        assertEquals(3, content.unreadable());
        content.setRuleEnabled("r", false);
        content.flush();
        var want = JsonParser.parseString(newer).getAsJsonObject();
        want.getAsJsonArray("rules").get(0).getAsJsonObject().addProperty("enabled", false);
        assertEquals(want, saved());
        assertTrue(Files.readString(file).contains("1.50"));
    }

    @Test
    void aListThatBecameSomethingElseIsNotReplaced() throws Exception {
        var content = loaded("{\"widgets\":{\"a\":{\"lines\":[\"x\"]}},\"rules\":[]}");
        assertEquals(1, content.unreadable());
        content.putWidget(widget("b", "new"));
        content.putWidget(widget("c", "new"));
        content.flush();
        assertTrue(Files.readString(file).replaceAll("\\s", "").contains("[{\"a\":{\"lines\":[\"x\"]}},{\"id\":\"b\""));
        var again = loaded();
        assertEquals(2, again.widgets().size());
        assertEquals(1, again.unreadable());
    }

    @Test
    void aDamagedFileIsKeptAndTheBackupComesBack() throws Exception {
        for (String broken : List.of("", "\0\0\0\0", GOOD.substring(0, GOOD.length() / 2), "[]", GOOD.replace("\"rules\":", "\"rules\""))) {
            try (var all = Files.list(folder)) {
                for (Path old : all.toList()) Files.delete(old);
            }
            var first = loaded();
            first.putWidget(widget("a", "good"));
            first.flush();
            first.putWidget(widget("b", "newest"));
            first.flush();
            Files.writeString(file, broken);

            var content = loaded();
            assertEquals(List.of("a"), content.widgets().stream().map(CustomWidget::id).toList());
            assertEquals(broken, beside("custom.damaged.json"));
            assertFalse(content.notice().isEmpty());
            // A start without a change, and then one that saves.
            content = loaded();
            assertEquals(1, content.widgets().size());
            content.putWidget(widget("c", "after"));
            assertEquals("a", JsonParser.parseString(beside("custom.json.bak")).getAsJsonObject()
                    .getAsJsonArray("widgets").get(0).getAsJsonObject().get("id").getAsString());
            content.flush();
            assertEquals(2, loaded().widgets().size());
            // Damaged once more: the first copy stays.
            Files.writeString(file, "again {");
            loaded();
            assertEquals(broken, beside("custom.damaged.json"));
            assertEquals("again {", beside("custom.damaged-2.json"));
        }
    }

    @Test
    void aFileThatCouldNotBeOpenedIsNotReplacedByAnEmptyOne() throws Exception {
        // A folder in its place cannot be read, like a file another program holds.
        Files.createDirectory(file);
        var content = loaded();
        assertEquals(1, problems.size());
        Files.delete(file);
        Files.writeString(file, GOOD);
        content.putWidget(widget("b", "new"));
        content.flush();
        assertEquals(GOOD, beside("custom.changed.json"));
        assertEquals(1, loaded().widgets().size());
    }

    @Test
    void aFileChangedWhileTheGameRunsIsKeptBeside() throws Exception {
        var content = loaded(GOOD);
        content.setRuleEnabled("r", false);
        content.flush();
        String byHand = Files.readString(file).replace("\"x\"", "\"by hand\"");
        Files.writeString(file, byHand);
        content.flush();
        assertEquals(byHand, Files.readString(file), "nothing to save, nothing written");
        content.setRuleEnabled("r", true);
        content.flush();
        assertEquals(byHand, beside("custom.changed.json"));
        assertEquals(1, problems.size());
        content.setRuleEnabled("r", false);
        content.flush();
        assertFalse(Files.exists(folder.resolve("custom.changed-2.json")), "our own file is no change");
        Files.delete(file);
        content.setRuleEnabled("r", true);
        content.flush();
        assertEquals(1, loaded().rules().size());
    }

    @Test
    void commentsAndAFieldTwiceAreKeptInACopyBeforeTheFirstSave() throws Exception {
        for (String odd : List.of(GOOD.replace("\"rules\"", "/* mine */ \"rules\""), GOOD.replace("\"rules\"", "\"rules\":[1],\"rules\""))) {
            Files.deleteIfExists(folder.resolve("custom.changed.json"));
            var content = loaded(odd);
            assertFalse(Files.exists(folder.resolve("custom.changed.json")));
            content.setRuleEnabled("r", false);
            content.flush();
            assertEquals(odd, beside("custom.changed.json"));
        }
    }

    @Test
    void aSaveThatFailsIsTriedAgainWithoutAnotherChange() throws Exception {
        // The first write needs a folder where a file stands.
        file = folder.resolve("config/custom.json");
        Files.createFile(folder.resolve("config"));
        var content = content(Runnable::run);
        content.putWidget(widget("a", "kept"));
        for (int i = 0; i < CustomContent.SAVE_DELAY_TICKS + 3 * 600; i++) content.tick();
        assertEquals(1, problems.size(), "said once: " + problems);
        assertEquals("Could not save yet, trying again", content.notice());
        Files.delete(folder.resolve("config"));
        for (int i = 0; i < CustomContent.RETRY_TICKS; i++) content.tick();
        assertEquals("", content.notice());
        assertEquals(1, loaded().widgets().size());
    }

    @Test
    void aDiskThatIsFullLeavesTheFileAsItWas() throws Exception {
        var content = loaded(GOOD);
        // The new content cannot be written beside the file.
        Path temp = Files.createDirectory(folder.resolve("custom.json.tmp"));
        content.putWidget(widget("b", "new"));
        content.flush();
        assertEquals(GOOD, Files.readString(file));
        content.putWidget(widget("c", "newer"));
        content.flush();
        assertEquals(1, problems.size());
        Files.delete(temp);
        content.flush();
        assertEquals(3, loaded().widgets().size());
        assertFalse(Files.exists(folder.resolve("custom.changed.json")));
    }

    @Test
    void quittingWritesBothEditsOfTheLastSecondAndAnOlderSaveComesTooLate() {
        var queue = new ArrayDeque<Runnable>();
        var content = content(queue::add);
        content.putWidget(widget("a", "one"));
        for (int i = 0; i < CustomContent.SAVE_DELAY_TICKS; i++) content.tick();
        assertEquals(1, queue.size());
        content.putWidget(widget("a", "two"));
        content.tick();
        content.putWidget(widget("b", "three"));
        content.flush();
        queue.forEach(Runnable::run);
        assertEquals(List.of("two", "three"), loaded().widgets().stream().map(w -> w.lines().getFirst().source()).toList());
    }

    @Test
    void aCrashBetweenWritingAndRenamingCostsNothing() throws Exception {
        var content = loaded(GOOD);
        // The new content stands complete or half in the temporary file, the backup is already made.
        for (String half : List.of("{\"widg", GOOD.replace("\"x\"", "\"later\""))) {
            Files.writeString(folder.resolve("custom.json.tmp"), half);
            Files.copy(file, folder.resolve("custom.json.bak"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            content = loaded();
            assertEquals("x", content.widgets().getFirst().lines().getFirst().source());
        }
        content.putWidget(widget("b", "new"));
        content.flush();
        assertEquals(2, loaded().widgets().size());
    }

    @Test
    void anotherStartOrSoundLeavesNoFieldThatWouldWinWhenItIsReadAgain() throws Exception {
        var content = loaded("{\"rules\":[{\"name\":\"r\",\"chatContains\":\"x\",\"chatMatches\":\"old\",\"title\":\"t\","
                + "\"sound\":\"PING\",\"sound_choice\":\"game:block.bell.use\"}]}");
        content.putRule(rule("r", "trigger auction.sold do title t"));
        content.flush();
        var again = loaded().rules().getFirst();
        assertEquals("auction.sold", again.when().trigger().orElseThrow().value());
        assertTrue(again.soundChoice().isEmpty(), again.describe());
    }

    @Test
    void twoWithOneNameBothStayAndARenamedOneIsTheOneThatCounts() throws Exception {
        String two = "{\"rules\":[{\"name\":\"b\",\"chatContains\":\"b\",\"title\":\"t\"},{\"name\":\"a\",\"chatContains\":\"first\",\"title\":\"t\"},"
                + "{\"name\":\"a\",\"chatContains\":\"second\",\"title\":\"t\"}]}";
        var content = loaded(two);
        assertEquals("second", content.rules().get(1).when().chatContains().orElseThrow());
        content.putRule("a", rule("c", "chat second do title t"));
        content.putRule("b", rule("a", "chat b do title t"));
        content.flush();
        assertEquals(3, saved().getAsJsonArray("rules").size());
        var again = loaded();
        assertEquals(List.of("a", "c"), names(again));
        assertEquals("b", again.rules().getFirst().when().chatContains().orElseThrow());
    }

    @Test
    void moreThanTheMostStaysAndCanBeEdited() throws Exception {
        var root = new JsonObject();
        for (String list : List.of("widgets", "rules")) {
            var all = new JsonArray();
            for (int i = 0; i < 1_000; i++) {
                all.add(JsonParser.parseString(list.equals("rules") ? "{\"name\":\"r" + i + "\",\"chatContains\":\"x\",\"title\":\"" + "t".repeat(500) + "\"}"
                        : "{\"id\":\"w" + i + "\",\"lines\":[\"x\"]}"));
            }
            root.add(list, all);
        }
        var content = loaded(root.toString());
        assertThrows(IllegalArgumentException.class, () -> content.putWidget(widget("more", "x")));
        content.putWidget(widget("w5", "y"));
        content.flush();
        var again = loaded();
        assertEquals(1_000, again.widgets().size());
        assertEquals(1_000, again.rules().size());
        assertEquals("y", again.widgets().get(5).lines().getFirst().source());
        assertTrue(problems.isEmpty(), problems.toString());
    }
}
