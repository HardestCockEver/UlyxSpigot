package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.NetherWartsState;

@Deprecated(since = "1.13", forRemoval = true)
public class NetherWarts extends MaterialData {
    public NetherWarts() {
        super(Material.LEGACY_NETHER_WARTS);
    }

    public NetherWarts(NetherWartsState state) {
        this();
        this.setState(state);
    }

    public NetherWarts(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public NetherWarts(Material type, byte data) {
        super(type, data);
    }

    public NetherWartsState getState() {
        switch (this.getData()) {
            case 0:
                return NetherWartsState.SEEDED;
            case 1:
                return NetherWartsState.STAGE_ONE;
            case 2:
                return NetherWartsState.STAGE_TWO;
            default:
                return NetherWartsState.RIPE;
        }
    }

    public void setState(NetherWartsState state) {
        switch (state) {
            case SEEDED:
                this.setData((byte)0);
                return;
            case STAGE_ONE:
                this.setData((byte)1);
                return;
            case STAGE_TWO:
                this.setData((byte)2);
                return;
            case RIPE:
                this.setData((byte)3);
                return;
        }
    }

    @Override
    public String toString() {
        return this.getState() + " " + super.toString();
    }

    public NetherWarts clone() {
        return (NetherWarts)super.clone();
    }
}
