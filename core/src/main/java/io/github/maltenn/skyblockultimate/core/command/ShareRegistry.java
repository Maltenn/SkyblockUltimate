package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Keeps the offers and decides which one a key press may send. Only {@link #press} reaches a gateway. */
public final class ShareRegistry implements ShareOffers {
    /** Shorter than anyone reads and reacts: a press this soon was meant for whatever showed before. */
    static final long GLANCE_MILLIS = 400;
    /** A press this soon after a line went away was meant for that line. */
    static final long GONE_MILLIS = 3_000;
    static final long CONFIRM_MILLIS = 10_000;
    private static final int MAX_COMMAND = 255;

    public enum Press {
        /** The line went out and its offer is used up. */
        SENT,
        /** The player has not seen this line yet. Show it: the next press sends it. */
        LOOK,
        /** The gate refused, for example too soon after another command. The offer stays. */
        WAIT,
        NOTHING
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final InstantSource clock;
    private final Scheduler scheduler;
    private final Supplier<Optional<PartyInfo>> party;
    private final Runnable askParty;
    private final Consumer<Next> onSent;
    private final ValuePublisher<Next> published;
    private final List<Slot> slots = new ArrayList<>();
    private final List<Idle> idle = new ArrayList<>();
    private long sequence;
    private Subscription timer;
    private String keyName;
    private Next last;
    private Subject shown, confirmed;
    private long shownSince, confirmedAt, goneAt = Long.MIN_VALUE / 2;

    private record Idle(Id owner, BooleanSupplier ask) {}

    private record Subject(Slot slot, String key) {}

    /**
     * @param party the known party, empty while unknown
     * @param askParty asks Hypixel's Mod API for a fresh party, so a party line is not offered on old news
     * @param onSent told after a line went out
     */
    public ShareRegistry(ClientThread thread, ErrorSink errors, InstantSource clock, Scheduler scheduler,
            Supplier<Optional<PartyInfo>> party, Runnable askParty, ValuePublisher<Next> published,
            Consumer<Next> onSent) {
        this.thread = thread;
        this.errors = errors;
        this.clock = clock;
        this.scheduler = scheduler;
        this.party = party;
        this.askParty = askParty;
        this.published = published;
        this.onSent = onSent;
    }

    @Override
    public Handle open(Id owner, Consumer<Offer> sent) {
        thread.check("ShareOffers.open");
        var slot = new Slot(Objects.requireNonNull(owner), Objects.requireNonNull(sent));
        slots.add(slot);
        return slot;
    }

    @Override
    public Subscription whenIdle(Id owner, BooleanSupplier ask) {
        thread.check("ShareOffers.whenIdle");
        var entry = new Idle(Objects.requireNonNull(owner), Objects.requireNonNull(ask));
        idle.add(entry);
        return () -> idle.remove(entry);
    }

    /** Whether a feature now has something to offer, and the player chose to send it unseen. */
    private boolean askIdle() {
        for (Idle entry : List.copyOf(idle)) {
            boolean send = false;
            try {
                send = entry.ask.getAsBoolean();
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner, "share ask", e);
            }
            refresh();
            if (shown != null) return send && shown.slot.owner.equals(entry.owner);
        }
        return false;
    }

    /** The bound key as the player reads it, or null while a press could not send anything. */
    public void setKey(String name) {
        if (Objects.equals(name, keyName)) return;
        thread.check("ShareOffers.setKey");
        keyName = name;
        refresh();
    }

    /** Another server: points on the old one mean nothing there. */
    public void worldChanged() {
        thread.check("ShareOffers.worldChanged");
        for (Slot slot : slots) {
            if (slot.offer != null && slot.offer.thisWorld()) slot.offer = null;
            slot.used.values().removeIf(thisWorld -> thisWorld);
        }
        refresh();
    }

    /** Looks again after the party or the time changed. */
    public void refresh() {
        long now = clock.millis();
        Slot slot = current(now);
        Next next = slot == null || keyName == null ? null : slot.next(keyName);
        Subject subject = next == null ? null : new Subject(slot, slot.offer.key());
        if (!Objects.equals(subject, shown)) {
            if (subject == null) goneAt = now;
            shown = subject;
            shownSince = now;
        }
        if (!Objects.equals(next, last)) {
            last = next;
            if (next == null) published.clear();
            else published.set(next);
        }
        boolean waiting = slots.stream().anyMatch(s -> s.offer != null);
        if (waiting && timer == null) timer = scheduler.every(10, this::refresh);
        if (!waiting && timer != null) {
            timer.close();
            timer = null;
        }
    }

    public Optional<Next> next() {
        return Optional.ofNullable(last);
    }

    /**
     * One deliberate press of the Share key.
     *
     * @param seen whether the Share card is on screen
     * @param gateway sends one command without its slash; false when it did not go out
     */
    public Press press(boolean seen, Predicate<String> gateway) {
        thread.check("ShareOffers.press");
        refresh();
        long now = clock.millis();
        boolean unseen = shown == null && askIdle() && now - goneAt >= GONE_MILLIS;
        if (shown == null) return Press.NOTHING;
        boolean looked = unseen || shown.equals(confirmed) && now - confirmedAt < CONFIRM_MILLIS;
        if (!looked && (!seen || now - shownSince < GLANCE_MILLIS)) {
            confirmed = shown;
            confirmedAt = now;
            return Press.LOOK;
        }
        Slot slot = shown.slot;
        Offer offer = slot.offer;
        Next sent = last;
        if (!gateway.test(command(offer))) return Press.WAIT;
        confirmed = null;
        slot.used.put(offer.key(), offer.thisWorld());
        slot.offer = null;
        refresh();
        try {
            slot.sent.accept(offer);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            errors.report(slot.owner, "share sent", e);
        }
        onSent.accept(sent);
        return Press.SENT;
    }

    private Slot current(long now) {
        Slot best = null;
        for (Slot slot : slots) {
            if (slot.offer == null) continue;
            if (now >= slot.expires) slot.offer = null;
            else if ((best == null || slot.order > best.order) && reachable(slot.offer.channel())) best = slot;
        }
        return best;
    }

    private boolean reachable(Channel channel) {
        return channel != Channel.PARTY || party.get().map(PartyInfo::inParty).orElse(true);
    }

    private static String command(Offer offer) {
        String word = switch (offer.channel()) {
            case PARTY -> "pc";
            case GUILD -> "gc";
            case ALL -> "ac";
            case COOP -> "cc";
        };
        return word + " " + offer.text().strip();
    }

    /** One line the server takes as typed: no breaks, control characters or formatting codes. */
    private static boolean sendable(Offer offer) {
        return !offer.text().isBlank() && command(offer).length() <= MAX_COMMAND
                && offer.text().chars().noneMatch(c -> c == '§' || Character.isISOControl(c)
                        || Character.getType(c) == Character.LINE_SEPARATOR
                        || Character.getType(c) == Character.PARAGRAPH_SEPARATOR);
    }

    private final class Slot implements Handle {
        private final Id owner;
        private final Consumer<Offer> sent;
        /** Subjects already sent, and whether each was tied to its server. */
        private final Map<String, Boolean> used = new HashMap<>();
        private Offer offer;
        private String subject;
        private long order, expires;

        Slot(Id owner, Consumer<Offer> sent) {
            this.owner = owner;
            this.sent = sent;
        }

        Next next(String key) {
            return new Next(owner, offer.label(), offer.channel(), offer.text().strip(), key);
        }

        @Override
        public boolean set(Offer value) {
            thread.check("ShareOffers.set");
            if (!slots.contains(this)) return false;
            if (!sendable(value)) {
                clear();
                return false;
            }
            if (used.containsKey(value.key())) {
                clear();
                return true;
            }
            boolean fresh = offer == null || !value.key().equals(subject);
            boolean same = value.equals(offer);
            offer = value;
            subject = value.key();
            expires = clock.millis() + value.lifetimeMillis();
            if (fresh) {
                order = ++sequence;
                if (value.channel() == Channel.PARTY && keyName != null) askParty.run();
            }
            if (!same) refresh();
            return true;
        }

        @Override
        public void clear() {
            thread.check("ShareOffers.clear");
            if (offer == null) return;
            offer = null;
            refresh();
        }

        @Override
        public Optional<String> key() {
            thread.check("ShareOffers.key");
            return shown != null && shown.slot == this ? Optional.of(keyName) : Optional.empty();
        }

        @Override
        public void close() {
            clear();
            slots.remove(this);
        }
    }
}
