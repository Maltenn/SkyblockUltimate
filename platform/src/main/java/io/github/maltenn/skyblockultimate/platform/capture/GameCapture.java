package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.platform.menu.ClientOnlyScreen;
import io.github.maltenn.skyblockultimate.platform.mixin.PlayerTabOverlayAccessor;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem.PetIdentity;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Turns what the client received into facts (docs/architecture.md section 5.1): chat and action
 * bar, connection changes, the sidebar, the tab list and container menus.
 *
 * <p>Sidebar, tab list and menu slots are read only on ticks after a packet changed them (the
 * mixin hooks set the flags), and a snapshot equal to the previous one is not sent again.
 * Everything here runs on the client thread.
 */
public final class GameCapture {
    /** Hypixel's sidebar has at most 15 lines; vanilla shows no more either. */
    private static final int MAX_SIDEBAR_LINES = 15;
    /** The tab list shows at most 80 entries (4 columns of 20). */
    private static final int MAX_TAB_ENTRIES = 80;
    private static final Comparator<PlayerScoreEntry> SIDEBAR_ORDER =
            Comparator.comparingInt(PlayerScoreEntry::value).reversed()
                    .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

    private final FactQueue queue;
    private List<String> gameHover = List.of();

    /** Shared with the immediately following ALLOW_GAME filter, before the fact queue drains. */
    List<String> gameHover() {
        return gameHover;
    }

    private Facts.Scoreboard lastScoreboard;
    private Facts.TabList lastTabList;
    private Facts.MenuContents lastMenuContents;
    private int openMenuId = -1;
    private long ticks;
    private Comparator<PlayerInfo> tabOrder;

    public GameCapture(FactQueue queue) {
        this.queue = Objects.requireNonNull(queue);
        CaptureHooks.titleSink = queue::offer;
        CaptureHooks.borderSink = queue::offer;
    }

