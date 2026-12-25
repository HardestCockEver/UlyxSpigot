package io.papermc.paper.datacomponent.item.consumable;

import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;
import net.kyori.adventure.key.Key;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
interface ConsumableTypesBridge {
    Optional<ConsumableTypesBridge> BRIDGE = ServiceLoader.load(ConsumableTypesBridge.class, ConsumableTypesBridge.class.getClassLoader()).findFirst();

    static ConsumableTypesBridge bridge() {
        return BRIDGE.orElseThrow();
    }

    ConsumeEffect.ApplyStatusEffects applyStatusEffects(List<PotionEffect> var1, float var2);

    ConsumeEffect.RemoveStatusEffects removeStatusEffects(RegistryKeySet<PotionEffectType> var1);

    ConsumeEffect.ClearAllStatusEffects clearAllStatusEffects();

    ConsumeEffect.PlaySound playSoundEffect(Key var1);

    ConsumeEffect.TeleportRandomly teleportRandomlyEffect(float var1);
}
