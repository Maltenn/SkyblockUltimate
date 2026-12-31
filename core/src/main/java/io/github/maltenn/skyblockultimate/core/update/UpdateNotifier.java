package io.github.maltenn.skyblockultimate.core.update;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.api.link.Links.Link;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.ModRelease;
import io.github.maltenn.skyblockultimate.core.data.ModRelease.Channel;
import io.github.maltenn.skyblockultimate.core.update.UpdateCheck.Result;
import io.github.maltenn.skyblockultimate.core.update.UpdateCheck.State;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** Session-local release notices and command state, fed only by the existing game data service. */
public final class UpdateNotifier {
    /** Installed versions and whether this is a development client. */
    public record Environment(String modVersion, String minecraftVersion, boolean development) {}

    private static final String PREFIX = "sbu.update_check.";
    private static final Setting<String> CHANNEL = Setting.choice(PREFIX + "channel", "auto", "auto", "stable", "beta");
    private static final Setting<Boolean> CHAT = Setting.toggle(PREFIX + "chat", true);
    private static final Setting<Boolean> OTHER = Setting.toggle(PREFIX + "other_minecraft", true);
    private static final Setting<Boolean> WHATS_NEW = Setting.toggle(PREFIX + "whats_new", true);
    /** Not a choice, so not among the settings: the version that ran last, or empty on the first run. */
    private static final Setting<String> LAST_RUN = Setting.text(PREFIX + "last_run", "");
    private static final Id FOUND = Id.of("sbu.update_found");
    private static final Link RELEASES = new Link("Release page",
            URI.create("https://github.com/Maltenn/SkyblockUltimate/releases"));
    private static final Optional<Link> MODRINTH = Optional.empty();
    private static final List<Link> LINKS = MODRINTH.map(link -> List.of(RELEASES, link)).orElse(List.of(RELEASES));

    private final Supplier<GameData> data;
    private final Environment env;
    private final Optional<SemVer> running;
    private final Set<SemVer> announced = new HashSet<>();
    private final Set<SemVer> triggered = new HashSet<>();
    private Result result = Result.empty(State.NO_INFO);
    private String channel;
    private boolean active;

    private UpdateNotifier(Supplier<GameData> data, Environment env) {
        this.data = data;
        this.env = env;
        running = SemVer.tryParse(env.modVersion());
    }

    public static UpdateNotifier create(Supplier<GameData> data, Environment env) {
        return new UpdateNotifier(data, env);
    }

    public static ModuleDescriptor module(Supplier<GameData> data, Environment env) {
        return create(data, env).module();
    }

    /** @param more other features of the mod itself */
    public ModuleDescriptor module(FeatureDescriptor... more) {
        var feature = new FeatureDescriptor(Id.of("sbu.update_check"), Scope.always(), RulesRating.SAFE, true,
                () -> context -> new Activation(context).start(), () -> List.of(CHANNEL, CHAT, OTHER, WHATS_NEW));
        var all = new ArrayList<>(List.of(feature, io.github.maltenn.skyblockultimate.core.PauseReminder.feature()));
        all.addAll(List.of(more));
        return new ModuleDescriptor(Id.of("sbu"), Set.of(), all);
    }

    public Result result() {
        return result;
    }

    public String status() {
        if (!active) {
            return "the update check is off. Turn it on in /sbu settings check for updates";
        }
        String prefix = env.modVersion() + ", " + channel + ": ";
        return switch (result.state()) {
            case AVAILABLE -> {
                ModRelease latest = result.latest().orElseThrow();
                yield prefix + latest.version() + " available (released " + latest.date() + ")";
            }
            case OTHER_MINECRAFT -> {
                ModRelease latest = result.latest().orElseThrow();
                yield prefix + latest.version() + " needs Minecraft " + String.join(", ", latest.minecraft());
            }
            case UP_TO_DATE -> prefix + "up to date";
            case AHEAD -> prefix + "newer than the last release";
            case NO_INFO -> env.modVersion() + (running.isEmpty() ? ": not a released version" : ": no word about new versions yet");
        };
    }

    /** Also used on explicit command, without consuming a notification or repeating the alert. */
    public void offer(Links links) {
        result.latest().ifPresent(release -> {
            boolean other = result.state() == State.OTHER_MINECRAFT;
            String text = (result.important() ? "Important update: " : "")
                    + "Skyblock Ultimate " + release.version() + " is out"
                    + (other ? " for Minecraft " + String.join(", ", release.minecraft()) : "")
                    + " (you have " + env.modVersion() + (other ? " on " + env.minecraftVersion() : "") + ")"
                    + release.summary().map(s -> ": " + s).orElse("");
            links.offer(text, LINKS);
        });
    }

    public Optional<SemVer> running() {
        return running;
    }

    /** Every listed version, newest first. The betas only for a player who follows them or runs one. */
    public List<ModRelease> notes() {
        return data.get().releases().stream()
                .filter(r -> r.channel() == ModRelease.Channel.STABLE || "beta".equals(channel)
                        || running.filter(r.version()::equals).isPresent())
                .sorted(Comparator.comparing(ModRelease::version).reversed()).toList();
    }

