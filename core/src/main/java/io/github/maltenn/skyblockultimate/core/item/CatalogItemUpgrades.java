package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.GearFacts;
import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import io.github.maltenn.skyblockultimate.api.item.ItemNeed;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Supplier;

/** Follows daily catalog replacements without a second download. */
public record CatalogItemUpgrades(Supplier<ItemCatalog> catalog) implements ItemUpgrades {
    @Override
    public List<UpgradeCost> salvages(String id) {
        return catalog.get().salvages.getOrDefault(id.toUpperCase(Locale.ROOT), List.of());
    }

    @Override
    public boolean salvageable(String id) {
        return catalog.get().flag(id, ItemCatalog.SALVAGEABLE);
    }

    @Override
    public Optional<Boolean> auctionable(String id) {
        return catalog.get().answer(id, ItemCatalog.AUCTION_YES, ItemCatalog.AUCTION_NO);
    }

    @Override
    public Optional<Boolean> tradeable(String id) {
        return catalog.get().answer(id, ItemCatalog.TRADE_YES, ItemCatalog.TRADE_NO);
    }

    @Override
    public Optional<Binding> soulbound(String id) {
        return catalog.get().flag(id, ItemCatalog.SOLO) ? Optional.of(Binding.SOLO)
                : catalog.get().flag(id, ItemCatalog.COOP) ? Optional.of(Binding.COOP) : Optional.empty();
    }

    @Override
    public boolean dungeonConvertible(String id) {
        return catalog.get().flag(id, ItemCatalog.CONVERTS);
    }

    @Override
    public OptionalInt catacombsLevel(String id) {
        Integer level = catalog.get().catacombs.get(id.toUpperCase(Locale.ROOT));
        return level == null ? OptionalInt.empty() : OptionalInt.of(level);
    }

    @Override
    public List<ItemNeed> needs(String id) {
        return catalog.get().needs.getOrDefault(id.toUpperCase(Locale.ROOT), List.of());
    }

    @Override
    public Optional<String> source(String id) {
        return catalog.get().source(id);
    }

    @Override
    public OptionalInt defaultColor(String id) {
        return catalog.get().appearance(id).map(ItemAppearance::dyeColor).orElseGet(OptionalInt::empty);
    }

    @Override
    public Map<String, Integer> defaultColors() {
        return catalog.get().colors();
    }

    @Override
    public List<List<UpgradeCost>> starCosts(String id) {
        return catalog.get().stars.getOrDefault(id.toUpperCase(Locale.ROOT), List.of());
    }

    @Override
    public Optional<Prestige> prestige(String id) {
        return Optional.ofNullable(catalog.get().prestiges.get(id.toUpperCase(Locale.ROOT)));
    }

    @Override
    public Optional<String> previousTier(String id) {
        return Optional.ofNullable(catalog.get().previous.get(id.toUpperCase(Locale.ROOT)));
    }

    @Override
    public Map<String, List<UpgradeCost>> gemSlotCosts(String id) {
        return catalog.get().gemSlots.getOrDefault(id.toUpperCase(Locale.ROOT), Map.of());
    }

    @Override
    public Optional<CatalogFacts> facts(String id) {
        return Optional.ofNullable(catalog.get().facts.get(id.toUpperCase(Locale.ROOT)));
    }

    @Override
    public Optional<GearFacts> gear(String id) {
        return Optional.ofNullable(catalog.get().gear.get(id.toUpperCase(Locale.ROOT)));
    }

    @Override
    public Collection<GearFacts> allGear() {
        return catalog.get().gear.values();
    }

    @Override
    public Optional<MuseumEntry> museum(String id) {
        return Optional.ofNullable(catalog.get().museum.get(id.toUpperCase(Locale.ROOT)));
    }

    @Override
    public List<MuseumEntry> museumEntries() {
        return catalog.get().memberships;
    }
}
