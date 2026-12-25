package org.bukkit.block.data;

public interface Attachable extends BlockData {
    boolean isAttached();

    void setAttached(boolean var1);
}
