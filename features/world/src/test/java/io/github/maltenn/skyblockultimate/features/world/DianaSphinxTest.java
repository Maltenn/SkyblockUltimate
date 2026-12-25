package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaSphinx.*;
import static io.github.maltenn.skyblockultimate.features.world.SphinxCard.CARD;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaSphinxTest {
    private static final String Q = "Which item rarity comes after Mythic?";
    private static final String RIGHT_LINE = "Right answer! The Sphinx is intrigued by your superior intellect.";
    private long now = 1750000000000L;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_sphinx"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        for (String name : List.of("question", "answer", "unknown", "mismatch", "result")) {
            events.put(name, new ArrayList<>());
            game.services().triggers().listen(Id.of("diana.sphinx_" + name), events.get(name)::add);
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private List<Decision> burst(String... lines) {
        var decisions = Arrays.stream(lines).map(line -> game.services().chatFilter().decide(line)).toList();
        for (String line : lines) game.accept(new Facts.Chat(GameText.of(line), false));
        game.ticks(1);
        return decisions;
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void closed() {
        assertTrue(values.get(QUESTION).isEmpty());
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(values.get(ANSWER).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void consecutiveBlocks() {
        burst("  Question  ", "", Q, " ", "A) Ruby");
        assertEquals("waiting", values.get(STATE).orElseThrow());
        assertEquals("Divine", values.get(ANSWER).orElseThrow());
        assertEquals("after_mythic", values.get(QUESTION).orElseThrow());
        var lines = burst("", "   B) Divine", "", "C) Junk", "", "Click your response to answer!");
        assertTrue(lines.get(1).decorates());
        assertEquals(5, lines.stream().filter(Decision::keeps).count());
        assertEquals("answer", values.get(STATE).orElseThrow());
        assertEquals("B) Divine", values.get(ANSWER).orElseThrow());
        assertEquals(SphinxCard.preview(), values.get(CARD).orElseThrow());
        assertEquals(List.of(Map.of("question", "after_mythic", "known", true)), events.get("question"));
        assertEquals(List.of(Map.of("question", "after_mythic", "letter", "B", "text", "Divine")), events.get("answer"));
        burst("", RIGHT_LINE, RIGHT_LINE);
        closed();
        assertEquals(1L, values.get(RIGHT).orElseThrow());
        assertTrue(values.get(WRONG).isEmpty());
        assertTrue(burst("Question", "Which of these is NOT a pet?", "C) Slime").getLast().decorates());
        burst("Wrong answer!\nmore");
        closed();
        assertEquals(1L, values.get(WRONG).orElseThrow());
        assertEquals(List.of(Map.of("right", true, "question", "after_mythic"),
                Map.of("right", false, "question", "not_a_pet")), events.get("result"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void anAnsweredQuestionGoesWhenAsked() {
        var gone = new ArrayList<List<String>>();
        game.services().chatFilter().onTakeBack(lines -> gone.add(lines));
        String[] block = {"", "Question", "", Q, "", "   A) Junk", "   B) Divine", "   C) Ruby", "", "Click your response to answer!", ""};
        burst(block);
        burst(RIGHT_LINE);
        assertEquals(List.of(), gone, "off by default");
        settings.set(TIDY, true);
        burst(RIGHT_LINE);
        burst(block);
        burst("[MVP+] Alex: A) no idea", "Alex: hi");
        now += 45_000;
        burst("Wrong answer!");
        assertEquals(1, gone.size(), "also after the round is no longer followed");
        assertEquals(Arrays.asList(block).subList(0, 10), gone.getFirst(), "without what others wrote");
        burst("Wrong answer!");
        burst(block);
        now += 91_000;
        burst("Wrong answer!");
        burst("Question", Q, "A) Junk");
        burst("Wrong answer!");
        burst(block);
        location("dynamic");
        location("hub");
        burst(RIGHT_LINE);
        assertEquals(1, gone.size());
    }

    @Test
    void missingData() {
        assertTrue(burst("Question", "New?", "A) Divine", "B) Junk", "C) Ruby").stream().allMatch(Decision::keeps));
        assertEquals("not known", values.get(CARD).orElseThrow().answer());
        assertEquals("unknown", values.get(STATE).orElseThrow());
        assertTrue(values.get(ANSWER).isEmpty());
        assertEquals(List.of(Map.of("question", "New?")), events.get("unknown"));
        assertEquals(List.of("New?"), game.hovers());
        assertTrue(burst("Question", Q, "A) Junk", "B) Ruby", "C) Slime", "C) Divine").stream().allMatch(Decision::keeps));
        assertEquals("mismatch", values.get(STATE).orElseThrow());
        assertEquals("no match", values.get(CARD).orElseThrow().answer());
        assertEquals(List.of(Map.of("question", "after_mythic", "answer", "Divine")), events.get("mismatch"));
        assertEquals(2, game.alerts().size());
        assertTrue(game.alerts().getFirst().endsWith("Sphinx: question not known"));
        assertTrue(game.alerts().getLast().endsWith("Sphinx: no option matches Divine"));
        settings.set(UNKNOWN_LINE, false);
        burst("Question", "Another?");
        assertEquals(2, game.alerts().size());
    }

    @Test
    void lifecycle() {
        location("dynamic");
        assertTrue(burst("Question", Q, "B) Divine", RIGHT_LINE).stream().allMatch(Decision::keeps));
        assertTrue(events.values().stream().allMatch(List::isEmpty));
        location("hub");
        burst("Question", Q);
        assertTrue(values.get(CARD).isPresent());
        now += 30000;
        game.ticks(20);
        closed();
        assertTrue(burst("B) Divine").getFirst().keeps());
        burst("Question", Q, "Question");
        closed();
        burst(Q);
        location("dynamic");
        closed();
        location("hub");
        assertTrue(burst("B) Divine").getFirst().keeps());
        burst("Question", Q, RIGHT_LINE, "Question", Q);
        settings.set(MARK, false);
        closed();
        assertTrue(values.get(RIGHT).isEmpty());
        assertTrue(burst("Question", Q, "B) Divine").stream().allMatch(Decision::keeps));
        closed();
        settings.set(MARK, true);
        burst("Question", Q);
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
        settings.set(Setting.toggle("world.diana_sphinx.enabled", true), false);
        game.kernel().features().refresh();
        closed();
        assertTrue(burst("B) Divine").getFirst().keeps());
    }

    @Test
    void overridesAffectDispatchOnly() {
        settings.set(LINE, true);
        settings.set(SOUND, true);
        burst("Question", Q);
        // Preserve both declared examples while moving the live answer to B.
        assertTrue(game.chat().setOverrides(Map.of(Id.of("chat.diana.sphinx.a_after_mythic"),
                "\\s*(?<letter>[ABC])\\) (?:New|(?<!C\\) )Divine)")).isEmpty());
        var lines = burst("C) Divine", "B) New");
        assertTrue(lines.getFirst().decorates());
        assertTrue(lines.getLast().keeps());
        assertEquals("B) New", values.get(ANSWER).orElseThrow());
        assertEquals("Sphinx ✔ B) New", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertTrue(game.alerts().contains("sound PING"));
    }
}
