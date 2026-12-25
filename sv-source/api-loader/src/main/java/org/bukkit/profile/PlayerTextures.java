package org.bukkit.profile;

import java.net.URL;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface PlayerTextures {
    boolean isEmpty();

    void clear();

    @Nullable
    URL getSkin();

    void setSkin(@Nullable URL var1);

    void setSkin(@Nullable URL var1, @Nullable PlayerTextures.SkinModel var2);

    @NotNull
    PlayerTextures.SkinModel getSkinModel();

    @Nullable
    URL getCape();

    void setCape(@Nullable URL var1);

    long getTimestamp();

    boolean isSigned();

    public static enum SkinModel {
        CLASSIC,
        SLIM;
    }
}
