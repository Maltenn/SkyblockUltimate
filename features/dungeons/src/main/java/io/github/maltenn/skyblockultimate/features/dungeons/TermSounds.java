package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.Set;

@RegisterFeature(id = "dungeons.term_sounds", islands = {"dungeon"}, enabledByDefault = false)
public final class TermSounds implements Feature {
    private static final String ID = "dungeons.term_sounds";
    static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", false);
    public static final Setting<String> CLICK = Setting.text(ID + ".click", "ping");
    public static final Setting<String> DONE = Setting.text(ID + ".done", "level_up");
    public static final Setting<Long> VOLUME = Setting.wholeNumber(ID + ".volume", 100, 0, 100);
    public static final Setting<Boolean> KEEP_SERVER = Setting.toggle(ID + ".keep_server", false);
    private static final String PLING = "minecraft:block.note_block.pling";

    private TermAttempt attempt = new TermAttempt();
    private TermKind open;
    /** The last filled board of this attempt, kept while the server reopens the terminal. */
    private Menu board;
    private String self = "";
    private Subscription demand;
    private FeatureContext context;
    private InstantSource clock;
    private Sounds sounds;
    private boolean finished;
    private long quietUntil = -1;
    private long passUntil = -1;
    private long mutedAt = -1;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        sounds = context.service(Sounds.class);
        context.own(sounds.watch(Set.of(PLING)));
        context.on(SoundHeard.class, this::heard);
        context.on(MenuChanged.class, this::menu);
        context.on(MobsUpdated.class, e -> {
            if (!e.self().isEmpty()) {
                self = e.self();
                release();
            }
        });
        context.own((Subscription) this::release);
        context.on(ProfileChanged.class, e -> reset());
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SimonPatterns.PROGRESS, this::progress));
        context.own(chat.on(context.featureId(), GoldorPatterns.GATE, m -> preserve()));
        context.own(chat.on(context.featureId(), SplitCues.TERMS.cue(), m -> preserve()));
    }

    private void release() {
        if (demand != null) demand.close();
        demand = null;
    }

    private void reset() {
        release();
        attempt = new TermAttempt();
        open = null;
        board = null;
        quietUntil = passUntil = mutedAt = -1;
    }

    private void menu(MenuChanged change) {
        if (change.reset()) {
            reset();
            return;
        }
        long now = clock.millis();
        if (change.menu().isEmpty() || change.opened()) {
            open = change.menu().flatMap(TermKind::of).orElse(null);
            if (open == null) {
                attempt.close(now);
                release();
                return;
            }
            if (attempt.open(open, now)) {
                finished = false;
                board = null;
            }
            if (self.isEmpty() && demand == null) demand = context.service(Mobs.class).need();
            return;
        }
        var menu = change.menu().orElseThrow();
        if (open == null || menu.items().isEmpty()) return;
        // Hypixel closes and reopens a terminal after every click (Skyblocker ContainerSolverManager.java,
        // ColorTerminal.java), so compare with the last board of the attempt, not the last event.
        var before = board != null && board.title().equals(menu.title()) ? board : null;
        // Fewer items than before is a board still filling, or our own click lifting a pane.
        if (before != null && menu.items().size() < before.items().size()) return;
        board = menu;
        if (finished || before == null) return;
        var reaction = TermReaction.read(open, before, menu);
        if (reaction != TermReaction.SILENT) accept(reaction);
    }

    private void progress(TextMatch match) {
        String player = match.group("name");
        String action = match.group("kind");
        if (!player.equalsIgnoreCase(self) || !action.equals("activated a terminal")) {
            preserve();
        } else if (attempt.finish(self, player, action, clock.millis()).isPresent() && !finished) {
            accept(TermReaction.DONE);
        }
    }

    private void accept(TermReaction reaction) {
        quietUntil = clock.millis() + 500;
        finished = reaction == TermReaction.DONE;
        play(context, reaction);
    }

    static void play(FeatureContext context, TermReaction reaction) {
        var settings = context.service(Settings.class);
        if (!settings.get(ENABLED) || reaction == TermReaction.SILENT) return;
        double gain = settings.get(VOLUME) / 100.0;
        if (gain == 0) return;
        SoundChoice.parse(settings.get(reaction == TermReaction.DONE ? DONE : CLICK))
                .filter(choice -> choice.kind() != SoundChoice.Kind.NONE)
                .ifPresent(choice -> context.service(Alerts.class).play(new SoundChoice(
                        choice.kind(), choice.name(), gain * choice.volume(), choice.pitch())));
    }

    private void heard(SoundHeard sound) {
        // Raw signature from Odin TerminalSounds.kt. UNVERIFIED until a live F7 recording.
        if (sound.relative() || !PLING.equals(sound.id()) || sound.volume() != 8f
                || sound.pitch() != 4.047619f || context.service(Settings.class).get(KEEP_SERVER)) return;
        long now = clock.millis();
        if (now <= passUntil) {
            passUntil = -1;
        } else if (open == TermKind.MELODY) {
            // No click cue of ours takes its place there, so the server's note stays.
            return;
        } else if (open != null || now <= quietUntil) {
            sounds.quietCurrent(sound);
            mutedAt = now;
        }
    }

    /** Chat and positional audio can arrive in either order. Protect one matching team note. */
    private void preserve() {
        long now = clock.millis();
        if ((open == null && now > quietUntil) || context.service(Settings.class).get(KEEP_SERVER)) return;
        if (mutedAt >= 0 && now - mutedAt <= 100) {
            mutedAt = -1;
            context.service(Alerts.class).play(new SoundChoice(SoundChoice.Kind.GAME, PLING, 1, 2));
        } else {
            passUntil = now + 500;
        }
    }
}
