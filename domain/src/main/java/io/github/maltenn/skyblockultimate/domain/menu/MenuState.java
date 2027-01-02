package io.github.maltenn.skyblockultimate.domain.menu;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.domain.text.UnparsedReport;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The open menu: its type from the title ({@link MenuTypes}), its items as plain text, the
 * {@link SkyblockValues#MENU} value and {@link MenuChanged} events. Runs only on SkyBlock.
 */
public final class MenuState {
    private final PatternCatalog catalog;
    private final PublishedValues values;
    private final SimpleEventBus events;
    private final UnparsedReport unparsed;
    private int containerId = -1;
    private Menu menu;
    /** What the title may mean, while only the items can tell. */
    private MenuTypes.Recognised unproven;
    /** The open menu's slots as captured, for {@link #tooltip}. */
    private List<SlotItem> raw = List.of();

    public MenuState(PatternCatalog catalog, PublishedValues values, SimpleEventBus events, UnparsedReport unparsed) {
        this.catalog = Objects.requireNonNull(catalog);
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
        this.unparsed = Objects.requireNonNull(unparsed);
    }

    public void opened(Facts.MenuOpened opened) {
        String title = CleanText.clean(opened.title().plain()).strip();
        Optional<MenuTypes.Recognised> recognised = MenuTypes.recognise(catalog, title);
        // Supply the storage type to observers without promoting vanilla chests to SkyBlock menus.
        if (recognised.isEmpty() && catalog.compiled(MenuTypes.CHEST.pattern()).matcher(title).matches()) {
            recognised = Optional.of(new MenuTypes.Recognised(MenuTypes.CHEST.id(), Optional.empty()));
        }
        reportUnproven();
        if (recognised.isPresent() && MenuTypes.needsProof(catalog, recognised.get(), title)) {
            unproven = recognised.get();
            recognised = Optional.empty();
        } else if (recognised.isEmpty()) {
            unparsed.add("menu.title", title);
        }
        String type = recognised.map(MenuTypes.Recognised::type).orElse(Menu.UNKNOWN);
        Optional<String> detail = recognised.flatMap(MenuTypes.Recognised::detail);
        containerId = opened.containerId();
        raw = List.of();
        change(new Menu(type, title, detail, opened.containerSlots(), List.of()));
    }

    public void contents(Facts.MenuContents contents) {
        if (menu == null || contents.containerId() != containerId) {
            return;
        }
        List<SlotItem> before = raw;
        List<MenuItem> known = menu.items();
        List<MenuItem> items = new ArrayList<>(contents.items().size());
        for (int i = 0; i < contents.items().size(); i++) {
            // A repaint sends the whole page for one changed icon. The others say what they said.
            SlotItem slot = contents.items().get(i);
            items.add(i < before.size() && i < known.size() && slot.equals(before.get(i)) ? known.get(i) : item(slot));
        }
        raw = contents.items();
        String type = menu.type();
        Optional<String> detail = menu.titleDetail();
        if (unproven != null && MenuTypes.bazaarPage(catalog, items)) {
            type = unproven.type();
            detail = unproven.detail();
            unproven = null;
        }
        change(new Menu(type, menu.title(), detail, menu.slots(), items));
    }

    public void closed(Facts.MenuClosed closed) {
        if (menu != null && closed.containerId() == containerId) {
            close(false);
        }
    }

    /** Forget the menu without a fact, for example when the connection or island changes. */
    public void close() {
        close(true);
    }

    /** A title nothing proved is one we do not know. */
    private void reportUnproven() {
        if (unproven != null && menu != null) {
            unparsed.add("menu.title", menu.title());
        }
        unproven = null;
    }

    private void close(boolean reset) {
        reportUnproven();
        raw = List.of();
        if (menu != null) {
            change(null, reset);
        }
        containerId = -1;
    }

    public Optional<Menu> menu() {
        return Optional.ofNullable(menu);
    }

    /** The name and lore of a slot as the game wrote them, with colour codes. */
    public List<String> tooltip(int slot) {
        for (SlotItem item : raw) {
            if (item.slot() == slot) {
                List<String> lines = new ArrayList<>(item.lore().size() + 1);
                lines.add(item.name().formatted());
                for (GameText line : item.lore()) {
                    lines.add(line.formatted());
                }
                return lines;
            }
        }
        return List.of();
    }

    /** Read styles on demand. A colour code resets strikethrough just like an explicit reset. */
    public List<String> struckLore(int slot) {
        for (SlotItem item : raw) {
            if (item.slot() != slot) continue;
            List<String> spans = new ArrayList<>();
            for (GameText line : item.lore()) {
                String text = line.formatted();
                if (!text.contains("§m") && !text.contains("§M")) continue;
                boolean strike = false;
                StringBuilder span = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    if (c == '§' && i + 1 < text.length()) {
                        char code = Character.toLowerCase(text.charAt(++i));
                        if (code == 'm') strike = true;
                        else if (code == 'r' || Character.digit(code, 16) >= 0) strike = false;
                    } else if (strike) {
                        span.append(c);
                    } else if (!span.isEmpty()) {
                        spans.add(span.toString().strip());
                        span.setLength(0);
                    }
                }
                if (!span.isEmpty()) spans.add(span.toString().strip());
            }
            return List.copyOf(spans);
        }
        return List.of();
    }

    public void leaveSkyblock() {
        close();
        values.withdrawAll();
    }

    private void change(Menu next) {
        change(next, false);
    }

    private void change(Menu next, boolean reset) {
        Optional<Menu> previous = Optional.ofNullable(menu);
        menu = next;
        if (next == null || !next.known()) {
            values.clear(SkyblockValues.MENU);
        } else {
            values.set(SkyblockValues.MENU, next.type());
        }
        events.post(new MenuChanged(Optional.ofNullable(next), previous, reset));
    }

    private static char nameColor(String formatted) {
        for (int i = formatted.indexOf('\u00a7'); i >= 0 && i + 1 < formatted.length();
                i = formatted.indexOf('\u00a7', i + 2)) {
            char code = Character.toLowerCase(formatted.charAt(i + 1));
            if ("0123456789abcdef".indexOf(code) >= 0) return code;
        }
        return '\0';
    }

    static MenuItem item(SlotItem slot) {
        List<String> lore = new ArrayList<>(slot.lore().size());
        for (GameText line : slot.lore()) {
            lore.add(CleanText.clean(line.plain()));
        }
        return new MenuItem(slot.slot(), slot.itemId(), Optional.ofNullable(slot.skyblockId()), slot.count(),
                CleanText.clean(slot.name().plain()).strip(), lore, slot.glint(), nameColor(slot.name().formatted()),
                Optional.ofNullable(slot.pet()), Optional.ofNullable(slot.auctionItem()));
    }
}
