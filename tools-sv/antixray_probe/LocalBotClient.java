package org.ulyxspigot.antixrayprobe;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.configuration.ClientboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ClientboundSelectKnownPacks;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.handshake.ClientIntent;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import net.minecraft.network.protocol.handshake.HandshakeProtocols;
import net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket;
import net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket;
import net.minecraft.network.protocol.login.LoginProtocols;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

/**
 * Real TCP localhost bot client that speaks Minecraft 1.21.11 Handshake -> Login -> Configuration -> Play
 * using the server's own {@link ProtocolInfo} codecs and verifies Anti-Xray behavior directly on
 * wire-level packets sent over the loopback socket.
 */
public final class LocalBotClient {

    private static final int OVERWORLD_SECTIONS = 24;
    private static final int OVERWORLD_MIN_SECTION_Y = -4;

    public static void main(String[] args) throws Exception {
        String host = "127.0.0.1";
        int port = -1;
        Path reportOut = null;
        for (int i = 0; i < args.length - 1; i++) {
            switch (args[i]) {
                case "--host" -> host = args[i + 1];
                case "--port" -> port = Integer.parseInt(args[i + 1]);
                case "--report" -> reportOut = Path.of(args[i + 1]);
            }
        }
        if (port <= 0) {
            throw new IllegalArgumentException("Usage: LocalBotClient --port <port> [--report <jsonPath>]");
        }

        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(List.of(BuiltInRegistries.BLOCK_ENTITY_TYPE));
        Function<ByteBuf, RegistryFriendlyByteBuf> decorator = RegistryFriendlyByteBuf.decorator(registries);
        ProtocolInfo<?> playClientbound = bindClientboundPlay(decorator);
        ProtocolInfo<?> playServerbound = GameProtocols.SERVERBOUND_TEMPLATE.bind(decorator, () -> false);

        IdMapper<Holder<Biome>> dummyBiomes = new IdMapper<>();
        Holder<Biome> firstBiome = null;
        for (int i = 0; i < 256; i++) {
            Holder<Biome> h = Holder.direct(new Biome.BiomeBuilder()
                .temperature(0.8F)
                .downfall(0.4F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4 + i).build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .build());
            if (i == 0) {
                firstBiome = h;
            }
            dummyBiomes.add(h);
        }
        Strategy<Holder<Biome>> biomeStrategy = Strategy.createForBiomes(dummyBiomes);
        Strategy<BlockState> blockStrategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);

        List<ClientScenarioVerifier> verifiers = new ArrayList<>();
        verifiers.add(new CaveRevealWireVerifier());

