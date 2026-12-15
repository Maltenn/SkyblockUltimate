package io.github.maltenn.skyblockultimate.domain.chat;

/** Independently configurable categories of repetitive chat. */
public enum ChatFold {
    /** Empty lines and decorative dividers. */
    SEPARATORS("separators", "Separators"),
    /** Lobby, connection and Watchdog announcements. */
    LOBBY("lobby", "Lobby chatter"),
    /** Repeated combat and ability notifications. */
    ABILITY("ability", "Ability spam"),
    /** Public player advertisements. */
    ADS("ads", "Ads"),
    /** Daily Sky Mall buff notices. */
    SKY_MALL("sky_mall", "Sky Mall");

    private final String key;
    private final String label;

    ChatFold(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }
}
