package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.command.PromptClicks.Choice;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Keeps the commands of the server's latest prompts and decides whether a key press may run one.
 * Only {@link #press} reaches a gateway.
 */
public final class PromptRegistry implements PromptKeys {
    /** As for the Share key: a press sooner than this was meant for whatever the card showed before. */
    static final long GLANCE_MILLIS = 400;
    /** How long the first of two presses counts. */
    static final long ARMED_MILLIS = 5_000;
    /** The feature hears a line within a tick or two of the platform. */
    static final long HEARD_MILLIS = 5_000;
    private static final int KEEP = 4;

    public enum Press {
        SENT,
        /** The card has not been on screen long enough to be read. */
        LOOK,
        /** Yes on a careful question: the next press accepts. */
        AGAIN,
        /** The gate refused, for example too soon after another command. The question stays. */
        WAIT,
        NOTHING
    }

    private record Heard(String line, List<Choice> choices, long at) {}

    private record Live(Slot slot, Question question, String yes, String no, long until) {
        boolean same(Live other) {
            return other != null && slot == other.slot && question.line().equals(other.question.line())
                    && question.careful() == other.question.careful()
                    && Objects.equals(yes, other.yes) && Objects.equals(no, other.no);
        }
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final InstantSource clock;
    private final ValuePublisher<Ready> published;
    private final Deque<Heard> heard = new ArrayDeque<>();
    private String yesKey = "", noKey = "";
    private Live live;
    private boolean visible, sending;
    private long seenSince, armedAt = Long.MIN_VALUE;
    private Ready last;

    public PromptRegistry(ClientThread thread, ErrorSink errors, InstantSource clock, ValuePublisher<Ready> published) {
        this.thread = thread;
        this.errors = errors;
        this.clock = clock;
        this.published = published;
    }

    /** A chat line that came from the server, with what its choices run. Called before the feature hears it. */
    public void received(String line, List<Choice> choices) {
        thread.check("PromptKeys.received");
        if (choices.isEmpty()) return;
        heard.addFirst(new Heard(line, List.copyOf(choices), clock.millis()));
        if (heard.size() > KEEP) heard.removeLast();
    }

    /** Another world or server: old prompts mean nothing there. */
    public void worldChanged() {
        thread.check("PromptKeys.worldChanged");
        heard.clear();
        end();
    }

    @Override
    public Handle open(Id owner, Consumer<Answer> answered) {
        thread.check("PromptKeys.open");
        return new Slot(Objects.requireNonNull(owner), Objects.requireNonNull(answered));
    }

    /** The feature whose question is live, so the platform can look for its card. */
    public Optional<Id> asking() {
        return live == null ? Optional.empty() : Optional.of(live.slot.owner);
    }

    /**
     * Once per tick.
     *
     * @param seen whether the player can see the question's card now, with no screen open
     * @param yes name of the bound Yes key, or empty
     * @param no name of the bound No key, or empty
     */
    public void tick(boolean seen, String yes, String no) {
        thread.check("PromptKeys.tick");
        // One key for both answers would be a guess, so it answers neither.
        boolean clash = yes.equals(no);
        String accept = clash ? "" : yes, decline = clash ? "" : no;
        boolean keys = !accept.equals(yesKey) || !decline.equals(noKey);
        yesKey = accept;
        noKey = decline;
        if (live == null && last == null) return;
        long now = clock.millis();
        if (seen && (!visible || keys)) seenSince = now;
        visible = seen;
        refresh(now);
    }

    private void refresh(long now) {
        if (live != null && now >= live.until) {
            live = null;
            armedAt = Long.MIN_VALUE;
        }
        String yes = live == null || live.yes == null ? "" : yesKey;
        String no = live == null || live.no == null ? "" : noKey;
        Ready next = yes.isEmpty() && no.isEmpty() ? null
                : new Ready(yes, no, live.question.careful(), !yes.isEmpty() && armed(now));
        if (Objects.equals(next, last)) return;
        last = next;
        if (next == null) published.clear();
        else published.set(next);
    }

    private boolean armed(long now) {
        return armedAt != Long.MIN_VALUE && now - armedAt < ARMED_MILLIS;
    }

    /**
     * One deliberate press of the Yes or the No key.
     *
     * @param gateway sends one command without its slash; false when it did not go out
     */
    public Press press(Answer answer, Predicate<String> gateway) {
        thread.check("PromptKeys.press");
        long now = clock.millis();
        refresh(now);
        if (live == null || last == null) return Press.NOTHING;
        String command = answer == Answer.YES ? live.yes : live.no;
        if (command == null || (answer == Answer.YES ? last.yesKey() : last.noKey()).isEmpty()) return Press.NOTHING;
        if (!visible || now - seenSince < GLANCE_MILLIS) return Press.LOOK;
        if (answer == Answer.YES && live.question.careful()) {
            if (!armed(now)) {
                armedAt = now;
                refresh(now);
                return Press.AGAIN;
            }
            if (now - armedAt < GLANCE_MILLIS) return Press.AGAIN;
        }
        sending = true;
        try {
            if (!gateway.test(command.substring(1))) return Press.WAIT;
        } finally {
            sending = false;
        }
        answered(answer);
        return Press.SENT;
    }

    /** A command that left the client by any other way, without its slash: a click in chat answers too. */
    public void left(String command) {
        if (live == null || sending) return;
        thread.check("PromptKeys.left");
        if (live.yes != null && live.yes.substring(1).equals(command)) answered(Answer.YES);
        else if (live.no != null && live.no.substring(1).equals(command)) answered(Answer.NO);
    }

    private void answered(Answer answer) {
        Slot slot = live.slot;
        // Nothing heard so far can be answered again. The server has to ask first.
        heard.clear();
        end();
        try {
            slot.answered.accept(answer);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(slot.owner, "prompt answered", e);
        }
    }

    private void end() {
        live = null;
        armedAt = Long.MIN_VALUE;
        refresh(clock.millis());
    }

    private final class Slot implements Handle {
        private final Id owner;
        private final Consumer<Answer> answered;
        private boolean closed;

        Slot(Id owner, Consumer<Answer> answered) {
            this.owner = owner;
            this.answered = answered;
        }

        @Override
        public void ask(Question question) {
            thread.check("PromptKeys.ask");
            if (closed) return;
            long now = clock.millis();
            Live next = find(question, now);
            if (next == null || !next.same(live)) {
                armedAt = Long.MIN_VALUE;
                seenSince = now;
            }
            live = next;
            refresh(now);
        }

        private Live find(Question question, long now) {
            for (Heard line : heard) {
                if (now - line.at >= HEARD_MILLIS || !line.line.equals(question.line())) continue;
                String yes = command(line, question.yes());
                String no = command(line, question.no());
                if (yes == null && no == null || Objects.equals(yes, no)) return null;
                return new Live(this, question, yes, no, now + question.lifetimeMillis());
            }
            return null;
        }

        private String command(Heard line, String label) {
            if (label.isEmpty()) return null;
            for (Choice choice : line.choices) {
                if (choice.label().equals(label)) return choice.command();
            }
            return null;
        }

        @Override
        public void clear() {
            thread.check("PromptKeys.clear");
            if (live != null && live.slot == this) end();
        }

        @Override
        public void close() {
            clear();
            closed = true;
        }
    }
}
