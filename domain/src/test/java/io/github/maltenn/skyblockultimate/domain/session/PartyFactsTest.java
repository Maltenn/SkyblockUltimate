package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PartyFactsTest {
    @Test void readerOnlyReplayWithoutStandardServices() {
        var kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
        var session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        session.accept(new Facts.PartyInfo(false, List.of()));
        var answer = kernel.services().get(SkyblockState.class).party().orElseThrow();
        assertFalse(answer.inParty());
        assertEquals(0, answer.atMillis());
    }

    @Test void roundTripAndConnectionLifetime() {
        var fact = new Facts.PartyInfo(true, List.of(
                new Facts.PartyInfo.Member("00000000-0000-0000-0000-000000000001", "LEADER", true),
                new Facts.PartyInfo.Member("00000000-0000-0000-0000-000000000002", "MODERATOR", false)));
        var timed = new TimedFact(3, fact);
        assertTrue(FactCodec.encode(timed).contains("party_info"));
        assertEquals(timed, FactCodec.decode(FactCodec.encode(timed)));
        var kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
        kernel.services().register(InstantSource.class, InstantSource.fixed(Instant.ofEpochMilli(123)));
        var session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));
        var state = kernel.services().get(SkyblockState.class);
        var events = new ArrayList<PartyChanged>();
        kernel.events().subscribe(Id.of("test"), PartyChanged.class, EventPriority.NORMAL, events::add);
        session.accept(fact);
        assertTrue(state.party().isEmpty());
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        session.accept(fact);
        var party = state.party().orElseThrow();
        assertEquals(123, party.atMillis());
        assertTrue(party.leader().orElseThrow().self());
        assertEquals(PartyRole.MODERATOR, party.others().getFirst().role());
        session.accept(new Facts.Connection(false));
        assertTrue(state.party().isEmpty());
        assertEquals(List.of(new PartyChanged(party)), events);
    }
}
