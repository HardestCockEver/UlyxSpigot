package io.papermc.paper.datacomponent.item.consumable;

import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.List;
import net.kyori.adventure.key.Key;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ConsumeEffect {
    @Contract(value = "_ -> new", pure = true)
    static ConsumeEffect.TeleportRandomly teleportRandomlyEffect(float diameter) {
        return ConsumableTypesBridge.bridge().teleportRandomlyEffect(diameter);
    }

    @Contract(value = "_ -> new", pure = true)
    static ConsumeEffect.RemoveStatusEffects removeEffects(RegistryKeySet<PotionEffectType> effects) {
        return ConsumableTypesBridge.bridge().removeStatusEffects(effects);
    }

    @Contract(value = "_ -> new", pure = true)
    static ConsumeEffect.PlaySound playSoundConsumeEffect(Key key) {
        return ConsumableTypesBridge.bridge().playSoundEffect(key);
    }

    @Contract(value = "-> new", pure = true)
    static ConsumeEffect.ClearAllStatusEffects clearAllStatusEffects() {
        return ConsumableTypesBridge.bridge().clearAllStatusEffects();
    }

    @Contract(value = "_, _ -> new", pure = true)
    static ConsumeEffect.ApplyStatusEffects applyStatusEffects(List<PotionEffect> effects, float probability) {
        return ConsumableTypesBridge.bridge().applyStatusEffects(effects, probability);
    }

    @Experimental
    @NonExtendable
    public interface ApplyStatusEffects extends ConsumeEffect {
        List<PotionEffect> effects();

        float probability();
    }

    @Experimental
    @NonExtendable
    public interface ClearAllStatusEffects extends ConsumeEffect {
    }

    @Experimental
    @NonExtendable
    public interface PlaySound extends ConsumeEffect {
        Key sound();
    }

    @Experimental
    @NonExtendable
    public interface RemoveStatusEffects extends ConsumeEffect {
        RegistryKeySet<PotionEffectType> removeEffects();
    }

    @Experimental
    @NonExtendable
    public interface TeleportRandomly extends ConsumeEffect {
        float diameter();
    }
}
