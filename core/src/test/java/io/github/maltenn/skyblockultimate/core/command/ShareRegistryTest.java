package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Channel;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Handle;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Next;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Offer;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.TickScheduler;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry.Press;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShareRegistryTest {
    private static final Id MOB = Id.of("test.mob"), FISH = Id.of("test.fish");
    private final List<String> sent = new ArrayList<>();
    private final List<String> told = new ArrayList<>();
    private final List<Id> errors = new ArrayList<>();
    private final List<Next> after = new ArrayList<>();
    private final ClientThread thread = new ClientThread();
    private Optional<PartyInfo> party = Optional.empty();
    private TickScheduler scheduler;
    private ValueRegistry values;
    private ShareRegistry shares;
    private Handle mob, fish;
    private long now = 1_000;
    private int asked;

    @BeforeEach
    void start() {
        thread.bindToCurrentThread();
        scheduler = new TickScheduler(thread, (id, during, e) -> errors.add(id));
        values = new ValueRegistry(thread);
        shares = new ShareRegistry(thread, (id, during, e) -> errors.add(id), () -> Instant.ofEpochMilli(now),
                scheduler.scopedTo(Id.of("test.share")), () -> party, () -> asked++,
                values.publish(io.github.maltenn.skyblockultimate.api.command.ShareOffers.NEXT), after::add);
        mob = shares.open(MOB, offer -> told.add(offer.key()));
        fish = shares.open(FISH, offer -> told.add(offer.key()));
        shares.setKey("G");
    }

    private static Offer offer(String key, String text) {
        return new Offer(key, "Label", Channel.PARTY, text, 60_000, true);
    }

    private Press press() {
        now += 1_000;
        return shares.press(true, sent::add);
    }

    private String shown() {
        return values.get(io.github.maltenn.skyblockultimate.api.command.ShareOffers.NEXT).map(Next::text).orElse(null);
    }

    @Test
    void onePressSendsWhatIsShownOnce() {
        assertEquals(Press.NOTHING, press());
        assertTrue(mob.set(offer("a", " x: 1, y: 2, z: 3 | Mob ")));
        assertEquals(new Next(MOB, "Label", Channel.PARTY, "x: 1, y: 2, z: 3 | Mob", "G"), shares.next().orElseThrow());
        assertEquals(Optional.of("G"), mob.key());
        assertTrue(fish.key().isEmpty());
        assertEquals(Press.SENT, press());
        assertEquals(List.of("pc x: 1, y: 2, z: 3 | Mob"), sent);
        assertEquals(List.of("a"), told);
        assertEquals(1, after.size());
        assertNull(shown());
        // The mob keeps moving and the feature keeps offering it, but it was shared.
        assertTrue(mob.set(offer("a", "x: 9, y: 2, z: 3 | Mob")));
        assertEquals(Press.NOTHING, press());
        mob.set(offer("b", "next"));
        assertEquals(Press.SENT, press());
        assertEquals(2, sent.size());
        assertEquals(0, scheduler.pending());
    }

    @Test
    void newestSubjectWinsAndUpdatesKeepTheirPlace() {
        mob.set(offer("a", "mob"));
        fish.set(offer("a", "fish"));
        mob.set(offer("a", "mob moved"));
        assertEquals("fish", shown());
        press();
        assertEquals("mob moved", shown());
        mob.set(offer("c", "third"));
        assertEquals("third", shown());
        mob.close();
        assertNull(shown());
        assertFalse(mob.set(offer("d", "closed")));
        assertEquals(List.of("pc fish"), sent);
    }

    @Test
    void endsByTimeAndByServer() {
        mob.set(offer("a", "mob"));
        fish.set(new Offer("k", "Kill time", Channel.GUILD, "killed", 2_000, false));
        shares.worldChanged();
        assertEquals("killed", shown());
        now += 1_999;
        ticks();
        assertEquals("killed", shown());
        now += 1;
        ticks();
        assertNull(shown());
        assertEquals(0, scheduler.pending());
        // Entity ids start over on a new server, a sent message does not.
        mob.set(offer("a", "mob"));
        press();
        fish.set(new Offer("k", "Kill time", Channel.GUILD, "killed", 2_000, false));
        press();
        assertEquals(List.of("pc mob", "gc killed"), sent);
        shares.worldChanged();
        fish.set(new Offer("k", "Kill time", Channel.GUILD, "killed", 2_000, false));
        assertNull(shown());
        mob.set(offer("a", "mob"));
        assertEquals("mob", shown());
    }

    private void ticks() {
        for (int i = 0; i < 10; i++) scheduler.tick();
    }

    @Test
    void anUnseenLineIsShownFirst() {
        mob.set(offer("a", "mob"));
        now += 5_000;
        assertEquals(Press.LOOK, shares.press(false, sent::add));
        assertEquals(Press.SENT, shares.press(false, sent::add));
        mob.set(offer("b", "mob"));
        now += 5_000;
        assertEquals(Press.LOOK, shares.press(false, sent::add));
        now += ShareRegistry.CONFIRM_MILLIS;
        assertEquals(Press.LOOK, shares.press(false, sent::add));
        // A newer offer that slides in under the finger is not what the player meant to send.
        now += 5_000;
        fish.set(offer("f", "fish"));
        now += ShareRegistry.GLANCE_MILLIS - 1;
        assertEquals(Press.LOOK, shares.press(true, sent::add));
        assertEquals(List.of("pc mob"), sent);
        now += 1;
        assertEquals(Press.SENT, shares.press(true, sent::add));
        assertEquals(List.of("pc mob", "pc fish"), sent);
    }

    @Test
    void anIdlePressAsksForSomethingToShow() {
        var once = new boolean[1];
        var ask = shares.whenIdle(MOB, () -> {
            mob.set(offer("here" + now, "spot " + now));
            return once[0];
        });
        assertEquals(Press.LOOK, press(), "shown first");
        assertTrue(sent.isEmpty());
        String line = shown();
        assertEquals(Press.SENT, press());
        assertEquals(List.of("pc " + line), sent);

        once[0] = true;
        assertEquals(Press.LOOK, press(), "a second after a line went away, the press may have been for that one");
        mob.clear();
        now += 5_000;
        assertEquals(Press.SENT, press(), "the player chose to send at once");
        assertEquals(2, sent.size());

        fish.set(offer("fish", "a fish"));
        now += 5_000;
        assertEquals(Press.SENT, press());
        assertEquals("pc a fish", sent.getLast(), "never asked while something waits");
        ask.close();
        now += 5_000;
        assertEquals(Press.NOTHING, press());
    }

    @Test
    void aBrokenOrEmptyAskOffersNothing() {
        shares.whenIdle(MOB, () -> { throw new IllegalStateException("broken"); });
        shares.whenIdle(FISH, () -> true);
        assertEquals(Press.NOTHING, press());
        assertEquals(List.of(MOB), errors);
        assertTrue(sent.isEmpty());
    }

    @Test
    void refusedByTheGateStays() {
        mob.set(offer("a", "mob"));
        now += 1_000;
        assertEquals(Press.WAIT, shares.press(true, command -> false));
        assertEquals("mob", shown());
        assertTrue(told.isEmpty());
        assertEquals(Press.SENT, press());
    }

    @Test
    void partyLinesNeedAPartyWhenItIsKnown() {
        mob.set(offer("a", "mob"));
        assertEquals(1, asked);
        mob.set(offer("a", "mob moved"));
        assertEquals(1, asked);
        assertEquals("mob moved", shown());
        party = Optional.of(new PartyInfo(false, List.of(), 0));
        shares.refresh();
        assertNull(shown());
        assertEquals(Press.NOTHING, press());
        fish.set(new Offer("g", "Fish", Channel.GUILD, "fish", 60_000, true));
        mob.set(offer("b", "newer but unreachable"));
        assertEquals("fish", shown());
        party = Optional.of(new PartyInfo(true, List.of(), 0));
        shares.refresh();
        assertEquals("newer but unreachable", shown());
    }

    @Test
    void onlyOnePlainLineEverLeaves() {
        for (String bad : List.of("", "  ", "a\nb", "a\rb", "§cred", "a\u2028b", "a\u0000b", "a\u007fb", "x".repeat(253))) {
            mob.set(offer("a", "good"));
            assertFalse(mob.set(offer("a", bad)), bad);
            assertNull(shown());
        }
        assertTrue(mob.set(offer("a", "/p leave")));
        press();
        // A command in the text is only ever text after the channel word.
        assertEquals(List.of("pc /p leave"), sent);
        assertTrue(mob.set(offer("b", "x".repeat(252))));
        var words = new ArrayList<String>();
        for (Channel channel : Channel.values()) {
            mob.set(new Offer(channel.id(), "Label", channel, "hi", 60_000, true));
            now += 1_000;
            shares.press(true, words::add);
            assertEquals(Optional.of(channel), Channel.of(channel.id()));
        }
        assertEquals(List.of("pc hi", "gc hi", "ac hi", "cc hi"), words);
        assertTrue(Channel.of("current").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new Offer("a", "", Channel.ALL, "", 500, true));
    }

    @Test
    void quietWithoutAKeyAndSafeWithABrokenListener() {
        shares.setKey(null);
        mob.set(offer("a", "mob"));
        assertNull(shown());
        assertEquals(0, asked);
        assertTrue(mob.key().isEmpty());
        assertEquals(Press.NOTHING, press());
        shares.setKey("H");
        assertEquals("H", shares.next().orElseThrow().key());
        mob.clear();
        var broken = shares.open(Id.of("test.broken"), offer -> { throw new IllegalStateException(); });
        broken.set(offer("z", "hi"));
        assertEquals(Press.SENT, press());
        assertEquals(List.of(Id.of("test.broken")), errors);
        assertEquals(1, after.size());
    }
}
