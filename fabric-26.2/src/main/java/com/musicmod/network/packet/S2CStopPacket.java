package com.musicmod.network.packet;

import com.musicmod.client.ClientMusicManager;
import net.minecraft.network.FriendlyByteBuf;
import com.musicmod.compat.Dist;
import com.musicmod.compat.DistExecutor;
import com.musicmod.network.PacketContext;

import java.util.function.Supplier;

/**
 * 服务器 -> 客户端：通知停止播放。
 */
public class S2CStopPacket {

    public S2CStopPacket() {}

    public S2CStopPacket(FriendlyByteBuf buf) {}

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<PacketContext> ctx) {
        ctx.get().enqueueWork(() -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    ClientMusicManager.getInstance().onStop());
        });
        ctx.get().setPacketHandled(true);
    }
}