package com.musicmod.network;

import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 传输层上下文，替代 Forge 的 NetworkEvent.Context。
 * 实现 Supplier 自身，以兼容现有包处理器中的 ctx.get() 写法。
 */
public class PacketContext implements Supplier<PacketContext> {

    private final ServerPlayer sender;
    private final Consumer<Runnable> executor;

    public PacketContext(ServerPlayer sender, Consumer<Runnable> executor) {
        this.sender = sender;
        this.executor = Objects.requireNonNull(executor);
    }

    @Override
    public PacketContext get() {
        return this;
    }

    public void enqueueWork(Runnable runnable) {
        executor.accept(runnable);
    }

    public ServerPlayer getSender() {
        return sender;
    }

    public void setPacketHandled(boolean handled) {
        // Fabric 的 receiver 返回后自动视为已处理
    }
}
