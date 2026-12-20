package org.ulyxspigot.ulyxspigot.async;

import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.bukkit.Bukkit;

public final class UlyxAsyncInventoryUpdates {
   private UlyxAsyncInventoryUpdates() {
   }

   public static void reconfigure(boolean shouldEnable) {
      if (shouldEnable) {
         Bukkit.getLogger().warning("[UlyxSpigot] Ignoring asynchronous.inventory-updates.enabled: slot corrections must stay in container state order.");
      }
   }

   public static boolean isEnabled() {
      return false;
   }

   public static void send(ServerGamePacketListenerImpl packetListener, Packet<?> packet) {
      // A separate queue can deliver a correction after a later full sync or a menu close.
      UlyxAsyncPacketSending.send(packetListener, packet);
   }

   public static void shutdown() {
      // No worker or pending corrections to drain.
   }
}
