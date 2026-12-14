package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReplayHarnessTest {
    private static final Id COIN_LOG = Id.of("probe.coin_log");
    private static final TextPattern COINS = TextPattern.anchored(
            "probe.coins_earned", "coins!", "You earned (?<amount>[\\d,]+) coins!", "You earned 250 coins!");

    private final List<String> log = new ArrayList<>();

    private ModuleDescriptor probeModule() {
        FeatureDescriptor coinLog = new FeatureDescriptor(COIN_LOG, Scope.islands("hub"), RulesRating.SAFE, true,
                () -> context -> {
                    log.add("activated");
                    context.own(context.service(ChatPatterns.class).on(context.featureId(), COINS,
                            match -> log.add("coins " + match.group("amount"))));
                    context.own(() -> log.add("deactivated"));
                });
        return new ModuleDescriptor(Id.of("probe"), Set.of(), List.of(coinLog));
    }

    @Test
    void replaysARecordingThroughTheRealWiring() {
        List<GameContextChanged> changes = new ArrayList<>();
        ReplayHarness harness = new ReplayHarness(probeModule());
        harness.kernel().events().subscribe(Id.of("test"), GameContextChanged.class,
                EventPriority.NORMAL, changes::add);

        harness.play(Recording.resource("/recordings/hub-visit.jsonl"));

        assertEquals(List.of("activated", "coins 250", "deactivated"), log);
        GameContext lobby = new GameContext(true, false, Optional.empty());
        assertEquals(List.of(lobby, GameContext.skyblock("hub"), lobby),
                changes.stream().map(GameContextChanged::current).toList());
        assertEquals("100/100❤", harness.session().actionBar().plain());
        assertEquals("Purse: 1,234", harness.session().scoreboard().lines().getFirst().plain());
        assertEquals(FeatureState.ENABLED, harness.kernel().features().state(COIN_LOG));
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void disconnectingLeavesEveryScope() {
        ReplayHarness harness = new ReplayHarness(probeModule());
        harness.accept(new Facts.HypixelHello("PRODUCTION"))
                .accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub"));
        assertEquals(FeatureState.ACTIVE, harness.kernel().features().state(COIN_LOG));

        harness.accept(new Facts.Connection(false));

        assertEquals(GameContext.NOWHERE, harness.session().context());
        assertEquals(FeatureState.ENABLED, harness.kernel().features().state(COIN_LOG));
    }

    @Test
    void menuContentsOnlyCountForTheOpenMenu() {
        ReplayHarness harness = new ReplayHarness();
        harness.accept(new Facts.MenuOpened(7, GameText.of("Bazaar"), 54))
                .accept(new Facts.MenuContents(6, List.of()));
        assertTrue(harness.session().menuContents().isEmpty(), "contents of another container are ignored");

        harness.accept(new Facts.MenuContents(7, List.of())).accept(new Facts.MenuClosed(7));
        assertTrue(harness.session().menu().isEmpty());
    }
}
