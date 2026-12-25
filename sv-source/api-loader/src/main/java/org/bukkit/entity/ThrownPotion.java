package org.bukkit.entity;

import java.util.Collection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.jetbrains.annotations.NotNull;

public interface ThrownPotion extends ThrowableProjectile {
    @NotNull
    Collection<PotionEffect> getEffects();

    @NotNull
    @Override
    ItemStack getItem();

    @Override
    void setItem(@NotNull ItemStack var1);

    @NotNull
    PotionMeta getPotionMeta();

    void setPotionMeta(@NotNull PotionMeta var1);

    void splash();
}
