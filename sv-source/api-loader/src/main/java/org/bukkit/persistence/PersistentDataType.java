package org.bukkit.persistence;

import org.jetbrains.annotations.NotNull;

public interface PersistentDataType<P, C> {
    PersistentDataType<Byte, Byte> BYTE = new PersistentDataType.PrimitivePersistentDataType<>(Byte.class);
    PersistentDataType<Short, Short> SHORT = new PersistentDataType.PrimitivePersistentDataType<>(Short.class);
    PersistentDataType<Integer, Integer> INTEGER = new PersistentDataType.PrimitivePersistentDataType<>(Integer.class);
    PersistentDataType<Long, Long> LONG = new PersistentDataType.PrimitivePersistentDataType<>(Long.class);
    PersistentDataType<Float, Float> FLOAT = new PersistentDataType.PrimitivePersistentDataType<>(Float.class);
    PersistentDataType<Double, Double> DOUBLE = new PersistentDataType.PrimitivePersistentDataType<>(Double.class);
    PersistentDataType<Byte, Boolean> BOOLEAN = new PersistentDataType.BooleanPersistentDataType();
    PersistentDataType<String, String> STRING = new PersistentDataType.PrimitivePersistentDataType<>(String.class);
    PersistentDataType<byte[], byte[]> BYTE_ARRAY = new PersistentDataType.PrimitivePersistentDataType<>(byte[].class);
    PersistentDataType<int[], int[]> INTEGER_ARRAY = new PersistentDataType.PrimitivePersistentDataType<>(int[].class);
    PersistentDataType<long[], long[]> LONG_ARRAY = new PersistentDataType.PrimitivePersistentDataType<>(long[].class);
    @Deprecated(since = "1.20.4")
    PersistentDataType<PersistentDataContainer[], PersistentDataContainer[]> TAG_CONTAINER_ARRAY = new PersistentDataType.PrimitivePersistentDataType<>(
        PersistentDataContainer[].class
    );
    PersistentDataType<PersistentDataContainer, PersistentDataContainer> TAG_CONTAINER = new PersistentDataType.PrimitivePersistentDataType<>(
        PersistentDataContainer.class
    );
    ListPersistentDataTypeProvider LIST = new ListPersistentDataTypeProvider();

    @NotNull
    Class<P> getPrimitiveType();

    @NotNull
    Class<C> getComplexType();

    @NotNull
    P toPrimitive(@NotNull C var1, @NotNull PersistentDataAdapterContext var2);

    @NotNull
    C fromPrimitive(@NotNull P var1, @NotNull PersistentDataAdapterContext var2);

    public static class BooleanPersistentDataType implements PersistentDataType<Byte, Boolean> {
        @NotNull
        @Override
        public Class<Byte> getPrimitiveType() {
            return Byte.class;
        }

        @NotNull
        @Override
        public Class<Boolean> getComplexType() {
            return Boolean.class;
        }

        @NotNull
        public Byte toPrimitive(@NotNull Boolean complex, @NotNull PersistentDataAdapterContext context) {
            return (byte)(complex ? 1 : 0);
        }

        @NotNull
        public Boolean fromPrimitive(@NotNull Byte primitive, @NotNull PersistentDataAdapterContext context) {
            return primitive != 0;
        }
    }

    public static class PrimitivePersistentDataType<P> implements PersistentDataType<P, P> {
        private final Class<P> primitiveType;

        PrimitivePersistentDataType(@NotNull Class<P> primitiveType) {
            this.primitiveType = primitiveType;
        }

        @NotNull
        @Override
        public Class<P> getPrimitiveType() {
            return this.primitiveType;
        }

        @NotNull
        @Override
        public Class<P> getComplexType() {
            return this.primitiveType;
        }

        @NotNull
        @Override
        public P toPrimitive(@NotNull P complex, @NotNull PersistentDataAdapterContext context) {
            return complex;
        }

        @NotNull
        @Override
        public P fromPrimitive(@NotNull P primitive, @NotNull PersistentDataAdapterContext context) {
            return primitive;
        }
    }
}
