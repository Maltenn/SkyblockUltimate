package io.github.maltenn.skyblockultimate.platform.net;

import io.github.maltenn.skyblockultimate.platform.net.BackendClient.Kept;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** What {@code /sbu privacy} does. Each request comes from one command; deleting needs a second one. */
public final class PrivacyDesk {
    static final Duration CONFIRM_WITHIN = Duration.ofMinutes(1);

    private final BackendClient backend;
    private final Path folder;
    private final InstantSource clock;
    private final Consumer<String> say;
    private final Consumer<String> agree;
    private final Runnable switchOff;
    private boolean reminded;
    private Instant confirmUntil = Instant.MIN;

    PrivacyDesk(BackendClient backend, Path folder, InstantSource clock, Consumer<String> say, Consumer<String> agree, Runnable switchOff) {
        this.backend = backend;
        this.folder = folder;
        this.clock = clock;
        this.say = say;
        this.agree = agree;
        this.switchOff = switchOff;
    }

    public void overview() {
        say.accept("Online features: " + backend.status() + ".");
        var place = backend.place();
        if (place.isEmpty()) {
            say.accept("There is no online service yet. Nothing is sent, on or off.");
            return;
        }
        explain(place.get());
        say.accept("/sbu privacy export, delete or leaderboard on|off");
    }

    /** Switched on, but never asked: says so once a game, and nothing is sent meanwhile. */
    void remind() {
        if (backend.needsConsent()) {
            if (!reminded) {
                reminded = true;
                backend.place().ifPresent(this::explain);
            }
        } else {
            reminded = false;
        }
    }

    static List<String> terms(String place) {
        return List.of("Our server " + place + " gets your Minecraft name and account id, the account ids of players"
                        + " near you when their cosmetics are shown, and what you ask it for. It also sees your IP address.",
                "When you list a party or ask to join one, other players see your Minecraft name.",
                "Your game asks Mojang to vouch for you, as when joining a server. Your login token goes only to"
                        + " Mojang, never to us.");
    }

    private void explain(String place) {
        terms(place).forEach(say);
        if (backend.needsConsent()) {
            say.accept("Nothing is sent until you agree: /sbu privacy agree");
        }
    }

    public void agree() {
        var place = backend.place();
        if (place.isEmpty()) {
            say.accept(BackendException.Kind.NO_ADDRESS.text);
        } else if (!backend.needsConsent()) {
            say.accept("Online features: " + backend.status() + ".");
        } else {
            agree.accept(place.get());
            say.accept("Agreed. To stop, switch Online features off or type /sbu privacy delete.");
        }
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
                boolean banned = result.value().contains(Kept.BAN);
                say.accept("Your online account is deleted. Online features are off now"
                        + (banned ? "." : "; using them again makes a new account."));
                if (banned) {
                    say.accept("The block stays: the service keeps your account id for it.");
                }
                if (result.value().contains(Kept.PURCHASE)) {
                    say.accept("Your purchase of the client stays on record, so you keep it.");
                }
            } else {
                if (backend.deleting()) {
                    say.accept("Until your account is confirmed as deleted, the mod sends nothing by itself.");
                }
                say.accept("Not confirmed as deleted. " + result.failure().text);
            }
        });
    }

    public void leaderboard(Optional<Boolean> optIn) {
        backend.leaderboard(optIn, result -> say.accept(!result.ok() ? result.failure().text : result.value()
                ? "Your name may appear on leaderboards." : "Your name stays off leaderboards."));
    }
}
