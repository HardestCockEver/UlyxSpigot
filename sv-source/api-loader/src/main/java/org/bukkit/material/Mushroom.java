package org.bukkit.material;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.material.types.MushroomBlockTexture;

@Deprecated(since = "1.13", forRemoval = true)
public class Mushroom extends MaterialData {
    private static final byte NORTH_LIMIT = 4;
    private static final byte SOUTH_LIMIT = 6;
    private static final byte EAST_WEST_LIMIT = 3;
    private static final byte EAST_REMAINDER = 0;
    private static final byte WEST_REMAINDER = 1;
    private static final byte NORTH_SOUTH_MOD = 3;
    private static final byte EAST_WEST_MOD = 1;

    public Mushroom(Material shroom) {
        super(shroom);
        Preconditions.checkArgument(shroom == Material.LEGACY_HUGE_MUSHROOM_1 || shroom == Material.LEGACY_HUGE_MUSHROOM_2, "Not a mushroom!");
    }

    public Mushroom(Material shroom, BlockFace capFace) {
        this(shroom, MushroomBlockTexture.getCapByFace(capFace));
    }

    public Mushroom(Material shroom, MushroomBlockTexture texture) {
        this(shroom, texture.getData());
    }

    @Deprecated(since = "1.6.2")
    public Mushroom(Material shroom, byte data) {
        super(shroom, data);
        Preconditions.checkArgument(shroom == Material.LEGACY_HUGE_MUSHROOM_1 || shroom == Material.LEGACY_HUGE_MUSHROOM_2, "Not a mushroom!");
    }

    public boolean isStem() {
        return this.getData() == MushroomBlockTexture.STEM_SIDES.getData() || this.getData() == MushroomBlockTexture.ALL_STEM.getData();
    }

    @Deprecated(since = "1.9")
    public void setStem() {
        this.setData(MushroomBlockTexture.STEM_SIDES.getData());
    }

    public MushroomBlockTexture getBlockTexture() {
        return MushroomBlockTexture.getByData(this.getData());
    }

    public void setBlockTexture(MushroomBlockTexture texture) {
        this.setData(texture.getData());
    }

    public boolean isFacePainted(BlockFace face) {
        byte data = this.getData();
        if (data != MushroomBlockTexture.ALL_PORES.getData()
            && data != MushroomBlockTexture.STEM_SIDES.getData()
            && data != MushroomBlockTexture.ALL_STEM.getData()) {
            switch (face) {
                case WEST:
                    return data < 4;
                case EAST:
                    return data > 6;
                case NORTH:
                    return data % 3 == 0;
                case SOUTH:
                    return data % 3 == 1;
                case UP:
                    return true;
                case DOWN:
                case SELF:
                    return data == MushroomBlockTexture.ALL_CAP.getData();
                default:
                    return false;
            }
        } else {
            return false;
        }
    }

    @Deprecated(since = "1.9")
    public void setFacePainted(BlockFace face, boolean painted) {
        if (painted != this.isFacePainted(face)) {
            byte data = this.getData();
            if (data == MushroomBlockTexture.ALL_PORES.getData() || this.isStem()) {
                data = MushroomBlockTexture.CAP_TOP.getData();
            }

            if (data == MushroomBlockTexture.ALL_CAP.getData() && !painted) {
                data = MushroomBlockTexture.CAP_TOP.getData();
                face = face.getOppositeFace();
                painted = true;
            }

            switch (face) {
                case WEST:
                    if (painted) {
                        data = (byte)(data - 3);
                    } else {
                        data = (byte)(data + 3);
                    }
                    break;
                case EAST:
                    if (painted) {
                        data = (byte)(data + 3);
                    } else {
                        data = (byte)(data - 3);
                    }
                    break;
                case NORTH:
                    if (painted) {
                        data++;
                    } else {
                        data--;
                    }
                    break;
                case SOUTH:
                    if (painted) {
                        data--;
                    } else {
                        data++;
                    }
                    break;
                case UP:
                    if (!painted) {
                        data = MushroomBlockTexture.ALL_PORES.getData();
                    }
                    break;
                case DOWN:
                case SELF:
                    if (painted) {
                        data = MushroomBlockTexture.ALL_CAP.getData();
                    } else {
                        data = MushroomBlockTexture.ALL_PORES.getData();
                    }
                    break;
                default:
                    throw new IllegalArgumentException("Can't paint that face of a mushroom!");
            }

            this.setData(data);
        }
    }

    public Set<BlockFace> getPaintedFaces() {
        EnumSet<BlockFace> faces = EnumSet.noneOf(BlockFace.class);
        if (this.isFacePainted(BlockFace.WEST)) {
            faces.add(BlockFace.WEST);
        }

        if (this.isFacePainted(BlockFace.NORTH)) {
            faces.add(BlockFace.NORTH);
        }

        if (this.isFacePainted(BlockFace.SOUTH)) {
            faces.add(BlockFace.SOUTH);
        }

        if (this.isFacePainted(BlockFace.EAST)) {
            faces.add(BlockFace.EAST);
        }

        if (this.isFacePainted(BlockFace.UP)) {
            faces.add(BlockFace.UP);
        }

        if (this.isFacePainted(BlockFace.DOWN)) {
            faces.add(BlockFace.DOWN);
        }

        return faces;
    }

    @Override
    public String toString() {
        return this.getItemType() + (this.isStem() ? " STEM " : " CAP ") + this.getPaintedFaces();
    }

    public Mushroom clone() {
        return (Mushroom)super.clone();
    }
}
