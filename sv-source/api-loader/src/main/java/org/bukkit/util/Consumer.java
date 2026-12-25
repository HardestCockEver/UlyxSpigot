package org.bukkit.util;

@Deprecated(since = "1.20.2", forRemoval = true)
public interface Consumer<T> extends java.util.function.Consumer<T> {
    @Override
    void accept(T var1);
}
