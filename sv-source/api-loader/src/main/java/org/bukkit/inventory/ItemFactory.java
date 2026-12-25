package org.bukkit.inventory;

import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.Random;
import java.util.function.UnaryOperator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.event.HoverEvent.ShowItem;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.hover.content.Content;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.UndefinedNullability;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ItemFactory {
    @UndefinedNullability
    ItemMeta getItemMeta(@NotNull Material var1);

    boolean isApplicable(@Nullable ItemMeta var1, @Nullable ItemStack var2) throws IllegalArgumentException;

    boolean isApplicable(@Nullable ItemMeta var1, @Nullable Material var2) throws IllegalArgumentException;

    boolean equals(@Nullable ItemMeta var1, @Nullable ItemMeta var2) throws IllegalArgumentException;

    @Nullable
    ItemMeta asMetaFor(@NotNull ItemMeta var1, @NotNull ItemStack var2) throws IllegalArgumentException;

    @Nullable
    ItemMeta asMetaFor(@NotNull ItemMeta var1, @NotNull Material var2) throws IllegalArgumentException;

    @NotNull
    Color getDefaultLeatherColor();

    @NotNull
    ItemStack createItemStack(@NotNull String var1) throws IllegalArgumentException;

    @Nullable
    Material getSpawnEgg(@NotNull EntityType var1);

    @Deprecated(since = "1.19.3")
    @NotNull
    ItemStack enchantItem(@NotNull Entity var1, @NotNull ItemStack var2, int var3, boolean var4);

    @Deprecated(since = "1.19.3")
    @NotNull
    ItemStack enchantItem(@NotNull World var1, @NotNull ItemStack var2, int var3, boolean var4);

    @Deprecated(since = "1.19.3")
    @NotNull
    ItemStack enchantItem(@NotNull ItemStack var1, int var2, boolean var3);

    @NotNull
    HoverEvent<ShowItem> asHoverEvent(@NotNull ItemStack var1, @NotNull UnaryOperator<ShowItem> var2);

    @NotNull
    Component displayName(@NotNull ItemStack var1);

    @Deprecated(since = "1.18.1", forRemoval = true)
    @Nullable
    String getI18NDisplayName(@Nullable ItemStack var1);

    @NotNull
    ItemStack ensureServerConversions(@NotNull ItemStack var1);

    @Deprecated
    @NotNull
    Content hoverContentOf(@NotNull ItemStack var1);

    @Deprecated
    @NotNull
    Content hoverContentOf(@NotNull Entity var1);

    @Deprecated
    @NotNull
    Content hoverContentOf(@NotNull Entity var1, @Nullable String var2);

    @Deprecated
    @NotNull
    Content hoverContentOf(@NotNull Entity var1, @Nullable BaseComponent var2);

    @Deprecated
    @NotNull
    Content hoverContentOf(@NotNull Entity var1, @NotNull BaseComponent[] var2);

    @NotNull
    ItemStack enchantWithLevels(@NotNull ItemStack var1, int var2, boolean var3, @NotNull Random var4);

    @NotNull
    ItemStack enchantWithLevels(@NotNull ItemStack var1, int var2, @NotNull RegistryKeySet<Enchantment> var3, @NotNull Random var4);
}
