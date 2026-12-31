package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Keeps the errands on offer. Only {@link #press} and {@link #click} reach a gateway, once each. */
public final class HelpRegistry implements HelpOffers {
    /** Shorter than anyone reads and reacts: a press this soon was meant for whatever was offered before. */
    static final long GLANCE_MILLIS = 400;
    /** A warp that moves up after another errand waits longer: a second press for that one must not take the player away. */
    static final long WARP_PAUSE_MILLIS = 3_000;
    private static final Pattern ITEM = Pattern.compile("[A-Z0-9_]{2,64}(?::[0-9]{1,2})?");

    private static final Pattern PRODUCT = Pattern.compile("[A-Za-z][A-Za-z0-9' -]{1,39}");

    public enum Result { SENT, WAIT, NOTHING }

    /** A chat line with its button. The number names the offer to {@link #click}. */
    public record Line(Id owner, String text, String button, int number) {}

    private final ClientThread thread;
    private final InstantSource clock;
    private final Scheduler scheduler;
    private final ValuePublisher<Next> published;
    private final Consumer<Line> chat;
    private final Consumer<Next> onSent;
    private final List<Slot> slots = new ArrayList<>();
    private String keyName;
    private int numbers;
    private Subscription timer;
    private Next last;
    private Slot shown;
    private long shownSince;
    /** When an errand went out last; negative before the first. */
    private long sentAt = -1;

    /**
     * @param chat writes a line with a button to the player's own chat
     * @param onSent told after an errand went out
     */
    public HelpRegistry(ClientThread thread, InstantSource clock, Scheduler scheduler, ValuePublisher<Next> published,
            Consumer<Line> chat, Consumer<Next> onSent) {
        this.thread = thread;
        this.clock = clock;
        this.scheduler = scheduler;
        this.published = published;
        this.chat = chat;
        this.onSent = onSent;
    }

    @Override
    public Handle open(Id owner) {
        thread.check("HelpOffers.open");
        var slot = new Slot(Objects.requireNonNull(owner));
        slots.add(slot);
        return slot;
    }

    /** The bound key as the player reads it, or null while there is none. */
    public void setKey(String name) {
        if (Objects.equals(name, keyName)) return;
        thread.check("HelpOffers.setKey");
        keyName = name;
        refresh();
    }

    public Optional<Next> next() {
        return Optional.ofNullable(last);
    }

    private void refresh() {
        long now = clock.millis();
        Slot best = null;
        boolean waiting = false;
        for (Slot slot : slots) {
            if (slot.errand != null && now >= slot.expires) slot.errand = null;
            if (slot.errand == null) continue;
            waiting = true;
            if (best == null || slot.number > best.number) best = slot;
        }
        if (best != shown) shownSince = now;
        shown = best;
        Next next = best == null ? null
                : new Next(best.owner, best.errand.button(), Objects.requireNonNullElse(keyName, ""));
        if (!Objects.equals(next, last)) {
            last = next;
            if (next == null) published.clear();
            else published.set(next);
        }
        if (waiting && timer == null) timer = scheduler.every(20, this::refresh);
        if (!waiting && timer != null) {
            timer.close();
            timer = null;
        }
    }

    /**
     * One deliberate press of the key: the newest errand.
     *
     * @param gateway sends one command without its slash; false when it did not go out
     */
    public Result press(Predicate<String> gateway) {
        thread.check("HelpOffers.press");
        refresh();
        if (shown == null || clock.millis() - shownSince < GLANCE_MILLIS) return Result.NOTHING;
        if (shown.errand instanceof Warp && sentAt >= 0 && clock.millis() - sentAt < WARP_PAUSE_MILLIS) return Result.NOTHING;
        return send(shown, gateway);
    }

    /** One click on the button of a chat line. */
    public Result click(int number, Predicate<String> gateway) {
        thread.check("HelpOffers.click");
        refresh();
        for (Slot slot : slots) {
            if (slot.errand != null && slot.number == number) return send(slot, gateway);
        }
        return Result.NOTHING;
    }

    private Result send(Slot slot, Predicate<String> gateway) {
        if (!gateway.test(command(slot.errand))) return Result.WAIT;
        var sent = new Next(slot.owner, slot.errand.button(), Objects.requireNonNullElse(keyName, ""));
        slot.done = slot.errand;
        sentAt = clock.millis();
        slot.errand = null;
        refresh();
        onSent.accept(sent);
        return Result.SENT;
    }

    static String command(Errand errand) {
        return switch (errand) {
            case Fetch fetch -> "gfs " + fetch.itemId() + " " + fetch.count();
            // Source: SkyHanni HypixelCommands.kt (bazaar).
            case Bazaar bazaar -> "bz " + bazaar.product();
            // The contact's name on the server (Skyblocker CallMaddox.java).
            case Call call -> switch (call.contact()) {
                case MADDOX -> "call slayer";
            };
            // Source: SkyHanni StonksAuctionTimer.kt.
            case Warp warp -> switch (warp.place()) {
                case STONKS -> "warp stonks";
                // Warp words of WarpCatalog.
                case FORGE -> "warp forge";
                case GARDEN -> "warp garden";
                case DUNGEON_HUB -> "warp dungeon_hub";
                case ELIZABETH -> "warp elizabeth";
                case HUB -> "warp hub";
                case HOME -> "warp home";
                case PARK -> "warp park";
                case GALATEA -> "warp galatea";
                case TORRHUS -> "warp torrhus";
            };
        };
    }

    private static boolean sendable(Errand errand) {
        return switch (errand) {
            case Fetch fetch -> fetch.count() <= 9_999_999 && ITEM.matcher(fetch.itemId()).matches();
            case Bazaar bazaar -> PRODUCT.matcher(bazaar.product()).matches();
            case Call ignored -> true;
            case Warp ignored -> true;
        };
    }

    private static boolean sameThing(Errand a, Errand b) {
        return a instanceof Fetch one && b instanceof Fetch two ? one.itemId().equals(two.itemId()) : a.equals(b);
    }

    private final class Slot implements Handle {
        private final Id owner;
        private Errand errand, done;
        private long expires;
        private int number;

        Slot(Id owner) {
            this.owner = owner;
        }

        @Override
        public boolean set(Errand value, String line, long lifetimeMillis) {
            thread.check("HelpOffers.set");
            if (lifetimeMillis < 1_000 || lifetimeMillis > 600_000) {
                throw new IllegalArgumentException("an offer lasts 1 s to 10 min, not " + lifetimeMillis + " ms");
            }
            if (!slots.contains(this)) return false;
            if (!sendable(value)) {
                clear();
                return false;
            }
            if (value.equals(done)) return true;
            boolean fresh = !value.equals(errand);
            // A press meant for the errand this one replaces must not send the new one. A new count alone is the same errand.
            if (shown == this && errand != null && !sameThing(value, errand)) shownSince = clock.millis();
            errand = value;
            done = null;
            expires = clock.millis() + lifetimeMillis;
            if (fresh) number = ++numbers;
            refresh();
            if (fresh && !line.isEmpty()) chat.accept(new Line(owner, line, value.button(), number));
            return true;
        }

        @Override
        public void clear() {
            thread.check("HelpOffers.clear");
            done = null;
            if (errand == null) return;
            errand = null;
            refresh();
        }

        @Override
        public Optional<String> key() {
            thread.check("HelpOffers.key");
            return shown == this && keyName != null ? Optional.of(keyName) : Optional.empty();
        }

        @Override
        public void close() {
            clear();
            slots.remove(this);
        }
    }
}