    /** What this copy of the mod brought since {@code last}, newest first, without versions nobody wrote about. */
    static List<ModRelease> since(List<ModRelease> notes, SemVer last, SemVer now) {
        return notes.stream().filter(r -> r.version().compareTo(last) > 0 && r.version().compareTo(now) <= 0
                && !r.lines().isEmpty()).toList();
    }

    private final class Activation {
        private final FeatureContext context;
        private final Settings settings;
        private final Values values;
        private final ValuePublisher<String> state;
        private final ValuePublisher<String> latest;
        private final ValuePublisher<String> stream;
        private final ValuePublisher<Boolean> important;
        private GameData seen;
        private Subscription delay;
        private boolean ready;

        Activation(FeatureContext context) {
            this.context = context;
            settings = context.service(Settings.class);
            values = context.service(Values.class);
            state = publish("state", String.class);
            latest = publish("latest", String.class);
            stream = publish("channel", String.class);
            important = publish("important", Boolean.class);
            publish("running", String.class).set(env.modVersion());
        }

        private <T> ValuePublisher<T> publish(String name, Class<T> type) {
            return context.own(values.publish(ValueKey.of("sbu.update_" + name, type)));
        }

        void start() {
            active = true;
            context.own(() -> {
                active = false;
                result = Result.empty(State.NO_INFO);
            });
            context.own(settings.onChange(CHANNEL, ignored -> refresh(data.get())));
            context.own(settings.onChange(CHAT, ignored -> announce()));
            context.own(settings.onChange(OTHER, ignored -> announce()));
            context.own(values.observe(SkyblockValues.ISLAND, island -> location(island.isPresent())));
            location(values.get(SkyblockValues.ISLAND).isPresent());
            context.scheduler().every(100, () -> {
                GameData current = data.get();
                if (current != seen) {
                    refresh(current);
                }
            });
            refresh(data.get());
        }

        private void location(boolean present) {
            if (!present) {
                ready = false;
                if (delay != null) {
                    delay.close();
                    delay = null;
                }
            } else if (delay == null && !ready) {
                delay = context.scheduler().after(300, () -> {
                    ready = true;
                    delay = null;
                    whatsNew();
                    announce();
                });
            }
        }

        private void refresh(GameData current) {
            seen = current;
            if (ready) whatsNew();
            String choice = settings.get(CHANNEL);
            Channel wanted = running.map(v -> UpdateCheck.channelFor(choice, v))
                    .orElse("beta".equals(choice) ? Channel.BETA : Channel.STABLE);
            channel = wanted.name().toLowerCase(Locale.ROOT);
            result = running.map(v -> UpdateCheck.evaluate(current.releases(), v, env.minecraftVersion(), wanted))
                    .orElseGet(() -> Result.empty(State.NO_INFO));
            stream.set(channel);
            result.latest().ifPresentOrElse(r -> latest.set(r.version().toString()), latest::clear);
            boolean same = result.state() == State.AVAILABLE;
            if (same) {
                important.set(result.important());
            } else {
                important.clear();
            }
            state.set(result.state().name().toLowerCase(Locale.ROOT));
            if (!env.development()) {
                result.latest().filter(r -> triggered.add(r.version())).ifPresent(r ->
                        context.service(Triggers.class).fire(FOUND, Map.of(
                                "version", r.version().toString(), "running", env.modVersion(), "channel", channel,
                                "important", result.important(), "minecraft", String.join(", ", r.minecraft()),
                                "same_minecraft", same)));
            }
            announce();
        }

        /** One line after an update, once. Notes can be published later than the build, so it waits for them. */
        private void whatsNew() {
            if (env.development() || running.isEmpty()) return;
            SemVer now = running.get();
            var last = SemVer.tryParse(settings.get(LAST_RUN));
            if (last.isEmpty() || last.get().compareTo(now) > 0 || !settings.get(WHATS_NEW)) {
                settings.set(LAST_RUN, now.toString());
                return;
            }
            var notes = notes();
            var news = since(notes, last.get(), now);
            // A skipped version may be listed before this one is: its change must not stand for this update.
            if (news.isEmpty() || notes.stream().noneMatch(r -> r.version().equals(now))) return;
            settings.set(LAST_RUN, now.toString());
            context.service(Links.class).offer("Skyblock Ultimate is now " + now + ": " + news.getFirst().lines().getFirst()
                    + " · /sbu update notes", LINKS);
        }

        private void announce() {
            if (!ready || env.development() || !settings.get(CHAT)
                    || (result.state() == State.OTHER_MINECRAFT && !settings.get(OTHER))) {
                return;
            }
            result.latest().filter(r -> announced.add(r.version())).ifPresent(r -> {
                offer(context.service(Links.class));
                if (result.important()) {
                    context.service(Alerts.class).line("Important Skyblock Ultimate update: " + r.version(), 6);
                }
            });
        }
    }
}
