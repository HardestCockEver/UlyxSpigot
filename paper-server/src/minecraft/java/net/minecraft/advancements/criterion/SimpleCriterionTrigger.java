package net.minecraft.advancements.criterion;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.CriterionTriggerInstance;
import net.minecraft.advancements.CriterionTrigger.Listener;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootContext;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public abstract class SimpleCriterionTrigger<T extends SimpleCriterionTrigger.SimpleInstance> implements CriterionTrigger<T> {
    public final void addPlayerListener(PlayerAdvancements playerAdvancements, Listener<T> listener) {
        playerAdvancements.criterionData.computeIfAbsent(this, managerx -> Sets.newHashSet()).add(listener);
    }

    public final void removePlayerListener(PlayerAdvancements playerAdvancements, Listener<T> listener) {
        Set<Listener<T>> set = (Set<Listener<T>>)(Set<?>)playerAdvancements.criterionData.get(this);
        if (set != null) {
            set.remove(listener);
            if (set.isEmpty()) {
                playerAdvancements.criterionData.remove(this);
            }
        }
    }

    public final void removePlayerListeners(PlayerAdvancements playerAdvancements) {
        playerAdvancements.criterionData.remove(this);
    }

    protected void trigger(ServerPlayer player, Predicate<T> testTrigger) {
        if (!UlyxConfig.isPerformanceDisableCriterionTrigger()) {
            PlayerAdvancements advancements = player.getAdvancements();
            Set<Listener<T>> set = (Set<Listener<T>>)(Set<?>)advancements.criterionData.get(this);
            if (set != null && !set.isEmpty()) {
                LootContext lootContext = null;
                List<Listener<T>> list = null;

                for (Listener<T> listener : set) {
                    T simpleInstance = (T)listener.trigger();
                    if (testTrigger.test(simpleInstance)) {
                        Optional<ContextAwarePredicate> optional = simpleInstance.player();
                        if (optional.isEmpty()
                            || optional.get().matches(lootContext = lootContext == null ? EntityPredicate.createContext(player, player) : lootContext)) {
                            if (list == null) {
                                list = Lists.newArrayList();
                            }

                            list.add(listener);
                        }
                    }
                }

                if (list != null) {
                    for (Listener<T> listenerx : list) {
                        listenerx.run(advancements);
                    }
                }
            }
        }
    }

    public interface SimpleInstance extends CriterionTriggerInstance {
        default void validate(CriterionValidator validator) {
            validator.validateEntity(this.player(), "player");
        }

        Optional<ContextAwarePredicate> player();
    }
}
