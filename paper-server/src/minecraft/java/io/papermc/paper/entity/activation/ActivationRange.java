package io.papermc.paper.entity.activation;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spigotmc.SpigotWorldConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.UlyxDab;

public final class ActivationRange {
    static Activity[] VILLAGER_PANIC_IMMUNITIES = new Activity[]{Activity.HIDE, Activity.PRE_RAID, Activity.RAID, Activity.PANIC};
    static AABB maxBB = new AABB(0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
    private static Set<EntityType<?>> ENTITIES_THAT_FLY = Set.of(EntityType.GHAST, EntityType.HAPPY_GHAST, EntityType.PHANTOM);

    private ActivationRange() {
    }

    private static int checkInactiveWakeup(Entity entity) {
        Level world = entity.level();
        SpigotWorldConfig config = world.spigotConfig;
        long inactiveFor = MinecraftServer.currentTick - entity.activatedTick;
        if (entity.activationType == ActivationType.VILLAGER) {
            if (inactiveFor > config.wakeUpInactiveVillagersEvery && world.wakeupInactiveRemainingVillagers > 0) {
                world.wakeupInactiveRemainingVillagers--;
                return config.wakeUpInactiveVillagersFor;
            }
        } else if (entity.activationType == ActivationType.ANIMAL) {
            if (inactiveFor > config.wakeUpInactiveAnimalsEvery && world.wakeupInactiveRemainingAnimals > 0) {
                world.wakeupInactiveRemainingAnimals--;
                return config.wakeUpInactiveAnimalsFor;
            }
        } else if (entity.activationType == ActivationType.FLYING_MONSTER) {
            if (inactiveFor > config.wakeUpInactiveFlyingEvery && world.wakeupInactiveRemainingFlying > 0) {
                world.wakeupInactiveRemainingFlying--;
                return config.wakeUpInactiveFlyingFor;
            }
        } else if ((entity.activationType == ActivationType.MONSTER || entity.activationType == ActivationType.RAIDER)
            && inactiveFor > config.wakeUpInactiveMonstersEvery
            && world.wakeupInactiveRemainingMonsters > 0) {
            world.wakeupInactiveRemainingMonsters--;
            return config.wakeUpInactiveMonstersFor;
        }

        return -1;
    }

    public static boolean initializeEntityActivationState(Entity entity, SpigotWorldConfig config) {
        return entity.activationType == ActivationType.MISC && config.miscActivationRange <= 0
            || entity.activationType == ActivationType.RAIDER && config.raiderActivationRange <= 0
            || entity.activationType == ActivationType.ANIMAL && config.animalActivationRange <= 0
            || entity.activationType == ActivationType.MONSTER && config.monsterActivationRange <= 0
            || entity.activationType == ActivationType.VILLAGER && config.villagerActivationRange <= 0
            || entity.activationType == ActivationType.WATER && config.waterActivationRange <= 0
            || entity.activationType == ActivationType.FLYING_MONSTER && config.flyingMonsterActivationRange <= 0
            || entity instanceof EyeOfEnder
            || entity instanceof Player
            || entity instanceof ThrowableProjectile
            || entity instanceof EnderDragon
            || entity instanceof EnderDragonPart
            || entity instanceof WitherBoss
            || entity instanceof AbstractHurtingProjectile
            || entity instanceof LightningBolt
            || entity instanceof PrimedTnt
            || entity instanceof FallingBlockEntity
            || entity instanceof AbstractMinecart
            || entity instanceof AbstractBoat
            || entity instanceof EndCrystal
            || entity instanceof FireworkRocketEntity
            || entity instanceof ThrownTrident;
    }

    public static void activateEntities(Level world) {
        int miscActivationRange = world.spigotConfig.miscActivationRange;
        int raiderActivationRange = world.spigotConfig.raiderActivationRange;
        int animalActivationRange = world.spigotConfig.animalActivationRange;
        int monsterActivationRange = world.spigotConfig.monsterActivationRange;
        int waterActivationRange = world.spigotConfig.waterActivationRange;
        int flyingActivationRange = world.spigotConfig.flyingMonsterActivationRange;
        int villagerActivationRange = world.spigotConfig.villagerActivationRange;
        world.wakeupInactiveRemainingAnimals = Math.min(world.wakeupInactiveRemainingAnimals + 1, world.spigotConfig.wakeUpInactiveAnimals);
        world.wakeupInactiveRemainingVillagers = Math.min(world.wakeupInactiveRemainingVillagers + 1, world.spigotConfig.wakeUpInactiveVillagers);
        world.wakeupInactiveRemainingMonsters = Math.min(world.wakeupInactiveRemainingMonsters + 1, world.spigotConfig.wakeUpInactiveMonsters);
        world.wakeupInactiveRemainingFlying = Math.min(world.wakeupInactiveRemainingFlying + 1, world.spigotConfig.wakeUpInactiveFlying);
        int maxRange = Math.max(monsterActivationRange, animalActivationRange);
        maxRange = Math.max(maxRange, raiderActivationRange);
        maxRange = Math.max(maxRange, miscActivationRange);
        maxRange = Math.max(maxRange, flyingActivationRange);
        maxRange = Math.max(maxRange, waterActivationRange);
        maxRange = Math.max(maxRange, villagerActivationRange);
        maxRange = Math.min((world.spigotConfig.simulationDistance << 4) - 8, maxRange);
        int interval = UlyxConfig.getPerformanceTickingEntityTicksBetweenActivationRangeDelay();
        boolean dynamicBrain = UlyxConfig.isPerformanceDynamicBrainEnabled();
        boolean tickMarkers = world.paperConfig().entities.markers.tick;
        Predicate<Entity> needsActivation = e -> e.activatedTick < MinecraftServer.currentTick || e.activatedPriority != 1
            || (dynamicBrain && !e.activatedPriorityReset) || e instanceof EnderDragon;

        for (Player player : world.players()) {
            player.activatedTick = MinecraftServer.currentTick;
            if (!world.spigotConfig.ignoreSpectatorActivation || !player.isSpectator()) {
                // Keep a live query for movement, spawns and priority changes. On intermediate
                // ticks filter out overlapping players' already-active, minimum-priority hits.
                boolean compact = interval > 1 && ((long)MinecraftServer.currentTick + player.getId()) % interval != 0;
                int worldHeight = world.getHeight();
                AABB bounds = player.getBoundingBox();
                maxBB = bounds.inflate(maxRange, worldHeight, maxRange);
                ActivationType.MISC.boundingBox = activationBox(bounds, worldHeight, miscActivationRange, maxRange, compact);
                ActivationType.RAIDER.boundingBox = activationBox(bounds, worldHeight, raiderActivationRange, maxRange, compact);
                ActivationType.ANIMAL.boundingBox = activationBox(bounds, worldHeight, animalActivationRange, maxRange, compact);
                ActivationType.MONSTER.boundingBox = activationBox(bounds, worldHeight, monsterActivationRange, maxRange, compact);
                ActivationType.WATER.boundingBox = activationBox(bounds, worldHeight, waterActivationRange, maxRange, compact);
                ActivationType.FLYING_MONSTER.boundingBox = activationBox(bounds, worldHeight, flyingActivationRange, maxRange, compact);
                ActivationType.VILLAGER.boundingBox = activationBox(bounds, worldHeight, villagerActivationRange, maxRange, compact);
                List<Entity> entities = world.getEntities((Entity)null, maxBB, compact ? needsActivation : e -> true);

                for (Entity entity : entities) {
                    if (tickMarkers || !(entity instanceof Marker)) {
                        activateEntity(entity);
                        if (dynamicBrain && UlyxDab.dabEnabled(entity.getType())) {
                            if (!entity.activatedPriorityReset) {
                                entity.activatedPriorityReset = true;
                                entity.activatedPriority = UlyxConfig.getPerformanceDynamicBrainMaximumActivationPriority();
                            }

                            int squaredDistance = (int)player.distanceToSqr(entity);
                            entity.activatedPriority = squaredDistance > UlyxDab.startDistanceSquared()
                                ? Math.max(
                                    1, Math.min(squaredDistance >> UlyxConfig.getPerformanceDynamicBrainActivationDistanceModifier(), entity.activatedPriority)
                                )
                                : 1;
                        } else {
                            entity.activatedPriority = 1;
                        }
                    }
                }
            }
        }
    }

    private static AABB activationBox(AABB bounds, int height, int range, int maxRange, boolean compact) {
        return compact && range == maxRange ? maxBB : bounds.inflate(range, height, range);
    }

    private static void activateEntity(Entity entity) {
        if (MinecraftServer.currentTick > entity.activatedTick) {
            if (entity.defaultActivationState) {
                entity.activatedTick = MinecraftServer.currentTick;
                return;
            }

            if (entity.activationType.boundingBox.intersects(entity.getBoundingBox())) {
                entity.activatedTick = MinecraftServer.currentTick;
            }
        }
    }

    public static int checkEntityImmunities(Entity entity) {
        SpigotWorldConfig config = entity.level().spigotConfig;
        int inactiveWakeUpImmunity = checkInactiveWakeup(entity);
        if (inactiveWakeUpImmunity > -1) {
            return inactiveWakeUpImmunity;
        } else if (entity.getRemainingFireTicks() > 0) {
            return 2;
        } else if (entity.activatedImmunityTick >= MinecraftServer.currentTick) {
            return 1;
        } else {
            long inactiveFor = MinecraftServer.currentTick - entity.activatedTick;
            if (entity.activationType != ActivationType.WATER && entity.isInWater() && entity.isPushedByFluid()) {
                return 100;
            } else if (entity.onGround() && !(entity.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5F)) {
                if (entity instanceof AbstractArrow arrow) {
                    if (!arrow.isInGround()) {
                        return 1;
                    }
                } else if (!entity.onGround() && !isEntityThatFlies(entity)) {
                    return 10;
                }

                if (entity instanceof LivingEntity living) {
                    if (living.onClimbable() || living.jumping || living.hurtTime > 0 || !living.activeEffects.isEmpty() || living.isFreezing()) {
                        return 1;
                    }

                    if (entity instanceof Mob mob && mob.getTarget() != null) {
                        return 20;
                    }

                    if (entity instanceof Bee bee) {
                        BlockPos movingTarget = bee.getMovingTarget();
                        if (bee.isAngry()
                            || bee.getHivePos() != null && bee.getHivePos().equals(movingTarget)
                            || bee.getSavedFlowerPos() != null && bee.getSavedFlowerPos().equals(movingTarget)) {
                            return 20;
                        }
                    }

                    if (entity instanceof Villager villager) {
                        Brain<Villager> behaviorController = villager.getBrain();
                        if (config.villagersActiveForPanic) {
                            for (Activity activity : VILLAGER_PANIC_IMMUNITIES) {
                                if (behaviorController.isActive(activity)) {
                                    return 100;
                                }
                            }
                        }

                        if (config.villagersWorkImmunityAfter > 0
                            && inactiveFor >= config.villagersWorkImmunityAfter
                            && behaviorController.isActive(Activity.WORK)) {
                            return config.villagersWorkImmunityFor;
                        }
                    }

                    if (entity instanceof Llama llama && llama.inCaravan()) {
                        return 1;
                    }

                    if (entity instanceof Animal animal) {
                        if (animal.isBaby() || animal.isInLove()) {
                            return 5;
                        }

                        if (entity instanceof Sheep sheep && sheep.isSheared()) {
                            return 1;
                        }
                    }

                    if (entity instanceof Creeper creeper && creeper.isIgnited()) {
                        return 20;
                    }

                    if (entity instanceof Mob mob && mob.targetSelector.hasTasks()) {
                        return 0;
                    }

                    if (entity instanceof Pillager var19) {
                        ;
                    }
                }

                return entity instanceof ExperienceOrb ? 20 : -1;
            } else {
                return 100;
            }
        }
    }

    public static boolean checkIfActive(Entity entity) {
        if (UlyxConfig.isBehaviorDisableActivationRange()) {
            return true;
        } else if (!(entity instanceof FireworkRocketEntity) && !(entity instanceof ItemEntity)) {
            if (!entity.defaultActivationState
                && entity.tickCount >= 200
                && entity.isAlive()
                && (entity.portalProcess == null || entity.portalProcess.hasExpired())
                && entity.portalCooldown <= 0) {
                if (entity instanceof Mob mob && mob.getLeashHolder() instanceof Player) {
                    return true;
                } else {
                    boolean isActive = entity.activatedTick >= MinecraftServer.currentTick;
                    entity.isTemporarilyActive = false;
                    if (!isActive && (MinecraftServer.currentTick - entity.activatedTick - 1L) % 20L == 0L) {
                        int immunity = checkEntityImmunities(entity);
                        if (immunity >= 0) {
                            entity.activatedTick = MinecraftServer.currentTick + immunity;
                        } else {
                            entity.isTemporarilyActive = true;
                        }

                        isActive = true;
                    }

                    return isActive;
                }
            } else {
                return true;
            }
        } else {
            return true;
        }
    }

    private static boolean isEntityThatFlies(Entity entity) {
        return ENTITIES_THAT_FLY.contains(entity.getType());
    }
}
