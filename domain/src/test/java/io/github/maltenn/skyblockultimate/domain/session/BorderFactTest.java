package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.world.BorderWarning;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BorderFactTest {
    @Test void roundTrip() {
        var fact = new TimedFact(8, new Facts.Border(true, 10000, 5));
        assertEquals(fact, FactCodec.decode(FactCodec.encode(fact)));
    }

    @Test void onlyHypixelBorderUpdatesUseTheSessionClock() {
        var kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
        kernel.services().register(InstantSource.class, InstantSource.fixed(Instant.ofEpochMilli(123)));
        var session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));
        var seen = new ArrayList<BorderWarning>();
        kernel.events().subscribe(Id.of("test"), BorderWarning.class, EventPriority.NORMAL, seen::add);
        var reset = new Facts.Border(true, 10000, 5);
        var delay = new Facts.Border(false, 20, -1);
        session.accept(new Facts.Connection(true));
        session.accept(reset);
        session.accept(delay);
        assertTrue(seen.isEmpty());
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        session.accept(reset);
        session.accept(delay);
        assertEquals(List.of(new BorderWarning(true, 10000, 5, 123), new BorderWarning(false, 20, -1, 123)), seen);
    }
}
