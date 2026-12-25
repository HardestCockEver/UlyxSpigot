package io.papermc.paper.text;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
public interface Filtered<T> {
    @Contract(value = "_, _ -> new", pure = true)
    static <T> Filtered<T> of(T raw, @Nullable T filtered) {
        @Internal
        record Instance<T>(T raw, @Nullable T filtered) implements Filtered<T> {
        }

        return new Instance<>(raw, filtered);
    }

    @Contract(pure = true)
    T raw();

    @Contract(pure = true)
    @Nullable T filtered();
}
