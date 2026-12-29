package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

@RegisterFeature(id = "everyday.party")
public final class PartyPanel implements Feature {
    public static final Setting<Boolean> LOOTSHARE = Setting.toggle("everyday.party.lootshare", true);
    public static final Setting<Double> RADIUS = Setting.number("everyday.party.radius", 30, 5, 64);
    public static final Setting<Boolean> SHOW_SELF = Setting.toggle("everyday.party.show_self", false);
    public static final Setting<Boolean> IN_DUNGEONS = Setting.toggle("everyday.party.in_dungeons", false);
    public static final Setting<Long> MAX_ROWS = Setting.wholeNumber("everyday.party.max_rows", 8, 1, 20);
    public static final Setting<Boolean> RANGE_ALERT = Setting.toggle("everyday.party.range_alert", false);

    /** Let the platform catalogue feature evidence without a dependency on domain. */
    public static void registerPatterns(BiConsumer<String, TextPattern> observed, Consumer<TextPattern> unverified) {
        observed.accept("SkyHanni PartyApi.kt (you.joined), SBO PartyFinderManager.kt",
                PartyPatterns.YOU_JOINED);
        observed.accept("SkyHanni PartyApi.kt (others.joined), SBO PartyFinderManager.kt",
                PartyPatterns.MEMBER_JOINED);
        observed.accept("SkyHanni PartyApi.kt (others.inparty)",
                PartyPatterns.PARTYING_WITH);
        observed.accept("SkyHanni PartyApi.kt (dungeonfinder.join, kuudrafinder.join)",
                PartyPatterns.FINDER_JOINED);
        observed.accept("SBO HypixelPartyFinder.kt (queued), Odin PartyUtils.kt (dungeon finder)",
                PartyPatterns.FINDER_QUEUED);
        observed.accept("SBO HypixelPartyFinder.kt (de-listed)",
                PartyPatterns.FINDER_DELISTED);
        observed.accept("SkyHanni PartyApi.kt (others.left, others.kicked, others.disconnect), SBO PartyFinderManager.kt",
                PartyPatterns.MEMBER_LEFT);
        observed.accept("SkyHanni PartyApi.kt (others.offline), SBO PartyFinderManager.kt",
                PartyPatterns.MEMBER_OFFLINE);
        observed.accept("Odin PartyUtils.kt (leaderDisconnected), noammaddons PartyUtils.kt (memberDisconnected), Skysoft ChatTabMessageRouter.kt",
                PartyPatterns.DISCONNECTED);
        observed.accept("Odin PartyUtils.kt (leaderRejoined), noammaddons PartyUtils.kt (rejoined), Skysoft ChatTabMessageRouter.kt",
                PartyPatterns.REJOINED);
        observed.accept("SkyHanni PartyApi.kt (others.transfer.leave, others.transfer.voluntary), SBO PartyFinderManager.kt",
                PartyPatterns.TRANSFERRED);
        observed.accept("SBO PartyFinderManager.kt (leaderChangeRegexes)",
                PartyPatterns.LEADER_PROMOTED);
        observed.accept("Skysoft ChatTabMessageRouter.kt (party moderator promotions and demotions)",
                PartyPatterns.ROLE_CHANGED);
        observed.accept("SkyHanni PartyApi.kt (members.start)",
                PartyPatterns.LIST_HEADER);
        observed.accept("SkyHanni PartyApi.kt (members.list.withkind)",
                PartyPatterns.LIST_ROW);
        observed.accept("SkyHanni PartyApi.kt (cleanPlayerName over others.inparty and members.list)",
                PartyPatterns.NAME_IN_LIST);
        PartyInvitePatterns.register(observed);
    }

    private ValuePublisher<Boolean> inParty;
    private ValuePublisher<Long> size;
    private ValuePublisher<String> leader;
    private ValuePublisher<Boolean> youLead;
    private ValuePublisher<String> role;
    private ValuePublisher<String> members;
    private ValuePublisher<String> source;
    private ValuePublisher<Long> inRange;
    private ValuePublisher<Long> outOfRange;
    private ValuePublisher<Long> away;
    private ValuePublisher<Long> farthest;
    private ValuePublisher<Boolean> allInRange;
    private ValuePublisher<Long> needsHelp;
    private ValuePublisher<PartyCard.View> view;
    private PartyCard.View lastView;
    private PartyBook book;
    private Party party;
    private PlayerPosition player;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private static final AcrossWarps<AtomicReference<PartyBook>> LAST = new AcrossWarps<>(AtomicReference::new);
    private final PartyRange range = new PartyRange();
    private final PartyNeeds needs = new PartyNeeds();
    private final Map<String, Long> warned = new HashMap<>();
    private boolean all;
    private int tabSize = -1;
    private Long mismatch;
    private boolean mismatchRequested;

