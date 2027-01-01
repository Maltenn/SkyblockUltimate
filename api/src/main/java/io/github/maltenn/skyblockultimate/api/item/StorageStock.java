package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.skyblock.PetPatterns;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Optional;

/** What the Ender Chest, Backpack and Personal Vault pages held when the player last opened them. A page never opened is not listed. */
@Experimental
public record StorageStock(List<Page> pages) {
    // Shared with the storage preview (sources and catalogue in StoragePatterns).
    public static final TextPattern ENDER = TextPattern.anchored("menu.storage.ender_page", "Ender Chest",
            "Ender Chest(?: \\((?<page>[1-9][0-9]?)/(?<pages>[1-9][0-9]?)\\))?",
            "Ender Chest (2/9)", "Ender Chest (1/9)", "Ender Chest (4/5)", "Ender Chest");
    public static final TextPattern BACKPACK = TextPattern.anchored("menu.storage.backpack_page", "Backpack",
            "\\S.* Backpack(?: ✦)? \\(Slot #(?<slot>[1-9][0-9]?)\\)",
            "Jumbo Backpack (Slot #2)", "Jumbo Backpack (Slot #6)", "Jumbo Backpack (Slot #4)", "Small Backpack (Slot #12)",
            "Small Backpack ✦ (Slot #9)");
    public static final TextPattern VAULT = TextPattern.anchored("menu.storage.vault", "Personal Vault",
            "Personal Vault", "Personal Vault");
    public static final TextPattern VISITED = TextPattern.anchored("menu.storage.vault_visited", "s Profile",
            "To .+'s Profile", "To Player1's Profile");

    /** A vault reached through another player's profile belongs to them. */
    public static boolean visited(Menu menu) {
        return menu.items().stream().anyMatch(item -> item.skyblockId().isEmpty()
                && item.lore().stream().anyMatch(line -> VISITED.compiled().matcher(line.strip()).matches()));
    }

    /** Published by the storage preview while the profile is known. */
    public static final ValueKey<StorageStock> STOCK = ValueKey.of("items.storage_stock", StorageStock.class);

    public StorageStock {
        pages = List.copyOf(pages);
    }

    /**
     * @param storage {@code ender_chest}, {@code backpack} or {@code personal_vault}
     * @param number the Ender Chest page or Backpack slot, from 1
     * @param readMillis when it was last open, epoch ms
     */
    @Experimental
    public record Page(String storage, int number, long readMillis, List<Entry> entries) {
        public Page {
            entries = List.copyOf(entries);
        }
    }

    /**
     * One slot with a SkyBlock item.
     *
     * @param priceKey what {@code Prices} knows it by
     * @param fingerprint tells this very item from others of its kind, see {@link #fingerprint(String)}
     */
    @Experimental
    public record Entry(String priceKey, Optional<String> fingerprint, String name, int count, boolean soulbound,
                        UpgradeValue upgrades) {
        public Entry(String priceKey, Optional<String> fingerprint, String name, int count, boolean soulbound) {
            this(priceKey, fingerprint, name, count, soulbound, UpgradeValue.NONE);
        }

        /** What to ask {@code Prices} for its worth: {@link #priceKey}, for a trained pet with its level. */
        public String copyKey() { return StorageStock.copyKey(priceKey, name); }
    }

    /**
     * The key of a stored item's price as {@code Prices.copyKey} writes it, as far as its name tells: a pet shows its level
     * ({@code [Lvl 100] Bee} is {@code BEE;4+100}), but not its skin. Anything else keeps its key.
     */
    @Experimental
    public static String copyKey(String priceKey, String name) {
        if (priceKey.indexOf(';') < 0) return priceKey;
        var pet = PetPatterns.LABEL.compiled().matcher(name);
        if (!pet.matches()) return priceKey;
        int level = Integer.parseInt(pet.group("level").replace(",", ""));
        return priceKey + (level >= 200 ? "+200" : level >= 100 ? "+100" : "");
    }

    /** A short one-way form of an item's own id, so that the id itself is never stored. */
    public static String fingerprint(String uuid) {
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < uuid.length(); i++) hash = (hash ^ uuid.charAt(i)) * 0x100000001b3L;
        return Long.toUnsignedString(hash, 36);
    }
}
