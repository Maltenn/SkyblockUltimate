package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Source;
import java.time.Instant;
import java.time.InstantSource;
import java.util.function.Consumer;

final class RabbitSequencer {
    private final InstantSource clock;
    private final Consumer<RabbitFind> emit;
    private Source pending;
    private Instant expires;
    private boolean factory;
    private Instant factoryUntil = Instant.MIN;
    private RabbitFind open;

    RabbitSequencer(InstantSource clock, Consumer<RabbitFind> emit) {
        this.clock = clock;
        this.emit = emit;
    }

    void factory(boolean active) {
        if (factory && !active) factoryUntil = clock.instant().plusSeconds(3);
        factory = active;
    }

    void context(Source source) {
        expire();
        pending = source;
        expires = clock.instant().plusSeconds(2);
    }

    void visitor(String mode) {
        if (Islands.id(mode).equals("garden")) context(Source.VISITOR);
    }

    void rabbit(String name, Rarity rarity) {
        if (open != null) finish(Outcome.UNKNOWN, 0, 0);
        Instant now = clock.instant();
        Source source = factory || !now.isAfter(factoryUntil) ? Source.FACTORY : Source.OTHER;
        if (pending != null && !now.isAfter(expires)) source = pending;
        pending = null;
        open = new RabbitFind(name, rarity, source, Outcome.UNKNOWN, 0, 0, now);
    }

    void bought(String name) {
        expire();
        if (open != null && open.name().equals(name)) {
            open = new RabbitFind(name, open.rarity(), Source.BOUGHT, Outcome.UNKNOWN, 0, 0, open.at());
        }
    }

    boolean expire() {
        if (open != null && clock.instant().isAfter(open.at().plusSeconds(3))) finish(Outcome.UNKNOWN, 0, 0);
        return open != null;
    }

    void close(Outcome outcome, long chocolate, double multiplier, String crushedName) {
        if (expire() && (crushedName == null || open.name().equals(crushedName))) {
            finish(outcome, chocolate, multiplier);
        }
    }

    private void finish(Outcome outcome, long chocolate, double multiplier) {
        RabbitFind rabbit = open;
        open = null;
        emit.accept(new RabbitFind(rabbit.name(), rabbit.rarity(), rabbit.source(), outcome,
                chocolate, multiplier, rabbit.at()));
    }
}
