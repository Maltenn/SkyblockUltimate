package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Guidance and one offer. Maddox is only called when the player presses the key or the button. */
@RegisterFeature(id = "combat.slayer_rewards")
public final class SlayerRewards implements Feature {
    private static final String PREFIX = "combat.slayer_rewards.";
    public static final Setting<Boolean> MENU_MARKS = Setting.toggle(PREFIX + "menu_marks", true);
    public static final Setting<Boolean> CLAIM_REMINDER = Setting.toggle(PREFIX + "claim_reminder", true);
    public static final Setting<Boolean> QUEST_REMINDER = Setting.toggle(PREFIX + "quest_reminder", true);
    public static final Setting<Boolean> ON_KILL = Setting.toggle(PREFIX + "on_kill", true);
    public static final Setting<Boolean> ON_FAIL = Setting.toggle(PREFIX + "on_fail", true);
    public static final Setting<Long> DELAY = Setting.wholeNumber(PREFIX + "delay_seconds", 4, 0, 30).more();
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more();
    public static final Setting<String> COLOR = Setting.text(PREFIX + "color", "").more();

    static final ValueKey<Long> PENDING = ValueKey.of("slayer.rewards_pending", Long.class);
    static final ValueKey<String> LINES = ValueKey.of("slayer.rewards_lines", String.class);
    static final ValueKey<Long> GAP = ValueKey.of("slayer.no_quest_seconds", Long.class);
    static final ValueKey<Long> PHONE = ValueKey.of("slayer.phone_seconds", Long.class);
    private record Rows(List<Element> items) {}
    private static final ValueKey<Rows> ROWS = ValueKey.of("slayer.rewards_rows", Rows.class);

    private RewardBook book = new RewardBook();
    private static final class Kept {
        final QuestGap gap = new QuestGap();
        final PhoneCooldown phone = new PhoneCooldown();
    }

