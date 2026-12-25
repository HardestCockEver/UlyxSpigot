package org.bukkit.entity.minecart;

import org.bukkit.entity.Minecart;

public interface PoweredMinecart extends Minecart {
    int getFuel();

    void setFuel(int var1);

    double getPushX();

    double getPushZ();

    void setPushX(double var1);

    void setPushZ(double var1);
}
