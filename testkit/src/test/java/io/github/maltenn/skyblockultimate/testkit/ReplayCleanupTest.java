package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReplayCleanupTest {
    private static final AcrossWarps<AtomicReference<ReplayHarness>> GAMES =
            new AcrossWarps<>(AtomicReference::new);
    private final List<WeakReference<Values>> finished = new ArrayList<>();
    private ReplayHarness shared;

    @BeforeAll
    void startSharedGame() {
        shared = new ReplayHarness();
        GAMES.of(shared.session().values()).set(shared);
    }

    @Test
    void forgetsEveryGameBuiltInOneTest() {
        rememberGame();
        rememberGame();
    }

    @Test
    @NoWarpAfter("exercise cleanup when the warp check is disabled")
    void forgetsGamesEvenWithoutAWarp() {
        rememberGame();
    }

    private void rememberGame() {
        var game = new ReplayHarness();
        Values values = game.session().values();
        // Like a tracker handle, the stored value leads back to the weak key through the game.
        GAMES.of(values).set(game);
        finished.add(new WeakReference<>(values));
    }

    @AfterAll
    void onlyTheSharedGameSurvives() {
        try {
            assertSame(shared, GAMES.of(shared.session().values()).get());
            for (int attempt = 0; attempt < 10 && !allCollected(); attempt++) {
                System.gc();
            }
            assertTrue(allCollected(), "AcrossWarps still holds a finished replay");
        } finally {
            GAMES.forget(shared.session().values());
        }
    }

    private boolean allCollected() {
        return finished.stream().allMatch(reference -> reference.refersTo(null));
    }
}
