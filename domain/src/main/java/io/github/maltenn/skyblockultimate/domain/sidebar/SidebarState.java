package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.UnparsedReport;
import java.util.Objects;
import java.util.Optional;

/**
 * Publishes what the sidebar says as values ({@link SkyblockValues}) and events
 * ({@link SidebarChanged}, {@link PurseChanged}, {@link AreaChanged}). It runs only when the
 * sidebar actually changed, and only on SkyBlock.
 *
 * <p>A line that is missing from one update keeps its last value, because the sidebar flickers
 * while Hypixel rewrites it during events.
 */
public final class SidebarState {
    private final SidebarParser parser;
    private final PublishedValues values;
    private final SimpleEventBus events;
    private final UnparsedReport unparsed;
    private Sidebar sidebar = Sidebar.EMPTY;
    private Long lastPurse;
    private String lastArea;
    private String server;

    public SidebarState(SidebarParser parser, PublishedValues values, SimpleEventBus events, UnparsedReport unparsed) {
        this.parser = Objects.requireNonNull(parser);
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
        this.unparsed = Objects.requireNonNull(unparsed);
    }

    /** Applies a changed sidebar. Call only while on SkyBlock. */
    public void accept(Facts.Scoreboard fact) {
        ParsedSidebar read = parser.parse(fact);
        read.sidebar().unparsed().forEach(line -> unparsed.add("sidebar", line));

        String title = read.sidebar().title().strip();
        if (title.isEmpty()) values.clear(SkyblockValues.GUEST);
        else values.set(SkyblockValues.GUEST, parser.guestTitle(title));
        values.setIfPresent(SkyblockValues.BITS, read.bits());
        // A new server first ends the old layout, so the same code there counts as news.
        if (read.server().isPresent() && !read.server().get().equals(server)) {
            server = read.server().get();
            values.clear(SkyblockValues.MINESHAFT_LAYOUT);
        }
        values.setIfPresent(SkyblockValues.SERVER, read.server());
        values.setIfPresent(SkyblockValues.MINESHAFT_LAYOUT, read.shaftLayout());
        values.setIfPresent(SkyblockValues.DATE, read.date());
        values.setIfPresent(SkyblockValues.TIME, read.time());
        values.set(SkyblockValues.TIME_VISIBLE, read.time().isPresent());
        if (read.profileMode().isEmpty() && parser.plainTitle(read.sidebar().title())) {
            values.clear(SkyblockValues.PROFILE_MODE);
        } else {
            values.setIfPresent(SkyblockValues.PROFILE_MODE, read.profileMode());
        }
        values.setIfPresent(SkyblockValues.OBJECTIVE, read.objective());
        values.setIfPresent(SkyblockValues.COPPER, read.copper());
        values.setIfPresent(SkyblockValues.BRASS, read.copper());
        values.setIfPresent(SkyblockValues.SOWDUST, read.sowdust());
        values.setIfPresent(SkyblockValues.MOTES_EXACT, read.motes());
        values.setIfPresent(SkyblockValues.MOTES, read.motes().map(Double::longValue));
        values.setIfPresent(SkyblockValues.NORTH_STARS, read.northStars());

        if (read.purse().isPresent() && !read.purse().get().equals(lastPurse)) {
            Long previous = lastPurse;
            lastPurse = read.purse().get();
            values.set(SkyblockValues.PURSE, lastPurse);
            if (previous != null) {
                events.post(new PurseChanged(previous, lastPurse));
            }
        }
        if (read.area().isPresent() && !read.area().get().equals(lastArea)) {
            Optional<String> previous = Optional.ofNullable(lastArea);
            lastArea = read.area().get();
            values.set(SkyblockValues.AREA, lastArea);
            events.post(new AreaChanged(previous, lastArea));
        }
        if (!read.sidebar().lines().equals(sidebar.lines()) || !read.sidebar().title().equals(sidebar.title())
                || !read.sidebar().barPercent().equals(sidebar.barPercent())
                || !read.sidebar().symbolColors().equals(sidebar.symbolColors())) {
            sidebar = read.sidebar();
            events.post(new SidebarChanged(sidebar));
        }
    }

    /** The last sidebar read, empty outside SkyBlock. */
    public Sidebar sidebar() {
        return sidebar;
    }

    /** Forgets everything and withdraws the values: the player left SkyBlock. */
    public void leaveSkyblock() {
        values.withdrawAll();
        sidebar = Sidebar.EMPTY;
        lastPurse = null;
        lastArea = null;
        server = null;
    }

    /**
     * The tab list of a new server arrives before its sidebar. Name the server at once, so features
     * neither file that tab under another server nor reset it when the sidebar follows. A warp has
     * withdrawn the old id by then, so there is nothing to compare with.
     * Live recording 2026-12-14: location {@code mini13DV} is sidebar {@code m13DV}. Other names wait.
     */
    public void changeServer(String locationName) {
        values.set(SkyblockValues.TIME_VISIBLE, false);
        serverId(locationName).ifPresent(id -> values.set(SkyblockValues.SERVER, id));
    }

    private static Optional<String> serverId(String locationName) {
        return locationName.matches("mini\\d+[A-Z]+") ? Optional.of("m" + locationName.substring(4)) : Optional.empty();
    }

    /**
     * Another server is another mineshaft. Call before anyone hears of the new island, so nobody takes the old layout
     * for the new one. The sidebar can be first and have named the new server and its layout already: that stays.
     */
    public void endLayout(String locationName) {
        String next = serverId(locationName).orElse(null);
        if (next == null || !next.equals(server)) values.clear(SkyblockValues.MINESHAFT_LAYOUT);
        server = next;
    }

    /** Area and objective are per island: forget them when the island changes; keep currencies. */
    public void changeIsland() {
        values.set(SkyblockValues.TIME_VISIBLE, false);
        values.clear(SkyblockValues.GUEST);
        lastArea = null;
        values.clear(SkyblockValues.AREA);
        values.clear(SkyblockValues.OBJECTIVE);
    }
}
