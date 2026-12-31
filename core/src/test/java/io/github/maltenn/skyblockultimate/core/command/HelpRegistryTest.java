package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Call;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Contact;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Fetch;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Handle;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Next;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.TickScheduler;
import io.github.maltenn.skyblockultimate.core.command.HelpRegistry.Line;
import io.github.maltenn.skyblockultimate.core.command.HelpRegistry.Result;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HelpRegistryTest {
    private static final Id NPC = Id.of("test.npc"), SLAYER = Id.of("test.slayer");
    private static final Fetch ROSE = new Fetch("ENCHANTED_POPPY", 1);
    private static final Call MADDOX = new Call(Contact.MADDOX);
    private final List<String> sent = new ArrayList<>();
    private final List<Line> chat = new ArrayList<>();
    private final List<Next> after = new ArrayList<>();
    private TickScheduler scheduler;
    private HelpRegistry help;
    private Handle npc, slayer;
    private long now = 1_000;

    @BeforeEach
    void start() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        scheduler = new TickScheduler(thread, (id, during, e) -> fail(e));
        help = new HelpRegistry(thread, () -> Instant.ofEpochMilli(now), scheduler.scopedTo(Id.of("test.help")),
                new ValueRegistry(thread).publish(io.github.maltenn.skyblockultimate.api.command.HelpOffers.NEXT),
                chat::add, after::add);
        npc = help.open(NPC);
        slayer = help.open(SLAYER);
        help.setKey("H");
    }

    private Result press() {
        now += 1_000;
        return help.press(sent::add);
    }

    @Test
    void onePressSendsTheNewestOnce() {
        assertEquals(Result.NOTHING, press());
        assertTrue(npc.set(ROSE, "Pablo", 60_000));
        assertTrue(slayer.set(MADDOX, "", 60_000));
        assertEquals(new Next(SLAYER, "Call Maddox", "H"), help.next().orElseThrow());
        assertEquals(Optional.of("H"), slayer.key());
        assertTrue(npc.key().isEmpty());
        assertEquals(List.of(new Line(NPC, "Pablo", "Fetch 1", 1)), chat, "No line for the second");
        assertEquals(Result.SENT, press());
        assertEquals(List.of("call slayer"), sent);
        slayer.set(MADDOX, "", 60_000);
        assertEquals("Fetch 1", help.next().orElseThrow().button(), "Done stays done until cleared");
        assertEquals(Result.SENT, press());
        assertEquals(Result.NOTHING, press());
        assertEquals(List.of("call slayer", "gfs ENCHANTED_POPPY 1"), sent);
        assertEquals(2, after.size());
        assertEquals(0, scheduler.pending());
        slayer.clear();
        slayer.set(MADDOX, "", 60_000);
        assertEquals(Result.SENT, press());
    }

    @Test
    void aButtonDoesOnlyItsOwnOffer() {
        npc.set(ROSE, "Pablo", 60_000);
        npc.set(ROSE, "Pablo", 60_000);
        assertEquals(1, chat.size(), "The same errand is one line");
        int old = chat.getLast().number();
        npc.set(new Fetch("ENCHANTED_POPPY", 2), "Pablo", 60_000);
        assertEquals(Result.NOTHING, help.click(old, sent::add));
        assertEquals(Result.NOTHING, help.click(99, sent::add));
        assertEquals(Result.SENT, help.click(chat.getLast().number(), sent::add));
        assertEquals(Result.NOTHING, help.click(chat.getLast().number(), sent::add));
        assertEquals(List.of("gfs ENCHANTED_POPPY 2"), sent);
    }

    @Test
    void aPressMeantForSomethingElseDoesNothing() {
        npc.set(ROSE, "", 60_000);
        assertEquals(Result.NOTHING, help.press(sent::add), "Shown a moment ago");
        now += HelpRegistry.GLANCE_MILLIS;
        assertEquals(Result.WAIT, help.press(command -> false));
        assertTrue(help.next().isPresent(), "Not lost when the gate says wait");
        assertEquals(Result.SENT, help.press(sent::add));
    }

    @Test
    void offersExpireCloseAndRefuseStrangeItems() {
        npc.set(ROSE, "", 5_000);
        now += 5_000;
        scheduler.tick();
        assertEquals(Result.NOTHING, press());
        npc.set(ROSE, "", 5_000);
        assertTrue(help.next().isPresent());
        for (String id : List.of("rose; party list", "ROSE 64", "", "/HUB", "A\nB")) {
            assertFalse(npc.set(new Fetch(id, 1), "x", 5_000), id);
            assertTrue(help.next().isEmpty());
        }
        assertTrue(npc.set(new Fetch("INK_SACK:3", 64), "", 5_000));
        npc.close();
        assertTrue(help.next().isEmpty());
        assertFalse(npc.set(ROSE, "", 5_000));
        assertThrows(IllegalArgumentException.class, () -> slayer.set(MADDOX, "", 999));
        assertThrows(IllegalArgumentException.class, () -> new Fetch("ROSE", 0));
        assertTrue(chat.isEmpty() && sent.isEmpty());
        assertEquals(0, scheduler.pending());
    }

    @Test
    void opensOneBazaarPage() {
        assertTrue(npc.set(new HelpOffers.Bazaar("Booster Cookie"), "", 5_000));
        now += HelpRegistry.GLANCE_MILLIS;
        assertEquals(Result.SENT, help.press(sent::add));
        assertEquals(List.of("bz Booster Cookie"), sent);
        for (String name : List.of("", "Rose; hub", "Rose\nhub", "/hub")) {
            assertFalse(npc.set(new HelpOffers.Bazaar(name), "", 5_000), name);
        }
    }

    @Test
    void warpsToOneKnownPlace() {
        assertTrue(npc.set(new HelpOffers.Warp(HelpOffers.Place.STONKS), "Stonks", 5_000));
        assertEquals("Warp to Stonks", chat.getLast().button());
        assertEquals(Result.SENT, press());
        assertEquals(Result.NOTHING, press());
        assertEquals(List.of("warp stonks"), sent);
    }

    @Test
    void everyPlaceHasItsOwnWarp() {
        var warps = java.util.Arrays.stream(HelpOffers.Place.values())
                .map(place -> HelpRegistry.command(new HelpOffers.Warp(place))).toList();
        assertEquals(List.of("warp stonks", "warp forge", "warp garden", "warp dungeon_hub", "warp elizabeth", "warp hub",
                "warp home", "warp park", "warp galatea", "warp torrhus"), warps);
    }

    @Test
    void aSecondPressForAnotherErrandDoesNotWarp() {
        npc.set(new HelpOffers.Warp(HelpOffers.Place.STONKS), "", 60_000);
        slayer.set(MADDOX, "", 60_000);
        assertEquals(Result.SENT, press());
        now += HelpRegistry.GLANCE_MILLIS + 100;
        assertEquals(Result.NOTHING, help.press(sent::add));
        assertEquals(List.of("call slayer"), sent);
        now += HelpRegistry.WARP_PAUSE_MILLIS;
        assertEquals(Result.SENT, help.press(sent::add));
        assertEquals(List.of("call slayer", "warp stonks"), sent);
    }

    @Test
    void aPressMeantForTheReplacedErrandOfTheSameOwnerDoesNothing() {
        npc.set(ROSE, "", 60_000);
        now += 5_000;
        npc.set(new Fetch("ENCHANTED_POPPY", 2), "", 60_000);
        assertEquals(Result.WAIT, help.press(command -> false), "A new count is the same errand");
        npc.set(new Fetch("ENCHANTED_COAL", 64), "", 60_000);
        now += HelpRegistry.GLANCE_MILLIS - 1;
        assertEquals(Result.NOTHING, help.press(sent::add), "Meant for the poppies");
        now += 1;
        assertEquals(Result.SENT, help.press(sent::add));
        assertEquals(List.of("gfs ENCHANTED_COAL 64"), sent);
    }
}
