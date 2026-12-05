package dev.weft.impl.command;

import dev.weft.api.ModInitializer;
import dev.weft.api.command.CommandRegistrationCallback;

import java.util.Objects;

public final class CommandEntrypoint implements ModInitializer {
    @Override public void onInitialize() { Objects.requireNonNull(CommandRegistrationCallback.EVENT); }
}
