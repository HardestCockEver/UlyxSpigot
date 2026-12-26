package org.ulyxspigot.ulyxspigot.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public final class UlyxPacketFilters {
   private UlyxPacketFilters() {
   }

   public static @Nullable Packet<?> filter(ServerGamePacketListenerImpl listener, Packet<?> packet) {
      if ((packet instanceof ClientboundLevelParticlesPacket || packet instanceof ClientboundBundlePacket)
         && UlyxConfig.isParticlesDisableSpawnerParticles()
         && ca.spottedleaf.moonrise.common.util.TickThread.isTickThreadFor(listener.player.level())) {
         ServerLevel level = listener.player.level();
         return filter(packet, pos -> {
            BlockState state = level.getBlockStateIfLoaded(pos);
            return state != null && state.is(Blocks.SPAWNER);
         });
      }
      return filter(packet, null);
   }

   static @Nullable Packet<?> filter(Packet<?> packet, @Nullable Predicate<BlockPos> loadedSpawnerAt) {
      if (packet instanceof ClientboundBundlePacket bundle) {
         return filterBundle(bundle, loadedSpawnerAt);
      }
      return shouldBlock(packet, loadedSpawnerAt) ? null : packet;
   }

   private static @Nullable ClientboundBundlePacket filterBundle(ClientboundBundlePacket bundle, @Nullable Predicate<BlockPos> loadedSpawnerAt) {
      if (!hasSoundFilters() && !UlyxConfig.isParticlesDisableSpawnerParticles() && !UlyxConfig.isParticlesDisableDeathParticles()
         && !UlyxConfig.isParticlesDisableNewCombatParticles() && !UlyxConfig.isCombatDisableSweepingEdge()
         && !UlyxConfig.isParticlesDisableWaterSplashParticles() && !UlyxConfig.isParticlesDisableBubbleColumnParticles()
         && !UlyxConfig.isParticlesDisableEffectParticles()) {
         return bundle;
      }
      List<Packet<? super ClientGamePacketListener>> kept = new ArrayList<>();
      boolean changed = false;
      for (Packet<? super ClientGamePacketListener> child : bundle.subPackets()) {
         if (shouldBlock(child, loadedSpawnerAt)) {
            changed = true;
         } else {
            kept.add(child);
         }
      }
      if (!changed) {
         return bundle;
      }
      return kept.isEmpty() ? null : new ClientboundBundlePacket(kept);
   }

   private static boolean shouldBlock(Packet<?> packet, @Nullable Predicate<BlockPos> loadedSpawnerAt) {
      if (packet instanceof ClientboundSoundPacket || packet instanceof ClientboundSoundEntityPacket) {
         return hasSoundFilters() && shouldBlockSound(resolveSoundKey(packet, UlyxConfig.useFastPacketFilters()));
      }
      if (packet instanceof ClientboundLevelEventPacket event && !event.isGlobalEvent()) {
         return switch (event.getType()) {
            case LevelEvent.PARTICLES_MOBBLOCK_SPAWN -> UlyxConfig.isParticlesDisableSpawnerParticles();
            case LevelEvent.PARTICLES_SMASH_ATTACK -> UlyxConfig.isParticlesDisableNewCombatParticles();
            default -> false;
         };
      }
      if (packet instanceof ClientboundAnimatePacket animation) {
         return (animation.getAction() == ClientboundAnimatePacket.CRITICAL_HIT
            || animation.getAction() == ClientboundAnimatePacket.MAGIC_CRITICAL_HIT) && UlyxConfig.isParticlesDisableNewCombatParticles();
      }
      if (packet instanceof ClientboundEntityEventPacket event) {
         return event.getEventId() == EntityEvent.POOF && UlyxConfig.isParticlesDisableDeathParticles();
      }
      if (packet instanceof ClientboundLevelParticlesPacket particles) {
         if (shouldBlockParticle(particles.getParticle(), false)) {
            return true;
         }
         return loadedSpawnerAt != null && UlyxConfig.isParticlesDisableSpawnerParticles()
            && shouldBlockSpawnerParticles(particles, loadedSpawnerAt, UlyxConfig.useFastPacketFilters());
      }
      return false;
   }

   private static boolean hasSoundFilters() {
      return UlyxConfig.isSoundsDisableFootStepSounds() || UlyxConfig.isSoundsDisableShieldSounds()
         || UlyxConfig.isSoundsDisablePiglinAngerSound() || UlyxConfig.isSoundsDisableNewCombatSounds()
         || UlyxConfig.isSoundsDisablePistonSounds();
   }

   private static boolean shouldBlockSound(@Nullable Identifier key) {
      if (key == null || !Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace())) {
         return false;
      }
      String path = key.getPath();
      return switch (path) {
         case "item.shield.block", "item.shield.break" -> UlyxConfig.isSoundsDisableShieldSounds();
         case "entity.piglin.angry", "entity.zombified_piglin.angry" -> UlyxConfig.isSoundsDisablePiglinAngerSound();
         case "entity.player.attack.crit", "entity.player.attack.knockback", "entity.player.attack.nodamage",
              "entity.player.attack.strong", "entity.player.attack.sweep", "entity.player.attack.weak",
              "item.mace.smash_air", "item.mace.smash_ground", "item.mace.smash_ground_heavy" -> UlyxConfig.isSoundsDisableNewCombatSounds();
         case "block.piston.contract", "block.piston.extend" -> UlyxConfig.isSoundsDisablePistonSounds();
         default -> UlyxConfig.isSoundsDisableFootStepSounds()
            && (path.startsWith("block.") || path.startsWith("entity."))
            && (path.endsWith(".step") || path.endsWith(".step_sand") || path.endsWith(".step_wood")
               || path.endsWith(".step_water") || path.endsWith(".step_lava"));
      };
   }

   private static @Nullable Identifier resolveSoundKey(Packet<?> packet, boolean fast) {
      if (fast) {
         Holder<SoundEvent> sound = packet instanceof ClientboundSoundPacket positional
            ? positional.getSound() : ((ClientboundSoundEntityPacket)packet).getSound();
         return sound.value().location();
      }
      return invokeGetter(packet, "getSound") instanceof Holder<?> holder && holder.value() instanceof SoundEvent sound
         ? sound.location() : null;
   }

   public static boolean shouldBlockParticle(ParticleOptions particle, boolean playerSource) {
      var type = particle.getType();
      if (type == ParticleTypes.SWEEP_ATTACK) {
         return UlyxConfig.isParticlesDisableNewCombatParticles() || UlyxConfig.isCombatDisableSweepingEdge();
      }
      if (type == ParticleTypes.DAMAGE_INDICATOR) {
         return UlyxConfig.isParticlesDisableNewCombatParticles();
      }
      if (type == ParticleTypes.SPLASH) {
         return UlyxConfig.isParticlesDisableWaterSplashParticles();
      }
      if (type == ParticleTypes.BUBBLE_COLUMN_UP || type == ParticleTypes.CURRENT_DOWN) {
         return UlyxConfig.isParticlesDisableBubbleColumnParticles();
      }
      if (type == ParticleTypes.ENTITY_EFFECT || type == ParticleTypes.INSTANT_EFFECT || type == ParticleTypes.EFFECT) {
         return UlyxConfig.isParticlesDisableEffectParticles();
      }
      return playerSource && (type == ParticleTypes.BLOCK || type == ParticleTypes.BLOCK_CRUMBLE)
         && UlyxConfig.isParticlesDisableBlockBreakParticles();
   }

   private static boolean shouldBlockSpawnerParticles(ClientboundLevelParticlesPacket packet, Predicate<BlockPos> loadedSpawnerAt, boolean fast) {
      ParticleOptions particle;
      if (fast) {
         particle = packet.getParticle();
      } else if (invokeGetter(packet, "getParticle") instanceof ParticleOptions options) {
         particle = options;
      } else {
         return false;
      }
      if (particle.getType() != ParticleTypes.SMOKE && particle.getType() != ParticleTypes.FLAME) {
         return false;
      }
      BlockPos pos;
      if (fast) {
         pos = BlockPos.containing(packet.getX(), packet.getY(), packet.getZ());
      } else if (invokeGetter(packet, "getX") instanceof Double x && invokeGetter(packet, "getY") instanceof Double y
         && invokeGetter(packet, "getZ") instanceof Double z) {
         pos = BlockPos.containing(x, y, z);
      } else {
         return false;
      }
      return loadedSpawnerAt.test(pos) || loadedSpawnerAt.test(pos.below()) || loadedSpawnerAt.test(pos.above())
         || loadedSpawnerAt.test(pos.north()) || loadedSpawnerAt.test(pos.south())
         || loadedSpawnerAt.test(pos.east()) || loadedSpawnerAt.test(pos.west());
   }

   // These level events otherwise instruct the client to play both a sound and particles.
   public static @Nullable Packet<?> levelEventPacket(int type, BlockPos pos, int data, boolean playerSource, RandomSource random) {
      SoundEvent sound;
      SoundSource source;
      float volume;
      float pitch;
      if (type == LevelEvent.PARTICLES_DESTROY_BLOCK && playerSource && UlyxConfig.isParticlesDisableBlockBreakParticles()) {
         BlockState state = Block.stateById(data);
         if (state.isAir()) {
            return null;
         }
         var soundType = state.getSoundType();
         sound = soundType.getBreakSound();
         source = SoundSource.BLOCKS;
         volume = (soundType.getVolume() + 1.0F) / 2.0F;
         pitch = soundType.getPitch() * 0.8F;
      } else if ((type == LevelEvent.PARTICLES_SPELL_POTION_SPLASH || type == LevelEvent.PARTICLES_INSTANT_POTION_SPLASH)
         && UlyxConfig.isParticlesDisableEffectParticles()) {
         sound = SoundEvents.SPLASH_POTION_BREAK;
         source = SoundSource.NEUTRAL;
         volume = 1.0F;
         pitch = 0.9F + random.nextFloat() * 0.1F;
      } else {
         return new ClientboundLevelEventPacket(type, pos, data, false);
      }
      return new ClientboundSoundPacket(Holder.direct(sound), source, pos.getX() + 0.5, pos.getY() + 0.5,
         pos.getZ() + 0.5, volume, pitch, random.nextLong());
   }

   private static @Nullable Object invokeGetter(Object target, String methodName) {
      try {
         return target.getClass().getMethod(methodName).invoke(target);
      } catch (ReflectiveOperationException ignored) {
         return null;
      }
   }
}
