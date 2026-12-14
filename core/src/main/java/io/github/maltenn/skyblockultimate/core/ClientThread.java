package io.github.maltenn.skyblockultimate.core;

/**
 * Guards the rule that all feature, domain and event code runs on the client thread
 * (docs/architecture.md section 6). The platform binds the real client thread at startup;
 * tests bind the test thread.
 */
public final class ClientThread {
    private volatile Thread owner;

    /** Declares the calling thread to be the client thread. */
    public void bindToCurrentThread() {
        owner = Thread.currentThread();
    }

    public boolean isCurrent() {
        return owner == Thread.currentThread();
    }

    /** Fails loudly when called from any other thread, or before a thread was bound. */
    public void check(String what) {
        Thread current = Thread.currentThread();
        if (owner != current) {
            throw new IllegalStateException(what + " must run on the client thread, but ran on '"
                    + current.getName() + "'");
        }
    }
}
