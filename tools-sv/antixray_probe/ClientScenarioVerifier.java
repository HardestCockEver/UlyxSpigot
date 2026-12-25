package org.ulyxspigot.antixrayprobe;

import java.io.IOException;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Client-side wire packet verifier contract for {@link LocalBotClient}.
 * S22 (BlockEntity Shield), S23 (Raytrace Hider), S24, and S25 can implement additional
 * verifiers to inspect live TCP packets sent by the server.
 */
public interface ClientScenarioVerifier {

    String id();

    /** Called when a full chunk packet arrives over the TCP connection. */
    default void onChunkPacket(
        LocalBotClient.BotSession session,
        ClientboundLevelChunkWithLightPacket packet,
        LevelChunkSection[] decodedSections,
        int minSectionY
    ) throws IOException {
    }

    /** Called whenever a single- or multi-block update changes a block state on the wire. */
    default void onBlockUpdate(LocalBotClient.BotSession session, BlockPos pos, BlockState newState) throws IOException {
    }

    /** Called for every decoded PLAY packet (e.g., BlockEntityDataPacket for S22). */
    default void onPlayPacket(LocalBotClient.BotSession session, Packet<?> packet) throws IOException {
    }

    /** Called once the client has acknowledged spawn teleport and sent ServerboundPlayerLoadedPacket. */
    default void onClientReadyInWorld(LocalBotClient.BotSession session) throws IOException {
    }

    /** Return true once all wire assertions for this scenario have passed. */
    boolean isComplete();

    /** Structured key-value summary included in the JSON probe report. */
    Map<String, String> summary();
}
