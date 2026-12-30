package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerNotes;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;

@RegisterFeature(id = "dungeons.party_finder")
public final class PartyFinder implements Feature {
    public static final Setting<Boolean> TINT = Setting.toggle("dungeons.party_finder.tint", true);
    public static final Setting<Boolean> LABEL = Setting.toggle("dungeons.party_finder.floor_label", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("dungeons.party_finder.panel", true);
    public static final Setting<Long> MIN_LEVEL = Setting.wholeNumber("dungeons.party_finder.min_level", 0, 0, 50);
    public static final Setting<Boolean> CARRIES = Setting.toggle("dungeons.party_finder.mark_carries", true);
    public static final Setting<Boolean> NON_PUG = Setting.toggle("dungeons.party_finder.mark_non_pug", false);
    public static final Setting<Boolean> DIM = Setting.toggle("dungeons.party_finder.dim_blocked", true);
    public static final ValueKey<Boolean> OPEN = ValueKey.of("dungeons.party_finder_open", Boolean.class);
    public static final ValueKey<Long> MATCHES = ValueKey.of("dungeons.party_finder_matches", Long.class);
    public static final ValueKey<String> SELECTED = ValueKey.of("dungeons.selected_class", String.class);
    static final Id MATCH = Id.of("dungeons.party_finder_match");

    private final Map<DungeonClass, ValuePublisher<Long>> levels = new EnumMap<>(DungeonClass.class);
    private final Map<Integer, PartyListing> listings = new HashMap<>();
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    /** Made when first hovered, then kept: a hover asks again every frame. */
    private final Map<Integer, Element> panels = new HashMap<>();
    private final Map<Integer, PartyVerdict> verdicts = new HashMap<>();
    /** A slot's icon as last read. The page comes back whole for every repaint. */
    private record Icon(String name, List<String> lore, Optional<PartyListing> listing) {}
    private final Map<Integer, Icon> icons = new HashMap<>();
    private List<Pattern> basis = List.of();
    private Set<String> previous;
    private Menu menu;
    private TabList lastTab;
    private Values values;
    private ValuePublisher<Boolean> open;
    private ValuePublisher<Long> matches;
    private ValuePublisher<String> selected;
    private Triggers triggers;
    private Settings settings;
    private Tracker tracker;
    private Party party;
    private OwnClasses own;
    private ValuePublisher<Long> catacombs;
    private Subscription views;
    /** A party was red for its level, so one that is not red can be joined. */
    private boolean locksSeen;
    private Runnable renew = () -> { };

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        party = context.service(Party.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        open = context.own(values.publish(OPEN));
        matches = context.own(values.publish(MATCHES));
        selected = context.own(values.publish(SELECTED));
        for (var cls : DungeonClass.values()) {
            var key = ValueKey.of("dungeons.class_level_" + cls.id, Long.class);
            levels.put(cls, context.own(values.publish(key)));
        }
        catacombs = context.own(values.publish(ValueKey.of("dungeons.catacombs_level", Long.class)));
        profile();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        context.own(values.observe(CataProgress.KEY, known -> known.ifPresent(progress -> {
            if (own.provesCatacombs(progress.level())) save();
        })));
        context.on(MenuChanged.class, event -> read(event.menu().orElse(null)));
        var game = context.service(SkyblockState.class);
        // Player-only tab changes do not emit a widget event.
        context.scheduler().every(20, () -> {
            if (!island().equals("dungeon") || game.tabList() == lastTab) return;
            party.localName().ifPresent(self -> {
                lastTab = game.tabList();
                boolean learned = false;
                for (String line : DungeonText.lines(lastTab)) learned |= own.tab(self, line);
                if (learned) save();
            });
        });
        bind(context);
        renew = () -> {
            views.close();
            bind(context);
        };
        context.own((Subscription) () -> views.close());
        for (Setting<?> option : List.of(TINT, LABEL, PANEL, MIN_LEVEL, CARRIES, NON_PUG, DIM)) {
            context.own(settings.onChange(option, ignored -> {
                if (menu == null) return;
                render(false);
                renew.run();
            }));
        }
        // The hover cards say who the player knows, and must not while streaming.
        for (ValueKey<?> known : List.of(PlayedBefore.KEY, PlayerNotes.KEY, DisplayMasks.STREAMER)) {
            context.own(values.observe(known, ignored -> {
                if (menu == null) return;
                panels.clear();
                renew.run();
            }));
        }
        game.menu().ifPresent(this::read);
    }

    private void bind(FeatureContext context) {
        var slots = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, current) ->
                current.equals(menu) ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        var hover = context.service(MenuPanels.class).addHover(context.featureId(), (current, item, shift) ->
                current.equals(menu) ? panel(item.slot()) : Element.EMPTY);
        views = () -> {
            slots.close();
            hover.close();
        };
    }

