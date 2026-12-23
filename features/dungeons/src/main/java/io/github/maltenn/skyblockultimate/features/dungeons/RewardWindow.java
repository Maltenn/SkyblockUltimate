package io.github.maltenn.skyblockultimate.features.dungeons;

final class RewardWindow {
    static final int GRACE_MS = 3000;
    private final TitleMatch chests = new TitleMatch(ChestProfitPatterns.CHEST_TITLE);
    private String tier = "";
    private long until;

    void menu(String title, long now) {
        var chest = chests.test(title) ? ChestProfitPatterns.CHEST_TITLE.compiled().matcher(title) : null;
        if (chest != null && chest.matches()) {
            tier = chest.group("tier");
            until = Long.MAX_VALUE;
        } else if (until == Long.MAX_VALUE) {
            until = now + GRACE_MS;
        }
    }

    String tier(long now) {
        return now < until ? tier : "";
    }

    void reset() {
        tier = "";
        until = 0;
    }
}
