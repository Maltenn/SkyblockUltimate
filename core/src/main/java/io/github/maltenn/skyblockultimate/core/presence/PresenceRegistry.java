package io.github.maltenn.skyblockultimate.core.presence;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.presence.PresenceActivity;
import io.github.maltenn.skyblockultimate.api.presence.PresenceStatus;
import io.github.maltenn.skyblockultimate.api.presence.RichPresence;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.LongConsumer;

/** Client-thread activity stack. No transport operation runs in the tick hook. */
public final class PresenceRegistry implements RichPresence {
    private static final Id OWNER = Id.of("core.presence");
    private static final Setting<String> APP = Setting.text("social.discord.app_id", "");
    private final ClientThread thread;
    private final Values values;
    private final Settings settings;
    private final InstantSource clock;
    private final ErrorSink errors;
    private final ConcurrentLinkedQueue<Throwable> failures = new ConcurrentLinkedQueue<>();
    private final Set<String> reported = new HashSet<>();
    private final LinkedHashSet<Entry> stack = new LinkedHashSet<>();
    private PresenceLink link = new PresenceLink(new PipeTransport(), failures::add, false);
    private String app = "", last;
    private long builtIn = DiscordApp.ID;
    private long session, closed, generation, revisions;
    private boolean opened;
    private int ticks;

    public PresenceRegistry(ClientThread thread, Values values, Settings settings, InstantSource clock, ErrorSink errors) {
        this.thread = thread;
        this.values = values;
        this.settings = settings;
        this.clock = clock;
        this.errors = errors;
    }

    /** Installs a deterministic worker for replay tests before the first handle opens. */
    @Internal
    public LongConsumer replay(DiscordTransport transport) {
        thread.check("Discord replay");
        if (opened) throw new IllegalStateException("Already running");
        builtIn = 0; // Replays supply an explicit app id and remain independent of release metadata.
        link = new PresenceLink(transport, failures::add, true);
        return now -> { while (link.step(now)) { /* drain immediate actions */ } };
    }

    @Override public Handle show(PresenceActivity activity) {
        thread.check("Discord show");
        if (stack.isEmpty()) session = sessionStartEpochSecond();
        Entry entry = new Entry();
        stack.add(entry);
        entry.set(activity);
        return entry;
    }

    @Override public long sessionStartEpochSecond() {
        long now = clock.instant().getEpochSecond();
        return stack.isEmpty() && (!opened || now - closed >= 600) ? now : session;
    }

    /** Replay diagnostics for lifecycle and redundant updates. */
    @Internal public int handles() { return stack.size(); }
    @Internal public long revisions() { return revisions; }
    @Internal public PresenceActivity current() { return stack.getLast().activity; }

    @Override public PresenceStatus status() {
        if (stack.isEmpty()) return PresenceStatus.OFF;
        if (app.isEmpty()) return PresenceStatus.NO_APP;
        PresenceStatus current = link.status();
        return current == PresenceStatus.OFF ? PresenceStatus.CONNECTING : current;
    }

    @Override public void retry() {
        thread.check("Discord retry");
        generation++;
        if (!stack.isEmpty()) refresh(true);
    }

    public void tick() {
        if (++ticks < 20) return;
        ticks = 0;
        for (Throwable error; (error = failures.poll()) != null;) errors.report(OWNER, "Discord worker", error);
        if (!stack.isEmpty()) refresh(false);
    }

    public void shutdown() { link.shutdown(); }

    private String application() {
        String id = settings.get(APP);
        if (!id.isEmpty() && id.chars().allMatch(c -> c >= '0' && c <= '9')) return id;
        return builtIn == 0 ? "" : Long.toString(builtIn);
    }

    private void refresh(boolean force) {
        String id = application();
        String next = stack.isEmpty() ? null : stack.getLast().render();
        if (force || !id.equals(app) || !java.util.Objects.equals(next, last)) {
            if (!id.equals(app)) generation++;
            app = id;
            last = next;
            link.submit(app, last, generation);
        }
    }

    private final class Entry implements Handle {
        private PresenceActivity activity;
        private Line details, state, large, small;

        @Override public void set(PresenceActivity next) {
            thread.check("Discord set");
            if (!stack.contains(this)) return;
            opened = true;
            revisions++;
            stack.addLast(this);
            activity = next;
            details = parse(next.details());
            state = parse(next.state());
            large = parse(next.largeText());
            small = parse(next.smallText());
            refresh(false);
        }

        private Line parse(String source) {
            try {
                Template template = Template.parse(source);
                Map<String, Id> ids = new HashMap<>();
                for (String name : template.names()) {
                    if (privateValue(name)) return null;
                    for (String rule : activity.hiddenValues()) {
                        if (rule.endsWith(".") ? name.startsWith(rule) : name.equals(rule)) return null;
                    }
                    ids.put(name, Id.of(name));
                }
                return new Line(template, ids);
            } catch (IllegalArgumentException error) {
                if (reported.add(error.getMessage())) errors.report(OWNER, "Discord template", error);
                return null;
            }
        }

        private String render() {
            String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
            return DiscordPayloads.activity(text(details, island), text(state, island), text(large, island),
                    text(small, island), activity.startEpochSecond(), island, activity.buttons());
        }

        @Override public void close() {
            thread.check("Discord close");
            if (!stack.remove(this)) return;
            if (stack.isEmpty()) closed = clock.instant().getEpochSecond();
            refresh(false);
        }
    }

    private record Line(Template template, Map<String, Id> ids) {}

    private static boolean privateValue(String name) {
        return name.equals("skyblock.server") || name.equals("skyblock.profile_id")
                || name.startsWith("chat") || name.startsWith("server.") || name.startsWith("world.chat")
                || name.startsWith("dungeon.team_") || name.equals("dungeon.last_leap")
                || name.startsWith("carry.") || name.startsWith("party.") || name.contains(".party") || name.contains("player")
                || name.contains("visitor") || name.contains("owner") || name.contains("plot")
                || name.startsWith("sbu.alert.") || name.equals("combat.target_name");
    }

    private String text(Line line, String island) {
        if (line == null) return "";
        for (var id : line.ids().values()) {
            if ((island.equals("garden") || island.equals("private_island"))
                    && (id.value().equals("skyblock.area") || id.value().equals("skyblock.tab.area"))) return "";
            Object value = values.get(id).orElse(null);
            if (!(value instanceof String || value instanceof Number || value instanceof Boolean
                    || value instanceof SkyblockDate || value instanceof Enum<?>)) return "";
        }
        return line.template().render(name -> values.get(line.ids().get(name)).orElse(null));
    }
}
