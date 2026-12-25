package org.bukkit.entity;

import io.papermc.paper.entity.Leashable;
import org.bukkit.Material;
import org.bukkit.TreeSpecies;
import org.jetbrains.annotations.NotNull;

public interface Boat extends Vehicle, Leashable {
    @Deprecated(since = "1.19", forRemoval = true)
    @NotNull
    TreeSpecies getWoodType();

    @Deprecated(since = "1.19", forRemoval = true)
    void setWoodType(@NotNull TreeSpecies var1);

    @Deprecated(since = "1.21.2")
    @NotNull
    Boat.Type getBoatType();

    @Deprecated(since = "1.21.2")
    void setBoatType(@NotNull Boat.Type var1);

    @Deprecated(since = "1.9")
    double getMaxSpeed();

    @Deprecated(since = "1.9")
    void setMaxSpeed(double var1);

    @Deprecated(since = "1.9")
    double getOccupiedDeceleration();

    @Deprecated(since = "1.9")
    void setOccupiedDeceleration(double var1);

    @Deprecated(since = "1.9")
    double getUnoccupiedDeceleration();

    @Deprecated(since = "1.9")
    void setUnoccupiedDeceleration(double var1);

    @Deprecated(since = "1.9")
    boolean getWorkOnLand();

    @Deprecated(since = "1.9")
    void setWorkOnLand(boolean var1);

    @NotNull
    Boat.Status getStatus();

    @NotNull
    Material getBoatMaterial();

    public static enum Status {
        NOT_IN_WORLD,
        IN_WATER,
        UNDER_WATER,
        UNDER_FLOWING_WATER,
        ON_LAND,
        IN_AIR;
    }

    @Deprecated(since = "1.21.2")
    public static enum Type {
        OAK(Material.OAK_PLANKS),
        SPRUCE(Material.SPRUCE_PLANKS),
        BIRCH(Material.BIRCH_PLANKS),
        JUNGLE(Material.JUNGLE_PLANKS),
        ACACIA(Material.ACACIA_PLANKS),
        CHERRY(Material.CHERRY_PLANKS),
        DARK_OAK(Material.DARK_OAK_PLANKS),
        MANGROVE(Material.MANGROVE_PLANKS),
        BAMBOO(Material.BAMBOO_PLANKS);

        private final Material materialBlock;

        private Type(Material materialBlock) {
            this.materialBlock = materialBlock;
        }

        @NotNull
        public Material getMaterial() {
            return this.materialBlock;
        }
    }
}
