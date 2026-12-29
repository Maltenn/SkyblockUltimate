package io.github.maltenn.skyblockultimate.features.world;

import java.util.Locale;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_lobby", islands = {"hub"})
public final class DianaLobby implements Feature {
    private static final String PREFIX = "world.diana_lobby.";
    public static final Setting<Long> STRANGERS = Setting.wholeNumber(PREFIX + "strangers", 4, 2, 15);
    public static final Setting<Long> WINDOW = Setting.wholeNumber(PREFIX + "window_seconds", 60, 15, 300);
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(PREFIX + "cooldown_seconds", 180, 30, 900);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> NAMES = Setting.toggle(PREFIX + "names", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", false);
    public static final Setting<Boolean> ALWAYS = Setting.toggle(PREFIX + "always", false);
    public static final Setting<String> TRUSTED = Setting.text(PREFIX + "trusted", "");
    static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<Long> PLAYERS = ValueKey.of("diana.lobby_players", Long.class);
    static final ValueKey<Long> OUTSIDE = ValueKey.of("diana.lobby_strangers", Long.class);
    static final ValueKey<Long> NEW = ValueKey.of("diana.lobby_new", Long.class);
    static final Id FILLING = Id.of("diana.lobby_filling");

    private static final class Trust {
        /** Names, separated by commas or spaces, any case. */
        static Set<String> of(String text) {
            return text.isBlank() ? Set.of() : Set.of(java.util.Arrays.stream(text.strip().toLowerCase(Locale.ROOT)
                    .split("[,;\\s]+")).filter(name -> !name.isEmpty()).distinct().toArray(String[]::new));
        }
    }

    private final Map<String, String> cache = new LinkedHashMap<>();
    private FeatureContext context;
    private DianaHunter hunter;
    private Settings settings;
    private Values values;
    private Party party;
    private SkyblockState state;
    private InstantSource clock;
    private Subscription poll, identity;
    private String self = "";
    private boolean requested;
    private DianaLobbyWatch watch;
    private TabList last;
    private List<String> names = List.of();
    private Output<Long> players, outside, arrivals;
    private Output<DianaLobbyCard> card;

    private record Output<T>(ValuePublisher<T> publisher, Values values, ValueKey<T> key) {
        void set(T value) {
            if (Objects.equals(values.get(key).orElse(null), value)) return;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private <T> Output<T> output(ValueKey<T> key) {
        return new Output<>(context.own(values.publish(key)), values, key);
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        party = context.service(Party.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        hunter = new DianaHunter(context, this::refresh);
        players = output(PLAYERS);
        outside = output(OUTSIDE);
        arrivals = output(NEW);
        card = output(DianaLobbyCard.CARD);
        context.own(context.service(Hud.class).add(DianaLobbyCard.widget()));
        context.own(this::stop);
        context.on(PartyChanged.class, ignored -> update(false));
        // A solo roster has no self UUID. Release entity demand after the first identity read.
        context.on(MobsUpdated.class, e -> {
            if (identity == null || e.self().isBlank()) return;
            self = e.self();
            identity.close();
            identity = null;
            update(false);
        });
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.PROFILE, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> {
                if (key == SkyblockValues.SERVER) requested = false;
                stop();
                refresh();
            }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(RITUAL, ignored -> refresh()));
        for (var setting : List.of(STRANGERS, WINDOW, COOLDOWN, TITLE, SOUND, NAMES, HUD, ALWAYS, TRUSTED))
            context.own(settings.onChange(setting, ignored -> refresh()));
        refresh();
    }

    private void refresh() {
        if (!values.get(SkyblockValues.ISLAND).map(Islands::id).filter("hub"::equals).isPresent()
                || !(settings.get(ALWAYS) || hunter.present() && values.get(RITUAL).orElse(false))) {
            stop();
            return;
        }
        if (watch == null) {
            watch = new DianaLobbyWatch();
            poll = context.scheduler().every(20, this::tick);
            if (self.isEmpty()) identity = context.service(Mobs.class).need();
        }
        update(false);
    }

    private void stop() {
        if (watch == null) return;
        poll.close();
        if (identity != null) identity.close();
        identity = null;
        watch = null;
        cache.clear();
        last = null;
        names = List.of();
        players.set(null);
        outside.set(null);
        arrivals.set(null);
        card.set(null);
    }

    private void tick() {
        var tab = state.tabList();
        if (tab == last && !watch.due(clock.millis())) return;
        if (tab != last) {
            last = tab;
            var parsed = new ArrayList<String>();
            for (String row : tab.players()) {
                String name = cache.computeIfAbsent(row, raw -> {
                    var match = DianaLobbyPatterns.PLAYER.compiled().matcher(raw);
                    return match.matches() ? match.group("name") : "";
                });
                if (cache.size() > DianaLobbyWatch.LIMIT) cache.remove(cache.keySet().iterator().next());
                if (!name.isEmpty()) parsed.add(name);
            }
            names = parsed;
        }
        update(true);
    }

    private void update(boolean read) {
        if (watch == null) return;
        var roster = party.available() ? state.party().orElse(null) : null;
        Set<String> ids = null;
        if (roster != null) {
            ids = new HashSet<>();
            for (var member : roster.members()) {
                ids.add(member.uuid());
                if (member.self()) self = party.name(member.uuid()).orElse(self);
            }
        } else if (!requested) {
            requested = true;
            party.refresh();
        }
        var rules = new DianaLobbyWatch.Rules(settings.get(STRANGERS), settings.get(WINDOW), settings.get(COOLDOWN));
        var trusted = Trust.of(settings.get(TRUSTED));
        // They are here, but they never count as strangers.
        var others = read ? names.stream().filter(name -> !trusted.contains(name.toLowerCase(Locale.ROOT))).toList() : null;
        long friends = names.stream().filter(name -> trusted.contains(name.toLowerCase(Locale.ROOT))).count();
        var s = watch.update(clock.millis(), others, self, ids, party::uuid, rules);
        players.set(s.players() + friends);
        outside.set((long) s.strangers());
        arrivals.set((long) s.recent().size());
        card.set(settings.get(HUD) ? new DianaLobbyCard(s.players() + (int) friends, s.party(), s.recent().size(),
                rules.window(), rules.threshold(), roster != null) : null);
        if (s.fire()) alert(s);
    }

    private void alert(DianaLobbyWatch.Snapshot s) {
        var alerts = context.service(Alerts.class);
        if (settings.get(TITLE)) alerts.notice("minecraft:player_head", "Lobby filling up", 2.5);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        int count = s.recent().size();
        String hover = "";
        if (settings.get(NAMES)) {
            hover = String.join("\n", s.recent().subList(0, Math.min(count, 10)));
            if (count > 10) hover += "\n+" + (count - 10) + " more";
        }
        alerts.chat(count + " strangers joined your Hub in " + s.seconds() + (s.seconds() == 1 ? " second" : " seconds"), hover);
        context.service(Triggers.class).fire(FILLING, Map.of("new", (long) count, "seconds", s.seconds(),
                "players", (long) s.players(), "strangers", (long) s.strangers()));
    }
}
