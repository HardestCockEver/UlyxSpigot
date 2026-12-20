package org.ulyxspigot.ulyxspigot.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;

public final class UlyxPacketFilters {
   private UlyxPacketFilters() {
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
               BlockPos pos = BlockPos.containing(x, y, z);
               return isSpawnerAt(level, pos)
                  || isSpawnerAt(level, pos.below())
                  || isSpawnerAt(level, pos.above())
                  || isSpawnerAt(level, pos.north())
                  || isSpawnerAt(level, pos.south())
                  || isSpawnerAt(level, pos.east())
                  || isSpawnerAt(level, pos.west());
            } else {
               return false;
            }
         }
      }
   }

   public static boolean shouldBlockFirePackets(ServerLevel level, Packet<?> packet, boolean ignoreInvisible) {
      // Metadata 0 replaces the entire shared flags byte. Even a fire-only value can clear
      // other flags on the client, so a whole-packet filter cannot safely suppress it.
      return false;
   }

   private static boolean isSpawnerAt(ServerLevel level, BlockPos pos) {
      return level.getBlockState(pos).is(Blocks.SPAWNER);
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
