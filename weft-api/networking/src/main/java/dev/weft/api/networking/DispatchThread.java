package dev.weft.api.networking;

/** Controls where a global Play receiver runs. */
public enum DispatchThread {
    /** Use vanilla's ordered packet queue for the logical server or client thread; this is the default. */
    MAIN,
    /** Run inline on the Netty receiving thread. Do not touch world, player, or UI state; enqueue that work on the game thread. */
    NETWORK
}
