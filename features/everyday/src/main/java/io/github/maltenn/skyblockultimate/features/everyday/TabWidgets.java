package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.everyday.TabSections.Section;
import java.util.*;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.tab_widgets")
public final class TabWidgets implements Feature {
    private static final String PREFIX = "everyday.tab_widgets.";
    public static final Setting<Long> MAX_LINES = Setting.wholeNumber(PREFIX + "max_lines", 6, 1, 15);
    public static final Setting<Boolean> METERS = Setting.toggle(PREFIX + "meters", true);
    public static final Setting<Boolean> ICONS = Setting.toggle(PREFIX + "icons", true);
    public static final Setting<Boolean> GROUPS = Setting.toggle(PREFIX + "groups", true);
    public static final Setting<Boolean> HIDE_NONE = Setting.toggle(PREFIX + "hide_none", true);
    public static final Setting<Long> MAX_SECTIONS = Setting.wholeNumber(PREFIX + "max_sections", 48, 16, 80);
    static final Setting<String> SEEN = Setting.text(PREFIX + "seen", "");
    // An evicted title must disappear from the picker without making its next visit a discovery.
    static final Setting<String> RETIRED = Setting.text(PREFIX + "retired", "");
    static final Setting<String> LINES = Setting.text(PREFIX + "lines", "");
    static final ValueKey<Long> SHOWN = ValueKey.of("everyday.tab_widgets_shown", Long.class);
    static final ValueKey<Long> SECTIONS = ValueKey.of("everyday.tab_sections", Long.class);
    static final ValueKey<Long> UNKNOWN = ValueKey.of("everyday.tab_unknown", Long.class);
    private static final ValueKey<Boolean> PREVIEW = ValueKey.of("everyday.tab_widget_preview", Boolean.class);
    public static final Id COMMAND = Id.of("everyday.tab_command");
    static final Id NEW = Id.of("everyday.tab_section_new");

    private final TabSections split = new TabSections();
    private final Map<String, Section> current = new LinkedHashMap<>();
    private final Map<String, String> seen = new LinkedHashMap<>();
    /** {@link #seen} as the setting keeps it; {@code null} once a title came or went. */
    private String seenText;
    /** Read from the setting when a new section comes or an old one goes: an island change alone has neither. */
    private Set<String> retired;
    private final Map<String, Card> cards = new LinkedHashMap<>();
    private final Set<String> visible = new HashSet<>();
    private final Map<String, Set<String>> islands = new HashMap<>();
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Hud hud;
    private DisplayMasks masks;
    private ValuePublisher<Long> shown;
    private ValuePublisher<Long> sections;
    private ValuePublisher<Long> unknown;
    private TabLinePicks picks;
    private String island;
    private TabList last;
    private boolean baseline = true;

