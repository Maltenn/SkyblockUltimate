package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Where;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The chapters and quests that come with the mod. */
class QuestCatalogTest {
    /** Tasks per set as the menu Chapters counts them, in the live recording and on the wiki. */
    @Test
    void everyChapterIsWhole() {
        assertEquals(List.of(19, 20, 9, 38, 47, 69, 65), QuestCatalog.sets().stream().map(QuestCatalog.Chapters::size).toList());
        assertEquals(List.of(3, 4, 3, 7, 7, 7, 7), QuestCatalog.sets().stream().map(set -> set.list().size()).toList());
        for (var set : QuestCatalog.sets()) for (var chapter : set.list()) assertTrue(chapter.tasks().size() >= 3, set.id() + chapter.number());
    }

    @Test
    void everyPlaceIsOneTheMapKnows() {
        for (var set : QuestCatalog.sets()) {
            place(set.id(), set.opener());
            for (var chapter : set.list()) for (var task : chapter.tasks()) if (task.at() != null) place(task.id(), task.at());
        }
        for (var quest : QuestCatalog.quests()) if (quest.at() != null) place(quest.id(), quest.at());
    }

    private static void place(String what, Where at) {
        assertTrue(AreaPlaces.on(at.island()).stream().anyMatch(place -> place.kind() == at.kind() && place.name().equals(at.name())),
                what + ": " + at);
    }

    @Test
    void hintsFitOnTheCard() {
        for (var set : QuestCatalog.sets()) for (var chapter : set.list()) for (var task : chapter.tasks())
            assertTrue(task.hint().length() <= 42, task.hint());
        for (var quest : QuestCatalog.quests()) assertTrue(quest.hint().length() <= 42, quest.hint());
    }

    /** What others save under these ids is lost when one changes. New ones go at the end of quest_ids.txt; none may leave it. */
    @Test
    void idsNeverChange() throws Exception {
        var ids = new ArrayList<String>();
        for (var set : QuestCatalog.sets()) for (var chapter : set.list()) for (var task : chapter.tasks()) ids.add(set.id() + "/" + task.id());
        for (var quest : QuestCatalog.quests()) ids.add("quest/" + quest.id());
        assertEquals(ids.size(), new HashSet<>(ids).size(), "one id twice");
        try (var saved = QuestCatalogTest.class.getResourceAsStream("/data/world/quest_ids.txt")) {
            assertEquals(new HashSet<>(new String(saved.readAllBytes(), StandardCharsets.UTF_8).lines().toList()), new HashSet<>(ids));
        }
    }

    @Test
    void everyCatchHasItsLine() {
        for (var set : QuestCatalog.sets()) for (var chapter : set.list()) for (var task : chapter.tasks())
            if (task.done().goal() == QuestCatalog.Goal.CATCH) for (String name : task.done().names())
                assertTrue(QuestCatalog.catches().containsKey(name), name);
    }
}
