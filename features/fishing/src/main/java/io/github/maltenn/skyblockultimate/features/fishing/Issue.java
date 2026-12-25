package io.github.maltenn.skyblockultimate.features.fishing;

enum Issue {
    BAIT_SACK("bait_sack", "Bait Sack off", "/baitsack → Use Baits From Sacks"),
    NO_BAIT("no_bait", "No bait", "Put bait in your inventory or Bait Sack"),
    ARMOR("armor", "Fishing armor %d/4", "Wear at least %d fishing pieces"),
    TROPHY("trophy", "%s: no trophies", "%s"),
    PEACE_TREATY("peace_treaty", "Hunter Armor: no sea creatures", "Take off all but one piece of Hunter Armor"),
    ROD_LIQUID("rod_liquid", "Water rod in lava", "Use a lava rod here"),
    WRONG_TOOL("wrong_tool", "%s isn't a rod", "Switch to a fishing rod");

    final String id;
    final String label;
    final String fix;

    Issue(String id, String label, String fix) {
        this.id = id;
        this.label = label;
        this.fix = fix;
    }
}