    @Override
    public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        triggers = ctx.service(Triggers.class);
        hud = ctx.service(Hud.class);
        masks = ctx.service(DisplayMasks.class);
        var sky = ctx.service(SkyblockState.class);
        shown = ctx.own(values.publish(SHOWN));
        sections = ctx.own(values.publish(SECTIONS));
        unknown = ctx.own(values.publish(UNKNOWN));
        picks = new TabLinePicks(settings.get(LINES));
        island = islandId();
        ctx.own(() -> cards.values().forEach(Card::close));
        for (String pair : settings.get(SEEN).split(";")) {
            int bar = pair.indexOf('|');
            if (bar < 1 || bar == pair.length() - 1) continue;
            String key = pair.substring(0, bar);
            String title = pair.substring(bar + 1);
            if (TabSections.key(key).equals(key) && !TabSectionPatterns.NEVER.compiled().matcher(title).matches())
                seen.put(key, title);
        }
        seenText = null;
        trim();
        restore();
        ctx.on(GameContextChanged.class, ignored -> {
            if (island.equals(islandId())) return;
            island = islandId();
            baseline = true;
            refresh(TabList.EMPTY, false);
        });
        ctx.on(TabWidgetChanged.class, ignored -> {
            // GameSession forgets some old widgets between setting ISLAND and posting the context.
            if (!island.equals(islandId())) return;
            TabList tab = sky.tabList();
            if (last != tab) refresh(tab, true);
        });
        ctx.own(settings.onChange(GROUPS, enabled -> {
            if (enabled) restore();
            refresh(last, false);
            trim();
        }));
        ctx.own(settings.onChange(MAX_SECTIONS, ignored -> trim()));
        ctx.own(settings.onChange(LINES, saved -> {
            var before = picks;
            picks = new TabLinePicks(saved);
            cards.forEach((key, card) -> {
                if (!before.choice(key).equals(picks.choice(key))) hud.invalidate(card.key.id());
            });
        }));
        for (var setting : List.of(METERS, ICONS, MAX_LINES, HIDE_NONE))
            ctx.own(settings.onChange(setting, ignored -> invalidate()));
        ctx.own(values.observe(DisplayMasks.STREAMER, ignored -> invalidate()));
        var alerts = ctx.service(Alerts.class);
        ctx.own(triggers.listen(COMMAND, fields -> {
            var safe = new LinkedHashMap<String, Section>();
            current.forEach((k, s) -> safe.put(k, masked(s)));
            TabCommand.run(fields.getOrDefault("args", "").toString(), safe, seen,
                    new TabLinePicks(picks), saved -> settings.set(LINES, saved), alerts::chat);
        }));
        refresh(sky.tabList(), false);
    }

    private String islandId() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private void invalidate() {
        cards.values().forEach(c -> hud.invalidate(c.key.id()));
    }

    private void restore() {
        seen.forEach((key, title) -> {
            if (settings.get(GROUPS) || !TabSections.isGroup(key))
                cards.computeIfAbsent(key, k -> new Card(k, title));
        });
    }

    private void refresh(TabList tab, boolean notify) {
        last = tab;
        var next = split.read(tab, settings.get(GROUPS));
        var previous = new HashMap<>(current);
        current.clear();
        int count = 0;
        boolean changed = false;
        for (Section s : next) {
            if (s.members().isEmpty()) count++;
            String k = s.key();
            current.put(k, s);
            Section before = previous.remove(k);
            if (s == before && (seen.containsKey(k) || next.size() > settings.get(MAX_SECTIONS))) continue;
            if (!island.isBlank()) islands.computeIfAbsent(k, ignored -> new LinkedHashSet<>()).add(island);
            boolean first = !seen.containsKey(k) && !cards.containsKey(k);
            if (!seen.containsKey(k)) {
                seen.put(k, s.title().replace('|', ' ').replace(';', ' '));
                seenText = null;
                changed = true;
            }
            if (s.equals(before)) continue;
            var card = cards.computeIfAbsent(k, id -> new Card(id, s.title()));
            card.publisher.set(s);
            hud.invalidate(card.key.id());
            if (first && notify && !baseline && !retired().contains(marker(k)))
                triggers.fire(NEW, Map.of("key", k, "title", s.title()));
        }
        previous.keySet().forEach(k -> {
            var card = cards.get(k);
            card.publisher.clear();
            hud.invalidate(card.key.id());
        });
        if (count > 0) baseline = false;
        publish(sections, count);
        publish(unknown, split.unknown());
        if (changed || !previous.isEmpty()) trim();
    }

    private static String marker(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

    private Set<String> retired() {
        if (retired == null) {
            retired = new LinkedHashSet<>();
            String saved = settings.get(RETIRED);
            if (!saved.isEmpty()) Collections.addAll(retired, saved.split(","));
        }
        return retired;
    }

    private void trim() {
        boolean more = false;
        int limit = settings.get(MAX_SECTIONS).intValue();
        var it = seen.keySet().iterator();
        while (seen.size() > limit && it.hasNext()) {
            String k = it.next();
            if (!current.containsKey(k)) {
                more |= retired().add(marker(k));
                it.remove();
                seenText = null;
            }
        }
        // All remaining sections may be live. Keep offering them, but bound the disk store.
        while (seen.size() > limit) {
            String k = seen.keySet().iterator().next();
            more |= retired().add(marker(k));
            seen.remove(k);
            seenText = null;
        }
        if (more) settings.set(RETIRED, String.join(",", retired));
        cards.entrySet().removeIf(entry -> {
            String k = entry.getKey();
            if (current.containsKey(k) || seen.containsKey(k)
                    && (!TabSections.isGroup(k) || settings.get(GROUPS))) return false;
            islands.remove(k);
            entry.getValue().close();
            return true;
        });
        if (seenText == null) seenText = seen.entrySet().stream().map(e -> e.getKey() + "|" + e.getValue())
                .collect(Collectors.joining(";"));
        if (!settings.get(SEEN).equals(seenText)) settings.set(SEEN, seenText);
    }

    private static void publish(ValuePublisher<Long> publisher, int count) {
        if (count == 0) publisher.clear();
        else publisher.set((long) count);
    }

    private final class Card {
        final String id;
        final ValueKey<Section> key;
        final ValuePublisher<Section> publisher;
        final io.github.maltenn.skyblockultimate.api.event.Subscription registration;

        Card(String id, String title) {
            this.id = id;
            key = ValueKey.of(PREFIX + id, Section.class);
            publisher = values.publish(key);
            var widget = HudWidget.builder(PREFIX + id).settings("everyday.tab_widgets")
                    .hiddenByDefault().show(Show.ALWAYS).rows(2)
                    .placement(Placement.screen(Anchor.TOP_LEFT, 160, 6))
                    .preview(PREVIEW, true)
                    .content(reader -> {
                        var section = reader.get(key);
                        boolean preview = reader.get(PREVIEW).orElse(false);
                        if (preview) section = Optional.ofNullable(current.get(id));
                        if (section.isEmpty() && !preview) return Element.EMPTY;
                        var s = section.orElseGet(() -> new Section(id, title, "", List.of(), List.of()));
                        return TabCardContent.build(masked(s), picks.choice(id), settings.get(MAX_LINES).intValue(),
                                settings.get(METERS), settings.get(HIDE_NONE), settings.get(ICONS),
                                reader.get(HudWidget.EXPANDED).orElse(false),
                                preview ? hints(id, title, section.isEmpty()) : List.of());
                    });
            if (!KNOWN.contains(id)) widget.name(title);
            registration = hud.add(widget.build(), on -> {
                if (on) visible.add(id);
                else visible.remove(id);
                publish(shown, visible.size());
            });
        }

        void close() {
            registration.close();
            publisher.close();
            if (visible.remove(id)) publish(shown, visible.size());
        }
    }

    private List<String> hints(String key, String title, boolean absent) {
        List<String> hints = new ArrayList<>();
        if (absent) hints.add("Not in your tab here. /tab to add it.");
        String other = DEDICATED.get(title);
        if (other != null) hints.add("Also shown by " + other + " card");
        if (islands.containsKey(key)) hints.add("Seen in: " + islands.get(key).stream()
                .map(TabWidgets::pretty).collect(Collectors.joining(", ")));
        return hints;
    }

    private static String pretty(String id) {
        return Arrays.stream(id.split("_")).filter(w -> !w.isEmpty())
                .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(Collectors.joining(" "));
    }

    private Section masked(Section s) {
        if (!values.get(DisplayMasks.STREAMER).orElse(false)) return s;
        boolean players = s.title().equals("Party") || s.key().equals("group_dungeon_party")
                || TabSectionPatterns.GROUP_DUNGEON_PARTY.compiled().matcher(s.title()).matches();
        return new Section(s.key(), s.title(), mask(s.value(), players),
                s.lines().stream().map(line -> mask(line, players)).toList(), List.of());
    }

    private String mask(String line, boolean players) {
        if (line.isBlank()) return line;
        StringBuilder result = new StringBuilder(line);
        for (var mask : masks.masks(DisplayMasks.Surface.COMMAND_OUTPUT, line))
            result.replace(mask.start(), mask.end(), mask.with());
        // The lobby masker need not recognise player names.
        return players ? "Hidden" : result.toString();
    }

    private static final Map<String, String> DEDICATED = Map.ofEntries(
            Map.entry("Fire Sales", "Fire Sale"),
            Map.entry("Stats", "Extra stats"), Map.entry("Pet", "Pet"), Map.entry("Election", "Mayor"),
            Map.entry("Active Effects", "Active effects"), Map.entry("Bestiary", "Bestiary"),
            Map.entry("Essence", "Essence"), Map.entry("Minions", "Minion helper"),
            Map.entry("Composter", "Composter cost"), Map.entry("Crop Milestones", "Best crop"),
            Map.entry("Jacob's Contest", "Contest medals"), Map.entry("Pests", "Pest finder"),
            Map.entry("Commissions", "Commissions"), Map.entry("Powders", "Powder"),
            Map.entry("Mining Event", "Mining events"), Map.entry("Event", "Clock and events"));
    private static final Set<String> KNOWN = Set.of(
            "area", "dungeon", "server", "gems", "fairy_souls",
            "profile", "sb_level", "bank", "interest", "soulflow",
            "pet", "pet_training", "pet_sitter", "kat", "fire_sales",
            "election", "mining_event", "event", "skills", "stats",
            "island", "minions", "island_closes_in", "north_stars", "collection",
            "jacobs_contest", "slayer", "daily_quests", "active_effects", "bestiary",
            "essence", "forges", "timers", "opened_rooms", "party",
            "trapper", "commissions", "powders", "crystals", "unclaimed_chests",
            "rain", "thunder", "dragon_spawned", "egg_respawning", "broodmother",
            "eyes_placed", "protector", "dragon", "volcano", "mage_reputation",
            "barbarian_reputation", "reputation", "faction_quests", "trophy_fish", "rift_info",
            "shens_auction", "composter", "garden_level", "brass", "copper",
            "sowdust", "pests", "pest_traps", "full_traps", "no_bait",
            "visitors", "crop_milestones", "crystal", "frozen_corpses", "scrap",
            "event_trackers", "agathas_contest", "mirias_contest", "salts", "cookie_buff",
            "dungeons", "bingo", "shards", "tracker_mobs", "good_to_know",
            "shen", "puzzles", "player_stats", "shard_traps", "starborn_temple",
            "pity", "pickaxe_ability", "dungeon_stats", "dungeon_buffs", "dungeon_deaths",
            "dungeon_downed", "dungeon_puzzles", "dungeon_discoveries", "dungeon_player_1", "dungeon_player_2",
            "dungeon_player_3", "dungeon_player_4", "dungeon_player_5", "group_profile", "group_traps",
            "group_pet", "group_area", "group_dungeon_party");
}
