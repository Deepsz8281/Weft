package dev.weft.impl.networking.mixin;

import dev.weft.impl.networking.ConnectionState;
import dev.weft.impl.networking.Negotiation;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.network.Connection
@Mixin(value = Connection.class, remap = false)
abstract class ConnectionMixin implements ConnectionState {
    @Unique private final Negotiation.State weft$channels = new Negotiation.State();

    @Override public Negotiation.State weft$negotiation() { return weft$channels; }
}
