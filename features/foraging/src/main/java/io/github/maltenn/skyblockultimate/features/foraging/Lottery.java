package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;

/** Both Heart rolls arrive anywhere, including before the profile is known. */
@RegisterFeature(id = "foraging.lottery")
public final class Lottery implements Feature {
    private static final String ID = "foraging.lottery";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> BEEKEEPER = Setting.toggle(ID + ".beekeeper", true);
    public static final Setting<Boolean> ARRIVAL = Setting.toggle(ID + ".arrival_line", false);

    public static final ValueKey<String> LABEL = ValueKey.of(ID, String.class);
    public static final ValueKey<String> KIND = ValueKey.of(ID + "_kind", String.class);
    public static final ValueKey<String> STATE = ValueKey.of(ID + "_state", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_left", Long.class);
    public static final ValueKey<Boolean> HERE = ValueKey.of(ID + "_here", Boolean.class);
    public static final ValueKey<Boolean> SHOW = ValueKey.of(ID + "_show", Boolean.class);
    public static final ValueKey<String> BEE = ValueKey.of("foraging.beekeeper", String.class);
    public static final ValueKey<String> BEE_KIND = ValueKey.of("foraging.beekeeper_kind", String.class);
    public static final ValueKey<String> BEE_STATE = ValueKey.of("foraging.beekeeper_state", String.class);

    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState skyblock;
    private InstantSource clock;
    private Values values;
    private ValuePublisher<Long> left;
    private ValuePublisher<Boolean> here, show;
    private Slot lottery, bee;
    private String header;
    private Instant headerAt;
    private boolean attached;
    private long seconds;
    private Boolean useful, visible;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(context.featureId());
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        skyblock = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        left = context.own(values.publish(LEFT));
        here = context.own(values.publish(HERE));
        show = context.own(values.publish(SHOW));
        lottery = new Slot(context, "lottery", LABEL, KIND, STATE);
        bee = new Slot(context, "beekeeper", BEE, BEE_KIND, BEE_STATE);
        header = null;
        visible = useful = null;
        seconds = 0;
        profile(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.isPresent())));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> publish()));
        context.own(settings.onChange(HUD, ignored -> publish()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), LotteryPatterns.HEADER, match -> {
            header = match.group("perk");
            headerAt = clock.instant();
        }));
        context.own(chat.on(context.featureId(), LotteryPatterns.BUFF, match -> chat(match.group("text").strip())));
        context.on(MenuChanged.class, event -> event.menu().filter(m -> m.type().equals("heart_of_the_forest"))
                .ifPresent(menu -> {
                    menu.item("Lottery").ifPresent(item -> read(lottery, item));
                    menu.item("Beekeeper").ifPresent(item -> read(bee, item));
                }));
        context.scheduler().every(20, this::tick);
    }

    private void profile(boolean known) {
        if (attached) header = null;
        attached = known;
        lottery.load();
        bee.load();
        publish();
    }

    private void chat(String text) {
        Instant now = clock.instant();
        String perk = header;
        header = null;
        if (perk != null && (now.isBefore(headerAt) || now.isAfter(headerAt.plusSeconds(3)))) perk = null;
        if ("Sky Mall".equals(perk) || text.isEmpty()) return;
        long day = DailyRoll.chatDay(now);
        DailyRoll roll = LotteryPatterns.parse(text, day);
        if (roll == DailyRoll.EMPTY) {
            if (perk == null) return;
            skyblock.reportUnparsed("chat.foraging.daily_perk_buff", text);
            String label = LotteryPatterns.tidy(text);
            if (label.isBlank()) return;
            roll = new DailyRoll("unknown", label, day, false, false);
        }
        Slot slot = roll.bee() ? bee : lottery;
        if (perk != null) {
            Slot named = "Beekeeper".equals(perk) ? bee : lottery;
            if (named != slot && !roll.kind().equals("unknown")) return;
            slot = named;
        }
        slot.receive(roll, "chat", island());
    }

    private void read(Slot slot, MenuItem item) {
        var lore = item.lore();
        var status = HotfPerk.read(item.name(), lore).state();
        boolean off = status == HotfPerk.State.DISABLED;
        boolean locked = status == HotfPerk.State.LOCKED;
        if (off || locked) {
            slot.receive(new DailyRoll("unknown", "", -1, off, locked), "menu", island());
            return;
        }
        for (int i = 0; i + 1 < lore.size(); i++) {
            if (!LotteryPatterns.CURRENT.compiled().matcher(lore.get(i).strip()).matches()) continue;
            var bullet = LotteryPatterns.BULLET.compiled().matcher(lore.get(++i).strip());
            if (!bullet.matches()) return;
            StringBuilder text = new StringBuilder(bullet.group("text").strip());
            while (++i < lore.size() && !lore.get(i).isBlank() && !text.isEmpty() && text.charAt(text.length() - 1) != '.') {
                text.append(' ').append(lore.get(i).strip());
            }
            DailyRoll roll = LotteryPatterns.parse(text.toString(), SkyblockCalendar.dayIndex(clock.instant()));
            if (roll != DailyRoll.EMPTY && roll.bee() == (slot == bee)) slot.receive(roll, "menu", island());
            return;
        }
    }

    private String island() { return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")); }

    private final class Slot {
        private final String key;
        private final ValuePublisher<String> label, kind, state;
        private DailyRoll roll = DailyRoll.EMPTY;
        private DailyRoll published;
        private String status;
        private DailyRoll pending;
        private String source, origin;

        Slot(FeatureContext context, String key, ValueKey<String> text, ValueKey<String> type, ValueKey<String> mode) {
            this.key = key;
            label = context.own(values.publish(text));
            kind = context.own(values.publish(type));
            state = context.own(values.publish(mode));
        }

        void load() {
            roll = attached ? DailyRoll.restore(tracker.label(key).orElse("")) : DailyRoll.EMPTY;
            if (!roll.kind().equals("unknown") && roll.bee() != (this == bee)) roll = DailyRoll.EMPTY;
            if (attached && pending != null) receive(pending, source, origin);
            pending = null;
        }

        void receive(DailyRoll next, String from, String where) {
            if (!attached) {
                if (pending != null && from.equals("menu") && next.day() >= 0 && pending.day() > next.day()) return;
                pending = next;
                source = from;
                origin = where;
                return;
            }
            if (next.off() || next.locked()) {
                next = new DailyRoll(roll.kind(), roll.text(), roll.day(), next.off(), next.locked());
            } else if (from.equals("menu")) {
                next = roll.menu(next);
            }
            if (next.equals(roll)) return;
            boolean changed = roll.day() != next.day() || !roll.kind().equals(next.kind());
            roll = next;
            tracker.setLabel(key, roll.save());
            publish();
            if (changed && this == lottery) {
                boolean helps = roll.helps(where);
                tracker.replace("pending", helps ? 0 : roll.day() + 1);
                triggers.fire(Id.of(ID + "_changed"), Map.of("kind", roll.kind(), "text", roll.text(),
                        "here", helps, "source", from));
            }
        }

        void update(Instant now) {
            String next = roll.state(now);
            if (published == roll && next.equals(status)) return;
            if (!next.equals(status)) state.set(next);
            if (next.equals("active")) {
                if (!next.equals(status) || !published.text().equals(roll.text())) label.set(roll.text());
                if (!next.equals(status) || !published.kind().equals(roll.kind())) kind.set(roll.kind());
            } else if ("active".equals(status)) {
                label.clear();
                kind.clear();
            }
            published = roll;
            status = next;
        }
    }

    private void publish() {
        Instant now = clock.instant();
        lottery.update(now);
        bee.update(now);
        String island = island();
        boolean active = lottery.status.equals("active");
        boolean helps = active && lottery.roll.helps(island);
        boolean display = settings.get(HUD) && DailyRoll.foraging(island) && (active || lottery.status.equals("stale"));
        if (useful == null || useful != helps) here.set(helps);
        if (visible == null || visible != display) show.set(display);
        useful = helps;
        visible = display;
        long remaining = active ? SkyblockCalendar.startOfDay(lottery.roll.day() + 1).getEpochSecond()
                - now.getEpochSecond() : 0;
        if (remaining != seconds) {
            seconds = remaining;
            if (active) left.set(seconds);
            else left.clear();
        }
    }

    private void tick() {
        publish();
        if (!attached || !useful || !settings.get(ARRIVAL)) return;
        long stamp = lottery.roll.day() + 1;
        if (tracker.total("pending") == stamp && tracker.total("announced") != stamp) {
            tracker.replace("announced", stamp);
            alerts.asked("Lottery: " + lottery.roll.text(), 3);
        }
    }
}
