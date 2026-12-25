package org.bukkit.block.data.type;

import org.bukkit.block.data.Attachable;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.Powerable;

public interface Tripwire extends Attachable, MultipleFacing, Powerable {
    boolean isDisarmed();

    void setDisarmed(boolean var1);
}
