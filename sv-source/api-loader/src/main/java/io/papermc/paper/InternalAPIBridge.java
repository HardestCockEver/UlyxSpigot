package io.papermc.paper;

import com.destroystokyo.paper.SkinParts;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.world.damagesource.CombatEntry;
import io.papermc.paper.world.damagesource.FallLocationType;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.util.Services;
import org.bukkit.GameRule;
import org.bukkit.block.Biome;
import org.bukkit.damage.DamageEffect;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pose;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Internal
public interface InternalAPIBridge {
    static InternalAPIBridge get() {
        class Holder {
            public static final InternalAPIBridge INSTANCE = (InternalAPIBridge)Services.service(InternalAPIBridge.class).orElseThrow();
        }

        return Holder.INSTANCE;
    }

    DamageEffect getDamageEffect(String var1);

    @Deprecated(forRemoval = true, since = "1.21.5")
    @ScheduledForRemoval(inVersion = "1.22")
    Biome constructLegacyCustomBiome();

    CombatEntry createCombatEntry(LivingEntity var1, DamageSource var2, float var3);

    CombatEntry createCombatEntry(DamageSource var1, float var2, @Nullable FallLocationType var3, float var4);

    Predicate<CommandSourceStack> restricted(Predicate<CommandSourceStack> var1);

    ResolvableProfile defaultMannequinProfile();

    @Contract(value = "-> new", pure = true)
    SkinParts.Mutable allSkinParts();

    Component defaultMannequinDescription();

    <MODERN, LEGACY> GameRule<LEGACY> legacyGameRuleBridge(
        GameRule<MODERN> var1, Function<LEGACY, MODERN> var2, Function<MODERN, LEGACY> var3, Class<LEGACY> var4
    );

    Set<Pose> validMannequinPoses();
}
