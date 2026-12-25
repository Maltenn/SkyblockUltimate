package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.time.InstantSource;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Decides whether a key press may accept an invite or repeat a command. Only {@link #press} reaches a gateway. */
public final class CommandOfferRegistry implements CommandOffers {
    /** As for the Share key: a press sooner than this was meant for whatever the card showed before. */
    static final long GLANCE_MILLIS = 400;
    private static final Pattern PLAYER = Pattern.compile("\\w{1,16}");

    /** Short forms that name nobody. A later invite or transfer would decide who a second send is about. */
    private static final Pattern NAMELESS = Pattern.compile("(?i)(?:p|party)\\s+accept\\s*|rpt\\s*");

    public enum Press {
        SENT,
        /** The card has not been on screen long enough to be read. */
        LOOK,
        /** Not allowed yet, or the gate refused. The offer stays. */
        WAIT,
        NOTHING
    }

    private record Live(Slot slot, String command, long readyAt, long until) {}

    private final ClientThread thread;
    private final ErrorSink errors;
    private final InstantSource clock;
    private final ValuePublisher<Keys> published;
    private final Map<Kind, Live> live = new EnumMap<>(Kind.class);
    private final Map<Kind, Long> seenSince = new EnumMap<>(Kind.class);
    private Keys keys;
    private Sent last;
    private boolean sending;

    public CommandOfferRegistry(ClientThread thread, ErrorSink errors, InstantSource clock, ValuePublisher<Keys> published) {
        this.thread = thread;
        this.errors = errors;
        this.clock = clock;
        this.published = published;
    }

    @Override
    public Handle open(Id owner, Kind kind, Runnable sent) {
        thread.check("CommandOffers.open");
        return new Slot(Objects.requireNonNull(owner), Objects.requireNonNull(kind), Objects.requireNonNull(sent));
    }

    @Override
    public Optional<Sent> lastSent() {
        return Optional.ofNullable(last);
    }

    /** Another server: what was refused there means nothing here. An invite still stands. */
    public void worldChanged() {
        thread.check("CommandOffers.worldChanged");
        last = null;
        end(Kind.SEND_AGAIN);
    }

    /** The feature with a live offer of this kind, so the platform can look for its card. */
    public Optional<Id> offering(Kind kind) {
        Live offer = live.get(kind);
        if (offer != null && clock.millis() >= offer.until) {
            end(kind);
            return Optional.empty();
        }
        return offer == null ? Optional.empty() : Optional.of(offer.slot.owner);
    }

    /** The bound keys, once per tick. Null while no key can work, as outside SkyBlock. */
    public void keys(Keys next) {
        if (Objects.equals(next, keys)) return;
        keys = next;
        if (next == null) published.clear();
        else published.set(next);
    }

    /** Once per tick: whether the player can see the card of this offer now, with no screen open. */
    public void seen(Kind kind, boolean visible) {
        if (!visible) seenSince.remove(kind);
        else seenSince.putIfAbsent(kind, clock.millis());
    }

    /**
     * One deliberate press.
     *
     * @param gateway sends one command without its slash; false when it did not go out
     */
    public Press press(Kind kind, Predicate<String> gateway) {
        thread.check("CommandOffers.press");
        long now = clock.millis();
        if (offering(kind).isEmpty()) return Press.NOTHING;
        Live offer = live.get(kind);
        Long seen = seenSince.get(kind);
        if (seen == null || now - seen < GLANCE_MILLIS) return Press.LOOK;
        if (now < offer.readyAt) return Press.WAIT;
        sending = true;
        try {
            if (!gateway.test(offer.command)) return Press.WAIT;
        } finally {
            sending = false;
        }
        sent(kind);
        return Press.SENT;
    }

    /** Every command that leaves the client, without its slash. */
    public void left(String command) {
        thread.check("CommandOffers.left");
        last = new Sent(command, clock.millis());
        if (sending || live.isEmpty()) return;
        for (Kind kind : Kind.values()) {
            Live offer = live.get(kind);
            if (offer != null && same(kind, offer.command, command)) sent(kind);
        }
    }

    private static boolean same(Kind kind, String offered, String command) {
        if (kind == Kind.SEND_AGAIN) return offered.equals(command);
        String text = command.toLowerCase(Locale.ROOT).strip();
        return (text.startsWith("p ") ? "party" + text.substring(1) : text).equals(offered.toLowerCase(Locale.ROOT));
    }

    private void sent(Kind kind) {
        Slot slot = live.get(kind).slot;
        end(kind);
        try {
            slot.sent.run();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(slot.owner, "command offer sent", e);
        }
    }

    private void end(Kind kind) {
        live.remove(kind);
        seenSince.remove(kind);
    }

    private final class Slot implements Handle {
        private final Id owner;
        private final Kind kind;
        private final Runnable sent;
        private boolean closed;

        Slot(Id owner, Kind kind, Runnable sent) {
            this.owner = owner;
            this.kind = kind;
            this.sent = sent;
        }

        @Override
        public boolean offer(String subject, long readyAt, long until) {
            thread.check("CommandOffers.offer");
            boolean fits = switch (kind) {
                case ACCEPT_INVITE, INVITE -> PLAYER.matcher(subject).matches();
                case SEND_AGAIN -> last != null && last.command().equals(subject)
                        && !NAMELESS.matcher(subject).matches();
            };
            if (closed || !fits || until <= clock.millis()) {
                clear();
                return false;
            }
            String command = switch (kind) {
                case ACCEPT_INVITE -> "party accept " + subject;
                case INVITE -> "party invite " + subject;
                case SEND_AGAIN -> subject;
            };
            Live before = live.get(kind);
            if (before == null || before.slot != this || !before.command.equals(command)) seenSince.remove(kind);
            live.put(kind, new Live(this, command, readyAt, until));
            return true;
        }

        @Override
        public void clear() {
            thread.check("CommandOffers.clear");
            Live offer = live.get(kind);
            if (offer != null && offer.slot == this) end(kind);
        }

        @Override
        public void close() {
            clear();
            closed = true;
        }
    }
}
