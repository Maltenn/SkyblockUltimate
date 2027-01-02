package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ExpSharePatterns.*;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** One atomic observation. Missing slots in a successful reading were explicitly empty. */
record ExpShareReading(List<Pet> pets, long readAt, int taming, boolean kuudra) {
    static final ExpShareReading NEW = new ExpShareReading(List.of(), -1, -1, false);

    record Pet(int slot, String name, String type, Optional<Rarity> tier, int level, String held, String skill) {
        boolean maxed() {
            // Only type decides the cap. Never infer a tier for active-pet matching.
            return level >= new PetLeveling(type, tier.orElse(Rarity.COMMON)).cap();
        }

        boolean boosted() {
            return held.equals("PET_ITEM_EXP_SHARE");
        }
    }

    static Optional<List<Pet>> read(Menu menu, List<SkyblockItem> items) {
        if (!menu.type().equals("exp_sharing")) return Optional.empty();
        PetInfo[] info = pair(menu, items);
        List<Pet> pets = new ArrayList<>();
        for (int slot = 30; slot <= 32; slot++) {
            MenuItem cell = menu.item(slot).orElse(null);
            if (cell == null) return Optional.empty();
            if (EMPTY.compiled().matcher(cell.name()).matches()) continue;
            var match = PET.compiled().matcher(cell.name().strip());
            if (!match.matches()) return Optional.empty();
            String name = match.group("name");
            int level = Integer.parseInt(match.group("level").replace(",", ""));
            String type = PetSkills.typeOf(name);
            String held = "";
            String skill = "";
            for (String line : cell.lore()) {
                var item = HELD.compiled().matcher(line.strip());
                if (item.matches()) {
                    held = item.group("item");
                    if (SHARE.compiled().matcher(held).matches()) held = "PET_ITEM_EXP_SHARE";
                }
                var kind = SKILL.compiled().matcher(line.strip());
                if (kind.matches()) skill = kind.group("skill");
            }
            PetInfo pet = info[slot - 30];
            if (pet != null) {
                type = pet.type();
                held = pet.heldItem().orElse(held);
                level = pet.level().orElseGet(() -> new PetLeveling(pet.type(), pet.tier()).levelAt(pet.exp()).level());
            }
            if (level > 200 || name.isBlank()) return Optional.empty();
            pets.add(new Pet(slot, name, type, Optional.ofNullable(pet).map(PetInfo::tier), level, held, skill));
        }
        return Optional.of(List.copyOf(pets));
    }

    /** The shared pets' own data, for their exact XP. Empty without a full match. */
    static List<PetInfo> exact(Menu menu, List<SkyblockItem> items) {
        return Arrays.stream(pair(menu, items)).filter(Objects::nonNull).toList();
    }

    private static PetInfo[] pair(Menu menu, List<SkyblockItem> items) {
        PetInfo[] result = new PetInfo[3];
        int index = 0;
        for (MenuItem cell : menu.items()) {
            if (cell.skyblockId().isEmpty()) continue;
            if (index >= items.size()) return new PetInfo[3];
            SkyblockItem item = items.get(index++);
            if (!item.name().equals(cell.name())) return new PetInfo[3];
            if (cell.slot() >= 30 && cell.slot() <= 32) result[cell.slot() - 30] = item.pet().orElse(null);
        }
        return index == items.size() ? result : new PetInfo[3];
    }

    ExpShareReading taming(int level) {
        return level >= 0 && level <= 60 ? new ExpShareReading(pets, readAt, level, kuudra) : this;
    }

    /** "Taming XLIX➜L" in chat, before anybody opens the menu again. */
    ExpShareReading risen(String what) {
        var step = PayoutPatterns.LEVEL_STEP.compiled().matcher(what);
        return step.matches() && step.group("name").equals("Taming") ? taming(SlotText.level(step.group("to"))) : this;
    }

    ExpShareReading learn(Menu menu) {
        if (menu.type().equals("your_skills")) {
            for (MenuItem cell : menu.items()) {
                String name = cell.name().strip();
                if (!name.startsWith("Taming ")) continue;
                var match = ItemPatterns.LEVELLED.compiled().matcher(name);
                if (match.matches()) return taming(SlotText.level(match.group("level")));
            }
        } else if (!kuudra && menu.type().equals("pets")) {
            for (MenuItem cell : menu.items()) {
                var match = PET.compiled().matcher(cell.name());
                if (match.matches() && match.group("name").equalsIgnoreCase("Kuudra")) {
                    return new ExpShareReading(pets, readAt, taming, true);
                }
            }
        }
        return this;
    }

    String save() {
        StringBuilder data = new StringBuilder().append(readAt).append('|').append(taming).append('|').append(kuudra);
        for (Pet pet : pets) {
            data.append('|').append(pet.slot).append('|').append(pet.name).append('|').append(pet.type)
                    .append('|').append(pet.tier.map(Enum::name).orElse("")).append('|').append(pet.level)
                    .append('|').append(pet.held).append('|').append(pet.skill);
        }
        String body = data.toString();
        return body.hashCode() + "|" + body;
    }

    static ExpShareReading load(String label) {
        try {
            String[] fields = label.split("\\|", -1);
            if (fields.length < 4 || fields.length > 25 || (fields.length - 4) % 7 != 0) return NEW;
            List<Pet> pets = new ArrayList<>();
            for (int i = 4; i < fields.length; i += 7) {
                var tier = fields[i + 3].isEmpty() ? Optional.<Rarity>empty() : Optional.of(Rarity.valueOf(fields[i + 3]));
                pets.add(new Pet(Integer.parseInt(fields[i]), fields[i + 1], fields[i + 2], tier,
                        Integer.parseInt(fields[i + 4]), fields[i + 5], fields[i + 6]));
            }
            var result = new ExpShareReading(List.copyOf(pets), Long.parseLong(fields[1]),
                    Integer.parseInt(fields[2]), Boolean.parseBoolean(fields[3]));
            return result.save().equals(label) ? result : NEW;
        } catch (IllegalArgumentException badLabel) {
            return NEW;
        }
    }
}
