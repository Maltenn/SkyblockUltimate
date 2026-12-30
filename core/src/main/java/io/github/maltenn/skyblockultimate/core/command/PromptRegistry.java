package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.command.PromptClicks.Choice;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Keeps the commands of the server's latest prompts and decides whether a key press may run one.
 * Only {@link #press}, {@link #pick} and {@link #click} reach a gateway.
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
        /** The choices have not been on screen long enough to be read. */
        LOOK,
        /** Anything but no on a careful question: the next press of the same key picks it. */
        AGAIN,
        /** The gate refused, for example too soon after another command. The question stays. */
        WAIT,
        NOTHING
    }

    private record Heard(String line, List<Choice> choices, long at) {}

    /**
     * The question to show now.
     *
     * @param id another one for every question, also when its words are the same
     * @param can for each choice whether a key can pick it
     * @param armed the choice whose first of two presses was made, or -1
     */
    public record Asked(long id, Question question, List<Boolean> can, int armed, String yesKey, String noKey) {}

    /** @param commands what each choice runs, null for one without a command */
    private record Live(Slot slot, Question question, List<String> commands, long until, long id) {
        String yes() { return command(question.yes()); }

        String no() { return command(question.no()); }

        private String command(String label) {
            int at = label.isEmpty() ? -1 : question.choices().indexOf(label);
            return at < 0 ? null : commands.get(at);
        }

        boolean same(Live other) {
            return other != null && slot == other.slot && question.line().equals(other.question.line())
                    && question.careful() == other.question.careful()
                    && commands.equals(other.commands);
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
    private long seenSince, armedAt = Long.MIN_VALUE, asked;
    private int armed = -1;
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

    /** The feature whose question is live. */
    public Optional<Id> asking() {
        return live == null ? Optional.empty() : Optional.of(live.slot.owner);
    }

    /** The live question, for the platform to show. */
    public Optional<Asked> asked() {
        if (live == null) return Optional.empty();
        return Optional.of(new Asked(live.id, live.question, live.commands.stream().map(Objects::nonNull).toList(),
                armed(clock.millis()) ? armed : -1, live.yes() == null ? "" : yesKey, live.no() == null ? "" : noKey));
    }

    /**
     * Once per tick.
     *
     * @param seen whether the player can see the choices now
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
        String yes = live == null || live.yes() == null ? "" : yesKey;
        String no = live == null || live.no() == null ? "" : noKey;
        Ready next = yes.isEmpty() && no.isEmpty() ? null
                : new Ready(yes, no, live.question.careful(), !yes.isEmpty() && armed(now)
                && live.question.choices().indexOf(live.question.yes()) == armed);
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
        if (answer == Answer.OTHER || (answer == Answer.YES ? last.yesKey() : last.noKey()).isEmpty()) return Press.NOTHING;
        return pick(live.question.choices().indexOf(answer == Answer.YES ? live.question.yes() : live.question.no()), gateway);
    }

    /**
     * One deliberate press of the key beside a choice.
     *
     * @param gateway sends one command without its slash; false when it did not go out
     */
    public Press pick(int choice, Predicate<String> gateway) {
        return choose(choice, true, gateway);
    }

    /** A click on a choice: as a click on it in chat, it is meant. */
    public Press click(int choice, Predicate<String> gateway) {
        return choose(choice, false, gateway);
    }

    private Press choose(int choice, boolean twice, Predicate<String> gateway) {
        thread.check("PromptKeys.pick");
        long now = clock.millis();
        refresh(now);
        if (live == null || choice < 0 || choice >= live.commands.size()) return Press.NOTHING;
        String command = live.commands.get(choice);
        if (command == null) return Press.NOTHING;
        if (!visible || now - seenSince < GLANCE_MILLIS) return Press.LOOK;
        Answer answer = answer(choice);
        if (twice && answer != Answer.NO && live.question.careful()) {
            if (!armed(now) || armed != choice) {
                armedAt = now;
                armed = choice;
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
        int choice = live.commands.indexOf("/" + command);
        if (choice >= 0) answered(answer(choice));
    }

    private Answer answer(int choice) {
        String label = live.question.choices().get(choice);
        return label.equals(live.question.yes()) ? Answer.YES : label.equals(live.question.no()) ? Answer.NO : Answer.OTHER;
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
                var commands = new ArrayList<String>();
                for (String label : question.choices()) commands.add(command(line, label));
                if (commands.stream().allMatch(Objects::isNull)) return null;
                Live found = new Live(this, question, commands, now + question.lifetimeMillis(), asked + 1);
                if (found.yes() != null && found.yes().equals(found.no())) return null;
                if (found.same(live)) return new Live(this, question, commands, found.until, live.id);
                asked++;
                return found;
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
