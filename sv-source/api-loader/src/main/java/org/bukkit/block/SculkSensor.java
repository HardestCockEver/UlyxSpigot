package org.bukkit.block;

public interface SculkSensor extends TileState {
    int getLastVibrationFrequency();

    void setLastVibrationFrequency(int var1);

    int getListenerRange();

    void setListenerRange(int var1);
}