        long deadlineMs = System.currentTimeMillis() + 60_000L;
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 15_000);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(30_000);

            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            // 1. Handshake -> LOGIN
            int protocolVersion = SharedConstants.getCurrentVersion().protocolVersion();
            sendPacket(out, HandshakeProtocols.SERVERBOUND, new ClientIntentionPacket(protocolVersion, host, port, ClientIntent.LOGIN));

            // 2. Login phase
            String botName = "AxProbeBot";
            sendPacket(out, LoginProtocols.SERVERBOUND, new ServerboundHelloPacket(botName, UUIDUtil.createOfflinePlayerUUID(botName)));
            while (true) {
                checkDeadline(deadlineMs, "Login phase");
                byte[] frame = readFrame(in);
                Packet<?> pkt = decodeFull(LoginProtocols.CLIENTBOUND, frame);
                if (pkt instanceof ClientboundLoginDisconnectPacket disc) {
                    throw new AssertionError("Disconnected during login: " + disc);
                }
                if (pkt instanceof ClientboundLoginFinishedPacket) {
                    sendPacket(out, LoginProtocols.SERVERBOUND, ServerboundLoginAcknowledgedPacket.INSTANCE);
                    break;
                }
            }

            // 3. Configuration phase
            sendPacket(out, ConfigurationProtocols.SERVERBOUND, new ServerboundClientInformationPacket(ClientInformation.createDefault()));
            while (true) {
                checkDeadline(deadlineMs, "Configuration phase");
                byte[] frame = readFrame(in);
                ByteBuf buf = Unpooled.wrappedBuffer(frame);
                Packet<?> pkt;
                try {
                    pkt = ConfigurationProtocols.CLIENTBOUND.codec().decode(buf);
                } catch (Throwable ignored) {
                    continue;
                } finally {
                    buf.release();
                }

                if (pkt instanceof ClientboundSelectKnownPacks packs) {
                    sendPacket(out, ConfigurationProtocols.SERVERBOUND, new ServerboundSelectKnownPacks(packs.knownPacks()));
                } else if (pkt instanceof ClientboundKeepAlivePacket ka) {
                    sendPacket(out, ConfigurationProtocols.SERVERBOUND, new ServerboundKeepAlivePacket(ka.getId()));
                } else if (pkt instanceof ClientboundPingPacket ping) {
                    sendPacket(out, ConfigurationProtocols.SERVERBOUND, new ServerboundPongPacket(ping.getId()));
                } else if (pkt instanceof ClientboundDisconnectPacket disc) {
                    throw new AssertionError("Disconnected during configuration: " + disc.reason().getString());
                } else if (pkt instanceof ClientboundFinishConfigurationPacket) {
                    sendPacket(out, ConfigurationProtocols.SERVERBOUND, ServerboundFinishConfigurationPacket.INSTANCE);
                    break;
                }
            }

            // 4. Play phase — inspect real wire packets
            BotSession session = new BotSession(out, playServerbound);
            boolean playerLoadedSent = false;

            while (!allComplete(verifiers)) {
                checkDeadline(deadlineMs, "Play phase wire verification");
                byte[] frame = readFrame(in);
                ByteBuf buf = Unpooled.wrappedBuffer(frame);
                Packet<?> pkt;
                try {
                    pkt = playClientbound.codec().decode(buf);
                } catch (Throwable ignoredDynamicRegistryPacket) {
                    // Join packets referencing dynamic registries (e.g. ClientboundLoginPacket) are safely skipped;
                    // chunk and block-update packets use static built-in Block.BLOCK_STATE_REGISTRY and decode cleanly.
                    continue;
                } finally {
                    buf.release();
                }

                if (pkt instanceof ClientboundKeepAlivePacket ka) {
                    session.send(new ServerboundKeepAlivePacket(ka.getId()));
                } else if (pkt instanceof ClientboundPingPacket ping) {
                    session.send(new ServerboundPongPacket(ping.getId()));
                } else if (pkt instanceof ClientboundDisconnectPacket disc) {
                    throw new AssertionError("Disconnected during play: " + disc.reason().getString());
                } else if (pkt instanceof ClientboundPlayerPositionPacket posPkt) {
                    session.send(new ServerboundAcceptTeleportationPacket(posPkt.id()));
                    if (!playerLoadedSent) {
                        session.send(instantiatePlayerLoadedPacket());
                        playerLoadedSent = true;
                        for (ClientScenarioVerifier v : verifiers) {
                            v.onClientReadyInWorld(session);
                        }
                    }
                } else if (pkt instanceof ClientboundChunkBatchFinishedPacket) {
                    session.send(new ServerboundChunkBatchReceivedPacket(20.0F));
                } else if (pkt instanceof ClientboundLevelChunkWithLightPacket chunkPkt) {
                    LevelChunkSection[] sections = decodeSections(chunkPkt, blockStrategy, biomeStrategy, firstBiome);
                    for (ClientScenarioVerifier v : verifiers) {
                        v.onChunkPacket(session, chunkPkt, sections, OVERWORLD_MIN_SECTION_Y);
                    }
                } else if (pkt instanceof ClientboundBlockUpdatePacket blockPkt) {
                    for (ClientScenarioVerifier v : verifiers) {
                        v.onBlockUpdate(session, blockPkt.getPos(), blockPkt.getBlockState());
                    }
                } else if (pkt instanceof ClientboundSectionBlocksUpdatePacket multiPkt) {
                    List<Map.Entry<BlockPos, BlockState>> updates = new ArrayList<>();
                    multiPkt.runUpdates((pos, state) -> updates.add(Map.entry(pos.immutable(), state)));
                    for (Map.Entry<BlockPos, BlockState> entry : updates) {
                        for (ClientScenarioVerifier v : verifiers) {
                            v.onBlockUpdate(session, entry.getKey(), entry.getValue());
                        }
                    }
                }

                for (ClientScenarioVerifier v : verifiers) {
                    v.onPlayPacket(session, pkt);
                }
            }

            // Signal disposable server to shut down cleanly and wait for server-side disconnect acknowledgement
            // so ServerGamePacketListenerImpl processes `/axprobe` before channelInactive marks the player disconnected.
            session.sendCommand("axprobe cave_reveal finish");
            while (true) {
                checkDeadline(deadlineMs, "Waiting for server shutdown acknowledgement");
                byte[] frame;
                try {
                    frame = readFrame(in);
                } catch (EOFException expectedClose) {
                    break;
                }
                ByteBuf buf = Unpooled.wrappedBuffer(frame);
                Packet<?> pkt;
                try {
                    pkt = playClientbound.codec().decode(buf);
                } catch (Throwable ignored) {
                    continue;
                } finally {
                    buf.release();
                }
                if (pkt instanceof ClientboundKeepAlivePacket ka) {
                    session.send(new ServerboundKeepAlivePacket(ka.getId()));
                } else if (pkt instanceof ClientboundPingPacket ping) {
                    session.send(new ServerboundPongPacket(ping.getId()));
                } else if (pkt instanceof ClientboundDisconnectPacket) {
                    break;
                }
            }
        }

        if (reportOut != null) {
            if (reportOut.getParent() != null) {
                Files.createDirectories(reportOut.getParent());
            }
            Files.writeString(reportOut, buildReportJson(verifiers), StandardCharsets.UTF_8);
        }
        System.out.println("PASS: LocalBotClient verified all Anti-Xray wire packet assertions over TCP");
    }

    private static LevelChunkSection[] decodeSections(
        ClientboundLevelChunkWithLightPacket chunkPkt,
        Strategy<BlockState> blockStrategy,
        Strategy<Holder<Biome>> biomeStrategy,
        Holder<Biome> defaultBiome
    ) {
        FriendlyByteBuf buf = chunkPkt.getChunkData().getReadBuffer();
        try {
            LevelChunkSection[] sections = new LevelChunkSection[OVERWORLD_SECTIONS];
            for (int i = 0; i < OVERWORLD_SECTIONS; i++) {
                LevelChunkSection sec = new LevelChunkSection(
                    new PalettedContainer<>(Blocks.AIR.defaultBlockState(), blockStrategy),
                    new PalettedContainer<>(defaultBiome, biomeStrategy)
                );
                sec.read(buf);
                sections[i] = sec;
            }
            return sections;
        } finally {
            buf.release();
        }
    }

    public static BlockState getBlock(LevelChunkSection[] sections, int minSectionY, int x, int y, int z) {
        return sections[(y >> 4) - minSectionY].getBlockState(x & 15, y & 15, z & 15);
    }

    private static boolean allComplete(List<ClientScenarioVerifier> verifiers) {
        for (ClientScenarioVerifier v : verifiers) {
            if (!v.isComplete()) {
                return false;
            }
        }
        return true;
    }

    private static void checkDeadline(long deadlineMs, String phase) {
        if (System.currentTimeMillis() > deadlineMs) {
            throw new AssertionError("Timed out in LocalBotClient during " + phase);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void sendPacket(OutputStream out, ProtocolInfo protocol, Packet<?> packet) throws IOException {
        ByteBuf payload = Unpooled.buffer();
        ByteBuf framed = Unpooled.buffer();
        try {
            ((StreamCodec) protocol.codec()).encode(payload, packet);
            int len = payload.readableBytes();
            VarInt.write(framed, len);
            framed.writeBytes(payload);
            byte[] bytes = new byte[framed.readableBytes()];
            framed.readBytes(bytes);
            synchronized (out) {
                out.write(bytes);
                out.flush();
            }
        } finally {
            payload.release();
            framed.release();
        }
    }

    private static Packet<?> decodeFull(ProtocolInfo<?> protocol, byte[] frame) {
        ByteBuf buf = Unpooled.wrappedBuffer(frame);
        try {
            return protocol.codec().decode(buf);
        } finally {
            buf.release();
        }
    }

    private static byte[] readFrame(InputStream in) throws IOException {
        int numRead = 0;
        int length = 0;
        int b;
        do {
            b = in.read();
            if (b < 0) {
                throw new EOFException("Server closed TCP stream unexpectedly");
            }
            length |= (b & 0x7F) << (7 * numRead);
            numRead++;
            if (numRead > 5) {
                throw new IOException("VarInt frame length too big");
            }
        } while ((b & 0x80) != 0);

        byte[] payload = in.readNBytes(length);
        if (payload.length != length) {
            throw new EOFException("Truncated packet frame: expected " + length + ", got " + payload.length);
        }
        return payload;
    }

    private static ProtocolInfo<?> bindClientboundPlay(Function<ByteBuf, RegistryFriendlyByteBuf> decorator) throws Exception {
        Object template = GameProtocols.CLIENTBOUND_TEMPLATE;
        for (Method m : template.getClass().getMethods()) {
            if (m.getName().equals("bind")) {
                m.setAccessible(true);
                if (m.getParameterCount() == 1) {
                    return (ProtocolInfo<?>) m.invoke(template, decorator);
                } else if (m.getParameterCount() == 2) {
                    return (ProtocolInfo<?>) m.invoke(template, decorator, (GameProtocols.Context) () -> false);
                }
            }
        }
        throw new IllegalStateException("Could not bind GameProtocols.CLIENTBOUND_TEMPLATE");
    }

    private static Packet<?> instantiatePlayerLoadedPacket() throws Exception {
        for (Field f : ServerboundPlayerLoadedPacket.class.getFields()) {
            if (f.getType() == ServerboundPlayerLoadedPacket.class) {
                return (Packet<?>) f.get(null);
            }
        }
        Constructor<ServerboundPlayerLoadedPacket> ctor = ServerboundPlayerLoadedPacket.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        return ctor.newInstance();
    }

    private static String buildReportJson(List<ClientScenarioVerifier> verifiers) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\n  \"status\": \"PASS\",\n  \"scenarios\": {\n");
        for (int i = 0; i < verifiers.size(); i++) {
            ClientScenarioVerifier v = verifiers.get(i);
            sb.append("    \"").append(v.id()).append("\": {\n");
            List<Map.Entry<String, String>> entries = new ArrayList<>(v.summary().entrySet());
            for (int j = 0; j < entries.size(); j++) {
                sb.append("      \"").append(entries.get(j).getKey()).append("\": \"")
                    .append(entries.get(j).getValue().replace("\"", "\\\"")).append("\"")
                    .append(j + 1 < entries.size() ? "," : "").append("\n");
            }
            sb.append("    }").append(i + 1 < verifiers.size() ? "," : "").append("\n");
        }
        sb.append("  }\n}\n");
        return sb.toString();
    }

    public static final class BotSession {
        private final OutputStream out;
        private final ProtocolInfo<?> playServerbound;

        BotSession(OutputStream out, ProtocolInfo<?> playServerbound) {
            this.out = out;
            this.playServerbound = playServerbound;
        }

        public void send(Packet<?> packet) throws IOException {
            sendPacket(this.out, this.playServerbound, packet);
        }

        public void sendCommand(String command) throws IOException {
            send(new ServerboundChatCommandPacket(command));
        }
    }

    /**
     * Wire packet verifier for S21 {@link CaveRevealScenario}:
     * 1. Initial chunk (0, 0) packet:
     *    - Buried diamond ore (12, 35, 4) -> disguised as minecraft:stone
     *    - Buried gold ore (6, 35, 1)     -> disguised as minecraft:stone
     *    - Air-exposed diamond ore (8, 35, 6) -> preserved as minecraft:diamond_ore
     * 2. After breaking cover stone (11, 35, 4) AND left-clicking cover stone (6, 35, 2):
     *    - Wire block update immediately reveals (12, 35, 4) -> minecraft:diamond_ore
     *    - Wire block update immediately reveals (6, 35, 1) -> minecraft:gold_ore
     */
    private static final class CaveRevealWireVerifier implements ClientScenarioVerifier {
        private static final BlockPos BURIED_BREAK_POS = new BlockPos(12, 35, 4);
        private static final BlockPos COVER_BREAK_POS = new BlockPos(11, 35, 4);
        private static final BlockPos BURIED_CLICK_POS = new BlockPos(6, 35, 1);
        private static final BlockPos COVER_CLICK_POS = new BlockPos(6, 35, 2);
        private static final BlockPos EXPOSED_POS = new BlockPos(8, 35, 6);

        private boolean chunkVerified;
        private boolean clientReady;
        private boolean actionsTriggered;
        private boolean breakOreRevealed;
        private boolean clickOreRevealed;
        private final Map<String, String> report = new LinkedHashMap<>();

        @Override
        public String id() {
            return CaveRevealScenario.ID;
        }

        @Override
        public void onChunkPacket(
            BotSession session,
            ClientboundLevelChunkWithLightPacket packet,
            LevelChunkSection[] decodedSections,
            int minSectionY
        ) throws IOException {
            if (packet.getX() != 0 || packet.getZ() != 0) {
                return;
            }
            BlockState wireBuriedBreak = getBlock(decodedSections, minSectionY, 12, 35, 4);
            BlockState wireBuriedClick = getBlock(decodedSections, minSectionY, 6, 35, 1);
            BlockState wireExposed = getBlock(decodedSections, minSectionY, 8, 35, 6);
            BlockState wireCaveAir = getBlock(decodedSections, minSectionY, 8, 35, 5);

            if (wireBuriedBreak != Blocks.STONE.defaultBlockState()) {
                throw new AssertionError("Buried diamond_ore at (12,35,4) leaked in chunk packet as: " + wireBuriedBreak);
            }
            if (wireBuriedClick != Blocks.STONE.defaultBlockState()) {
                throw new AssertionError("Buried gold_ore at (6,35,1) leaked in chunk packet as: " + wireBuriedClick);
            }
            if (wireExposed != Blocks.DIAMOND_ORE.defaultBlockState()) {
                throw new AssertionError("Air-exposed diamond_ore at (8,35,6) was wrongly hidden as: " + wireExposed);
            }
            if (!wireCaveAir.isAir()) {
                throw new AssertionError("Expected cave air at (8,35,5), got: " + wireCaveAir);
            }

            this.chunkVerified = true;
            this.report.put("initial_buried_12_35_4", wireBuriedBreak.toString());
            this.report.put("initial_buried_6_35_1", wireBuriedClick.toString());
            this.report.put("initial_exposed_8_35_6", wireExposed.toString());
            System.out.println("PASS_WIRE_INITIAL chunk=(0,0) buried(12,35,4)=" + wireBuriedBreak
                + " buried(6,35,1)=" + wireBuriedClick
                + " exposed(8,35,6)=" + wireExposed);
            maybeTriggerRevealActions(session);
        }

        @Override
        public void onClientReadyInWorld(BotSession session) throws IOException {
            this.clientReady = true;
            maybeTriggerRevealActions(session);
        }

        private void maybeTriggerRevealActions(BotSession session) throws IOException {
            if (!this.chunkVerified || !this.clientReady || this.actionsTriggered) {
                return;
            }
            this.actionsTriggered = true;
            // 1. Trigger server-side stone block break at (11,35,4) -> tests onBlockChange -> updateNearbyBlocks
            session.sendCommand("axprobe cave_reveal break_cover");
            // 2. Send real client START_DESTROY_BLOCK packet at (6,35,2) -> tests onPlayerLeftClickBlock -> updateNearbyBlocks
            session.send(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                COVER_CLICK_POS,
                Direction.SOUTH,
                1
            ));
        }

        @Override
        public void onBlockUpdate(BotSession session, BlockPos pos, BlockState newState) {
            if (pos.equals(COVER_BREAK_POS)) {
                this.report.put("cover_break_11_35_4_after", newState.toString());
            } else if (pos.equals(BURIED_BREAK_POS) && newState == Blocks.DIAMOND_ORE.defaultBlockState()) {
                this.breakOreRevealed = true;
                this.report.put("revealed_on_break_12_35_4", newState.toString());
                System.out.println("PASS_WIRE_REVEAL_BREAK pos=(12,35,4) revealed=" + newState);
            } else if (pos.equals(BURIED_CLICK_POS) && newState == Blocks.GOLD_ORE.defaultBlockState()) {
                this.clickOreRevealed = true;
                this.report.put("revealed_on_leftclick_6_35_1", newState.toString());
                System.out.println("PASS_WIRE_REVEAL_LEFTCLICK pos=(6,35,1) revealed=" + newState);
            } else if (pos.equals(EXPOSED_POS) && newState != Blocks.DIAMOND_ORE.defaultBlockState()) {
                throw new AssertionError("Air-exposed ore at (8,35,6) unexpectedly mutated to: " + newState);
            }
        }

        @Override
        public boolean isComplete() {
            return this.chunkVerified && this.breakOreRevealed && this.clickOreRevealed;
        }

        @Override
        public Map<String, String> summary() {
            return this.report;
        }
    }
}
