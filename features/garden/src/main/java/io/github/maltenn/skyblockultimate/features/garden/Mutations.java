package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.garden.MutationTable.Mutation;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;

/** What a Greenhouse mutation grows from, on the mutation itself (sack, Bazaar, inventory, guide) and by command. */
@RegisterFeature(id = "garden.mutations", islands = {"garden"}, ownOnly = true)
public final class Mutations implements Feature, ModCommands.Command {
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("garden.mutations.tooltip", true);
    private static final MutationTable TABLE = MutationTable.BUNDLED;
    private static final int SHOWN = 8;

    private Settings settings;
    private Optional<SackStock> sacks = Optional.empty();
    private Map<String, Long> carried = Map.of();
    /** Tooltips ask every frame. Empty again whenever the stock changes. */
    private final Map<String, List<TooltipLine>> made = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        settings.get(TOOLTIP);
        var tooltips = context.service(Tooltips.class);
        context.own(tooltips.add(context.featureId(), this::lines));
        context.own(tooltips.addMenu(context.featureId(), (menu, item) -> icon(item)));
        context.own(context.service(ModCommands.class).add(context.featureId(), "mutation", this));
        var values = context.service(Values.class);
        sacks = values.get(SackStock.STOCK);
        context.own(values.observe(SackStock.STOCK, next -> {
            sacks = next;
            made.clear();
        }));
        context.on(InventorySnapshot.class, this::carry);
    }

    private void carry(InventorySnapshot snapshot) {
        var next = new HashMap<String, Long>();
        for (SkyblockItem item : snapshot.slots().values()) {
            if (TABLE.byId().containsKey(item.id())) next.merge(item.id(), (long) item.count(), Long::sum);
        }
        if (next.equals(carried)) return;
        carried = next;
        made.clear();
    }

    private OptionalLong stock(String id) {
        var sack = sacks.flatMap(s -> s.forItem(id));
        long inventory = carried.getOrDefault(id, 0L);
        return sack.isEmpty() && inventory == 0 ? OptionalLong.empty()
                : OptionalLong.of(inventory + sack.map(SackStock.Entry::amount).orElse(0L));
    }

    private List<TooltipLine> lines(SkyblockItem item) {
        return TABLE.byId().containsKey(item.id()) && settings.get(TOOLTIP) ? tips(item.id()) : List.of();
    }

    private List<TooltipLine> tips(String id) {
        return made.computeIfAbsent(id, key -> MutationTips.lines(TABLE.byId().get(key), this::stock));
    }

    /** Icons in the Greenhouse's guide carry no id. One that already tells how the plant grows is left alone. */
    private List<Tooltips.MenuLine> icon(MenuItem item) {
        if (item.skyblockId().isPresent() || item.lore().isEmpty() || !settings.get(TOOLTIP)) return List.of();
        var mutation = TABLE.forName(item.name());
        if (mutation.isEmpty()) return List.of();
        for (String line : item.lore()) {
            if (MutationPatterns.GROUND.compiled().matcher(line).matches()) return List.of();
        }
        int last = item.lore().size() - 1;
        // Lines put into a menu icon cannot wait for Shift.
        return tips(mutation.get().id()).stream().filter(line -> !line.detail()).map(line -> new Tooltips.MenuLine(last, line)).toList();
    }

    @Override
    public String run(String input) {
        if (!input.isEmpty()) {
            return MutationTips.line(TABLE.typed(input)
                    .orElseThrow(() -> new IllegalArgumentException("No single mutation is called " + input)));
        }
        if (sacks.isEmpty() && carried.isEmpty()) {
            throw new IllegalArgumentException("Name a mutation, or open your Mutations Sack first");
        }
        var ready = TABLE.byId().values().stream().filter(m -> MutationTips.inStock(m, this::stock))
                .sorted(Comparator.comparingInt(Mutation::rank).reversed()).map(Mutation::name).toList();
        if (ready.isEmpty()) return "Your mutations are not enough for another one yet";
        return "Your mutations are enough for " + ready.stream().limit(SHOWN).collect(Collectors.joining(", "))
                + (ready.size() > SHOWN ? " and " + (ready.size() - SHOWN) + " more" : "");
    }

    @Override
    public List<String> suggest(String typed) {
        return TABLE.byId().values().stream().map(Mutation::name).sorted().toList();
    }
}
