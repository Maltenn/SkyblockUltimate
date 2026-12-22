package io.github.maltenn.skyblockultimate.features.combat;

enum AtomKind {
    // OBSERVED: SkyHanni AtomHitBox.kt, CRIMSON_ATOM_X/Y/Z decoded from SkyHanni-REPO constants/Skulls.json.
    EXE("Exe", "X", "9e46a39a8e61a4da07b17adef0ee2209f64da8aeb9a9bd6110a4e24e35ed74f3", "FF55FF55"),
    WAI("Wai", "Y", "f83fddf7aa6ff3c50abac7e6a7796e155cca4ccfce45734f66e411cbca989a04", "FFFFAA00"),
    ZEE("Zee", "Z", "4e8f19def33085db564909fc8c1b2eabc0ebc59cd89665f31e580f1fc2497b58", "FFC77DFF");

    final String name;
    final String gives;
    final String hash;
    final String color;

    AtomKind(String name, String gives, String hash, String color) {
        this.name = name;
        this.gives = gives;
        this.hash = hash;
        this.color = color;
    }

    AtomKind next() {
        return switch (this) {
            case EXE -> WAI;
            case WAI -> ZEE;
            case ZEE -> null;
        };
    }

    static AtomKind of(String hash) {
        if (EXE.hash.equals(hash)) return EXE;
        if (WAI.hash.equals(hash)) return WAI;
        if (ZEE.hash.equals(hash)) return ZEE;
        return null;
    }
}
