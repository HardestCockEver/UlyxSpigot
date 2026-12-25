package co.aikar.util;

import com.google.common.base.Function;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public class LoadingIntMap<V> extends Int2ObjectOpenHashMap<V> {
    private final Function<Integer, V> loader;

    public LoadingIntMap(@NotNull Function<Integer, V> loader) {
        this.loader = loader;
    }

    public LoadingIntMap(int expectedSize, @NotNull Function<Integer, V> loader) {
        super(expectedSize);
        this.loader = loader;
    }

    public LoadingIntMap(int expectedSize, float loadFactor, @NotNull Function<Integer, V> loader) {
        super(expectedSize, loadFactor);
        this.loader = loader;
    }

    @Nullable
    public V get(int key) {
        V res = (V)super.get(key);
        if (res == null) {
            res = (V)this.loader.apply(key);
            if (res != null) {
                this.put(key, res);
            }
        }

        return res;
    }

    public abstract static class Feeder<T> implements Function<T, T> {
        @Nullable
        public T apply(@Nullable Object input) {
            return this.apply();
        }

        @Nullable
        public abstract T apply();
    }
}
