package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.mining.SkyMallBuff.Kind;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Listen everywhere. Only announce selected rolls on islands where the perk applies. */
@RegisterFeature(id = "mining.sky_mall")
public final class SkyMall implements Feature {
    private static final String ID = "mining.sky_mall";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> ALERT = Setting.text(ID + ".alert", "goblins,titanium");
    public static final Setting<Boolean> REMIND = Setting.toggle(ID + ".remind", true);
    public static final Setting<Long> ENDING = Setting.wholeNumber(ID + ".ending", 60, 0, 600);

    public static final ValueKey<String> LABEL = ValueKey.of(ID, String.class);
    public static final ValueKey<String> BUFF = ValueKey.of(ID + "_buff", String.class);
    public static final ValueKey<String> STATE = ValueKey.of(ID + "_state", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_left", Long.class);
    public static final ValueKey<Boolean> WANTED = ValueKey.of(ID + "_wanted", Boolean.class);
    public static final ValueKey<Boolean> SHOW = ValueKey.of(ID + "_show", Boolean.class);

    private static final String TYPE = "heart_of_the_mountain";
    private static final String NAME = "Sky Mall";
    private static final Set<String> MINING = Set.of(MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
            MiningTab.MINESHAFT);
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern HEADER = TextPattern.anchored("chat.mining.sky_mall_new_day", "buff changed!",
            "New day! Your (?<perk>Sky Mall|Lottery) buff changed!",
            "New day! Your Sky Mall buff changed!", "New day! Your Lottery buff changed!");
    /** Source: Skyblocker SkyMallFilter.java; OBSERVED */
    static final TextPattern ROLL = TextPattern.anchored("chat.mining.sky_mall_buff", "New buff: ",
            "\\s*New buff: (?<text>.+)", "New buff: Gain +100 ⸕ Mining Speed.",
            "New buff: Gain +100⸕ Mining Speed.", "New buff: Gain +100\uE015 Mining Speed.", "New buff: Gain +50☘ Mining Fortune.", "New buff: Gain +15% more Powder while mining.",
            "New buff: -20% Pickaxe Ability cooldowns.", "New buff: 10x chance to find Golden and Diamond Goblins.",
            "New buff: Gain 5x Titanium drops.", "New buff: Gain 5x Titanium drops");
    /** Source: SkyHanni HotxPatterns.kt; OBSERVED */
    static final TextPattern CURRENT = TextPattern.of("menu.mining.sky_mall_current",
            "(?i)(?:(?:your|the) )?current (?:sky mall )?(?:effect|buff)(?: is)?\\s*:?",
            "Your Current Effect", "Current Effect:", "Your current buff is:");

    private ValuePublisher<String> label;
    private ValuePublisher<String> buff;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> left;
    private ValuePublisher<Boolean> wanted;
    private ValuePublisher<Boolean> show;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState skyblock;
    private InstantSource clock;
    private Values values;
    private SkyMallDay reading;
    private Instant headerAt;
    private boolean mallHeader;
    private boolean hud;
    private boolean remind;
    private long ending;
    private Set<Kind> selected;
    private long today;
    private long seconds;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        skyblock = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        label = context.own(values.publish(LABEL));
        buff = context.own(values.publish(BUFF));
        state = context.own(values.publish(STATE));
        left = context.own(values.publish(LEFT));
        wanted = context.own(values.publish(WANTED));
        show = context.own(values.publish(SHOW));

        Settings settings = context.service(Settings.class);
        configure(settings);
        for (var setting : List.of(HUD, ALERT, REMIND, ENDING)) {
            context.own(settings.onChange(setting, ignored -> {
                configure(settings);
                publish();
            }));
        }
        seconds = -1;
        reload();
        context.on(ProfileChanged.class, ignored -> reload());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reload()));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), HEADER, match -> {
            headerAt = clock.instant();
            mallHeader = NAME.equals(match.group("perk"));
            if (mallHeader) perk(false, false);
        }));
        context.own(chat.on(context.featureId(), ROLL, match -> chatRoll(match.group("text").strip())));
        context.on(MenuChanged.class, event -> event.menu().filter(menu -> TYPE.equals(menu.type()))
                .flatMap(menu -> menu.item(NAME)).ifPresent(this::read));
        context.scheduler().every(20, this::tick);
    }

    private void configure(Settings settings) {
        hud = settings.get(HUD);
        selected = SkyMallBuff.parseList(settings.get(ALERT));
        remind = settings.get(REMIND);
        ending = settings.get(ENDING);
    }

    private void reload() {
        headerAt = null;
        reading = SkyMallDay.restore(tracker.label("day").orElse(""));
        updateClock(clock.instant());
        publish();
    }

    private void perk(boolean off, boolean locked) {
        store(new SkyMallDay(reading.kind(), reading.text(), reading.day(), off, locked));
    }

    private void store(SkyMallDay next) {
        if (!next.equals(reading)) {
            reading = next;
            tracker.setLabel("day", next.save());
            updateClock(clock.instant());
            publish();
        }
    }

    private void chatRoll(String text) {
        Instant now = clock.instant();
        boolean paired = headerAt != null && !now.isBefore(headerAt) && !now.isAfter(headerAt.plusSeconds(3));
        headerAt = null;
        if (text.isEmpty() || (paired && !mallHeader)) return;
        Kind kind = SkyMallBuff.classify(text);
        if (kind == Kind.UNKNOWN) {
            if (!paired) return;
            skyblock.reportUnparsed("chat.mining.sky_mall_buff", text);
        }
        long day = SkyblockCalendar.dayIndex(now);
        if (remaining(now, day) <= 90) day++;
        accept(kind, text, day, "chat");
    }

    private void read(MenuItem item) {
        List<String> lore = item.lore();
        var status = HotmPerk.read(item.name(), lore).state();
        if (status == HotmPerk.State.DISABLED || status == HotmPerk.State.LOCKED) {
            perk(status == HotmPerk.State.DISABLED, status == HotmPerk.State.LOCKED);
            return;
        }
        boolean current = false;
        for (int i = 0; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (!current) {
                current = CURRENT.compiled().matcher(line).matches();
            } else if (!line.isEmpty()) {
                var bullet = MiningPatterns.BULLET.compiled().matcher(line);
                if (!bullet.matches()) return;
                String text = bullet.group("text");
                Kind kind = SkyMallBuff.classify(text);
                if (kind == Kind.UNKNOWN && i + 1 < lore.size()) {
                    text += " " + lore.get(i + 1).strip();
                    kind = SkyMallBuff.classify(text);
                }
                if (kind != Kind.UNKNOWN) accept(kind, text, SkyblockCalendar.dayIndex(clock.instant()), "menu");
                return;
            }
        }
    }

    private void accept(Kind kind, String text, long day, String source) {
        boolean changed = reading.day() != day || reading.kind() != kind;
        String display = SkyMallBuff.label(text);
        if (display.isEmpty()) display = kind.fallback;
        store(new SkyMallDay(kind, display, day, false, false));
        if (!changed) return;
        boolean notify = selected.contains(kind);
        triggers.fire(Id.of(ID + "_changed"), Map.of("buff", kind.key(), "text", display,
                "wanted", notify, "source", source));
        boolean onIsland = mining();
        if (notify && onIsland) {
            alerts.notice("minecraft:golden_pickaxe", "Sky Mall · " + display, 2);
            alerts.sound(Alerts.Sound.PING);
        }
        // Tracker totals retain delivery dates across restarts and profile switches. Zero means unset.
        tracker.replace("pending", notify && !onIsland ? day + 1 : 0);
    }

    private boolean mining() {
        return MINING.contains(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private void publish() {
        String status = reading.state(today);
        boolean active = status.equals("active");
        if (active) {
            label.set(reading.text());
            buff.set(reading.kind().key());
        } else {
            label.clear();
            buff.clear();
        }
        state.set(status);
        wanted.set(active && selected.contains(reading.kind()));
        show.set(hud && (active || status.equals("stale")));
    }

    private static long remaining(Instant now, long day) {
        return SkyblockCalendar.startOfDay(day + 1).getEpochSecond() - now.getEpochSecond();
    }

    private void updateClock(Instant now) {
        today = SkyblockCalendar.dayIndex(now);
        long next = remaining(now, today);
        // Once an early roll arrives, its expiry is a full day beyond the nearby boundary.
        if (reading.day() == today + 1 && next <= 90) {
            today++;
            next = remaining(now, today);
        }
        if (next != seconds) {
            seconds = next;
            left.set(next);
        }
    }

    private void tick() {
        long previous = today;
        updateClock(clock.instant());
        if (today != previous) publish();
        if (!reading.state(today).equals("active") || !selected.contains(reading.kind()) || !mining()) return;
        long stamp = today + 1;
        if (remind && tracker.total("pending") == stamp && tracker.total("reminded") != stamp) {
            tracker.replace("reminded", stamp);
            alerts.line("Sky Mall · " + reading.text(), 3);
        }
        if (ending > 0 && seconds <= ending && tracker.total("ended") != stamp) {
            tracker.replace("ended", stamp);
            alerts.line("Sky Mall · " + reading.text() + " ends in "
                    + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)), 3);
            triggers.fire(Id.of(ID + "_ending"), Map.of("buff", reading.kind().key(), "seconds", seconds));
        }
    }
}
