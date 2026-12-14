package io.github.maltenn.skyblockultimate.domain.session;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarState;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Turns the fact stream into the current game state, on the client thread.
 *
 * <p>For now it owns four things: the {@link GameContext} that drives feature activation (from
 * the Hypixel Mod API, never from the scoreboard), chat dispatch, the sidebar values (purse, bits,
 * area) and the published {@link Values}, and the latest raw snapshots of
 * sidebar, tab list, action bar and open menu. Typed per-domain parsers (docs/architecture.md
 * section 5.2) are built on top of these snapshots and move out of this class as they appear.
 */
public final class GameSession {
    private final Kernel kernel;
    private final ChatDispatcher chat;
    private final ValueRegistry values;
    private final SidebarState sidebar;

    private boolean onHypixel;
    private Facts.Location location;
    private GameContext context = GameContext.NOWHERE;
    private Facts.Scoreboard scoreboard = new Facts.Scoreboard(GameText.EMPTY, List.of());
    private Facts.TabList tabList = new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of());
    private GameText actionBar = GameText.EMPTY;
    private Facts.MenuOpened menu;
    private Facts.MenuContents menuContents;
    private long factsSeen;

    public GameSession(Kernel kernel, ChatDispatcher chat) {
        this.kernel = Objects.requireNonNull(kernel);
        this.chat = Objects.requireNonNull(chat);
        // The session provides the published game state, so it also provides the service for it.
        this.values = new ValueRegistry(kernel.clientThread());
        kernel.services().register(Values.class, values);
        this.sidebar = new SidebarState(values, kernel.events());
    }

    /** Applies one fact. Must run on the client thread. */
    public void accept(Fact fact) {
        kernel.clientThread().check("GameSession.accept");
        factsSeen++;
        switch (fact) {
            case Facts.Connection connection -> {
                onHypixel = false;
                location = null;
                menu = null;
                menuContents = null;
                updateContext();
            }
            case Facts.HypixelHello hello -> {
                onHypixel = true;
                updateContext();
            }
            case Facts.Location newLocation -> {
                onHypixel = true;
                location = newLocation;
                updateContext();
            }
            case Facts.Chat line -> {
                if (line.actionBar()) {
                    actionBar = line.text();
                } else {
                    chat.dispatch(line.text().plain());
                }
            }
            case Facts.Scoreboard board -> {
                scoreboard = board;
                if (context.onSkyblock()) {
                    sidebar.accept(board);
                }
            }
            case Facts.TabList tab -> tabList = tab;
            case Facts.MenuOpened opened -> {
                menu = opened;
                menuContents = null;
            }
            case Facts.MenuContents contents -> {
                if (menu != null && menu.containerId() == contents.containerId()) {
                    menuContents = contents;
                }
            }
            case Facts.MenuClosed closed -> {
                if (menu != null && menu.containerId() == closed.containerId()) {
                    menu = null;
                    menuContents = null;
                }
            }
            default -> {
                // A fact type this version does not use yet (for example from a newer recording).
            }
        }
    }

    private void updateContext() {
        GameContext next;
        if (!onHypixel) {
            next = GameContext.NOWHERE;
        } else if (location != null && "SKYBLOCK".equalsIgnoreCase(location.serverType())) {
            next = GameContext.skyblock(location.mode());
        } else {
            next = new GameContext(true, false, Optional.empty());
        }
        if (next.equals(context)) {
            return;
        }
        GameContext previous = context;
        context = next;
        if (!next.onSkyblock()) {
            sidebar.leaveSkyblock();
        } else if (previous.onSkyblock()) {
            sidebar.changeIsland();
        }
        kernel.features().setContext(next);
        kernel.events().post(new GameContextChanged(previous, next));
        if (next.onSkyblock() && !previous.onSkyblock()) {
            // The sidebar can arrive before the location does: read what is already showing.
            // Not on an island change, where the snapshot still shows the island just left.
            sidebar.accept(scoreboard);
        }
    }

    /** Every published piece of game state (docs/architecture.md section 8.1). */
    public Values values() {
        return values;
    }

    public GameContext context() {
        return context;
    }

    /** The last Hypixel Mod API location, if any. */
    public Optional<Facts.Location> location() {
        return Optional.ofNullable(location);
    }

    public Facts.Scoreboard scoreboard() {
        return scoreboard;
    }

    public Facts.TabList tabList() {
        return tabList;
    }

    public GameText actionBar() {
        return actionBar;
    }

    public Optional<Facts.MenuOpened> menu() {
        return Optional.ofNullable(menu);
    }

    public Optional<Facts.MenuContents> menuContents() {
        return Optional.ofNullable(menuContents);
    }

    /** Facts applied since startup, for the debug report. */
    public long factsSeen() {
        return factsSeen;
    }
}
