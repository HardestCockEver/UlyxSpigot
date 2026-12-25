package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.TreeSpecies;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Tree extends Wood {
    protected static final Material DEFAULT_TYPE = Material.LEGACY_LOG;
    protected static final BlockFace DEFAULT_DIRECTION = BlockFace.UP;

    public Tree() {
        this(DEFAULT_TYPE, DEFAULT_SPECIES, DEFAULT_DIRECTION);
    }

    public Tree(TreeSpecies species) {
        this(DEFAULT_TYPE, species, DEFAULT_DIRECTION);
    }

    public Tree(TreeSpecies species, BlockFace dir) {
        this(DEFAULT_TYPE, species, dir);
    }

    public Tree(Material type) {
        this(type, DEFAULT_SPECIES, DEFAULT_DIRECTION);
    }

    public Tree(Material type, TreeSpecies species) {
        this(type, species, DEFAULT_DIRECTION);
    }

    public Tree(Material type, TreeSpecies species, BlockFace dir) {
        super(type, species);
        this.setDirection(dir);
    }

    @Deprecated(since = "1.6.2")
    public Tree(Material type, byte data) {
        super(type, data);
    }

    public BlockFace getDirection() {
        switch (this.getData() >> 2 & 3) {
            case 0:
            default:
                return BlockFace.UP;
            case 1:
                return BlockFace.WEST;
            case 2:
                return BlockFace.NORTH;
            case 3:
                return BlockFace.SELF;
        }
    }

    public void setDirection(BlockFace dir) {
        this.setData((byte)(this.getData() & 3 | switch (dir) {
            default -> 0;
            case WEST, EAST -> 4;
            case NORTH, SOUTH -> 8;
            case SELF -> 12;
        }));
    }

    @Override
    public String toString() {
        return this.getSpecies() + " " + this.getDirection() + " " + super.toString();
    }

    public Tree clone() {
        return (Tree)super.clone();
    }
}
