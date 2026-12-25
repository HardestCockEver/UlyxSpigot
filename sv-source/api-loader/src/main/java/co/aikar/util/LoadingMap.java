package co.aikar.util;

import java.lang.reflect.Constructor;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public class LoadingMap<K, V> extends AbstractMap<K, V> {
    private final Map<K, V> backingMap;
    private final Function<K, V> loader;

    public LoadingMap(@NotNull Map<K, V> backingMap, @NotNull Function<K, V> loader) {
        this.backingMap = backingMap;
        this.loader = loader;
    }

    @NotNull
    public static <K, V> Map<K, V> of(@NotNull Map<K, V> backingMap, @NotNull Function<K, V> loader) {
        return new LoadingMap<>(backingMap, loader);
    }

    @NotNull
    public static <K, V> Map<K, V> newAutoMap(@NotNull Map<K, V> backingMap, @Nullable Class<? extends K> keyClass, @NotNull Class<? extends V> valueClass) {
        return new LoadingMap<>(backingMap, new LoadingMap.AutoInstantiatingLoader<>(keyClass, valueClass));
    }

    @NotNull
    public static <K, V> Map<K, V> newAutoMap(@NotNull Map<K, V> backingMap, @NotNull Class<? extends V> valueClass) {
        return newAutoMap(backingMap, null, valueClass);
    }

    @NotNull
    public static <K, V> Map<K, V> newHashAutoMap(@Nullable Class<? extends K> keyClass, @NotNull Class<? extends V> valueClass) {
        return newAutoMap(new HashMap<>(), keyClass, valueClass);
    }

    @NotNull
    public static <K, V> Map<K, V> newHashAutoMap(@NotNull Class<? extends V> valueClass) {
        return newHashAutoMap(null, valueClass);
    }

    @NotNull
    public static <K, V> Map<K, V> newHashAutoMap(
        @Nullable Class<? extends K> keyClass, @NotNull Class<? extends V> valueClass, int initialCapacity, float loadFactor
    ) {
        return newAutoMap(new HashMap<>(initialCapacity, loadFactor), keyClass, valueClass);
    }

    @NotNull
    public static <K, V> Map<K, V> newHashAutoMap(@NotNull Class<? extends V> valueClass, int initialCapacity, float loadFactor) {
        return newHashAutoMap(null, valueClass, initialCapacity, loadFactor);
    }

    @NotNull
    public static <K, V> Map<K, V> newHashMap(@NotNull Function<K, V> loader) {
        return new LoadingMap<>(new HashMap<>(), loader);
    }

    @NotNull
    public static <K, V> Map<K, V> newHashMap(@NotNull Function<K, V> loader, int initialCapacity) {
        return new LoadingMap<>(new HashMap<>(initialCapacity), loader);
    }

    @NotNull
    public static <K, V> Map<K, V> newHashMap(@NotNull Function<K, V> loader, int initialCapacity, float loadFactor) {
        return new LoadingMap<>(new HashMap<>(initialCapacity, loadFactor), loader);
    }

    @NotNull
    public static <K, V> Map<K, V> newIdentityHashMap(@NotNull Function<K, V> loader) {
        return new LoadingMap<>(new IdentityHashMap<>(), loader);
    }

    @NotNull
    public static <K, V> Map<K, V> newIdentityHashMap(@NotNull Function<K, V> loader, int initialCapacity) {
        return new LoadingMap<>(new IdentityHashMap<>(initialCapacity), loader);
    }

    @Override
    public int size() {
        return this.backingMap.size();
    }

    @Override
    public boolean isEmpty() {
        return this.backingMap.isEmpty();
    }

    @Override
    public boolean containsKey(@Nullable Object key) {
        return this.backingMap.containsKey(key);
    }

    @Override
    public boolean containsValue(@Nullable Object value) {
        return this.backingMap.containsValue(value);
    }

    @Nullable
    @Override
    public V get(@Nullable Object key) {
        V v = this.backingMap.get(key);
        return v != null ? v : this.backingMap.computeIfAbsent((K)key, this.loader);
    }

    @Nullable
    @Override
    public V put(@Nullable K key, @Nullable V value) {
        return this.backingMap.put(key, value);
    }

    @Nullable
    @Override
    public V remove(@Nullable Object key) {
        return this.backingMap.remove(key);
    }

    @Override
    public void putAll(@NotNull Map<? extends K, ? extends V> m) {
        this.backingMap.putAll(m);
    }

    @Override
    public void clear() {
        this.backingMap.clear();
    }

    @NotNull
    @Override
    public Set<K> keySet() {
        return this.backingMap.keySet();
    }

    @NotNull
    @Override
    public Collection<V> values() {
        return this.backingMap.values();
    }

    @Override
    public boolean equals(@Nullable Object o) {
        return this.backingMap.equals(o);
    }

    @Override
    public int hashCode() {
        return this.backingMap.hashCode();
    }

    @NotNull
    @Override
    public Set<Entry<K, V>> entrySet() {
        return this.backingMap.entrySet();
    }

    @NotNull
    public LoadingMap<K, V> clone() {
        return new LoadingMap<>(this.backingMap, this.loader);
    }

    private static class AutoInstantiatingLoader<K, V> implements Function<K, V> {
        final Constructor<? extends V> constructor;
        private final Class<? extends V> valueClass;

        AutoInstantiatingLoader(@Nullable Class<? extends K> keyClass, @NotNull Class<? extends V> valueClass) {
            try {
                this.valueClass = valueClass;
                if (keyClass != null) {
                    this.constructor = valueClass.getConstructor(keyClass);
                } else {
                    this.constructor = null;
                }
            } catch (NoSuchMethodException var4) {
                throw new IllegalStateException(valueClass.getName() + " does not have a constructor for " + (keyClass != null ? keyClass.getName() : null));
            }
        }

        @NotNull
        @Override
        public V apply(@Nullable K input) {
            try {
                return (V)(this.constructor != null ? this.constructor.newInstance(input) : this.valueClass.newInstance());
            } catch (Exception var3) {
                throw new ExceptionInInitializerError(var3);
            }
        }

        @Override
        public int hashCode() {
            return super.hashCode();
        }

        @Override
        public boolean equals(Object object) {
            return false;
        }
    }

    public abstract static class Feeder<T> implements Function<T, T> {
        @Nullable
        @Override
        public T apply(@Nullable Object input) {
            return this.apply();
        }

        @Nullable
        public abstract T apply();
    }
}
