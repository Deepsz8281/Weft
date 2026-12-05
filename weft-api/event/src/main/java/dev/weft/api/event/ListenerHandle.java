package dev.weft.api.event;

/** A single event registration that can be removed, even if the same callback was registered more than once. */
@FunctionalInterface
public interface ListenerHandle extends AutoCloseable {
    /** Removes this registration from future snapshots. Closing twice has no effect. */
    @Override void close();
}
