package io.github.maltenn.skyblockultimate.domain.pet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PetReaderTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
    private final GameSession session = new GameSession(kernel,
            new ChatDispatcher(kernel.clientThread(), kernel.features()));
    private final List<PetReading> read = new ArrayList<>();

    @BeforeEach
    void start() {
        kernel.events().subscribe(Id.of("test"), PetReading.class, EventPriority.NORMAL, read::add);
        session.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    private void tab(String formattedPet, String... lines) {
        List<GameText> entries = new ArrayList<>(List.of(GameText.of("Info"), GameText.of("Pet:"),
                new GameText(formattedPet.replaceAll("§.", ""), formattedPet)));
        for (String line : lines) entries.add(GameText.of(line));
        session.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:player_head", "PET", 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    @Test
    void chatSaysWhoCameAndWhoWent() {
        for (String line : List.of("Autopet equipped your [Lvl 200] [335✦] Golden Dragon! VIEW RULE (3)",
                "You summoned your Rabbit ✦!", "You despawned your Rabbit!")) {
            session.accept(new Facts.Chat(GameText.of(line), false));
        }
        assertEquals(List.of(PetReading.identity("Golden Dragon", 200, false), PetReading.identity("Rabbit", 0, false),
                PetReading.identity("Rabbit", 0, true)), read);
    }

    @Test
    void theTabWidgetGivesLevelRarityAndProgress() {
        tab(" §7[Lvl 85] §6§lTiger", " 2,877.5/9.7k XP (29.7%)");
        assertEquals(new PetReading("Tiger", 85, Rarity.LEGENDARY, 2877.5, 9700, 29.7, null, false, false), read.getLast());
        tab(" §7[Lvl 100] [122✦] §6Golden Dragon", " MAX LEVEL", " ▸ 25,353,248 XP");
        PetReading max = read.getLast();
        assertTrue(max.max());
        assertEquals(25_353_248, max.xp());
        assertEquals(-1, max.required());
        assertEquals(Rarity.LEGENDARY, max.rarity(), "the colour of the name, not of the level or the skin mark");
        int level = 1;
        for (Object[] pair : new Object[][]{{"f", Rarity.COMMON}, {"a", Rarity.UNCOMMON}, {"9", Rarity.RARE}, {"5", Rarity.EPIC},
                {"d", Rarity.MYTHIC}, {"6§r", null}, {"8", null}}) {
            tab(" [Lvl " + level++ + "] §" + pair[0] + "Bee");
            assertEquals(pair[1], read.getLast().rarity(), "§" + pair[0]);
        }
        tab(" No pet selected");
        assertEquals(PetReading.identity("", 0, true), read.getLast());
    }

    @Test
    void aWidgetThatLeavesTheTabListIsNoDismissal() {
        tab(" [Lvl 7] §5Bee");
        session.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of("Skills:"),
                GameText.of(" Farming 54: 100%"))));
        assertEquals(1, read.size());
    }

    @Test
    void theMenuSpeaksOnlyForTheActivePetAndOnlyWhenItsSlotChanged() {
        session.accept(new Facts.MenuOpened(2, GameText.of("Pets"), 54));
        SlotItem inactive = slot(10, "[Lvl 1] Bee", "COMMON PET", "Click to summon!");
        SlotItem active = slot(11, "[Lvl 7] Rabbit ✦", "Held Item: Green Bandana", "Progress to Level 8: 45.3%", "303.5/670",
                "Click to despawn!", "EPIC PET");
        session.accept(new Facts.MenuContents(2, List.of(inactive, active)));
        assertEquals(List.of(new PetReading("Rabbit", 7, Rarity.EPIC, 303.5, 670, 45.3, "Green Bandana", false, false)), read);
        session.accept(new Facts.MenuContents(2, List.of(slot(10, "[Lvl 2] Bee", "COMMON PET", "Click to summon!"), active)));
        assertEquals(1, read.size(), "another slot changed");
        session.accept(new Facts.MenuContents(2, List.of(inactive, slot(11, "[Lvl 8] Rabbit ✦", "Click to despawn"))));
        assertEquals(new PetReading("Rabbit", 8, null, -1, -1, -1, "", false, false), read.getLast(), "an item taken off is empty, not unknown");
    }
}
