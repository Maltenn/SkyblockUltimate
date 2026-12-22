package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import java.util.*;

/** Local annotations on the player's existing vanilla nameplate. */
@RegisterFeature(id = "combat.player_tags", enabledByDefault = false)
public final class PlayerTags implements Feature {
    public static final Setting<String> ENTRIES = Setting.text("combat.player_tags.entries", "");
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle("combat.player_tags.highlight", true);
    public static final Setting<Boolean> LOBBY_ALERT = Setting.toggle("combat.player_tags.lobby_alert", false);
    static final ValueKey<Long> COUNT = ValueKey.of("combat.player_tags_count", Long.class);
    static final ValueKey<Long> NEARBY = ValueKey.of("combat.player_tags_nearby", Long.class);
    static final ValueKey<String> NAMES = ValueKey.of("combat.player_tags_names", String.class);
    static final Id JOIN = Id.of("combat.player_tag_lobby");

    private FeatureContext context;
    private Settings settings;
    private Mobs mobs;
    private SkyblockState state;
    private PlayerTagBook book;
    private NameTagText.Handle handle;
    private WorldShapes.Handle shapes;
    private Subscription need, watch, poll;
    private ValuePublisher<Long> count, nearby;
    private ValuePublisher<String> names;
    private List<Shape> outlines = List.of();
    private String shown = "";
    private int total, visible;
    private boolean highlight;
    private String self = "";
    private TabList last;
    private boolean baseline;
    /** Polls left before a list with only the player in it counts as complete. */
    private int alone;
    private Set<String> present = new HashSet<>();
    private Set<String> incoming = new HashSet<>();
    private final Set<String> seen = new HashSet<>();
    private final TextMemo<String> rows = new TextMemo<>(raw -> {
        var match = PlayerTagPatterns.PLAYER.compiled().matcher(raw);
        return match.matches() ? match.group("name") : "";
    });

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        state = context.service(SkyblockState.class);
        var values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        nearby = context.own(values.publish(NEARBY));
        names = context.own(values.publish(NAMES));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::release);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> resetLobby()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> resetLobby()));
        context.on(ServerChanged.class, ignored -> resetLobby());
        context.on(MobsUpdated.class, event -> {
            if (handle == null) return;
            if (!event.self().isBlank()) self = event.self();
            update();
        });
        context.on(TabWidgetChanged.class, ignored -> readTab());
        context.own(settings.onChange(ENTRIES, this::configure));
        context.own(settings.onChange(HIGHLIGHT, value -> {
            highlight = value;
            if (handle != null) update();
        }));
        context.own(settings.onChange(LOBBY_ALERT, ignored -> alerts()));
        highlight = settings.get(HIGHLIGHT);
        configure(settings.get(ENTRIES));
    }

    private void configure(String saved) {
        book = PlayerTagBook.parse(saved);
        if (book.size() != total) {
            total = book.size();
            if (total == 0) count.clear();
            else count.set((long) total);
        }
        if (total == 0) {
            release();
            publish(0, "", List.of());
            return;
        }
        if (handle == null) {
            handle = context.own(context.service(NameTagText.class).addPlayers(context.featureId(), this::rewrite));
            need = mobs.need();
            watch = mobs.watchBodies(Set.of("minecraft:player"));
            alerts();
        } else {
            handle.refresh();
        }
        update();
    }

    private void release() {
        if (poll != null) poll.close();
        poll = null;
        if (handle != null) {
            handle.close();
            handle = null;
            watch.close();
            need.close();
        }
    }

    private Optional<Edit> rewrite(PlayerTag tag) {
        var entry = book.match(tag.uuid(), tag.name());
        int room = 64 - tag.plain().length();
        if (entry == null || room < 2 || tag.spans().size() >= 16) return Optional.empty();
        String suffix = " ✦";
        if (!entry.note().isEmpty() && room >= 3) {
            String note = entry.note();
            if (note.length() > room - 2) {
                int end = room - 3;
                if (end > 0 && Character.isHighSurrogate(note.charAt(end - 1))) end--;
                note = note.substring(0, end) + "…";
            }
            suffix = "  " + note;
        }
        var spans = new ArrayList<>(tag.spans());
        spans.add(new Span(suffix, entry.rgb(), false));
        return Optional.of(Edit.text(spans));
    }

    private void update() {
        boolean changed = false;
        int n = 0;
        var joined = new StringJoiner(", ");
        var next = new ArrayList<Shape>();
        for (var body : mobs.bodies()) {
            if (!body.type().equals("minecraft:player") || !body.variant().equals("real")) continue;
            var profile = mobs.profile(body.id()).orElse(null);
            if (profile == null) continue;
            var entry = book.match(profile.uuid(), profile.name());
            if (entry == null) continue;
            changed |= book.learn(profile);
            if (n >= 30) continue;
            joined.add(profile.name());
            n++;
            if (highlight) next.add(new Shape.Outline(body.box(), 0xAA000000 | entry.rgb(), false, false));
        }
        publish(n, joined.toString(), next);
        if (changed) settings.set(ENTRIES, book.save());
    }

    private void publish(int n, String list, List<Shape> next) {
        if (!outlines.equals(next)) {
            outlines = next;
            shapes.set(next);
        }
        if (visible != n) {
            visible = n;
            if (n == 0) nearby.clear();
            else nearby.set((long) n);
        }
        if (!shown.equals(list)) {
            shown = list;
            if (list.isEmpty()) names.clear();
            else names.set(list);
        }
    }

    private void resetLobby() {
        last = state.tabList();
        baseline = false;
        alone = 0;
        seen.clear();
        present.clear();
        incoming.clear();
        rows.clear();
        publish(0, "", List.of());
    }

    private void alerts() {
        if (poll != null) poll.close();
        poll = null;
        if (handle == null || !settings.get(LOBBY_ALERT)) return;
        // Player-only changes do not post widget events. Compare snapshot identity before parsing.
        poll = context.scheduler().every(10, () -> {
            if (alone > 0 && --alone == 0) baseline = true;
            readTab();
        });
        baseline = false;
        alone = 0;
        last = null;
        readTab();
    }

    private void readTab() {
        if (poll == null) return;
        var tab = state.tabList();
        if (tab == last) return;
        last = tab;
        rows.begin(PlayerTagPatterns.PLAYER.compiled());
        incoming.clear();
        for (String row : tab.players()) {
            String name = rows.get(row);
            if (name.isEmpty()) continue;
            String key = name.toLowerCase(Locale.ROOT);
            incoming.add(key);
            if (name.equalsIgnoreCase(self)) continue;
            var entry = book.named(name);
            if (entry == null || !seen.add(key) || !baseline || present.contains(key)) continue;
            var uuid = context.service(Party.class).uuid(name);
            if (uuid.isPresent() && !entry.uuid().isEmpty() && !entry.uuid().equals(uuid.get())) continue;
            context.service(Alerts.class).chat(name + " is in your lobby", entry.note());
            context.service(Triggers.class).fire(JOIN, Map.of("name", name));
        }
        // A new lobby lists the player alone for about a second before everyone else (live recording 2026-12-14).
        if (!baseline && incoming.size() == 1 && incoming.contains(self.toLowerCase(Locale.ROOT))) {
            if (alone == 0) alone = 6;
        } else if (!incoming.isEmpty()) {
            baseline = true;
            alone = 0;
        }
        var previous = present;
        present = incoming;
        incoming = previous;
    }
}
