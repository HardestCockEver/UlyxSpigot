package org.bukkit.entity;

public interface Trident extends AbstractArrow, ThrowableProjectile {
    boolean hasGlint();

    void setGlint(boolean var1);

    int getLoyaltyLevel();

    void setLoyaltyLevel(int var1);

    boolean hasDealtDamage();

    void setHasDealtDamage(boolean var1);

    @Override
    void setDamage(double var1);

    @Override
    double getDamage();
}
