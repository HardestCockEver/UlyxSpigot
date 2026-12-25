package co.aikar.util;

import com.google.common.base.Function;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public final class JSONUtil {
    private JSONUtil() {
    }

    @NotNull
    public static JSONUtil.JSONPair pair(@NotNull String key, @Nullable Object obj) {
        return new JSONUtil.JSONPair(key, obj);
    }

    @NotNull
    public static JSONUtil.JSONPair pair(long key, @Nullable Object obj) {
        return new JSONUtil.JSONPair(String.valueOf(key), obj);
    }

    @NotNull
    public static Map<String, Object> createObject(@NotNull JSONUtil.JSONPair... data) {
        return appendObjectData(new LinkedHashMap(), data);
    }

    @NotNull
    public static Map<String, Object> appendObjectData(@NotNull Map parent, @NotNull JSONUtil.JSONPair... data) {
        for (JSONUtil.JSONPair JSONPair : data) {
            parent.put(JSONPair.key, JSONPair.val);
        }

        return parent;
    }

    @NotNull
    public static List toArray(@NotNull Object... data) {
        return Lists.newArrayList(data);
    }

    @NotNull
    public static <E> List toArrayMapper(@NotNull E[] collection, @NotNull Function<E, Object> mapper) {
        return toArrayMapper(Lists.newArrayList(collection), mapper);
    }

    @NotNull
    public static <E> List toArrayMapper(@NotNull Iterable<E> collection, @NotNull Function<E, Object> mapper) {
        List array = Lists.newArrayList();

        for (E e : collection) {
            Object object = mapper.apply(e);
            if (object != null) {
                array.add(object);
            }
        }

        return array;
    }

    @NotNull
    public static <E> Map toObjectMapper(@NotNull E[] collection, @NotNull Function<E, JSONUtil.JSONPair> mapper) {
        return toObjectMapper(Lists.newArrayList(collection), mapper);
    }

    @NotNull
    public static <E> Map toObjectMapper(@NotNull Iterable<E> collection, @NotNull Function<E, JSONUtil.JSONPair> mapper) {
        Map object = Maps.newLinkedHashMap();

        for (E e : collection) {
            JSONUtil.JSONPair JSONPair = (JSONUtil.JSONPair)mapper.apply(e);
            if (JSONPair != null) {
                object.put(JSONPair.key, JSONPair.val);
            }
        }

        return object;
    }

    public static class JSONPair {
        final String key;
        final Object val;

        JSONPair(@NotNull String key, @NotNull Object val) {
            this.key = key;
            this.val = val;
        }
    }
}
