package com.destroystokyo.paper;

import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true, since = "1.20.6")
public interface Namespaced {
    @NotNull
    String getNamespace();

    @NotNull
    String getKey();
}
