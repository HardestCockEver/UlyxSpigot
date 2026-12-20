package org.ulyxspigot.ulyxspigot.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;

public final class UlyxPacketFilters {
   private UlyxPacketFilters() {
   }

   public static boolean shouldBlock(ServerGamePacketListenerImpl listener, Packet<?> packet) {
      if (UlyxConfig.useFastPacketFilters()) {
         if (packet instanceof ClientboundLevelParticlesPacket particles) {
            if (!UlyxConfig.isParticlesDisableSpawnerParticles() || !Bukkit.isPrimaryThread()) return false;
            var type = particles.getParticle().getType();
            if (type != net.minecraft.core.particles.ParticleTypes.SMOKE && type != net.minecraft.core.particles.ParticleTypes.FLAME) return false;
            return nearSpawner(listener.player.level(), BlockPos.containing(particles.getX(), particles.getY(), particles.getZ()));
         }
         if (!(packet instanceof ClientboundSoundPacket) && !(packet instanceof ClientboundSoundEntityPacket)) return false;
         boolean footsteps = UlyxConfig.isSoundsDisableFootStepSounds();
         boolean shields = UlyxConfig.isSoundsDisableShieldSounds();
         if (!footsteps && !shields) return false;
         Holder<SoundEvent> sound = packet instanceof ClientboundSoundPacket positional
            ? positional.getSound() : ((ClientboundSoundEntityPacket)packet).getSound();
         Identifier key = BuiltInRegistries.SOUND_EVENT.getKey(sound.value());
         if (key == null) return false;
         String path = key.getPath();
         return (footsteps && path.contains("step")) || (shields && ("item.shield.block".equals(path) || "item.shield.break".equals(path)));
      }
      return (UlyxConfig.isSoundsDisableFootStepSounds() && shouldBlockFootstepSound(packet))
         || (UlyxConfig.isSoundsDisableShieldSounds() && shouldBlockShieldSound(packet))
         || (UlyxConfig.isParticlesDisableSpawnerParticles() && shouldBlockSpawnerParticles(listener.player.level(), packet));
   }

   public static boolean shouldBlockFootstepSound(Packet<?> packet) {
      if (!(packet instanceof ClientboundSoundPacket) && !"ClientboundSoundEntityPacket".equals(packet.getClass().getSimpleName())) {
         return false;
      } else {
         Identifier key = resolveSoundKey(packet);
         return key != null && key.getPath().contains("step");
      }
   }

   public static boolean shouldBlockShieldSound(Packet<?> packet) {
      if (!(packet instanceof ClientboundSoundPacket) && !"ClientboundSoundEntityPacket".equals(packet.getClass().getSimpleName())) {
         return false;
      } else {
         Identifier key = resolveSoundKey(packet);
         if (key == null) {
            return false;
         } else {
            String path = key.getPath();
            return "item.shield.block".equals(path) || "item.shield.break".equals(path);
         }
      }
   }

   public static boolean shouldBlockSpawnerParticles(ServerLevel level, Packet<?> packet) {
      if (packet instanceof ClientboundLevelParticlesPacket particlesPacket) {
         return !Bukkit.isPrimaryThread() ? false : shouldBlockSpawnerParticlesSync(level, particlesPacket);
      } else {
         return false;
      }
   }

   private static boolean shouldBlockSpawnerParticlesSync(ServerLevel level, ClientboundLevelParticlesPacket particlesPacket) {
      Identifier particleKey = resolveParticleKey(particlesPacket);
      if (particleKey == null) {
         return false;
      } else {
         String particleName = particleKey.getPath();
         if (!"smoke".equals(particleName) && !"flame".equals(particleName)) {
            return false;
         } else {
            Double x = readDouble(particlesPacket, "x", "getX");
            Double y = readDouble(particlesPacket, "y", "getY");
            Double z = readDouble(particlesPacket, "z", "getZ");
            if (x != null && y != null && z != null) {
                return nearSpawner(level, BlockPos.containing(x, y, z));
            } else {
               return false;
            }
         }
      }
   }

   private static boolean nearSpawner(ServerLevel level, BlockPos pos) {
      return isSpawnerAt(level, pos) || isSpawnerAt(level, pos.below()) || isSpawnerAt(level, pos.above())
         || isSpawnerAt(level, pos.north()) || isSpawnerAt(level, pos.south())
         || isSpawnerAt(level, pos.east()) || isSpawnerAt(level, pos.west());
   }

   private static boolean isSpawnerAt(ServerLevel level, BlockPos pos) {
      var state = level.getBlockStateIfLoaded(pos);
      return state != null && state.is(Blocks.SPAWNER);
   }

   private static Identifier resolveSoundKey(Object packet) {
      if (invokeNoArg(packet, "sound", "getSound") instanceof Holder<?> holder) {
         return holder.value() instanceof SoundEvent soundEvent ? BuiltInRegistries.SOUND_EVENT.getKey(soundEvent) : null;
      } else {
         return null;
      }
   }

   private static Identifier resolveParticleKey(Object packet) {
      return invokeNoArg(packet, "particle", "getParticle") instanceof ParticleOptions particleOptions
         ? BuiltInRegistries.PARTICLE_TYPE.getKey(particleOptions.getType())
         : null;
   }

   private static Double readDouble(Object target, String... methodNames) {
      return invokeNoArg(target, methodNames) instanceof Number number ? number.doubleValue() : null;
   }

   private static Object invokeNoArg(Object target, String... methodNames) {
      for (String methodName : methodNames) {
         try {
            return target.getClass().getMethod(methodName).invoke(target);
         } catch (ReflectiveOperationException var7) {
         }
      }

      return null;
   }
}
