package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Answer;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Handle;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Question;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Ready;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.command.PromptClicks.Choice;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry.Press;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PromptRegistryTest {
    private static final Id OWNER = Id.of("test.prompt");
    private static final String LINE = "Hunt? [YES] - [NO]";
    private final List<String> sent = new ArrayList<>();
    private final List<Answer> told = new ArrayList<>();
    private final List<Id> errors = new ArrayList<>();
    private final ClientThread thread = new ClientThread();
    private ValueRegistry values;
    private PromptRegistry prompts;
    private Handle handle;
    private long now = 1_000;

    @BeforeEach
    void start() {
        thread.bindToCurrentThread();
        values = new ValueRegistry(thread);
        prompts = new PromptRegistry(thread, (id, during, e) -> errors.add(id), () -> Instant.ofEpochMilli(now),
                values.publish(PromptKeys.READY));
        handle = prompts.open(OWNER, told::add);
        tick(true);
    }

    private void tick(boolean seen) {
        prompts.tick(seen, "Y", "N");
    }

    private void hear(String id) {
        prompts.received(LINE, List.of(new Choice("YES", "/chatprompt " + id + " YES"),
                new Choice("NO", "/chatprompt " + id + " NO")));
    }

    private void ask(boolean careful) {
        handle.ask(new Question(LINE, "YES", "NO", careful, 30_000));
        tick(true);
    }

    private Press press(Answer answer) {
        return prompts.press(answer, sent::add);
    }

    private Ready ready() {
        return values.get(PromptKeys.READY).orElse(null);
    }

    @Test
    void onePressRunsTheServersCommandOnce() {
        assertEquals(Press.NOTHING, press(Answer.YES));
        hear("a");
        assertNull(ready());
        ask(false);
        assertEquals(new Ready("Y", "N", false, false), ready());
        assertEquals(Optional.of(OWNER), prompts.asking());
        now += PromptRegistry.GLANCE_MILLIS - 1;
        assertEquals(Press.LOOK, press(Answer.YES));
        now++;
        assertEquals(Press.SENT, press(Answer.YES));
        assertEquals(List.of("chatprompt a YES"), sent);
        assertEquals(List.of(Answer.YES), told);
        assertNull(ready());
        assertEquals(Press.NOTHING, press(Answer.YES));
        assertEquals(Press.NOTHING, press(Answer.NO));
        // The same line cannot be answered again until the server sends it again.
        ask(false);
        assertNull(ready());
        hear("b");
        ask(false);
        now += 1_000;
        assertEquals(Press.SENT, press(Answer.NO));
        assertEquals(List.of("chatprompt a YES", "chatprompt b NO"), sent);
    }

    @Test
    void theCardMustHaveBeenInView() {
        hear("a");
        ask(false);
        tick(false);
        now += 10_000;
        assertEquals(Press.LOOK, press(Answer.YES));
        tick(true);
        assertEquals(Press.LOOK, press(Answer.YES));
        now += PromptRegistry.GLANCE_MILLIS;
        // A new question under the finger is not what the player answered.
        hear("b");
        handle.clear();
        ask(false);
        assertEquals(Press.LOOK, press(Answer.YES));
        now += PromptRegistry.GLANCE_MILLIS - 1;
        // The same question said again keeps its time on screen, new commands under it do not.
        hear("b");
        ask(false);
        now++;
        assertEquals(Press.WAIT, prompts.press(Answer.YES, command -> false));
        hear("c");
        ask(false);
        assertEquals(Press.LOOK, press(Answer.YES));
        assertEquals(List.of(), sent);
    }

    @Test
    void carefulYesTakesTwoPressesAndNoTakesOne() {
        hear("a");
        ask(true);
        now += 1_000;
        assertEquals(Press.AGAIN, press(Answer.YES));
        assertEquals(new Ready("Y", "N", true, true), ready());
        now += PromptRegistry.GLANCE_MILLIS - 1;
        assertEquals(Press.AGAIN, press(Answer.YES));
        now += PromptRegistry.ARMED_MILLIS;
        tick(true);
        assertEquals(new Ready("Y", "N", true, false), ready());
        assertEquals(Press.AGAIN, press(Answer.YES));
        now += PromptRegistry.GLANCE_MILLIS;
        assertEquals(Press.SENT, press(Answer.YES));
        hear("b");
        ask(true);
        now += 1_000;
        assertEquals(Press.AGAIN, press(Answer.YES));
        // The first press never carries over to another question.
        hear("c");
        ask(true);
        now += 1_000;
        assertEquals(Press.AGAIN, press(Answer.YES));
        assertEquals(Press.SENT, press(Answer.NO));
        assertEquals(List.of("chatprompt a YES", "chatprompt c NO"), sent);
    }

    @Test
    void endsWithTimeWorldAndFeature() {
        hear("a");
        ask(false);
        now += 30_000;
        tick(true);
        assertNull(ready());
        assertEquals(Press.NOTHING, press(Answer.YES));
        hear("b");
        ask(false);
        prompts.worldChanged();
        assertNull(ready());
        ask(false);
        assertNull(ready());
        hear("c");
        now += PromptRegistry.HEARD_MILLIS;
        ask(false);
        assertNull(ready());
        hear("d");
        ask(false);
        handle.close();
        assertNull(ready());
        ask(false);
        assertNull(ready());
        assertEquals(List.of(), sent);
    }

    @Test
    void onlyChoicesWithTheirOwnCommandGetAKey() {
        prompts.received(LINE, List.of(new Choice("YES", "/cb a")));
        ask(false);
        assertEquals(new Ready("Y", "", false, false), ready());
        now += 1_000;
        assertEquals(Press.NOTHING, press(Answer.NO));
        prompts.received(LINE, List.of(new Choice("YES", "/cb a"), new Choice("NO", "/cb a")));
        ask(false);
        assertNull(ready());
        prompts.received("other", List.of(new Choice("YES", "/cb a")));
        prompts.received(LINE, List.of());
        ask(false);
        assertNull(ready());
    }

    @Test
    void unboundAndSharedKeysDoNothing() {
        hear("a");
        ask(false);
        now += 1_000;
        prompts.tick(true, "", "");
        assertNull(ready());
        assertEquals(Press.NOTHING, press(Answer.YES));
        prompts.tick(true, "Y", "Y");
        assertNull(ready());
        prompts.tick(true, "", "N");
        assertEquals(new Ready("", "N", false, false), ready());
        // The key name is new on the card, so it has to be seen first too.
        assertEquals(Press.LOOK, press(Answer.NO));
        assertEquals(Press.NOTHING, press(Answer.YES));
    }

    @Test
    void aClickInChatAnswersToo() {
        hear("a");
        ask(false);
        prompts.left("warp hub");
        assertEquals(List.of(), told);
        prompts.left("chatprompt a NO");
        assertEquals(List.of(Answer.NO), told);
        assertNull(ready());
        hear("b");
        ask(false);
        now += 1_000;
        assertEquals(Press.SENT, prompts.press(Answer.YES, command -> {
            prompts.left(command);
            return true;
        }));
        assertEquals(List.of(Answer.NO, Answer.YES), told);
        handle = prompts.open(OWNER, answer -> { throw new IllegalStateException(); });
        hear("c");
        ask(false);
        prompts.left("chatprompt c YES");
        assertEquals(List.of(OWNER), errors);
    }

    @Test
    void anyChoiceCanBePickedByItsNumber() {
        String line = "Select an option: [Forest] [Caves] [Nowhere]";
        prompts.received(line, List.of(new Choice("Forest", "/chatprompt a 1"), new Choice("Caves", "/chatprompt a 2")));
        handle.ask(new Question(line, "Guide", "Where to?", List.of("Forest", "Caves", "Nowhere"), "", "", true, true, 30_000));
        tick(true);
        var asked = prompts.asked().orElseThrow();
        assertEquals(List.of(true, true, false), asked.can());
        assertNull(ready(), "neither yes nor no");
        assertEquals(Press.LOOK, prompts.pick(0, sent::add), "too soon to have been read");
        now += 1_000;
        assertEquals(Press.NOTHING, prompts.pick(2, sent::add), "the server gave it no command");
        assertEquals(Press.NOTHING, prompts.pick(3, sent::add));
        assertEquals(Press.AGAIN, prompts.pick(0, sent::add));
        assertEquals(0, prompts.asked().orElseThrow().armed());
        now += 1_000;
        assertEquals(Press.AGAIN, prompts.pick(1, sent::add), "another answer starts anew");
        assertEquals(List.of(), sent);
        assertEquals(Press.SENT, prompts.click(0, sent::add), "a click is meant");
        assertEquals(List.of("chatprompt a 1"), sent);
        assertEquals(List.of(Answer.OTHER), told);
        assertEquals(Optional.empty(), prompts.asked());
        assertEquals(Press.NOTHING, prompts.click(0, sent::add));
    }
}