    @Override public void activate(FeatureContext context) {
        party = context.service(Party.class);
        player = context.service(PlayerPosition.class);
        var state = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        var last = LAST.of(values);
        book = new PartyBook(last.get());
        last.set(book);
        inParty = context.own(values.publish(ValueKey.of("party.in_party", Boolean.class)));
        size = context.own(values.publish(ValueKey.of("party.size", Long.class)));
        leader = context.own(values.publish(ValueKey.of("party.leader", String.class)));
        youLead = context.own(values.publish(ValueKey.of("party.you_lead", Boolean.class)));
        role = context.own(values.publish(ValueKey.of("party.role", String.class)));
        members = context.own(values.publish(ValueKey.of("party.members", String.class)));
        source = context.own(values.publish(ValueKey.of("party.source", String.class)));
        inRange = context.own(values.publish(ValueKey.of("party.in_range", Long.class)));
        outOfRange = context.own(values.publish(ValueKey.of("party.out_of_range", Long.class)));
        away = context.own(values.publish(ValueKey.of("party.away", Long.class)));
        farthest = context.own(values.publish(ValueKey.of("party.farthest", Long.class)));
        allInRange = context.own(values.publish(ValueKey.of("party.all_in_range", Boolean.class)));
        needsHelp = context.own(values.publish(PartyCard.NEEDS));
        view = context.own(values.publish(PartyCard.VIEW));
        context.own(context.service(Hud.class).add(PartyCard.widget()));
        state.party().ifPresentOrElse(info -> book.packet(info, party::name), party::refresh);
        context.on(PartyChanged.class, e -> update(book.packet(e.party(), party::name)));
        var chat = context.service(ChatPatterns.class);
        for (var pattern : PartyPatterns.ALL) {
            if (pattern != PartyPatterns.NAME_IN_LIST) context.own(chat.on(context.featureId(), pattern, this::line));
        }
        context.own(chat.on(context.featureId(), ChatChannelPatterns.GONE, m -> {
            String text = m.text();
            String reason = text.startsWith("You left") ? "left" : text.startsWith("You have been") ? "kicked"
                    : text.startsWith("You are") ? "not_in_party" : "disbanded";
            update(book.ended(reason));
            party.refresh();
        }));
        readTab(state.tabList().widget("Party"));
        context.on(TabWidgetChanged.class, e -> {
            if (e.name().equalsIgnoreCase("Party")) readTab(e.widget());
        });
        context.own(values.observe(SkyblockValues.SERVER, ignored -> resetRange()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> resetRange()));
        context.own(settings.onChange(LOOTSHARE, ignored -> resetRange()));
        context.own(settings.onChange(RADIUS, ignored -> resetRange()));
        context.own(settings.onChange(SHOW_SELF, ignored -> publish()));
        context.own(settings.onChange(IN_DUNGEONS, ignored -> publish()));
        context.own(settings.onChange(MAX_ROWS, ignored -> publish()));
        context.scheduler().every(10, () -> {
            checkSize();
            if (book.size() > 0) publish();
            else if (!party.available()) source.set("chat");
        });
        publish();
    }

    private void readTab(Optional<TabWidget> widget) {
        int count = widget.map(w -> ChatChannelPatterns.SIZE.compiled().matcher(w.header()))
                .filter(m -> m.matches()).map(m -> Integer.parseInt(m.group("count"))).orElse(-1);
        if (count != tabSize) {
            mismatch = null;
            mismatchRequested = false;
            tabSize = count;
        }
        checkSize();
    }

    private void checkSize() {
        if (tabSize < 0 || tabSize == book.size()) {
            mismatch = null;
            mismatchRequested = false;
        } else if (mismatchRequested) return;
        else if (mismatch == null) mismatch = clock.millis();
        else if (clock.millis() - mismatch > 3000) {
            mismatchRequested = true;
            mismatch = null;
            party.refresh();
        }
    }

    private List<String> names(TextMatch match) {
        var matcher = PartyPatterns.NAME_IN_LIST.compiled().matcher(match.group("names"));
        var result = new ArrayList<String>();
        while (matcher.find()) result.add(matcher.group("player"));
        return result;
    }

    private void line(TextMatch m) {
        if (m.pattern() == PartyPatterns.LIST_HEADER) {
            book.listHeader((int) m.number("count"), clock.millis());
            return;
        }
        if (m.pattern() == PartyPatterns.DISCONNECTED || m.pattern() == PartyPatterns.REJOINED) {
            if (m.pattern() == PartyPatterns.DISCONNECTED) book.disconnected(m.group("player"), clock.millis());
            else book.rejoined(m.group("player"));
            publish();
            return;
        }
        PartyBook.Change change = switch (m.pattern().key().value()) {
            case "chat.party.you_joined" -> book.youJoined(m.group("player"));
            case "chat.party.member_joined", "chat.party.finder_joined" -> book.joined(m.group("player"));
            case "chat.party.partying_with" -> book.partyingWith(names(m));
            case "chat.party.member_left" -> book.left(m.group("player"), switch (m.group("how")) {
                case "has left the party" -> "left";
                case "has been removed from the party" -> "kicked";
                default -> "disconnected";
            });
            case "chat.party.member_offline" -> book.left(m.group("player"), "offline");
            case "chat.party.transferred" -> book.transferred(m.group("leader"), m.group("left"), m.group("by"));
            case "chat.party.leader_promoted" -> book.promoted(m.group("leader"));
            case "chat.party.role_changed" -> book.roleChanged(m.group("target"),
                    m.group("role").equals("Moderator") ? PartyRole.MODERATOR : PartyRole.MEMBER);
            case "chat.party.list_row" -> book.listRow(m.group("kind"), names(m), clock.millis());
            default -> null;
        };
        if (change != null) update(change);
        // A departure can be the first name we see for a remote UUID.
        if (change != null || m.pattern() == PartyPatterns.MEMBER_LEFT || m.pattern() == PartyPatterns.MEMBER_OFFLINE) {
            party.refresh();
        }
    }