    /** Registers the Fabric API listeners. Called once at startup. */
    public void register() {
        // The allow events, not GAME or CHAT: lines a chat filter hides must still be recorded.
        // Fabric stops asking at the first listener that says no, so capture runs in its own phase
        // ahead of the default one: a line another mod (SkyHanni, Skyblocker chat rules) or our
        // own filter hides is still seen by our features. Allow runs before any modify listener,
        // so the text is the server's.
        Identifier phase = Identifier.fromNamespaceAndPath("skyblockultimate", "capture");
        ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
        ClientReceiveMessageEvents.ALLOW_CHAT.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
        ClientReceiveMessageEvents.ALLOW_GAME.register(phase, (message, overlay) -> {
            gameHover = overlay ? List.of() : GameTexts.hovers(message);
            queue.offer(new Facts.Chat(GameTexts.of(message), overlay, gameHover));
            return true;
        });
        ClientReceiveMessageEvents.ALLOW_CHAT.register(phase, (message, signed, sender, params, time) -> {
            queue.offer(new Facts.Chat(GameTexts.of(message), false));
            return true;
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            forget();
            queue.offer(new Facts.Connection(true));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            forget();
            queue.offer(new Facts.Connection(false));
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ClientOnlyScreen) return;
            if (screen instanceof AbstractContainerScreen<?> container) {
                menuOpened(client, container);
                ScreenEvents.remove(screen).register(removed -> menuClosed(client, container));
            }
        });
    }

    private void forget() {
        CaptureHooks.reset();
        NetworkHooks.reset();
        lastScoreboard = null;
        lastTabList = null;
        lastMenuContents = null;
        openMenuId = -1;
    }

    /** Called once per client tick, before the queue is drained. */
    public void tick(Minecraft client) {
        ClientPacketListener connection = client.getConnection();
        if (connection == null) {
            return;
        }
        // A hook that is missing or unproven is replaced by re-reading every few ticks; the
        // comparison with the last snapshot keeps that from producing duplicate facts.
        ticks++;
        if (CaptureHooks.scoreboardChanged || CaptureHooks.SIDEBAR.pollDue(ticks)) {
            CaptureHooks.scoreboardChanged = false;
            Facts.Scoreboard board = readSidebar(connection.scoreboard());
            if (!board.equals(lastScoreboard)) {
                lastScoreboard = board;
                queue.offer(board);
            }
        }
        if (CaptureHooks.tabListChanged || CaptureHooks.TAB_LIST.pollDue(ticks)) {
            CaptureHooks.tabListChanged = false;
            Facts.TabList tab = readTabList(connection);
            if (!tab.equals(lastTabList)) {
                lastTabList = tab;
                queue.offer(tab);
            }
        }
        if (CaptureHooks.menuChanged || CaptureHooks.MENU.pollDue(ticks)) {
            CaptureHooks.menuChanged = false;
            if (client.gui.screen() instanceof AbstractContainerScreen<?> container
                    && !(container instanceof ClientOnlyScreen)
                    && container.getMenu().containerId == openMenuId) {
                captureContents(client, container);
            }
        }
    }

    private static Facts.Scoreboard readSidebar(Scoreboard scoreboard) {
        Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) {
            return new Facts.Scoreboard(GameText.EMPTY, List.of());
        }
        List<GameText> lines = scoreboard.listPlayerScores(objective).stream()
                .filter(entry -> !entry.isHidden())
                .sorted(SIDEBAR_ORDER)
                .limit(MAX_SIDEBAR_LINES)
                .map(entry -> GameTexts.of(
                        PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName())))
                .toList();
        return new Facts.Scoreboard(GameTexts.of(objective.getDisplayName()), lines);
    }

    private Facts.TabList readTabList(ClientPacketListener connection) {
        List<GameText> entries = connection.getListedOnlinePlayers().stream()
                .sorted(tabOrder())
                .limit(MAX_TAB_ENTRIES)
                .map(GameCapture::tabName)
                .toList();
        return new Facts.TabList(GameTexts.of(CaptureHooks.tabHeader), GameTexts.of(CaptureHooks.tabFooter), entries);
    }

    /**
     * Vanilla's tab list order. If the accessor mixin could not be installed, fall back to ordering
     * by name, which keeps the list stable instead of failing every tick.
     */
    private Comparator<PlayerInfo> tabOrder() {
        if (tabOrder == null) {
            try {
                tabOrder = PlayerTabOverlayAccessor.sbu$playerComparator();
            } catch (RuntimeException | LinkageError | AssertionError e) {
                tabOrder = Comparator.comparing(info -> info.getProfile().name(), String.CASE_INSENSITIVE_ORDER);
            }
        }
        return tabOrder;
    }

    private static GameText tabName(PlayerInfo info) {
        Component display = info.getTabListDisplayName();
        if (display != null) {
            return GameTexts.of(display);
        }
        return GameTexts.of(PlayerTeam.formatNameForTeam(info.getTeam(), Component.literal(info.getProfile().name())));
    }

    private void menuOpened(Minecraft client, AbstractContainerScreen<?> screen) {
        int id = screen.getMenu().containerId;
        if (id == openMenuId) {
            return; // Re-initialised after a window resize; still the same menu.
        }
        openMenuId = id;
        lastMenuContents = null;
        int containerSlots = (int) screen.getMenu().slots.stream()
                .filter(slot -> !isPlayerInventory(client, slot))
                .count();
        CaptureHooks.ARRIVAL.opened(id, containerSlots);
        queue.offer(new Facts.MenuOpened(id, GameTexts.of(screen.getTitle()), containerSlots));
        CaptureHooks.menuChanged = true;
    }

    private void captureContents(Minecraft client, AbstractContainerScreen<?> screen) {
        Facts.MenuContents contents = readMenu(client, screen);
        // The client builds blank slots before the first server update, and Hypixel fills some menus over two ticks.
        if (screen.getMenu() instanceof net.minecraft.world.inventory.ChestMenu && lastMenuContents == null
                && !CaptureHooks.ARRIVAL.whole(contents.items().size())) {
            // Look again next tick, also when no further packet comes.
            CaptureHooks.menuChanged |= !contents.items().isEmpty();
            return;
        }
        if (!contents.equals(lastMenuContents)) {
            lastMenuContents = contents;
            queue.offer(contents);
        }
    }

    private void menuClosed(Minecraft client, AbstractContainerScreen<?> screen) {
        if (screen instanceof ClientOnlyScreen) return;
        int id = screen.getMenu().containerId;
        if (id != openMenuId) {
            return;
        }
        // Include a local move followed by Escape in the same tick. Only in storage: a clicked button of a
        // SkyBlock menu also leaves its slot on this side until the server puts it back, or closes the menu.
        if (client.player != null && ownItems(screen.getTitle())) {
            captureContents(client, screen);
        }
        openMenuId = -1;
        lastMenuContents = null;
        queue.offer(new Facts.MenuClosed(id));
    }

    static boolean ownItems(Component title) {
        return MenuTypes.isStorage(GameTexts.title(title));
    }

    private static Facts.MenuContents readMenu(Minecraft client, AbstractContainerScreen<?> screen) {
        List<SlotItem> items = new ArrayList<>();
        for (Slot slot : screen.getMenu().slots) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || isPlayerInventory(client, slot)) {
                continue;
            }
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            var tag = data == null ? null : data.copyTag();
            String id = tag == null ? null : tag.getString("id").orElse(null);
            PetIdentity pet = tag == null ? null : tag.getString("petInfo")
                    .flatMap(json -> ItemReader.pet(json, ""))
                    .map(p -> new PetIdentity(p.uuid().orElse(null), p.tier(), p.active().orElse(null)))
                    .orElse(null);
            items.add(new SlotItem(
                    slot.index,
                    BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                    id,
                    stack.getCount(),
                    GameTexts.of(stack.getHoverName()),
                    lore(stack), stack.hasFoil(), pet));
        }
        return new Facts.MenuContents(screen.getMenu().containerId, items);
    }

    private static boolean isPlayerInventory(Minecraft client, Slot slot) {
        return client.player != null && slot.container == client.player.getInventory();
    }

    private static List<GameText> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) {
            return List.of();
        }
        return lore.lines().stream().map(GameTexts::of).toList();
    }
}
