package dev.weft.testmod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class TestPayloads {
    private TestPayloads() {}

    public record Ping(int sequence) implements CustomPacketPayload {
        public static final Type<Ping> TYPE = new Type<>(TestMod.id("ping"));
        public static final StreamCodec<ByteBuf, Ping> CODEC = ByteBufCodecs.VAR_INT.map(Ping::new, Ping::sequence);
        @Override public Type<Ping> type() { return TYPE; }
    }

    public record Pong(int sequence) implements CustomPacketPayload {
        public static final Type<Pong> TYPE = new Type<>(TestMod.id("pong"));
        public static final StreamCodec<ByteBuf, Pong> CODEC = ByteBufCodecs.VAR_INT.map(Pong::new, Pong::sequence);
        @Override public Type<Pong> type() { return TYPE; }
    }

    public record ThreadProbe() implements CustomPacketPayload {
        public static final Type<ThreadProbe> TYPE = new Type<>(TestMod.id("thread_probe"));
        public static final StreamCodec<ByteBuf, ThreadProbe> CODEC = StreamCodec.unit(new ThreadProbe());
        @Override public Type<ThreadProbe> type() { return TYPE; }
    }
}
