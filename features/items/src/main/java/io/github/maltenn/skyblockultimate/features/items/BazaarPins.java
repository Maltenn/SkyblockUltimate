package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The player's favourite products beside every Bazaar page, with what one costs now and how that moved today.
 * A click on one sends a single {@code /bz} for it, as typing it would.
 */
@RegisterFeature(id = "items.bazaar_pins")
public final class BazaarPins implements Feature {
    private static final String ID = "items.bazaar_pins";
    public static final Setting<String> LIST = Setting.text(ID + ".list", "");

    private Settings settings;
    private Prices prices;
    private MenuPanels panels;
    private InstantSource clock;
    private ListEditor editor;
    private BazaarPinBook book;
    private Map<Element, PanelPart> parts = Map.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        panels = context.service(MenuPanels.class);
        clock = context.service(InstantSource.class);
        editor = context.service(ListEditor.class);
        book = new BazaarPinBook(settings, prices);
        parts = Map.of();
        context.own(settings.onChange(LIST, ignored -> panels.refresh()));
        context.own(settings.onChange(PriceAlerts.LIST, ignored -> panels.refresh()));
        context.own(panels.add(context.featureId(), this::panel, element -> Optional.ofNullable(parts.get(element))));
    }

    private Element panel(MenuContents contents) {
        parts = Map.of();
        var menu = contents.menu().orElse(null);
        if (menu == null) return Element.EMPTY;
        var view = BazaarMenus.view(menu);
        boolean product = view.page() == BazaarMenus.Page.PRODUCT;
        if (!product && !menu.type().equals("bazaar_category")) return Element.EMPTY;
        String open = BazaarMenus.openProduct(menu, prices).orElse(null);
        var ids = book.ids();
        if (ids.isEmpty() && open == null) return Element.EMPTY;
        var found = new IdentityHashMap<Element, PanelPart>();
        var rows = new ArrayList<Element>();
        var alerts = AlertList.parse(settings.get(PriceAlerts.LIST));
        for (String id : ids) {
            String name = AlertList.name(id, prices);
            var buy = prices.bazaarBuy(id);
            var change = BazaarPinBook.change(id, prices);
            String value = buy.isEmpty() ? "" : Format.coins(buy.getAsDouble())
                    + (change.isPresent() ? " " + BazaarPinBook.percent(change.getAsDouble()) : "");
            Element row = id.equals(open) ? Ui.keyItemRow(id, name, value, Tone.NEUTRAL) : Ui.itemRow(id, name, value);
            var lore = new ArrayList<String>();
            buy.ifPresent(coins -> lore.add("Buy now: " + Format.coins(coins)));
            prices.bazaarSell(id).ifPresent(coins -> lore.add("Sell now: " + Format.coins(coins)));
            change.ifPresent(percent -> lore.add(book.since(id, clock.instant()) + ": " + BazaarPinBook.percent(percent)));
            alerts.stream().filter(alert -> alert.id().equals(id)).forEach(alert -> lore.add("Alert " + alert.words()));
            Optional<MenuButton> click = Optional.empty();
            if (!id.equals(open) && sendable(name)) {
                lore.add("Click to open");
                click = Optional.of(new MenuButton("bazaar_pin_open", "Open in the Bazaar", id, "bz " + name,
                        MenuButtons.State.NORMAL, false));
            }
            found.put(row, new PanelPart(Optional.of(new ItemTip(id, name, lore)), click));
            rows.add(row);
        }
        if (open != null) {
            boolean pinned = ids.contains(open);
            if (pinned || ids.size() < BazaarPinBook.LIMIT) {
                Element toggle = Ui.chip(pinned ? "Unpin" : "Pin this product", Tone.ACCENT);
                String id = open;
                found.put(toggle, PanelPart.local(() -> book.toggle(id)));
                rows.add(toggle);
            }
        }
        if (ids.size() > 1) {
            Element edit = Ui.chip("Edit list", Tone.ACCENT);
            found.put(edit, PanelPart.local(() -> editor.open(book)));
            rows.add(edit);
        }
        parts = found;
        return Ui.card(Ui.header("Pinned"), rows);
    }

    /** A name the command box takes: books and shards have signs a command may not carry. */
    private static boolean sendable(String name) {
        return name.length() <= 60 && name.chars().allMatch(c -> Character.isLetterOrDigit(c) || " '-.".indexOf(c) >= 0);
    }
}
