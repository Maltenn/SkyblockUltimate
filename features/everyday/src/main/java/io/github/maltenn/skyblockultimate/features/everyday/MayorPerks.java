package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;

/**
 * Which mayor perks are active, as {@code mayor.perk.<name>.active}. Slayer prices, minions, the carnival and
 * Diana features read them, so they do not depend on the mayor panel's switch.
 */
final class MayorPerks implements Feature {
    static final SharedReading<MayorPerks> READING = new SharedReading<>(MayorPerks::new);

    private Election election;
    private InstantSource clock;
    private PerkFlags flags;
    private MayorPanel.Borrowed borrowing;
    private boolean published;
    private Snapshot data;
    private String extra;

    @Override
    public void activate(FeatureContext context) {
        election = context.service(Election.class);
        clock = context.service(InstantSource.class);
        flags = new PerkFlags(context);
        borrowing = MayorPanel.BORROWED.of(context.service(Values.class));
        context.service(SkyblockState.class).menu().ifPresent(this::learn);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::learn));
        context.on(ElectionUpdated.class, event -> update());
        context.scheduler().every(20, this::update);
        update();
    }

    private void learn(Menu menu) {
        ElectionReadings.borrowed(menu).ifPresent(mayor -> {
            borrowing.learn(mayor, clock.instant());
            update();
        });
    }

    private void update() {
        Instant now = clock.instant();
        Term term = Term.at(now);
        Snapshot next = election.snapshot().filter(s -> s.year() == term.year()).orElse(null);
        String jerry = next != null && next.name().equalsIgnoreCase("Jerry") && !borrowing.over(term, now)
                ? borrowing.mayor : "";
        if (published && next == data && jerry.equals(extra)) return;
        published = true;
        data = next;
        extra = jerry;
        flags.update(next, jerry);
    }
}
