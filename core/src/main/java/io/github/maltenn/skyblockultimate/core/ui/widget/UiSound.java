package io.github.maltenn.skyblockultimate.core.ui.widget;

/** What just happened in one of our screens, for whoever plays sounds. */
public enum UiSound {
    /** A button, a tab, a choice or a row was pressed. */
    CLICK,
    /** A slider moved one step. */
    SLIDE,
    SWITCH_ON,
    SWITCH_OFF,
    /** A letter was typed; the space bar and deleting have their own. */
    KEY,
    SPACE,
    DELETE
}