    private void update(PartyBook.Change change) {
        checkSize();
        publish();
        if (change == null) return;
        for (String name : change.joined()) fire("joined", Map.of("player", name));
        for (String name : change.left()) fire("left", Map.of("player", name, "reason", change.reason()));
        if (!change.leader().isEmpty() && !change.leader().equals(change.previous())) {
            fire("leader_changed", Map.of("leader", change.leader(), "previous", change.previous()));
        }
        if (change.ended()) fire("ended", Map.of("reason", change.reason()));
    }

    private void fire(String event, Map<String, Object> data) {
        triggers.fire(Id.of("party." + event), data);
    }

    private void resetRange() {
        range.reset();
        needs.reset();
        publish();
    }

    private void publish() {
        // Without the official service, chat only describes what we saw this session.
        source.set(party.available() ? book.source() : "chat");
        var lobby = book.resolve(party::uuid, party::name);
        inParty.set(book.size() > 0);
        size.set((long) book.size());
        youLead.set(book.youLead());
        book.leader().ifPresentOrElse(leader::set, leader::clear);
        if (book.size() == 0) role.clear();
        else role.set(book.selfRole().name().toLowerCase(Locale.ROOT));
        var others = book.others();
        members.set(others.stream().map(PartyBook.Entry::label).collect(Collectors.joining(", ")));
        boolean enabled = settings.get(LOOTSHARE);
        var feet = enabled && !others.isEmpty() ? player.feet() : Optional.<Vec3>empty();
        long inside = 0, outside = 0, missing = 0, far = 0;
        var rows = new ArrayList<PartyCard.Row>();
        var keys = new HashSet<String>();
        Map<String, PartyCard.Row> exits = null;
        double radius = enabled ? settings.get(RADIUS) : 0;
        long now = clock.millis(), helpless = 0;
        needs.begin(values.get(InFight.WHAT).orElse(""), others.stream().map(PartyBook.Entry::key).collect(Collectors.toSet()));
        for (var e : others) {
            String key = e.key();
            keys.add(key);
            var previous = range.previous(key);
            boolean here = lobby.contains(key);
            var reading = enabled ? range.update(key, feet, here ? party.position(key) : Optional.empty(),
                    here, radius)
                    : new PartyRange.Reading(PartyRange.Mark.AWAY, 0);
            var need = needs.of(key, book.offline(e, now), here, enabled ? reading.mark() : null, now);
            if (need != PartyNeeds.Need.NONE) helpless++;
            var row = new PartyCard.Row(e.label(), e.role(), reading.mark(), reading.distance(), need);
            rows.add(row);
            if (!enabled) continue;
            far = Math.max(far, reading.distance());
            if (reading.inside()) inside++;
            else if (reading.mark() == PartyRange.Mark.OUT) {
                outside++;
                if (previous != null && previous.inside()) {
                    if (exits == null) exits = new LinkedHashMap<>();
                    exits.put(key, row);
                }
            } else missing++;
        }
        range.retain(keys);
        if (book.size() == 0) warned.clear();
        inRange.set(inside);
        outOfRange.set(outside);
        away.set(missing);
        farthest.set(far);
        boolean together = inside > 0 && inside == others.size();
        allInRange.set(together);
        needsHelp.set(helpless);
        if (settings.get(SHOW_SELF)) book.self().ifPresent(e ->
                rows.add(new PartyCard.Row(e.label(), e.role(), PartyRange.Mark.IN, 0)));
        boolean hidden = !settings.get(IN_DUNGEONS) && values.get(SkyblockValues.ISLAND).filter("dungeon"::equals).isPresent();
        var next = hidden || others.isEmpty() ? null
                : new PartyCard.View(book.size(), rows, enabled, settings.get(MAX_ROWS));
        if (!Objects.equals(lastView, next)) {
            lastView = next;
            if (next == null) view.clear();
            else view.set(next);
        }
        boolean entered = together && !all;
        all = together;
        if (entered) fire("all_in_range", Map.of("size", (long) book.size()));
        if (exits != null) exits.forEach(this::exit);
    }

    private void exit(String key, PartyCard.Row row) {
        fire("member_out_of_range", Map.of("player", row.name(), "distance", row.distance()));
        long now = clock.millis();
        if (settings.get(RANGE_ALERT) && now - warned.getOrDefault(key, now - 15000) >= 15000) {
            // A long-lived party can rotate through many members. Keep only live cooldowns.
            warned.values().removeIf(at -> now - at >= 15000);
            warned.put(key, now);
            alerts.chat(row.name() + " is too far for loot share · " + row.distance() + " m");
        }
    }
}
