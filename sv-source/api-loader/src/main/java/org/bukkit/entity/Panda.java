package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface Panda extends Animals, Sittable {
    @NotNull
    Panda.Gene getMainGene();

    void setMainGene(@NotNull Panda.Gene var1);

    @NotNull
    Panda.Gene getHiddenGene();

    void setHiddenGene(@NotNull Panda.Gene var1);

    boolean isRolling();

    void setRolling(boolean var1);

    boolean isSneezing();

    void setSneezing(boolean var1);

    boolean isOnBack();

    void setOnBack(boolean var1);

    boolean isEating();

    void setEating(boolean var1);

    boolean isScared();

    int getUnhappyTicks();

    void setSneezeTicks(int var1);

    int getSneezeTicks();

    void setEatingTicks(int var1);

    int getEatingTicks();

    void setUnhappyTicks(int var1);

    @Deprecated(forRemoval = true, since = "1.19")
    default void setIsOnBack(boolean onBack) {
        this.setOnBack(onBack);
    }

    @Deprecated(forRemoval = true, since = "1.19")
    default void setIsSitting(boolean sitting) {
        this.setSitting(sitting);
    }

    @NotNull
    Panda.Gene getCombinedGene();

    public static enum Gene {
        NORMAL(false),
        LAZY(false),
        WORRIED(false),
        PLAYFUL(false),
        BROWN(true),
        WEAK(true),
        AGGRESSIVE(false);

        private final boolean recessive;

        private Gene(boolean recessive) {
            this.recessive = recessive;
        }

        public boolean isRecessive() {
            return this.recessive;
        }
    }
}
