package com.destroystokyo.paper.util;

import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
public final class SneakyThrow {
    public static void sneaky(Throwable exception) {
        throwSneaky(exception);
    }

    private static <T extends Throwable> void throwSneaky(Throwable exception) throws T {
        throw exception;
    }
}
