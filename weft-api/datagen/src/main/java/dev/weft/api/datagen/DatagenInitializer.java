package dev.weft.api.datagen;

/** Optional {@code entrypoints.datagen} initializer, called by Shuttle's {@code runDatagen} after common bootstrap. */
@FunctionalInterface
public interface DatagenInitializer {
    /** Adds resources to the output for this mod on the calling thread. */
    void generate(DataOutput output);
}
