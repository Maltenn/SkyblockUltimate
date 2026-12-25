package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Keys;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Kind;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry.Press;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommandOfferRegistryTest {
    private final Id owner = Id.of("test.offer");
    private final ClientThread thread = new ClientThread();
    private final List<Id> errors = new ArrayList<>();
    private final List<Keys> keys = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();
    private long now = 1_000_000;
    private int told;
    private final CommandOfferRegistry offers = new CommandOfferRegistry(thread, (id, _, _) -> errors.add(id),
            () -> Instant.ofEpochMilli(now), new ValuePublisher<>() {
                @Override public void set(Keys value) { keys.add(value); }
                @Override public void clear() { keys.add(null); }
                @Override public void close() { }
            });

    CommandOfferRegistryTest() { thread.bindToCurrentThread(); }

    private Press press(Kind kind) {
        return offers.press(kind, command -> sent.add(command));
    }

    private void look(Kind kind) {
        offers.seen(kind, true);
        now += 400;
    }

    @Test void onePressAcceptsOnce() {
        var invite = offers.open(owner, Kind.ACCEPT_INVITE, () -> told++);
        assertEquals(Press.NOTHING, press(Kind.ACCEPT_INVITE));
        assertTrue(invite.offer("Steve", 0, now + 60_000));
        assertEquals(owner, offers.offering(Kind.ACCEPT_INVITE).orElseThrow());
        assertEquals(Press.LOOK, press(Kind.ACCEPT_INVITE), "not on screen");
        offers.seen(Kind.ACCEPT_INVITE, true);
        assertEquals(Press.LOOK, press(Kind.ACCEPT_INVITE), "not read yet");
        now += 400;
        assertEquals(Press.SENT, press(Kind.ACCEPT_INVITE));
        assertEquals(Press.NOTHING, press(Kind.ACCEPT_INVITE));
        assertEquals(List.of("party accept Steve"), sent);
        assertEquals(1, told);
    }

    @Test void anotherInviterHasToBeReadFirst() {
        var invite = offers.open(owner, Kind.ACCEPT_INVITE, () -> told++);
        invite.offer("Steve", 0, now + 60_000);
        look(Kind.ACCEPT_INVITE);
        invite.offer("Steve", 0, now + 60_000);
        invite.offer("Alex", 0, now + 60_000);
        offers.seen(Kind.ACCEPT_INVITE, true);
        assertEquals(Press.LOOK, press(Kind.ACCEPT_INVITE));
        now += 60_000;
        assertEquals(Press.NOTHING, press(Kind.ACCEPT_INVITE), "expired");
        assertEquals(List.of(), sent);
    }

    @Test void onlyAPlayerCanBeAccepted() {
        var invite = offers.open(owner, Kind.ACCEPT_INVITE, () -> told++);
        for (String bad : List.of("", "Steve now", "a;b", "seventeen_letters_", "§aSteve", "Steve\n")) {
            assertFalse(invite.offer(bad, 0, now + 1000), bad);
        }
        assertTrue(offers.offering(Kind.ACCEPT_INVITE).isEmpty());
    }

    @Test void typingItCountsToo() {
        var invite = offers.open(owner, Kind.ACCEPT_INVITE, () -> told++);
        invite.offer("Steve", 0, now + 60_000);
        offers.left("p list");
        assertEquals(0, told);
        offers.left("p accept steve");
        assertEquals(1, told);
        assertTrue(offers.offering(Kind.ACCEPT_INVITE).isEmpty());
    }

    @Test void onlyTheLastCommandCanGoAgain() {
        var again = offers.open(owner, Kind.SEND_AGAIN, () -> told++);
        assertFalse(again.offer("warp hub", 0, now + 1000), "nothing was sent");
        offers.left("warp hub");
        assertEquals("warp hub", offers.lastSent().orElseThrow().command());
        assertFalse(again.offer("party disband", 0, now + 1000), "a feature cannot choose the command");
        assertTrue(again.offer("warp hub", now + 2000, now + 12_000));
        look(Kind.SEND_AGAIN);
        assertEquals(Press.WAIT, press(Kind.SEND_AGAIN), "not allowed yet, and not kept for later");
        assertEquals(List.of(), sent);
        now += 2000;
        assertEquals(List.of(), sent);
        assertEquals(Press.WAIT, offers.press(Kind.SEND_AGAIN, _ -> false), "the gate refused");
        assertEquals(Press.SENT, press(Kind.SEND_AGAIN));
        assertEquals(Press.NOTHING, press(Kind.SEND_AGAIN));
        assertEquals(List.of("warp hub"), sent);
        assertEquals(1, told);
    }

    @Test void aCommandThatNamesNobodyIsNotRepeated() {
        var again = offers.open(owner, Kind.SEND_AGAIN, () -> told++);
        for (String nameless : List.of("p accept", "Party Accept ", "rpt")) {
            offers.left(nameless);
            assertFalse(again.offer(nameless, 0, now + 1000), nameless);
        }
        offers.left("p accept Steve");
        assertTrue(again.offer("p accept Steve", 0, now + 1000));
    }

    @Test void anotherServerForgetsTheCommandButNotTheInvite() {
        var again = offers.open(owner, Kind.SEND_AGAIN, () -> told++);
        var invite = offers.open(owner, Kind.ACCEPT_INVITE, () -> told++);
        offers.left("warp hub");
        again.offer("warp hub", 0, now + 1000);
        invite.offer("Steve", 0, now + 1000);
        offers.worldChanged();
        assertTrue(offers.lastSent().isEmpty());
        assertTrue(offers.offering(Kind.SEND_AGAIN).isEmpty());
        assertTrue(offers.offering(Kind.ACCEPT_INVITE).isPresent());
        invite.close();
        assertTrue(offers.offering(Kind.ACCEPT_INVITE).isEmpty());
        assertFalse(invite.offer("Steve", 0, now + 1000));
    }

    @Test void aFailingFeatureIsReported() {
        var invite = offers.open(owner, Kind.ACCEPT_INVITE, () -> { throw new IllegalStateException(); });
        invite.offer("Steve", 0, now + 1000);
        look(Kind.ACCEPT_INVITE);
        assertEquals(Press.SENT, press(Kind.ACCEPT_INVITE));
        assertEquals(List.of(owner), errors);
    }

    @Test void keysArePublishedWhenTheyChange() {
        offers.keys(new Keys("J", ""));
        offers.keys(new Keys("J", ""));
        offers.keys(null);
        assertEquals(2, keys.size());
        assertEquals(new Keys("J", ""), keys.getFirst());
        assertNull(keys.getLast());
        assertEquals("command_offer.keys", CommandOffers.KEYS.id().value());
    }
}
