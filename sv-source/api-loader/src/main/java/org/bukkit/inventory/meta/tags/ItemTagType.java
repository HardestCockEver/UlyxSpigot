package org.bukkit.inventory.meta.tags;

import org.jetbrains.annotations.NotNull;

@Deprecated(since = "1.14", forRemoval = true)
public interface ItemTagType<T, Z> {
    ItemTagType<Byte, Byte> BYTE = new ItemTagType.PrimitiveTagType<>(Byte.class);
    ItemTagType<Short, Short> SHORT = new ItemTagType.PrimitiveTagType<>(Short.class);
    ItemTagType<Integer, Integer> INTEGER = new ItemTagType.PrimitiveTagType<>(Integer.class);
    ItemTagType<Long, Long> LONG = new ItemTagType.PrimitiveTagType<>(Long.class);
    ItemTagType<Float, Float> FLOAT = new ItemTagType.PrimitiveTagType<>(Float.class);
    ItemTagType<Double, Double> DOUBLE = new ItemTagType.PrimitiveTagType<>(Double.class);
    ItemTagType<String, String> STRING = new ItemTagType.PrimitiveTagType<>(String.class);
    ItemTagType<byte[], byte[]> BYTE_ARRAY = new ItemTagType.PrimitiveTagType<>(byte[].class);
    ItemTagType<int[], int[]> INTEGER_ARRAY = new ItemTagType.PrimitiveTagType<>(int[].class);
    ItemTagType<long[], long[]> LONG_ARRAY = new ItemTagType.PrimitiveTagType<>(long[].class);
    ItemTagType<CustomItemTagContainer, CustomItemTagContainer> TAG_CONTAINER = new ItemTagType.PrimitiveTagType<>(CustomItemTagContainer.class);

    @NotNull
    Class<T> getPrimitiveType();

    @NotNull
    Class<Z> getComplexType();

    @NotNull
    T toPrimitive(@NotNull Z var1, @NotNull ItemTagAdapterContext var2);

    @NotNull
    Z fromPrimitive(@NotNull T var1, @NotNull ItemTagAdapterContext var2);

    public static class PrimitiveTagType<T> implements ItemTagType<T, T> {
        private final Class<T> primitiveType;

        PrimitiveTagType(@NotNull Class<T> primitiveType) {
            this.primitiveType = primitiveType;
        }

        @NotNull
        @Override
        public Class<T> getPrimitiveType() {
            return this.primitiveType;
        }

        @NotNull
        @Override
        public Class<T> getComplexType() {
            return this.primitiveType;
        }

        @NotNull
        @Override
        public T toPrimitive(@NotNull T complex, @NotNull ItemTagAdapterContext context) {
            return complex;
        }

        @NotNull
        @Override
        public T fromPrimitive(@NotNull T primitive, @NotNull ItemTagAdapterContext context) {
            return primitive;
        }
    }
}
