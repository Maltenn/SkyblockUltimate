package io.github.maltenn.skyblockultimate.platform.net;

import java.util.UUID;

/** Lets Mojang vouch for the player, the way joining a server does (docs/backend.md section 3). */
interface MojangJoin {
    record Account(String name, UUID id) {
    }

    Account account();

    /** Blocks. Tells Mojang, and only Mojang, that {@code account} joins the "server" {@code nonce}. */
    void join(Account account, String nonce) throws BackendException;
}
