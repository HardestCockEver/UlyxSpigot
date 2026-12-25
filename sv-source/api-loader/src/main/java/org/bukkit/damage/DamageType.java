package org.bukkit.damage;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Keyed;
import org.bukkit.Translatable;
import org.jetbrains.annotations.NotNull;

public interface DamageType extends Keyed, Translatable {
    DamageType ARROW = getDamageType("arrow");
    DamageType BAD_RESPAWN_POINT = getDamageType("bad_respawn_point");
    DamageType CACTUS = getDamageType("cactus");
    DamageType CAMPFIRE = getDamageType("campfire");
    DamageType CRAMMING = getDamageType("cramming");
    DamageType DRAGON_BREATH = getDamageType("dragon_breath");
    DamageType DROWN = getDamageType("drown");
    DamageType DRY_OUT = getDamageType("dry_out");
    DamageType ENDER_PEARL = getDamageType("ender_pearl");
    DamageType EXPLOSION = getDamageType("explosion");
    DamageType FALL = getDamageType("fall");
    DamageType FALLING_ANVIL = getDamageType("falling_anvil");
    DamageType FALLING_BLOCK = getDamageType("falling_block");
    DamageType FALLING_STALACTITE = getDamageType("falling_stalactite");
    DamageType FIREBALL = getDamageType("fireball");
    DamageType FIREWORKS = getDamageType("fireworks");
    DamageType FLY_INTO_WALL = getDamageType("fly_into_wall");
    DamageType FREEZE = getDamageType("freeze");
    DamageType GENERIC = getDamageType("generic");
    DamageType GENERIC_KILL = getDamageType("generic_kill");
    DamageType HOT_FLOOR = getDamageType("hot_floor");
    DamageType IN_FIRE = getDamageType("in_fire");
    DamageType IN_WALL = getDamageType("in_wall");
    DamageType INDIRECT_MAGIC = getDamageType("indirect_magic");
    DamageType LAVA = getDamageType("lava");
    DamageType LIGHTNING_BOLT = getDamageType("lightning_bolt");
    DamageType MACE_SMASH = getDamageType("mace_smash");
    DamageType MAGIC = getDamageType("magic");
    DamageType MOB_ATTACK = getDamageType("mob_attack");
    DamageType MOB_ATTACK_NO_AGGRO = getDamageType("mob_attack_no_aggro");
    DamageType MOB_PROJECTILE = getDamageType("mob_projectile");
    DamageType ON_FIRE = getDamageType("on_fire");
    DamageType OUT_OF_WORLD = getDamageType("out_of_world");
    DamageType OUTSIDE_BORDER = getDamageType("outside_border");
    DamageType PLAYER_ATTACK = getDamageType("player_attack");
    DamageType PLAYER_EXPLOSION = getDamageType("player_explosion");
    DamageType SONIC_BOOM = getDamageType("sonic_boom");
    DamageType SPEAR = getDamageType("spear");
    DamageType SPIT = getDamageType("spit");
    DamageType STALAGMITE = getDamageType("stalagmite");
    DamageType STARVE = getDamageType("starve");
    DamageType STING = getDamageType("sting");
    DamageType SWEET_BERRY_BUSH = getDamageType("sweet_berry_bush");
    DamageType THORNS = getDamageType("thorns");
    DamageType THROWN = getDamageType("thrown");
    DamageType TRIDENT = getDamageType("trident");
    DamageType UNATTRIBUTED_FIREBALL = getDamageType("unattributed_fireball");
    DamageType WIND_CHARGE = getDamageType("wind_charge");
    DamageType WITHER = getDamageType("wither");
    DamageType WITHER_SKULL = getDamageType("wither_skull");

    @NotNull
    private static DamageType getDamageType(@NotNull @Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).getOrThrow(Key.key("minecraft", key));
    }

    @NotNull
    @Override
    String getTranslationKey();

    @NotNull
    DamageScaling getDamageScaling();

    @NotNull
    DamageEffect getDamageEffect();

    @NotNull
    DeathMessageType getDeathMessageType();

    float getExhaustion();
}
