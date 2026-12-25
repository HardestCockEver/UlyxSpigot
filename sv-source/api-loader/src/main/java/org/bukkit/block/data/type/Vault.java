package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.jetbrains.annotations.NotNull;

public interface Vault extends Directional {
    @NotNull
    Vault.State getVaultState();

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    default Vault.State getTrialSpawnerState() {
        return this.getVaultState();
    }

    void setVaultState(@NotNull Vault.State var1);

    @Deprecated(since = "1.21.3", forRemoval = true)
    default void setTrialSpawnerState(@NotNull Vault.State state) {
        this.setVaultState(state);
    }

    boolean isOminous();

    void setOminous(boolean var1);

    public static enum State {
        INACTIVE,
        ACTIVE,
        UNLOCKING,
        EJECTING;
    }
}
