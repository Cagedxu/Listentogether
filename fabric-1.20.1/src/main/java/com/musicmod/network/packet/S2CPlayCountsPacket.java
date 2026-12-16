package com.musicmod.network.packet;

import com.musicmod.client.ClientTagStore;
import com.musicmod.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** 服务器 -> 客户端：当前存档的歌曲播放次数。 */
public class S2CPlayCountsPacket {
    private final Map<String, Integer> counts;

    public S2CPlayCountsPacket(Map<String, Integer> counts) {
        this.counts = new HashMap<>(counts);
    }

    public S2CPlayCountsPacket(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        this.counts = new HashMap<>(size);
        for (int i = 0; i < size; i++) counts.put(buf.readUtf(256), buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(counts.size());
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            buf.writeUtf(e.getKey(), 256);
            buf.writeVarInt(Math.max(0, e.getValue()));
        }
    }

    public void handle(Supplier<PacketContext> ctx) {
        ctx.get().enqueueWork(() -> ClientTagStore.getInstance().onPlayCountsReceived(counts));
        ctx.get().setPacketHandled(true);
    }

    public Map<String, Integer> getCounts() { return counts; }
}
