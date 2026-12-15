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
    /** Daily Sky Mall and Lottery buff notices. */
    SKY_MALL("sky_mall", "Sky Mall"),
    /** Sack pickup summaries ({@code [Sacks] +12 items. (Last 30s.)}). */
    SACKS("sacks", "Sack updates"),
    /** Warps, visits, spawn-point notes and menu throttling. */
    TRAVEL("travel", "Warps and visits"),
    /** Friends and guild members joining or leaving, and guild XP notes. */
    PRESENCE("presence", "Joins and leaves");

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
