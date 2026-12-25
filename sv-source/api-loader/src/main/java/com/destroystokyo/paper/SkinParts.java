package com.destroystokyo.paper;

import io.papermc.paper.InternalAPIBridge;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface SkinParts {
    @Contract(value = "-> new", pure = true)
    static SkinParts.Mutable allParts() {
        return InternalAPIBridge.get().allSkinParts();
    }

    boolean hasCapeEnabled();

    boolean hasJacketEnabled();

    boolean hasLeftSleeveEnabled();

    boolean hasRightSleeveEnabled();

    boolean hasLeftPantsEnabled();

    boolean hasRightPantsEnabled();

    boolean hasHatsEnabled();

    int getRaw();

    SkinParts.Mutable mutableCopy();

    public interface Mutable extends SkinParts {
        void setCapeEnabled(boolean var1);

        void setJacketEnabled(boolean var1);

        void setLeftSleeveEnabled(boolean var1);

        void setRightSleeveEnabled(boolean var1);

        void setLeftPantsEnabled(boolean var1);

        void setRightPantsEnabled(boolean var1);

        void setHatsEnabled(boolean var1);

        SkinParts immutableCopy();
    }
}
