package io.papermc.paper.event.entity;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class EntityAttemptSmashAttackEvent extends EntityEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final LivingEntity target;
    private final ItemStack weapon;
    private final boolean originalResult;
    private Event.Result result = Event.Result.DEFAULT;

    @Internal
    public EntityAttemptSmashAttackEvent(LivingEntity attacker, LivingEntity target, ItemStack weapon, boolean originalResult) {
        super(attacker);
        this.target = target;
        this.weapon = weapon;
        this.originalResult = originalResult;
    }

    public LivingEntity getTarget() {
        return this.target;
    }

    public ItemStack getWeapon() {
        return this.weapon.clone();
    }

    public boolean getOriginalResult() {
        return this.originalResult;
    }

    public Event.Result getResult() {
        return this.result;
    }

    public void setResult(Event.Result result) {
        this.result = result;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
