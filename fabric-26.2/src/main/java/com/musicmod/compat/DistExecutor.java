package com.musicmod.compat;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

import java.util.function.Supplier;

/**
 * Forge DistExecutor 的最小替代：只在指定环境执行。
 * S2C 包只在客户端解码/处理，因此这里主要服务客户端的惰性调用。
 */
public final class DistExecutor {

    private DistExecutor() {}

    /** Forge 中常见的 void 版本：() -> () -> Client.xxx() */
    public static void unsafeRunWhenOn(Dist dist, Supplier<? extends Runnable> supplier) {
        boolean client = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
        if ((dist == Dist.CLIENT) == client) {
            Runnable runnable = supplier.get();
            if (runnable != null) runnable.run();
        }
    }
}
