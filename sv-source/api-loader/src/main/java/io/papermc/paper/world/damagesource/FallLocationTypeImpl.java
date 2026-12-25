package io.papermc.paper.world.damagesource;

import org.jspecify.annotations.NullMarked;

@NullMarked
record FallLocationTypeImpl(String id) implements FallLocationType {
    @Override
    public String translationKey() {
        return "death.fell.accident." + this.id;
    }
}
