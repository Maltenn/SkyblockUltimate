package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.api.item.GardenIconPatterns.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.ArrayList;
import java.util.List;

@RegisterFeature(id = "garden.level", islands = {"garden"}, ownOnly = true)
public final class GardenLevel implements Feature, Tooltips.ShiftProvider {
    static final ValueKey<Long> LEVEL = ValueKey.of("garden.level", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("garden.xp_total", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("garden.xp_left", Long.class);
    static final ValueKey<Long> PAST = ValueKey.of("garden.xp_past_max", Long.class);
    static final ValueKey<Long> SESSION = ValueKey.of("garden.xp_session", Long.class);
    static final ValueKey<String> ROW = ValueKey.of("garden.level_row", String.class);
    private static final TitleMatch LEVELS = new TitleMatch(MENU);
    private static final String LABEL = "total";
    private static final class Visit { long gain; }
    private static final Kept<Visit> VISIT = new Kept<>(Visit::new);

    private Values values;
    private SkyblockState state;
    private Tracker tracker;
    private Visit visit;
    private GardenXp reading;
    private int tab;
    private boolean profileKnown;
    private ValuePublisher<Long> level, total, left, past, session;
    private ValuePublisher<String> row;

    @Override public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        state = ctx.service(SkyblockState.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("garden_level"));
        level = ctx.own(values.publish(LEVEL));
        total = ctx.own(values.publish(TOTAL));
        left = ctx.own(values.publish(LEFT));
        past = ctx.own(values.publish(PAST));
        session = ctx.own(values.publish(SESSION));
        row = ctx.own(values.publish(ROW));
        visit = VISIT.open(ctx);
        load();
        profileKnown = values.get(SkyblockValues.PROFILE_ID).isPresent();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, next -> {
            visit = VISIT.of(values);
            // After a warp the tab list can arrive before the profile id. Its level is already this profile's.
            if (profileKnown) tab = 0;
            // So is a Desk page opened in those seconds, and it is newer than the saved total.
            GardenXp early = !profileKnown && next.isPresent() ? reading : null;
            profileKnown = next.isPresent();
            if (early != null) replace(early);
            else load();
        }));
        GardenTab.watch(ctx, "Garden Level", widget -> {
            var match = TAB.compiled().matcher(widget.map(TabWidget::header).orElse(""));
            tab = match.matches() ? GardenXp.parse(match.group("level")) : 0;
            publish();
        });
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), GAIN, match ->
                GardenTab.number(match.group("xp")).ifPresent(this::gain)));
        ctx.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        state.menu().ifPresent(this::menu);
        ctx.own(ctx.service(Tooltips.class).addWithShift(ctx.featureId(), this));
    }

    private void load() {
        reading = null;
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            String data = tracker.label(LABEL).orElse("");
            if (data.startsWith("v1:")) {
                try {
                    long xp = Long.parseLong(data.substring(3));
                    if (xp >= 0 && xp < Long.MAX_VALUE / 2) reading = GardenXp.from(xp);
                } catch (NumberFormatException damaged) {
                    // Wait for a fresh icon.
                }
            }
        }
        publish();
    }

    private void menu(Menu menu) {
        if (!LEVELS.test(menu.title())) return;
        var name = new LineMatcher(NAME);
        for (var item : menu.items()) {
            if (!name.matches(item.name())) continue;
            var xp = GardenXp.read(item.lore(), text -> state.reportUnparsed("garden.level", text));
            if (xp != null) {
                replace(xp);
                return;
            }
        }
    }

    private void gain(long amount) {
        visit.gain += amount;
        if (reading != null && reading.total() >= 0) replace(GardenXp.from(reading.total() + amount));
        else publish();
    }

    private void replace(GardenXp xp) {
        reading = xp;
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            tracker.setLabel("level", Integer.toString(xp.level())); // for the profile viewer
            if (xp.total() < 0) tracker.removeLabel(LABEL);
            else tracker.setLabel(LABEL, "v1:" + xp.total());
        }
        publish();
    }

    private static void put(ValuePublisher<Long> out, long n) {
        if (n >= 0) out.set(n);
        else out.clear();
    }

    private void publish() {
        GardenXp shown = reading != null ? reading : tab > 0 ? new GardenXp(tab, -1, "") : null;
        put(level, shown == null ? -1 : shown.level());
        put(total, shown == null ? -1 : shown.total());
        put(left, shown == null ? -1 : shown.left());
        put(past, shown == null ? -1 : shown.past());
        put(session, visit.gain > 0 || reading != null ? visit.gain : -1);
        if (shown == null) row.clear();
        else row.set(shown.row());
    }

    @Override public List<TooltipLine> lines(SkyblockItem item, boolean shift) {
        return iconLines(item.lore(), shift);
    }

    @Override public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        if (reading == null || lore.isEmpty() || !ICON.compiled().matcher(lore.getFirst().strip()).matches()) return List.of();
        var lines = new ArrayList<TooltipLine>();
        if (reading.left() > 0) lines.add(new TooltipLine(GardenXp.number(reading.left()) + " Garden XP left", TooltipLine.AQUA));
        if (visit.gain > 0) lines.add(new TooltipLine("+" + GardenXp.number(visit.gain) + " Garden XP this session", TooltipLine.GREEN));
        return lines;
    }
}