    private Element panel(int slot) {
        var verdict = verdicts.get(slot);
        if (verdict == null || !settings.get(PANEL)) return Element.EMPTY;
        return panels.computeIfAbsent(slot, key ->
                PartyFinderPanel.render(listings.get(key), verdict, own, settings, values));
    }

    private Optional<PartyListing> listing(MenuItem item, PartyFinderLore.Reader reader) {
        Icon known = icons.get(item.slot());
        if (known == null || !known.name.equals(item.name()) || !known.lore.equals(item.lore())) {
            known = new Icon(item.name(), item.lore(), reader.parse(item.name(), item.lore()));
            icons.put(item.slot(), known);
        }
        return known.listing;
    }

    private String island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private void profile() {
        lastTab = null;
        read(null);
        locksSeen = false;
        own = OwnClasses.decode(tracker.label("classes").orElse(""));
        publish();
    }

    private void save() {
        tracker.setLabel("classes", own.encode());
        publish();
        if (menu != null) render(false);
        // The hover cards are kept by listing: one from before would lack the new level.
        renew.run();
    }

    private void publish() {
        own.selected().ifPresentOrElse(cls -> selected.set(cls.display), selected::clear);
        levels.forEach((cls, value) -> {
            if (own.level(cls) < 0) value.clear();
            else value.set((long) own.level(cls));
        });
        if (own.catacombs() < 0) catacombs.clear();
        else catacombs.set((long) own.catacombs());
    }

    private void read(Menu next) {
        menu = next != null && next.type().equals("party_finder") ? next : null;
        listings.clear();
        marks.clear();
        panels.clear();
        verdicts.clear();
        if (menu == null) icons.clear();
        open.set(menu != null);
        if (menu == null || menu.items().isEmpty()) {
            previous = null;
            matches.set(0L);
            if (next != null && PartyFinderPatterns.LEVELS.compiled().matcher(next.title().strip()).matches()) {
                boolean learned = false;
                for (var item : next.items()) learned |= own.menu(item.name());
                if (learned) save();
            }
            if (next != null && next.type().equals("catacombs_gate") && island().equals("dungeon_hub")) {
                next.item(45).flatMap(item -> PartyFinderLore.selected(item.lore())).ifPresent(cls -> {
                    own.select(cls);
                    save();
                });
            }
            return;
        }
        String self = party.localName().orElse("");
        boolean learned = false;
        var live = PartyFinderLore.expressions();
        if (!live.equals(basis)) icons.clear();
        basis = live;
        var reader = new PartyFinderLore.Reader();
        for (var item : menu.items()) {
            var parsed = listing(item, reader);
            if (parsed.isEmpty()) continue;
            var listing = parsed.get();
            listings.put(item.slot(), listing);
            for (var member : listing.members()) {
                if (self.equalsIgnoreCase(member.player())) learned |= own.learn(member.role(), member.level());
            }
        }
        learned |= requirements(self);
        if (learned) {
            tracker.setLabel("classes", own.encode());
            publish();
        }
        render(true);
    }

    /** Hypixel marks a party in red when the player's level is too low. Without the mark, the level is high enough. */
    private boolean requirements(String self) {
        locksSeen |= listings.values().stream().anyMatch(l -> l.dungeonMinimum() > 0
                && PartyFinderPatterns.LEVEL_LOCK.compiled().matcher(l.blocked()).matches());
        if (!locksSeen) return false;
        int proven = listings.values().stream().filter(l -> l.blocked().isEmpty() && !self.equalsIgnoreCase(l.leader()))
                .mapToInt(PartyListing::dungeonMinimum).max().orElse(0);
        return proven > 0 && own.provesCatacombs(proven);
    }

    private void render(boolean refresh) {
        marks.clear();
        panels.clear();
        verdicts.clear();
        Set<String> current = new HashSet<>();
        for (var entry : listings.entrySet()) {
            var listing = entry.getValue();
            var verdict = PartyVerdict.assess(listing, own);
            int slot = entry.getKey();
            verdicts.put(slot, verdict);
            boolean dim = verdict.status() == PartyVerdict.Status.BLOCKED && settings.get(DIM);
            var tint = settings.get(TINT) ? OptionalInt.of(dim ? 0x773B131B : verdict.status().tint)
                    : OptionalInt.empty();
            var label = settings.get(LABEL) && !listing.floor().isEmpty()
                    ? Optional.of(listing.floor()) : Optional.<String>empty();
            if (label.isPresent() || tint.isPresent()) {
                marks.put(slot, new SlotDecoration(label, dim ? 0x999999 : 0xFFFFFF, tint));
            }
            if (verdict.status() == PartyVerdict.Status.MATCH && current.add(listing.leader())
                    && refresh && previous != null && !previous.contains(listing.leader())) {
                triggers.fire(MATCH, Map.of("floor", listing.floor(), "leader", listing.leader()));
            }
        }
        previous = current;
        matches.set((long) current.size());
    }
}
