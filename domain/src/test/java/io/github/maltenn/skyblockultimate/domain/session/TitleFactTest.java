package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.TitleShown;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TitleFactTest {
    @Test void roundTrip() {
        var fact = new TimedFact(8, new Facts.Title(GameText.of("Move!"), true));
        assertEquals(fact, FactCodec.decode(FactCodec.encode(fact)));
    }

    @Test void onlyNonBlankHypixelTitlesUseTheSessionClock() {
        var kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
        kernel.services().register(InstantSource.class, InstantSource.fixed(Instant.ofEpochMilli(123)));
        var session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));
        var seen = new ArrayList<TitleShown>();
        kernel.events().subscribe(Id.of("test"), TitleShown.class, EventPriority.NORMAL, seen::add);
        var line = new Facts.Title(new GameText("Move!", "§aMove!"), true);
        session.accept(new Facts.Connection(true));
        session.accept(line);
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        session.accept(new Facts.Title(GameText.of("  "), false));
        session.accept(line);
        assertEquals(List.of(new TitleShown("Move!", true, 123)), seen);
    }
}
