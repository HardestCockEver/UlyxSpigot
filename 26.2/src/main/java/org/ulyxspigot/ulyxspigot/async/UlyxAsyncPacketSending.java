package org.ulyxspigot.ulyxspigot.async;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.flush.FlushConsolidationHandler;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.jspecify.annotations.Nullable;

public final class UlyxAsyncPacketSending {
   private static final String HANDLER_NAME = "ulyx_packet_flush";
   private static volatile boolean enabled;

   private UlyxAsyncPacketSending() {
   }

   public static void reconfigure(boolean shouldEnable) {
      enabled = shouldEnable;
   }

   public static boolean isEnabled() {
      return enabled;
   }

   /** Returns whether the event loop accepted the installation request. */
   public static boolean installIfEnabled(@Nullable Channel channel) {
      if (!enabled || channel == null || !channel.isActive()) {
         return false;
      }

      try {
         channel.eventLoop().execute(() -> {
            var pipeline = channel.pipeline();
            // Keep Paper's opt-out and its read-loop consolidation. Work before encoding,
            // where control packets and writes with callbacks can still be identified.
            if (channel.isActive() && pipeline.context("packet_handler") != null
               && pipeline.context(FlushConsolidationHandler.class) != null && pipeline.context(HANDLER_NAME) == null) {
               pipeline.addBefore("packet_handler", HANDLER_NAME, new GameplayFlushHandler());
            }
         });
         return true;
      } catch (RejectedExecutionException ignored) {
         return false;
      }
   }

   public static void send(ServerGamePacketListenerImpl packetListener, Packet<?> packet) {
      // Filters can access the player's level. Hand off to the connection here, in order
      // with direct sends and before the server resumes flushing for this tick.
      packetListener.send(packet);
   }

   public static void shutdown() {
      reconfigure(false);
   }

   // All state is confined to the channel's event loop. Writes always go through
   // immediately; only a transport flush may be deferred.
   private static final class GameplayFlushHandler extends ChannelDuplexHandler {
      private boolean hasGameplayWrites;
      private boolean hasOtherWrites;
      private boolean flushScheduled;
      private int pendingFlushes;

      @Override
      public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
         if (enabled && promise.isVoid() && isBatchable(msg)) {
            this.hasGameplayWrites = true;
         } else {
            // A pending gameplay flush must not pick up a later write-only
            // control packet or complete a later packet's callback early.
            // Forward the earlier flush before that write, leaving Paper's
            // read-loop consolidation in place downstream.
            this.flushPending(ctx);
            this.hasOtherWrites = true;
         }
         ctx.write(msg, promise);
      }

      @Override
      public void flush(ChannelHandlerContext ctx) {
         boolean defer = enabled && this.hasGameplayWrites && !this.hasOtherWrites && ctx.channel().isWritable();
         this.hasGameplayWrites = false;
         this.hasOtherWrites = false;
         if (!defer || ++this.pendingFlushes >= FlushConsolidationHandler.DEFAULT_EXPLICIT_FLUSH_AFTER_FLUSHES) {
            this.pendingFlushes = 0;
            ctx.flush();
         } else if (!this.flushScheduled) {
            this.flushScheduled = true;
            try {
               ctx.executor().execute(() -> {
                  this.flushScheduled = false;
                  this.flushPending(ctx);
               });
            } catch (RejectedExecutionException ignored) {
               this.flushScheduled = false;
               this.flushPending(ctx);
            }
         }
      }

      @Override
      public void channelWritabilityChanged(ChannelHandlerContext ctx) {
         if (!ctx.channel().isWritable()) {
            this.flushPending(ctx);
         }
         ctx.fireChannelWritabilityChanged();
      }

      @Override
      public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
         this.flushPending(ctx);
         ctx.fireExceptionCaught(cause);
      }

      @Override
      public void close(ChannelHandlerContext ctx, ChannelPromise promise) {
         this.flushPending(ctx);
         ctx.close(promise);
      }

      @Override
      public void disconnect(ChannelHandlerContext ctx, ChannelPromise promise) {
         this.flushPending(ctx);
         ctx.disconnect(promise);
      }

      @Override
      public void handlerRemoved(ChannelHandlerContext ctx) {
         this.flushPending(ctx);
      }

      private void flushPending(ChannelHandlerContext ctx) {
         if (this.pendingFlushes > 0) {
            this.hasGameplayWrites = false;
            this.pendingFlushes = 0;
            ctx.flush();
         }
      }

      private static boolean isBatchable(Object msg) {
         return msg instanceof Packet<?> packet && (packet instanceof ClientboundMoveEntityPacket
            || packet instanceof ClientboundRotateHeadPacket || packet instanceof ClientboundEntityPositionSyncPacket
            || packet instanceof ClientboundSetEntityDataPacket || packet instanceof ClientboundBlockUpdatePacket
            || packet instanceof ClientboundSectionBlocksUpdatePacket || packet instanceof ClientboundLevelChunkWithLightPacket
            || packet instanceof ClientboundContainerSetSlotPacket) && !packet.isTerminal() && !packet.hasFinishListener();
      }
   }
}
