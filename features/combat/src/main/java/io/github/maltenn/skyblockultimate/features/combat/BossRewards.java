package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;

/** Marks unclaimed Boss Collection rewards and mentions once per game start that some were left behind. */
@RegisterFeature(id = "combat.boss_rewards")
public final class BossRewards implements Feature {
    private static final String PREFIX = "combat.boss_rewards.";
    public static final Setting<Boolean> MARKS = Setting.toggle(PREFIX + "marks", true);
    public static final Setting<Boolean> REMINDER = Setting.toggle(PREFIX + "reminder", true);

    static final ValueKey<Long> WAITING = ValueKey.of("combat.boss_rewards_waiting", Long.class);
    /** Where bosses are fought or prepared, and nothing is going on when you arrive. */
    private static final Set<String> CALM = Set.of("hub", "dungeon_hub", "crimson_isle");
    private static final String SAVED = "waiting";
    /** Hypixel's summary of the open page sits here, as in every collection menu. */
    private static final int HEADER = 4;
    private static final int ARRIVAL_TICKS = 120;
    private static final int TINT = 0x6060D394;
    private static final int GREEN = 0x9ECE6A;
    /** Profiles that were reminded, or looked for themselves, since the game started. */
    private static final AcrossWarps<Set<String>> TOLD = new AcrossWarps<>(HashSet::new);

    // Asked for every slot of every menu: a title is matched once, not once per slot.
    private final TitleMatch overviewTitle = new TitleMatch(BossRewardPatterns.OVERVIEW);
    private final TitleMatch collectionTitle = new TitleMatch(BossRewardPatterns.COLLECTION);
    private final TitleMatch rewardsTitle = new TitleMatch(BossRewardPatterns.REWARDS);
    private final LineMatcher unclaimed = new LineMatcher(BossRewardPatterns.UNCLAIMED);
    private final LineMatcher claim = new LineMatcher(RewardPatterns.CLAIMABLE);
    private BossRewardBook book = new BossRewardBook();
    private String profile = "";
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Tracker tracker;
    private Scheduler scheduler;
    private SessionCard session;
    private Subscription soon;
    private SlotOverlays overlays;
    private ValuePublisher<Long> waiting;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(Id.of("boss_rewards"));
        overlays = context.service(SlotOverlays.class);
        scheduler = context.scheduler();
        session = SessionCard.of(context);
        waiting = context.own(values.publish(WAITING));
        context.own(overlays.addMenuSlots(context.featureId(), this::decorate));
        context.own(settings.onChange(MARKS, ignored -> overlays.refreshMarks()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.orElse(""))));
        profile(values.get(SkyblockValues.PROFILE_ID).orElse(""));
        context.own(values.observe(SkyblockValues.ISLAND, island -> arrived()));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void profile(String id) {
        if (id.equals(profile)) return;
        // Only what was read before the first profile line belongs to the profile it names.
        if (!profile.isEmpty()) book = new BossRewardBook();
        profile = id;
        if (!id.isEmpty()) {
            tracker.label(SAVED).ifPresent(book::load);
            if (book.looked()) looked();
        }
        publish();
        arrived();
    }

    private void looked() {
        if (profile.isEmpty()) return;
        TOLD.of(values).add(profile);
        String saved = book.save();
        if (saved.isEmpty()) tracker.removeLabel(SAVED);
        else if (!tracker.label(SAVED).equals(Optional.of(saved))) tracker.setLabel(SAVED, saved);
    }

    private void publish() {
        long total = book.total();
        if (values.get(WAITING).equals(Optional.of(total))) return;
        waiting.set(total);
        overlays.refreshMarks();
    }

    /** A moment after arriving, so lines of other features at the same time are not wiped. */
    private void arrived() {
        if (soon != null) soon.close();
        soon = scheduler.after(ARRIVAL_TICKS, this::remind);
    }

    private void remind() {
        if (profile.isEmpty() || book.total() == 0 || !settings.get(REMINDER)
                || !CALM.contains(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                || !TOLD.of(values).add(profile)) return;
        int total = book.total();
        var bosses = book.waiting().keySet();
        String rewards = total == 1 ? " reward" : " rewards";
        session.unlessCarried(scheduler, SessionCard.BOSS_REWARDS, () -> alerts.line(bosses.size() == 1
                ? "Boss Collections: " + total + " " + bosses.iterator().next() + rewards + " to claim"
                : "Boss Collections: " + total + rewards + " to claim (" + String.join(", ", bosses) + ")", 4));
    }

    /** 0 without the line: Hypixel leaves it out once everything is claimed. */
    private int unclaimed(MenuItem item) {
        List<String> lore = item.lore();
        for (int i = lore.size() - 1; i >= 0; i--) {
            Matcher match = unclaimed.match(lore.get(i).strip());
            if (match != null) return Integer.parseInt(match.group("count"));
        }
        return 0;
    }

    private static Matcher whole(TextPattern pattern, String text) {
        return LineMatcher.once(pattern, text.strip());
    }

    private void read(Menu menu) {
        if (menu.items().isEmpty()) return;
        String title = menu.title();
        if (overviewTitle.test(title)) {
            if (!overview(menu)) return;
        } else {
            boolean rewards = rewardsTitle.test(title);
            if (!rewards && !collectionTitle.test(title)) return;
            Matcher page = whole(rewards ? BossRewardPatterns.REWARDS : BossRewardPatterns.COLLECTION, title);
            if (page == null) return;
            var header = menu.item(HEADER).orElse(null);
            if (header == null || whole(BossRewardPatterns.ICON, header.name()) == null) return;
            String boss = page.group("boss");
            if (rewards) book.tier(boss, page.group("tier"), unclaimed(header));
            else book.collection(boss, unclaimed(header), tiers(menu));
        }
        looked();
        publish();
    }

    private boolean overview(Menu menu) {
        boolean any = false;
        for (MenuItem item : menu.items()) {
            Matcher icon = whole(BossRewardPatterns.ICON, item.name());
            if (icon == null) continue;
            any = true;
            book.boss(icon.group("boss"), unclaimed(item));
        }
        return any;
    }

    private Map<String, Integer> tiers(Menu menu) {
        var tiers = new HashMap<String, Integer>();
        for (MenuItem item : menu.items()) {
            if (item.slot() == HEADER) continue;
            Matcher icon = whole(BossRewardPatterns.ICON, item.name());
            if (icon != null && icon.group("tier") != null) tiers.put(icon.group("tier"), unclaimed(item));
        }
        return tiers;
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        if (!settings.get(MARKS)) return Optional.empty();
        if (menu.type().equals("collections")) {
            return book.total() > 0 && whole(BossRewardPatterns.OVERVIEW, item.name()) != null ? mark() : Optional.empty();
        }
        if (item.slot() == HEADER) return Optional.empty();
        String title = menu.title();
        if (overviewTitle.test(title)) {
            return unclaimed(item) > 0 ? mark() : Optional.empty();
        }
        boolean open = collectionTitle.test(title) && unclaimed(item) > 0
                || rewardsTitle.test(title) && claim.any(item.lore());
        return open ? Optional.of(SlotDecoration.highlight(TINT)) : Optional.empty();
    }

    private static Optional<SlotDecoration> mark() {
        return Optional.of(new SlotDecoration(Optional.of("!"), GREEN, OptionalInt.of(TINT)));
    }
}
