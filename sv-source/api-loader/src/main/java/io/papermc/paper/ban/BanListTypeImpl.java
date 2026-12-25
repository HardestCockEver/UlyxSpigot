package io.papermc.paper.ban;

import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
record BanListTypeImpl<T>(Class<T> typeClass) implements BanListType<T> {
}
