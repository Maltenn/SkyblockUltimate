package io.github.maltenn.skyblockultimate.platform.net;

/**
 * Why the backend gave no answer. The text is one of a fixed few and there is never a cause: a message from
 * the network or from Minecraft's session service could hold a token, and this one may be logged.
 */
final class BackendException extends Exception {
    private static final long serialVersionUID = 1L;

    enum Kind {
        OFF("Online features are off."),
        NOT_AGREED("Nothing sent. /sbu privacy says what is sent and how to agree."),
        NO_ADDRESS("There is no online service yet."),
        STOPPED("Online features were switched off before the answer came."),
        AWAY("The online service does not answer. Try again later."),
        BUSY("The online service is busy. Try again later."),
        CLOSED("The online service is switched off for now."),
        SIGN_IN("Minecraft did not confirm your account. Restart the game and try again."),
        BANNED("This account is blocked from the online service. /sbu privacy export and delete still work."),
        REFUSED("The online service refused the request."),
        FILE("The file could not be written.");

        final String text;

        Kind(String text) {
            this.text = text;
        }
    }

    final Kind kind;
    /** The server's own word for a refusal, such as {@code already_listed}; empty without one. */
    final String code;

    BackendException(Kind kind) {
        this(kind, "");
    }

    BackendException(Kind kind, String code) {
        super(kind.text);
        this.kind = kind;
        this.code = code;
    }
}
