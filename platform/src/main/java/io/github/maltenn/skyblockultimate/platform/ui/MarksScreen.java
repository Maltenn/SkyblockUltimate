package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.world.MarkList;
import io.github.maltenn.skyblockultimate.core.world.MarksPage;

/** A feature's saved marks, such as those of a dungeon room ({@code /sbu room edit}). */
public final class MarksScreen extends PageScreen<MarksPage> {
    public MarksScreen(HudHost host, MarkList list) {
        super(list.title(), host, new MarksPage(list), () -> null);
    }
}
