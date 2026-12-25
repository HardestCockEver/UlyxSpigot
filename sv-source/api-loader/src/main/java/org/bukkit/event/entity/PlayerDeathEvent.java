package org.bukkit.event.entity;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerDeathEvent extends EntityDeathEvent {
    private int newExp = 0;
    private int newLevel = 0;
    private int newTotalExp = 0;
    private boolean showDeathMessages;
    private Component deathMessage;
    private Component deathScreenMessageOverride = null;
    private boolean doExpDrop;
    private boolean keepLevel = false;
    private boolean keepInventory = false;
    @Deprecated
    private final List<ItemStack> itemsToKeep = new ArrayList<>();

    @Internal
    public PlayerDeathEvent(
        @NotNull Player player,
        @NotNull DamageSource damageSource,
        @NotNull List<ItemStack> drops,
        int droppedExp,
        @Nullable Component deathMessage,
        boolean showDeathMessages
    ) {
        this(player, damageSource, drops, droppedExp, 0, deathMessage, showDeathMessages);
    }

    @Internal
    public PlayerDeathEvent(
        @NotNull Player player,
        @NotNull DamageSource damageSource,
        @NotNull List<ItemStack> drops,
        int droppedExp,
        int newExp,
        @Nullable Component deathMessage,
        boolean showDeathMessages
    ) {
        this(player, damageSource, drops, droppedExp, newExp, 0, 0, deathMessage, showDeathMessages);
    }

    @Internal
    public PlayerDeathEvent(
        @NotNull Player player,
        @NotNull DamageSource damageSource,
        @NotNull List<ItemStack> drops,
        int droppedExp,
        int newExp,
        int newTotalExp,
        int newLevel,
        @Nullable Component deathMessage,
        boolean showDeathMessages
    ) {
        this(player, damageSource, drops, droppedExp, newExp, newTotalExp, newLevel, deathMessage, showDeathMessages, true);
    }

    @Internal
    public PlayerDeathEvent(
        @NotNull Player player,
        @NotNull DamageSource damageSource,
        @NotNull List<ItemStack> drops,
        int droppedExp,
        int newExp,
        int newTotalExp,
        int newLevel,
        @Nullable Component deathMessage,
        boolean showDeathMessages,
        boolean doExpDrop
    ) {
        super(player, damageSource, drops, droppedExp);
        this.newExp = newExp;
        this.newTotalExp = newTotalExp;
        this.newLevel = newLevel;
        this.deathMessage = deathMessage;
        this.showDeathMessages = showDeathMessages;
        this.doExpDrop = doExpDrop;
    }

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerDeathEvent(
        @NotNull Player player, @NotNull DamageSource damageSource, @NotNull List<ItemStack> drops, int droppedExp, @Nullable String deathMessage
    ) {
        this(player, damageSource, drops, droppedExp, 0, deathMessage);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerDeathEvent(
        @NotNull Player player, @NotNull DamageSource damageSource, @NotNull List<ItemStack> drops, int droppedExp, int newExp, @Nullable String deathMessage
    ) {
        this(player, damageSource, drops, droppedExp, newExp, 0, 0, deathMessage);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerDeathEvent(
        @NotNull Player player,
        @NotNull DamageSource damageSource,
        @NotNull List<ItemStack> drops,
        int droppedExp,
        int newExp,
        int newTotalExp,
        int newLevel,
        @Nullable String deathMessage
    ) {
        this(player, damageSource, drops, droppedExp, newExp, newTotalExp, newLevel, deathMessage, true);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerDeathEvent(
        @NotNull Player player,
        @NotNull DamageSource damageSource,
        @NotNull List<ItemStack> drops,
        int droppedExp,
        int newExp,
        int newTotalExp,
        int newLevel,
        @Nullable String deathMessage,
        boolean doExpDrop
    ) {
        super(player, damageSource, drops, droppedExp);
        this.newExp = newExp;
        this.newTotalExp = newTotalExp;
        this.newLevel = newLevel;
        this.showDeathMessages = true;
        this.deathMessage = LegacyComponentSerializer.legacySection().deserializeOrNull(deathMessage);
        this.doExpDrop = doExpDrop;
    }

    @NotNull
    public Player getEntity() {
        return (Player)this.entity;
    }

    public boolean getShowDeathMessages() {
        return this.showDeathMessages;
    }

    public void setShowDeathMessages(boolean displayDeathMessage) {
        this.showDeathMessages = displayDeathMessage;
    }

    @NotNull
    public Player getPlayer() {
        return this.getEntity();
    }

    public int getNewExp() {
        return this.newExp;
    }

    public void setNewExp(int exp) {
        this.newExp = exp;
    }

    public int getNewLevel() {
        return this.newLevel;
    }

    public void setNewLevel(int level) {
        this.newLevel = level;
    }

    public int getNewTotalExp() {
        return this.newTotalExp;
    }

    public void setNewTotalExp(int totalExp) {
        this.newTotalExp = totalExp;
    }

    public void deathMessage(@Nullable Component deathMessage) {
        this.deathMessage = deathMessage;
    }

    @Nullable
    public Component deathMessage() {
        return this.deathMessage;
    }

    @Deprecated
    public void setDeathMessage(@Nullable String deathMessage) {
        this.deathMessage = LegacyComponentSerializer.legacySection().deserializeOrNull(deathMessage);
    }

    @Deprecated
    @Nullable
    public String getDeathMessage() {
        return (String)LegacyComponentSerializer.legacySection().serializeOrNull(this.deathMessage);
    }

    public void deathScreenMessageOverride(@Nullable Component deathScreenMessageOverride) {
        this.deathScreenMessageOverride = deathScreenMessageOverride;
    }

    @Nullable
    public Component deathScreenMessageOverride() {
        return this.deathScreenMessageOverride;
    }

    public boolean shouldDropExperience() {
        return this.doExpDrop;
    }

    public void setShouldDropExperience(boolean doExpDrop) {
        this.doExpDrop = doExpDrop;
    }

    public boolean getKeepLevel() {
        return this.keepLevel;
    }

    public void setKeepLevel(boolean keepLevel) {
        this.keepLevel = keepLevel;
    }

    public void setKeepInventory(boolean keepInventory) {
        this.keepInventory = keepInventory;
    }

    public boolean getKeepInventory() {
        return this.keepInventory;
    }

    @NotNull
    public List<ItemStack> getItemsToKeep() {
        return this.itemsToKeep;
    }
}
