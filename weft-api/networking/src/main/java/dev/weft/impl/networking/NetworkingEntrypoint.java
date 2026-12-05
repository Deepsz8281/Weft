package dev.weft.impl.networking;

import dev.weft.api.ModInitializer;

import java.util.Objects;

public final class NetworkingEntrypoint implements ModInitializer {
    @Override public void onInitialize() { Objects.requireNonNull(Negotiation.TYPE); }
}
