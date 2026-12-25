package io.papermc.paper.entity;

import net.kyori.adventure.sound.Sound.Source;
import org.bukkit.entity.Entity;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Shearable extends Entity {
    default void shear() {
        this.shear(Source.PLAYER);
    }

    void shear(Source var1);

    boolean readyToBeSheared();
}
