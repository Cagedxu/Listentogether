package com.musicmod.network;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.function.Supplier;

/**
 * Small compatibility helper for the old Forge DistExecutor API.
 * Client-only lambdas still only execute when the current physical side matches.
 */
public final class DistExecutor {
    private DistExecutor() {}

    public static <T> T unsafeCallWhenOn(Dist dist, Supplier<Supplier<T>> callable) {
        if (FMLEnvironment.dist != dist) return null;
        return callable.get().get();
    }

    public static void unsafeRunWhenOn(Dist dist, Supplier<Runnable> runnable) {
        if (FMLEnvironment.dist == dist) runnable.get().run();
    }
}
