package com.musicmod.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Compatibility context used by the existing packet classes.
 * NeoForge 1.21.1 delivers payloads on the main thread by default, so enqueueWork
 * simply delegates to the payload context's main-thread helper.
 */
public final class NetworkEvent {
    public static final class Context {
        private final IPayloadContext payloadContext;

        public Context(IPayloadContext payloadContext) {
            this.payloadContext = payloadContext;
        }

        public ServerPlayer getSender() {
            return payloadContext.player() instanceof ServerPlayer player ? player : null;
        }

        public void enqueueWork(Runnable work) {
            payloadContext.enqueueWork(work);
        }

        public void setPacketHandled(boolean handled) {
            // NeoForge payload handlers always consume the payload after this method returns.
        }
    }

    private NetworkEvent() {}
}
