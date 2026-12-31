package io.github.maltenn.skyblockultimate.features.everyday;

/** Skins of the beach balls, as the hash in the skin's address. Source and licence: data/everyday/beach_ball.LICENSE.txt. */
final class BeachBallSkins {
    static final String NORMAL = "2adf9d71367cd6e505fb48caaa5acdcdff2a09f66c488daf04d045ee0bf528e1";
    static final String GIANT = "84bc6840f00d8ae486dad6e47e942c9d47e7a30c54947821eba7b8b16cc0f857";
    /** What the giant ball wore before. */
    static final String GIANT_BEFORE = "299ea120bd83d0c81a3c4627f5bce1b12fb03bcb57779c63dcc77e3f4ae8a793";

    private BeachBallSkins() {}

    static boolean is(String skin, boolean giant) {
        return giant ? skin.equals(GIANT) || skin.equals(GIANT_BEFORE) : skin.equals(NORMAL);
    }
}
