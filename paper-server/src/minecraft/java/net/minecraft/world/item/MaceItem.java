package net.minecraft.world.item;

import io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.bukkit.event.Event.Result;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class MaceItem extends Item {
    private static final int DEFAULT_ATTACK_DAMAGE = 5;
    private static final float DEFAULT_ATTACK_SPEED = -3.4F;
    public static final float SMASH_ATTACK_FALL_THRESHOLD = 1.5F;
    private static final float SMASH_ATTACK_HEAVY_THRESHOLD = 5.0F;
    public static final float SMASH_ATTACK_KNOCKBACK_RADIUS = 3.5F;
    private static final float SMASH_ATTACK_KNOCKBACK_POWER = 0.7F;

    public MaceItem(Properties properties) {
        super(properties);
    }

    public static ItemAttributeModifiers createAttributes() {
        return ItemAttributeModifiers.builder()
            .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 5.0, Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -3.4F, Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .build();
    }

    public static Tool createToolProperties() {
        return new Tool(List.of(), 1.0F, 2, false);
    }

    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean canSmashAttack = canSmashAttack(attacker);
        EntityAttemptSmashAttackEvent event = new EntityAttemptSmashAttackEvent(
            attacker.getBukkitLivingEntity(), target.getBukkitLivingEntity(), stack.asBukkitCopy(), canSmashAttack
        );
        event.callEvent();
        Result result = event.getResult();
        if (result == Result.ALLOW || canSmashAttack && result == Result.DEFAULT) {
            ServerLevel serverLevel = (ServerLevel)attacker.level();
            attacker.setDeltaMovement(attacker.getDeltaMovement().with(Axis.Y, 0.01F));
            if (attacker instanceof ServerPlayer serverPlayer) {
                serverPlayer.currentImpulseImpactPos = this.calculateImpactPosition(serverPlayer);
                serverPlayer.setIgnoreFallDamageFromCurrentImpulse(true);
                serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));
            }

            boolean heavy = getSmashFallDistance(attacker) > SMASH_ATTACK_HEAVY_THRESHOLD;
            if (target.onGround()) {
                if (attacker instanceof ServerPlayer serverPlayer) {
                    serverPlayer.setSpawnExtraParticlesOnFall(true);
                }

                SoundEvent soundEvent = heavy ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND;
                serverLevel.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), soundEvent, attacker.getSoundSource(), 1.0F, 1.0F);
            } else {
                serverLevel.playSound(
                    null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.MACE_SMASH_AIR, attacker.getSoundSource(), 1.0F, 1.0F
                );
            }

            knockback(serverLevel, attacker, target, heavy);
        }
    }

    private Vec3 calculateImpactPosition(ServerPlayer player) {
        return player.isIgnoringFallDamageFromCurrentImpulse()
                && player.currentImpulseImpactPos != null
                && player.currentImpulseImpactPos.y <= player.position().y
            ? player.currentImpulseImpactPos
            : player.position();
    }

    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (canSmashAttack(attacker)) {
            attacker.resetFallDistance();
        }
    }

    public float getAttackDamageBonus(Entity target, float damageAmount, DamageSource damageSource) {
        if (!(damageSource.getDirectEntity() instanceof LivingEntity attacker)) {
            return 0.0F;
        }

        double distance = getSmashFallDistance(attacker);
        if (!canSmashAttack(attacker, distance)) {
            return 0.0F;
        }

        double bonus;
        if (distance <= 3.0) {
            bonus = 4.0 * distance;
        } else if (distance <= 8.0) {
            bonus = 12.0 + 2.0 * (distance - 3.0);
        } else {
            bonus = 22.0 + distance - 8.0;
        }

        if (attacker.level() instanceof ServerLevel serverLevel) {
            bonus += EnchantmentHelper.modifyFallBasedDamage(serverLevel, attacker.getWeaponItem(), target, damageSource, 0.0F) * distance;
        }
        return (float)bonus;
    }

    private static void knockback(Level level, Entity attacker, Entity target, boolean heavy) {
        level.levelEvent(2013, target.getOnPos(), 750);
        level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3.5), knockbackPredicate(attacker, target)).forEach(livingEntity -> {
            Vec3 vec3 = livingEntity.position().subtract(target.position());
            double knockbackPower = getKnockbackPower(heavy, livingEntity, vec3);
            Vec3 vec31 = vec3.normalize().scale(knockbackPower);
            if (knockbackPower > 0.0) {
                livingEntity.push(vec31.x, 0.7F, vec31.z, attacker);
                if (livingEntity instanceof ServerPlayer serverPlayer) {
                    serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));
                }
            }
        });
    }

    private static Predicate<LivingEntity> knockbackPredicate(Entity attacker, Entity target) {
        return livingEntity -> {
            boolean flag = !livingEntity.isSpectator();
            boolean flag1 = livingEntity != attacker && livingEntity != target;
            boolean flag2 = !attacker.isAlliedTo(livingEntity);
            boolean flag3 = !(
                livingEntity instanceof TamableAnimal tamableAnimal
                    && target instanceof LivingEntity livingEntity1
                    && tamableAnimal.isTame()
                    && tamableAnimal.isOwnedBy(livingEntity1)
            );
            boolean flag4 = !(livingEntity instanceof ArmorStand armorStand && armorStand.isMarker());
            boolean flag5 = target.distanceToSqr(livingEntity) <= Math.pow(3.5, 2.0);
            boolean flag6 = !(livingEntity instanceof Player player && player.isCreative() && player.getAbilities().flying);
            return flag && flag1 && flag2 && flag3 && flag4 && flag5 && flag6;
        };
    }

    private static double getKnockbackPower(boolean heavy, LivingEntity entity, Vec3 offset) {
        return (3.5 - offset.length()) * 0.7F * (heavy ? 2 : 1) * (1.0 - entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
    }

    private static double getSmashFallDistance(Entity attacker) {
        if (UlyxConfig.isCombatMaceIgnoreFallDistance()) {
            return 0.0;
        }
        double limit = UlyxConfig.getCombatMaceLimitFallDistance();
        return limit >= 0.0 ? Math.min(attacker.fallDistance, limit) : attacker.fallDistance;
    }

    public static boolean canSmashAttack(LivingEntity entity) {
        return canSmashAttack(entity, getSmashFallDistance(entity));
    }

    private static boolean canSmashAttack(LivingEntity entity, double distance) {
        return distance > SMASH_ATTACK_FALL_THRESHOLD && !entity.isFallFlying();
    }

    public @Nullable DamageSource getItemDamageSource(LivingEntity entity) {
        return canSmashAttack(entity) ? entity.damageSources().mace(entity) : super.getItemDamageSource(entity);
    }
}
