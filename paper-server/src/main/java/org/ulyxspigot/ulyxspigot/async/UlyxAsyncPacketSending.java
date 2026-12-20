package org.ulyxspigot.ulyxspigot.async;

import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.bukkit.Bukkit;

public final class UlyxAsyncPacketSending {
   private UlyxAsyncPacketSending() {
   }

   public static void reconfigure(boolean shouldEnable) {
      if (shouldEnable) {
         Bukkit.getLogger().warning("[UlyxSpigot] Ignoring asynchronous.packet-sending.enabled: using the connection's ordered send path.");
      }
   }

   public static boolean isEnabled() {
      return false;
   }

   public static void send(ServerGamePacketListenerImpl packetListener, Packet<?> packet) {
      // Filters can access the player's level. Hand off to the connection here, in order
      // with direct sends and before the server resumes flushing for this tick.
      packetListener.send(packet);
   }

   public static void shutdown() {
      // The connection owns its outbound queue.
   }
}
