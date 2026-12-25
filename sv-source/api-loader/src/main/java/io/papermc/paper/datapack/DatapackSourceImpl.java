package io.papermc.paper.datapack;

import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
record DatapackSourceImpl(String name) implements DatapackSource {
    @Override
    public String toString() {
        return this.name;
    }
}
