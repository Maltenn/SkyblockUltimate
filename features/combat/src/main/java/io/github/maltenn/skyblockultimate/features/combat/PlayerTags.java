package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatSenderPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import java.util.*;

/** Local annotations on the player's existing vanilla nameplate. */
@RegisterFeature(id = "combat.player_tags", enabledByDefault = false)
public final class PlayerTags implements Feature {
    public static final Setting<String> ENTRIES = Setting.text("combat.player_tags.entries", "").main();
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle("combat.player_tags.highlight", true);
    public static final Setting<Boolean> TAB = Setting.toggle("combat.player_tags.tab", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("combat.player_tags.chat", true);
    public static final Setting<Boolean> LOBBY_ALERT = Setting.toggle("combat.player_tags.lobby_alert", false);
    public static final Setting<Boolean> LEAVE_ALERT = Setting.toggle("combat.player_tags.leave_alert", false);
    public static final Setting<Boolean> PARTY = Setting.toggle("combat.player_tags.party", false);
    public static final Setting<String> PARTY_COLOUR = Setting.choice("combat.player_tags.party_colour",
            "aqua", "aqua", "green", "gold", "red", "white").onlyIf(PARTY);
    public static final ValueKey<Long> PARTY_NEARBY = ValueKey.of("combat.party_nearby", Long.class);
    private ValuePublisher<Long> partyNearby;
    private ValuePublisher<PlayerNotes> notes;
    private Set<String> members = Set.of();
    private Party party;
    private Values values;
    static final ValueKey<Long> COUNT = ValueKey.of("combat.player_tags_count", Long.class);
    static final ValueKey<Long> NEARBY = ValueKey.of("combat.player_tags_nearby", Long.class);
    static final ValueKey<String> NAMES = ValueKey.of("combat.player_tags_names", String.class);
    static final Id JOIN = Id.of("combat.player_tag_lobby");

    private FeatureContext context;
    private Settings settings;
    private Mobs mobs;
    private SkyblockState state;
    private PlayerTagBook book;
    private NameTagText.Handle handle, tab;
    private Subscription chat;
    /** What each tab row gets, kept while neither the tags nor the lobby change. */
    private final Map<String, Optional<Span>> tabMarks = new HashMap<>();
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
        values = context.service(Values.class);
        party = context.service(Party.class);
        notes = context.own(values.publish(PlayerNotes.KEY));
        partyNearby = context.own(values.publish(PARTY_NEARBY));
        count = context.own(values.publish(COUNT));
        nearby = context.own(values.publish(NEARBY));
        names = context.own(values.publish(NAMES));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::release);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            resetLobby();
            if (book != null && settings.get(PARTY)) requestParty(true);
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> resetLobby()));
        context.on(ServerChanged.class, ignored -> resetLobby());
        context.on(MobsUpdated.class, event -> {
            if (watch == null) return;
            if (!event.self().isBlank()) self = event.self();
            update();
        });
        context.on(TabWidgetChanged.class, event -> {
            readTab();
            if (event.name().equals("Party") && settings.get(PARTY)) requestParty(false);
        });
        context.on(PartyChanged.class, event -> {
            if (settings.get(PARTY)) roster(event.party());
        });
        context.own(settings.onChange(PARTY, ignored -> requestParty(true)));
        context.own(settings.onChange(PARTY_COLOUR, ignored -> {
            if (!members.isEmpty()) update();
        }));
        context.own(settings.onChange(ENTRIES, this::configure));
        context.own(settings.onChange(HIGHLIGHT, value -> {
            highlight = value;
            if (watch != null) update();
        }));
        context.own(settings.onChange(TAB, ignored -> syncMarks()));
        context.own(settings.onChange(CHAT, ignored -> syncMarks()));
        context.own(settings.onChange(LOBBY_ALERT, ignored -> alerts()));
        context.own(settings.onChange(LEAVE_ALERT, ignored -> alerts()));
        highlight = settings.get(HIGHLIGHT);
        configure(settings.get(ENTRIES));
        if (settings.get(PARTY)) requestParty(true);
    }

    private boolean partyEnabled() {
        return settings.get(PARTY) && party.available()
                && !Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon");
    }

    private void requestParty(boolean useSnapshot) {
        // A changed widget invalidates the old answer until the shared request gate delivers another.
        roster(useSnapshot ? state.party().orElse(null) : null);
        if (partyEnabled()) party.refresh();
    }

    private void roster(PartyInfo info) {
        var next = new HashSet<String>();
        if (info != null && partyEnabled()) {
            for (var member : info.others()) next.add(member.uuid());
        }
        if (members.equals(next)) return;
        members = next;
        syncBodies();
    }

    private void configure(String saved) {
        book = PlayerTagBook.parse(saved);
        if (book.size() != total) {
            total = book.size();
            if (total == 0) count.clear();
            else count.set((long) total);
        }
        if (total == 0) notes.clear();
        else notes.set(new PlayerNotes(book.byName()));
        if (total == 0) {
            releaseTags();
        } else if (handle == null) {
            handle = context.service(NameTagText.class).addPlayers(context.featureId(), this::rewrite);
            alerts();
        } else {
            handle.refresh();
        }
        syncMarks();
        syncBodies();
    }

    private void syncMarks() {
        tabMarks.clear();
        boolean rows = total > 0 && settings.get(TAB), lines = total > 0 && settings.get(CHAT);
        if (rows && tab == null) tab = context.service(NameTagText.class).addTab(context.featureId(), this::tabMark);
        else if (!rows && tab != null) {
            tab.close();
            tab = null;
        }
        if (lines && chat == null) chat = context.service(ChatFilter.class).add(context.featureId(), this::chatMark);
        else if (!lines && chat != null) {
            chat.close();
            chat = null;
        }
    }

    /** Asked while the list is drawn. */
    private Optional<Span> tabMark(String row) {
        var known = tabMarks.get(row);
        if (known != null) return known;
        if (tabMarks.size() > 400) tabMarks.clear();
        var match = PlayerTagPatterns.PLAYER.compiled().matcher(row);
        var entry = match.matches() ? listed(match.group("name")) : null;
        var mark = Optional.ofNullable(entry)
                .map(e -> new Span(e.note().isEmpty() ? "✦" : e.note(), e.rgb(), false));
        tabMarks.put(row, mark);
        return mark;
    }

    /** A tag by name, unless the name now belongs to somebody else. */
    private PlayerTagBook.Entry listed(String name) {
        var entry = book.named(name);
        if (entry == null || entry.uuid().isEmpty()) return entry;
        return party.uuid(name).filter(uuid -> !uuid.equals(entry.uuid())).isPresent() ? null : entry;
    }

    private ChatFilter.Decision chatMark(String line) {
        var match = ChatSenderPatterns.sender(line);
        if (match == null) return ChatFilter.Decision.KEEP;
        var entry = listed(match.group("name"));
        if (entry == null) return ChatFilter.Decision.KEEP;
        return ChatFilter.Decision.insert(List.of(new ChatFilter.Insert(match.end("name"),
                List.of(new ChatFilter.Span(" ✦", entry.rgb(), false)),
                entry.note().isEmpty() ? Optional.of("Your tag") : Optional.of("Your tag: " + entry.note()))));
    }

    private void syncBodies() {
        if (total == 0 && members.isEmpty()) {
            releaseBodies();
            partyNearby.clear();
            publish(0, "", List.of());
            return;
        }
        if (watch == null) {
            need = mobs.need();
            watch = mobs.watchBodies(Set.of("minecraft:player"));
        }
        update();
    }

    private void release() {
        releaseTags();
        releaseBodies();
    }

    private void releaseTags() {
        if (poll != null) poll.close();
        poll = null;
        if (handle != null) {
            handle.close();
            handle = null;
        }
        if (tab != null) tab.close();
        if (chat != null) chat.close();
        tab = null;
        chat = null;
    }

    private void releaseBodies() {
        if (watch != null) {
            watch.close();
            need.close();
            watch = null;
            need = null;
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
        if (!members.isEmpty() && !partyEnabled()) {
            roster(null);
            return;
        }
        boolean changed = false;
        int n = 0, partyCount = 0;
        int colour = members.isEmpty() ? 0 : PlayerTagColours.rgb(settings.get(PARTY_COLOUR));
        var joined = new StringJoiner(", ");
        var next = new ArrayList<Shape>();
        for (var body : mobs.bodies()) {
            if (!body.type().equals("minecraft:player") || !body.variant().equals("real")) continue;
            var profile = mobs.profile(body.id()).orElse(null);
            if (profile == null) continue;
            var entry = book.match(profile.uuid(), profile.name());
            boolean member = members.contains(profile.uuid());
            if (member) partyCount++;
            if (member || entry != null && highlight) {
                int rgb = entry == null ? colour : entry.rgb();
                if (next.size() < 30) next.add(new Shape.Outline(body.box(), 0xAA000000 | rgb, false, false));
            }
            if (entry == null) continue;
            changed |= book.learn(profile);
            if (n >= 30) continue;
            joined.add(profile.name());
            n++;
        }
        if (partyCount == 0) partyNearby.clear();
        else partyNearby.set((long) partyCount);
        publish(n, joined.toString(), next);
        if (changed) settings.set(ENTRIES, book.saveAll());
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
        tabMarks.clear();
        seen.clear();
        present.clear();
        incoming.clear();
        rows.clear();
        partyNearby.clear();
        publish(0, "", List.of());
    }

    private void alerts() {
        if (poll != null) poll.close();
        poll = null;
        if (handle == null || !settings.get(LOBBY_ALERT) && !settings.get(LEAVE_ALERT)) return;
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

    /** The player's own row is there, so the list is of this lobby and a missing name has left it. */
    private void left() {
        for (String key : present) {
            if (incoming.contains(key)) continue;
            var entry = book.named(key);
            if (entry == null || key.equalsIgnoreCase(self)) continue;
            seen.remove(key);
            context.service(Alerts.class).chat(entry.name() + " left your lobby", entry.note());
        }
    }

    /** After a warp the list can come before we know the player's own name. One name without a tag is then the player. */
    private boolean onlyYou() {
        if (incoming.size() != 1) return false;
        String name = incoming.iterator().next();
        return self.isBlank() ? book.named(name) == null : name.equalsIgnoreCase(self);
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
            if (!settings.get(LOBBY_ALERT)) continue;
            context.service(Alerts.class).chat(name + " is in your lobby", entry.note());
            context.service(Triggers.class).fire(JOIN, Map.of("name", name));
        }
        if (baseline && settings.get(LEAVE_ALERT) && incoming.contains(self.toLowerCase(Locale.ROOT))) left();
        // A new lobby lists the player alone for about a second before everyone else (live recording 2026-12-14).
        if (!baseline && onlyYou()) {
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
