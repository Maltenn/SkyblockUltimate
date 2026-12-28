package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.LOADOUTS;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.SetBook.SetInfo;
import io.github.maltenn.skyblockultimate.features.items.SetBook.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The Loadouts menu (/loadouts). The armor and equipment sets of the Wardrobe are {@link Wardrobe}'s. */
@RegisterFeature(id = "items.loadouts")
public final class Loadouts implements Feature {
    static final String ID = "items.loadouts";
    public static final Setting<Boolean> NUMBERS = Setting.toggle(ID + ".numbers", true);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle(ID + ".highlight_equipped", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Long> PANEL_ROWS = Setting.wholeNumber(ID + ".panel_rows", 12, 4, 27).onlyIf(PANEL);
    public static final Setting<String> FAV_LOADOUTS = Setting.text(ID + ".favourites.loadouts", "");

    public static final ValueKey<Long> LOADOUT_SLOT = ValueKey.of("loadout.slot", Long.class);
    public static final ValueKey<String> LOADOUT_LABEL = ValueKey.of("loadout.label", String.class);
    public static final ValueKey<String> LOADOUT_PET = ValueKey.of("loadout.pet", String.class);
    public static final ValueKey<Long> LOADOUT_KNOWN = ValueKey.of("loadout.known", Long.class);

    private ValuePublisher<Long> slot, known;
    private ValuePublisher<String> label, pet;
    private Settings settings;
    private SetShelf shelf;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        slot = context.own(values.publish(LOADOUT_SLOT));
        label = context.own(values.publish(LOADOUT_LABEL));
        pet = context.own(values.publish(LOADOUT_PET));
        known = context.own(values.publish(LOADOUT_KNOWN));
        shelf = null;
        shelf = new SetShelf(context, context.service(Trackers.class).tracker(context.featureId()), null,
                Map.of(LOADOUTS, FAV_LOADOUTS), NUMBERS, HIGHLIGHT, this::publish);
        publish();
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), shelf::decorate));
        // One small card for what you wear, whichever of the two menus it came from. Each row names its menu.
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Armor set and loadout").hiddenByDefault()
                .placement(Placement.below(Id.of("items.sack_changes"), 4))
                .show(Show.WHEN_ACTIVE).activity(Wardrobe.SLOT, LOADOUT_SLOT).content(Loadouts::content)
                .preview(Wardrobe.SLOT, 3L).preview(Wardrobe.LABEL, "Necron")
                .preview(LOADOUT_SLOT, 7L).preview(LOADOUT_PET, "Golden Dragon").build()));
    }

    private void publish() {
        if (shelf == null) return; // still being built
        var loadout = shelf.publish(LOADOUTS, slot, label);
        loadout.flatMap(i -> shelf.book().pet(i.number())).ifPresentOrElse(pet::set, pet::clear);
        shelf.count(LOADOUTS, known);
    }

    Element panel(MenuContents contents) {
        Menu menu = contents.menu().orElse(null);
        if (menu == null || !settings.get(PANEL) || shelf.own(menu) == null) return Element.EMPTY;
        SetBook book = shelf.book();
        var entries = book.known(LOADOUTS).values();
        if (entries.isEmpty()) return Element.EMPTY;
        int page = SetBook.page(menu);
        List<Element> rows = new ArrayList<>();
        int limit = settings.get(PANEL_ROWS).intValue();
        for (var info : entries) {
            if (rows.size() == limit) break;
            String number = Integer.toString(info.number());
            if (info.page() != page) number += " · page " + info.page();
            if (info.state() == State.EQUIPPED) number += " ✓";
            if (book.favourite(LOADOUTS, info.number())) number += " ★";
            Tone tone = info.state() == State.EQUIPPED ? Tone.SUCCESS
                    : book.favourite(LOADOUTS, info.number()) ? Tone.ACCENT : Tone.NEUTRAL;
            rows.add(Ui.row(number, SetShelf.label(info), tone));
        }
        if (entries.size() > limit) rows.add(Ui.hint("+" + (entries.size() - limit) + " more"));
        if (book.pages(LOADOUTS) > 1 && entries.stream().map(SetInfo::page).distinct().count() == 1) {
            rows.add(Ui.hint("Open each page once to fill this list"));
        }
        return Ui.card(Ui.header("Loadouts"), rows);
    }

    static Element content(ValueReader values) {
        var armor = values.get(Wardrobe.SLOT);
        var loadout = values.get(LOADOUT_SLOT);
        if (armor.isEmpty() && loadout.isEmpty()) return Element.EMPTY;
        return Ui.card(
                armor.map(n -> Ui.row("Armor set", n + values.get(Wardrobe.LABEL).map(s -> " · " + s).orElse(""),
                        Tone.NEUTRAL)).orElse(Element.EMPTY),
                loadout.map(n -> Ui.row("Loadout", n + values.get(LOADOUT_PET).or(() -> values.get(LOADOUT_LABEL))
                        .map(s -> " · " + s).orElse(""), Tone.NEUTRAL)).orElse(Element.EMPTY));
    }
}
