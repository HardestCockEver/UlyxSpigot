package org.ulyxspigot.ulyxspigot;

import ca.spottedleaf.moonrise.common.util.TickThread;
import com.google.common.util.concurrent.MoreExecutors;
import java.util.concurrent.ExecutorService;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.chunk.LevelChunk;

public final class UlyxAsyncChunkSend {
   // Keep the old field for callers compiled against previous server builds.
   @Deprecated
   public static final ExecutorService POOL = MoreExecutors.newDirectExecutorService();

   private UlyxAsyncChunkSend() {
   }

   public static ClientboundLevelChunkWithLightPacket createPacket(ServerGamePacketListenerImpl listener, ServerLevel level, LevelChunk chunk) {
       boolean modify = level.chunkPacketBlockController.shouldModify(listener.player, chunk);
       if (!modify && level.chunkPacketBlockController == io.papermc.paper.antixray.ChunkPacketBlockController.NO_OPERATION_INSTANCE
          && UlyxConfig.isAsyncChunkSendingEnabled()
         && !listener.connection.isMemoryConnection()
         && TickThread.isTickThreadFor(level, chunk.getPos().x(), chunk.getPos().z())) {
         return ClientboundLevelChunkWithLightPacket.withDeferredSections(chunk, level.getLightEngine());
      }
       return new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null, modify);
   }

   @Deprecated
   public static final class AsyncChunkSendThread extends Thread {
      private AsyncChunkSendThread() {
      }
   }
}