    private static final WarpMemory<Kept> MEMORY = new WarpMemory<>(Kept::new, WarpMemory.TRANSFER_MILLIS);
    /** The lines each profile was reminded of, once until the game closes. */
    private static final AcrossWarps<Map<String, Set<SlayerLevels>>> REMINDERS = new AcrossWarps<>(HashMap::new);
    private QuestGap gap;
    private PhoneCooldown phone;
    private Map<String, Set<SlayerLevels>> reminders;
    private Set<SlayerLevels> reminded = EnumSet.noneOf(SlayerLevels.class);
    private final Set<SlayerLevels> exact = EnumSet.noneOf(SlayerLevels.class);
    private final Map<SlayerLevels, Integer> deductions = new EnumMap<>(SlayerLevels.class);
    private boolean identified;
    private boolean deadZone;
    private long remaining = -1;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private HelpOffers.Handle help;
    private boolean callLater;
    private String callText = "";
    private InventoryQuery inventory;
    private InstantSource clock;
    private ValuePublisher<Long> pending, seconds, cooldown;
    private ValuePublisher<String> lines;
    private ValuePublisher<Rows> rows;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription marks;
    private String lastTitle;
    private Pattern titlePattern;
    private SlayerLevels rewardLine;
    private SlayerLevels bossLine;
    private final LineMatcher claim = new LineMatcher(RewardPatterns.CLAIMABLE);
    private int tint;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        owner = context.featureId();
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("slayer_rewards"));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        help = context.own(context.service(HelpOffers.class).open(owner));
        inventory = context.service(InventoryQuery.class);
        clock = context.service(InstantSource.class);
        overlays = context.service(SlotOverlays.class);
        pending = context.own(values.publish(PENDING));
        lines = context.own(values.publish(LINES));
        seconds = context.own(values.publish(GAP));
        cooldown = context.own(values.publish(PHONE));
        rows = context.own(values.publish(ROWS));
        reminders = REMINDERS.of(values);
        keep(MEMORY.open(context, this::keep));

        context.own((Subscription) this::closeMarks);
        context.own(settings.onChange(MENU_MARKS, enabled -> renewMarks()));
        context.own(settings.onChange(COLOR, color -> renewMarks()));
        context.own(settings.onChange(HUD, enabled -> publishRows()));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.slayer_rewards").hiddenByDefault()
                .name("hud.combat.slayer_rewards")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 96, 1f))
                .content(SlayerRewards::content).activity(LINES, GAP, PHONE)
                .preview(ROWS, new Rows(List.of(Ui.row("Wolf", "2 levels to claim", Tone.SUCCESS))))
                .preview(GAP, 6L).preview(PHONE, 12L).build()));

        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified) reset();
            if (id.isPresent()) attachProfile();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            deadZone = false;
            noCall();
            island.ifPresent(this::arrival);
        }));
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) attachProfile();
        else publishBook();
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, RewardPatterns.HINT, m -> {
            var line = SlayerLevels.fromWord(m.group("word"));
            if (line != null) changed(book.hint(line));
        }));
        context.own(chat.on(owner, SlayerLevel.UP, m -> {
            var line = SlayerLevels.fromWord(m.group("word"));
            if (line == null) return;
            if (!identified) deductions.merge(line, 1, Integer::sum);
            changed(book.levelUp(line));
        }));
        context.own(chat.on(owner, SlayerTracker.SLAIN, m -> {
            // The claim line of a boss whose "SLAIN" line already opened this gap.
            if (m.group("slain") != null || !gap.open()) ended("slain");
        }));
        context.own(chat.on(owner, SlayerTracker.FAILED, m -> ended("failed")));
        context.own(chat.on(owner, RewardPatterns.CANCELLED, m -> ended("cancelled")));
        context.own(chat.on(owner, SlayerTracker.STARTED, m -> started()));
        context.own(values.observe(SlayerTracker.PROGRESS, progress -> checkSidebar()));
        context.own(chat.on(owner, RewardPatterns.PHONE, m -> called()));
        context.own(chat.on(owner, RewardPatterns.NO_ANSWER, m -> called()));
        context.own(chat.on(owner, RewardPatterns.NO_RECEPTION, m -> {
            deadZone = true;
            noCall();
        }));
        context.scheduler().every(20, this::tick);
    }

    private void reset() {
        identified = false;
        book = new RewardBook();
        deductions.clear();
        exact.clear();
        reminded = EnumSet.noneOf(SlayerLevels.class);
        seconds.clear();
        noCall();
        publishBook();
    }

    private void keep(Kept kept) {
        gap = kept.gap;
        if (!gap.open()) seconds.clear(); // the time since a quest on the profile before
        phone = kept.phone;
        phone.secondsLeft(clock.instant()).filter(left -> left > 0)
                .ifPresentOrElse(this::publishPhone, () -> remaining = -1);
    }

    private void attachProfile() {
        identified = true;
        var session = reminders.computeIfAbsent(values.get(SkyblockValues.PROFILE_ID).orElseThrow(),
                id -> EnumSet.noneOf(SlayerLevels.class));
        session.addAll(reminded);
        reminded = session;
        for (var line : SlayerLevels.values()) {
            if (!exact.contains(line)) {
                book.merge(line, tracker.label(line.type).orElse(""), deductions.getOrDefault(line, 0));
            }
            if (exact.contains(line) || deductions.containsKey(line) || book.get(line).count() > 0) save(line);
        }
        deductions.clear();
        exact.clear();
        publishBook();
        values.get(SkyblockValues.ISLAND).ifPresent(this::arrival);
    }

    private void save(SlayerLevels line) {
        var entry = book.get(line);
        if (entry.count() == 0) tracker.removeLabel(line.type);
        else tracker.setLabel(line.type, entry.format());
    }

    private void changed(RewardBook.Change change) {
        if (!change.changed()) return;
        var line = change.line();
        if (identified) save(line);
        if (change.opened() || change.cleared()) publishBook();
        else publishRows();
        if (change.opened()) {
            var entry = change.after();
            triggers.fire(Id.of("slayer.rewards_unclaimed"), entry.known()
                    ? Map.of("type", line.type, "levels", (long) entry.count(), "source", entry.source())
                    : Map.of("type", line.type, "source", entry.source()));
        } else if (change.cleared()) {
            triggers.fire(Id.of("slayer.rewards_claimed"), Map.of("type", line.type));
        }
    }

    private void publishBook() {
        pending.set((long) book.pending());
        if (book.pending() == 0) lines.clear();
        else lines.set(book.lines().stream().map(line -> line.type).collect(Collectors.joining(",")));
        publishRows();
        renewMarks();
    }

    private void arrival(String island) {
        if (!settings.get(CLAIM_REMINDER)) return;
        var names = book.lines().stream()
                .filter(line -> island.equals("hub") || island.equals("rift") && line == SlayerLevels.VAMPIRE)
                .filter(reminded::add).map(line -> line.word).collect(Collectors.joining(", "));
        if (!names.isEmpty()) alerts.line("Slayer rewards waiting: " + names, 4);
    }

    private SlayerLevels rewardsLine(Menu menu) {
        var pattern = RewardPatterns.REWARDS.compiled();
        if (pattern != titlePattern || !menu.title().equals(lastTitle)) {
            lastTitle = menu.title();
            titlePattern = pattern;
            var match = pattern.matcher(lastTitle);
            rewardLine = match.matches() ? SlayerLevels.fromWord(match.group("word")) : null;
            bossLine = SlayerLevels.fromBoss(lastTitle);
        }
        return rewardLine;
    }

    private boolean claimable(MenuItem item) {
        for (String line : item.lore()) if (claim.matches(line)) return true;
        return false;
    }

    private static boolean leveling(MenuItem item) {
        return LineMatcher.once(RewardPatterns.BUTTON, item.name()) != null;
    }

    private void read(Menu menu) {
        if (menu.items().isEmpty()) return;
        var line = rewardsLine(menu);
        if (line != null) {
            int count = (int) menu.items().stream().filter(this::claimable).count();
            if (!identified) exact.add(line);
            changed(book.menu(line, count));
            return;
        }
        var boss = SlayerLevels.fromBoss(menu.title());
        if (boss != null && menu.items().stream().anyMatch(item -> leveling(item) && claimable(item))) {
            changed(book.iconHint(boss));
        }
    }

    private void closeMarks() {
        if (marks != null) marks.close();
        marks = null;
    }

    private void renewMarks() {
        closeMarks();
        tint = color(settings.get(COLOR));
        if (settings.get(MENU_MARKS)) marks = overlays.addMenuSlots(owner, this::decorate);
    }

    private static int color(String value) {
        if (value.length() == 6 || value.length() == 8) {
            try {
                return java.util.HexFormat.fromHexDigits(value) | (value.length() == 6 ? 0x60000000 : 0);
            } catch (IllegalArgumentException ignored) {
                // Keep the default while editing.
            }
        }
        return 0x6060D394;
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        if (menu.type().equals("slayer")) {
            if (book.pending() == 0) return Optional.empty();
            var bossName = SlayerLevelMenus.TITLE.compiled().matcher(item.name());
            if (bossName.find()) {
                var line = SlayerLevels.fromBoss(bossName.group());
                if (line != null && book.get(line).count() > 0) {
                    return Optional.of(new SlotDecoration(Optional.of("!"), 0x9ECE6A, OptionalInt.of(tint)));
                }
            }
        } else if (rewardsLine(menu) != null) {
            if (claimable(item)) return Optional.of(SlotDecoration.highlight(tint));
        } else if (bossLine != null && book.get(bossLine).count() > 0 && leveling(item)) {
            return Optional.of(SlotDecoration.highlight(tint));
        }
        return Optional.empty();
    }

    private void ended(String reason) {
        gap.ended(reason, values.get(SlayerTracker.BOSS).orElse(""), clock.instant());
        seconds.set(0L);
    }

    private void started() {
        gap.started(clock.instant());
        seconds.clear();
        noCall();
    }

    private void checkSidebar() {
        if (!gap.open() || values.get(SlayerTracker.BOSS).isEmpty()) return;
        gap.sidebar(values.get(SlayerTracker.PROGRESS).orElse(""), clock.instant());
        if (!gap.open()) {
            seconds.clear();
            noCall();
        }
    }

    private void called() {
        var now = clock.instant();
        phone.called(now);
        publishPhone(phone.secondsLeft(now).orElseThrow());
        noCall();
    }

    private void noCall() {
        callLater = false;
        help.clear();
    }

    /** Only when a call can go through: the phone of the last call may still ring. */
    private void offerCall() {
        callLater = remaining > 0;
        if (!callLater) help.set(new HelpOffers.Call(HelpOffers.Contact.MADDOX), callText, 120_000);
    }

    private void publishPhone(long left) {
        if (remaining == left) return;
        remaining = left;
        cooldown.set(left);
    }

    private void tick() {
        if (!gap.open() && remaining <= 0) return;
        var now = clock.instant();
        if (remaining > 0) publishPhone(phone.secondsLeft(now).orElseThrow());
        if (callLater && remaining <= 0) offerCall();
        if (gap.open()) {
            long elapsed = gap.secondsWithoutQuest(now).orElseThrow();
            if (values.get(GAP).orElse(-1L) != elapsed) seconds.set(elapsed);
            gap.due(now, settings.get(DELAY)).ifPresent(end -> {
                // Progress may be identical across quests, so no value change was delivered.
                checkSidebar();
                if (gap.open()) remind(end);
            });
        }
    }

    private void remind(QuestGap.End end) {
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (!settings.get(QUEST_REMINDER) || !settings.get(end.reason().equals("slain") ? ON_KILL : ON_FAIL)
                || island.equals("dungeon") || Islands.id(island).equals("kuudras_hollow")) return;
        var tier = SlayerLevels.Tier.parse(end.boss());
        var line = tier == null ? SlayerLevels.fromBoss(end.boss()) : tier.line();
        boolean rewards = line != null && book.get(line).count() > 0;
        String claim = rewards ? " · claim " + line.word + " levels" : "";
        if (!island.equals("rift") && !deadZone && inventory.contains(item -> item.id().equals("AATROX_BATPHONE")
                || item.id().startsWith("ABIPHONE"))) {
            // The chat line with its button says it all. It waits until the last call has rung out.
            callText = "No slayer quest" + claim;
            offerCall();
        } else {
            alerts.line("No slayer quest · " + (island.equals("rift") ? "visit Maddox in the Rift" : "visit Maddox") + claim, 4);
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        triggers.fire(Id.of("slayer.no_quest"), Map.of("reason", end.reason(), "boss", end.boss(),
                "island", island, "rewards", rewards));
    }

    private void publishRows() {
        if (!settings.get(HUD)) {
            rows.clear();
            return;
        }
        rows.set(new Rows(book.lines().stream().map(line -> {
            var entry = book.get(line);
            String label = !entry.known() ? "Claim levels"
                    : entry.count() + (entry.count() == 1 ? " level to claim" : " levels to claim");
            return Ui.row(line.word, label, Tone.SUCCESS);
        }).toList()));
    }

    static Element content(ValueReader reader) {
        var rewards = reader.get(ROWS);
        if (rewards.isEmpty()) return Element.EMPTY;
        var items = new ArrayList<>(rewards.get().items());
        reader.get(GAP).ifPresent(n -> items.add(Ui.row("No quest for", n + "s", Tone.WARNING)));
        long left = reader.get(PHONE).orElse(-1L);
        if (items.isEmpty() && left <= 0) return Element.EMPTY;
        if (left >= 0) items.add(left == 0 ? Ui.chip("Maddox can be called", Tone.SUCCESS)
                : Ui.chip("Call Maddox in " + left + "s", Tone.WARNING));
        return Ui.card(Ui.header("Maddox"), items);
    }
}
