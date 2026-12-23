package io.github.maltenn.skyblockultimate.platform.net;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Optional;
import java.util.function.Consumer;

/** What {@code /sbu privacy} does. Each request comes from one command; deleting needs a second one. */
public final class PrivacyDesk {
    static final Duration CONFIRM_WITHIN = Duration.ofMinutes(1);

    private final BackendClient backend;
    private final Path folder;
    private final InstantSource clock;
    private final Consumer<String> say;
    private final Runnable switchOff;
    private Instant confirmUntil = Instant.MIN;

    PrivacyDesk(BackendClient backend, Path folder, InstantSource clock, Consumer<String> say, Runnable switchOff) {
        this.backend = backend;
        this.folder = folder;
        this.clock = clock;
        this.say = say;
        this.switchOff = switchOff;
    }

    public void overview() {
        say.accept("Online features: " + backend.status() + ". Signing in is like joining a server: your game asks"
                + " Mojang to vouch for you. Your login token goes only to Mojang, never to us.");
        say.accept("/sbu privacy export, delete or leaderboard on|off");
    }

    public void export() {
        backend.export(folder, result -> say.accept(result.ok()
                ? "Saved everything the online service keeps about you: " + result.value() : result.failure().text));
    }

    /** Only asks. */
    public void delete() {
        confirmUntil = clock.instant().plus(CONFIRM_WITHIN);
        say.accept("This deletes your online account and everything tied to it, for good."
                + " To go on, type /sbu privacy delete confirm within a minute.");
    }

    public void confirmDelete() {
        boolean asked = clock.instant().isBefore(confirmUntil);
        confirmUntil = Instant.MIN;
        if (!asked) {
            say.accept("Nothing deleted. Type /sbu privacy delete first.");
            return;
        }
        backend.delete(result -> {
            if (result.ok()) {
                // Left on, the next request would sign in and make a new account.
                switchOff.run();
                say.accept("Your online account is deleted. Online features are off now;"
                        + " using them again makes a new account.");
            } else {
                say.accept("Not confirmed as deleted. " + result.failure().text);
            }
        });
    }

    public void leaderboard(Optional<Boolean> optIn) {
        backend.leaderboard(optIn, result -> say.accept(!result.ok() ? result.failure().text : result.value()
                ? "Your name may appear on leaderboards." : "Your name stays off leaderboards."));
    }
}
