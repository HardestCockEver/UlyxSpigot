package io.papermc.paper.antixray;

import io.papermc.paper.configuration.WorldConfiguration;
import io.papermc.paper.configuration.type.EngineMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.GlobalPalette;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.MissingPaletteEntryException;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PaletteResize;
import org.bukkit.Bukkit;

public final class ChunkPacketBlockControllerAntiXray extends ChunkPacketBlockController {

    private static final Palette<BlockState> GLOBAL_BLOCKSTATE_PALETTE = new GlobalPalette<>(Block.BLOCK_STATE_REGISTRY);
    private static final LevelChunkSection EMPTY_SECTION = null;
    private static final byte FLAG_TRANSPARENT = 1;
    private static final byte FLAG_NON_OBFUSCATE = 2;

    private static final ThreadLocal<ObfuscateContext> CONTEXT = ThreadLocal.withInitial(ObfuscateContext::new);

    private final Executor executor;
    private final EngineMode engineMode;
    private final int maxBlockHeight;
    private final int updateRadius;
    private final boolean usePermission;
    private final BlockState[] presetBlockStates;
    private final BlockState[] presetBlockStatesFull;
    private final BlockState[] presetBlockStatesStone;
    private final BlockState[] presetBlockStatesDeepslate;
    private final BlockState[] presetBlockStatesNetherrack;
    private final BlockState[] presetBlockStatesEndStone;
    private final int[] presetBlockStateBitsGlobal;
    private final int[] presetBlockStateBitsStoneGlobal;
    private final int[] presetBlockStateBitsDeepslateGlobal;
    private final int[] presetBlockStateBitsNetherrackGlobal;
    private final int[] presetBlockStateBitsEndStoneGlobal;
    private final int presetBlockStatesFullLength;
    // Packed per-global-BlockState flags: bit 0 = !solid (transparent), bit 1 = !obfuscate.
    // Replaces separate solidGlobal + obfuscateGlobal boolean[] tables so lookup fits in L1 cache.
    private final byte[] flagsGlobal = new byte[Block.BLOCK_STATE_REGISTRY.size()];
    private final boolean anyGlobalObfuscatable;
    private final int maxBlockHeightUpdatePosition;

    public ChunkPacketBlockControllerAntiXray(Level level, Executor executor) {
        this.executor = executor;
        WorldConfiguration.Anticheat.AntiXray paperWorldConfig = level.paperConfig().anticheat.antiXray;
        engineMode = paperWorldConfig.engineMode;
        maxBlockHeight = paperWorldConfig.maxBlockHeight >> 4 << 4;
        updateRadius = paperWorldConfig.updateRadius;
        usePermission = paperWorldConfig.usePermission;
        List<Block> toObfuscate;

        if (engineMode == EngineMode.HIDE) {
            toObfuscate = paperWorldConfig.hiddenBlocks;
            presetBlockStates = null;
            presetBlockStatesFull = null;
            presetBlockStatesStone = new BlockState[]{Blocks.STONE.defaultBlockState()};
            presetBlockStatesDeepslate = new BlockState[]{Blocks.DEEPSLATE.defaultBlockState()};
            presetBlockStatesNetherrack = new BlockState[]{Blocks.NETHERRACK.defaultBlockState()};
            presetBlockStatesEndStone = new BlockState[]{Blocks.END_STONE.defaultBlockState()};
            presetBlockStateBitsGlobal = null;
            presetBlockStateBitsStoneGlobal = new int[]{stateId(Blocks.STONE.defaultBlockState())};
            presetBlockStateBitsDeepslateGlobal = new int[]{stateId(Blocks.DEEPSLATE.defaultBlockState())};
            presetBlockStateBitsNetherrackGlobal = new int[]{stateId(Blocks.NETHERRACK.defaultBlockState())};
            presetBlockStateBitsEndStoneGlobal = new int[]{stateId(Blocks.END_STONE.defaultBlockState())};
            presetBlockStatesFullLength = 1;
        } else {
            toObfuscate = new ArrayList<>(paperWorldConfig.replacementBlocks);
            List<BlockState> presetBlockStateList = new LinkedList<>();

            for (Block block : paperWorldConfig.hiddenBlocks) {
                if (!(block instanceof EntityBlock)) {
                    toObfuscate.add(block);
                    presetBlockStateList.add(block.defaultBlockState());
                }
            }

            // The doc of the LinkedHashSet(Collection<? extends E>) constructor doesn't specify that the insertion order is the predictable iteration order of the specified Collection, although it is in the implementation
            Set<BlockState> presetBlockStateSet = new LinkedHashSet<>();
            // Therefore addAll(Collection<? extends E>) is used, which guarantees this order in the doc
            presetBlockStateSet.addAll(presetBlockStateList);
            presetBlockStates = presetBlockStateSet.isEmpty() ? new BlockState[]{Blocks.DIAMOND_ORE.defaultBlockState()} : presetBlockStateSet.toArray(new BlockState[0]);
            presetBlockStatesFull = presetBlockStateSet.isEmpty() ? new BlockState[]{Blocks.DIAMOND_ORE.defaultBlockState()} : presetBlockStateList.toArray(new BlockState[0]);
            presetBlockStatesStone = null;
            presetBlockStatesDeepslate = null;
            presetBlockStatesNetherrack = null;
            presetBlockStatesEndStone = null;
            presetBlockStateBitsGlobal = new int[presetBlockStatesFull.length];

            for (int i = 0; i < presetBlockStatesFull.length; i++) {
                presetBlockStateBitsGlobal[i] = stateId(presetBlockStatesFull[i]);
            }

            presetBlockStateBitsStoneGlobal = null;
            presetBlockStateBitsDeepslateGlobal = null;
            presetBlockStateBitsNetherrackGlobal = null;
            presetBlockStateBitsEndStoneGlobal = null;
            presetBlockStatesFullLength = presetBlockStatesFull.length;
        }

        Arrays.fill(flagsGlobal, FLAG_NON_OBFUSCATE);
        boolean hasAnyObfuscate = false;

        for (Block block : toObfuscate) {
            // Don't obfuscate air because air causes unnecessary block updates and causes block updates to fail in the void
            if (block != null && !block.defaultBlockState().isAir()) {
                // Replace all block states of a specified block
                for (BlockState blockState : block.getStateDefinition().getPossibleStates()) {
                    flagsGlobal[stateId(blockState)] &= ~FLAG_NON_OBFUSCATE;
                    hasAnyObfuscate = true;
                }
            }
        }
        anyGlobalObfuscatable = hasAnyObfuscate;

        EmptyLevelChunk emptyChunk = new EmptyLevelChunk(level, new ChunkPos(0, 0), MinecraftServer.getServer().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS));
        BlockPos zeroPos = new BlockPos(0, 0, 0);

        for (int i = 0; i < flagsGlobal.length; i++) {
            BlockState blockState = GLOBAL_BLOCKSTATE_PALETTE.valueFor(i);

            if (blockState != null) {
                boolean solid = blockState.isRedstoneConductor(emptyChunk, zeroPos)
                    && !blockState.is(Blocks.SPAWNER) && !blockState.is(Blocks.BARRIER) && !blockState.is(Blocks.SHULKER_BOX) && !blockState.is(Blocks.SLIME_BLOCK) && !blockState.is(Blocks.MANGROVE_ROOTS)
                    || paperWorldConfig.lavaObscures && blockState == Blocks.LAVA.defaultBlockState();
                // Comparing blockState == Blocks.LAVA.defaultBlockState() instead of blockState.is(Blocks.LAVA) ensures that only "stationary lava" is used
                // shulker box checks TE.
                if (!solid) {
                    flagsGlobal[i] |= FLAG_TRANSPARENT;
                }
            } else {
                flagsGlobal[i] |= FLAG_TRANSPARENT;
            }
        }

        maxBlockHeightUpdatePosition = maxBlockHeight + updateRadius - 1;
    }

    private static int stateId(BlockState state) {
        int id = Block.BLOCK_STATE_REGISTRY.getId(state);
        return id == -1 ? 0 : id;
    }

    private int getPresetBlockStatesFullLength() {
        return presetBlockStatesFullLength;
    }

    @Override
    public BlockState[] getPresetBlockStates(Level level, ChunkPos chunkPos, int chunkSectionY) {
        // Return the block states to be added to the paletted containers so that they can be used for obfuscation
        int bottomBlockY = chunkSectionY << 4;

        if (bottomBlockY < maxBlockHeight) {
            if (engineMode == EngineMode.HIDE) {
                return switch (level.getWorld().getEnvironment()) {
                    case NETHER -> presetBlockStatesNetherrack;
                    case THE_END -> presetBlockStatesEndStone;
                    default -> bottomBlockY < 0 ? presetBlockStatesDeepslate : presetBlockStatesStone;
                };
            }

            return presetBlockStates;
        }

        return null;
    }

    @Override
    public boolean shouldModify(ServerPlayer player, LevelChunk chunk) {
        return !usePermission || !player.getBukkitEntity().hasPermission("paper.antixray.bypass");
    }

    @Override
    public ChunkPacketInfoAntiXray getChunkPacketInfo(ClientboundLevelChunkWithLightPacket chunkPacket, LevelChunk chunk) {
        // Return a new instance to collect data and objects in the right state while creating the chunk packet for thread safe access later
        return new ChunkPacketInfoAntiXray(chunkPacket, chunk, this);
    }

    @Override
    public void modifyBlocks(ClientboundLevelChunkWithLightPacket chunkPacket, ChunkPacketInfo<BlockState> chunkPacketInfo) {
        if (!(chunkPacketInfo instanceof ChunkPacketInfoAntiXray)) {
            chunkPacket.setReady(true);
            return;
        }

        if (!Bukkit.isPrimaryThread()) {
            // Plugins?
            MinecraftServer.getServer().scheduleOnMain(() -> modifyBlocks(chunkPacket, chunkPacketInfo));
            return;
        }

        LevelChunk chunk = chunkPacketInfo.getChunk();
        int x = chunk.getPos().x();
        int z = chunk.getPos().z();
        Level level = chunk.getLevel();
        ((ChunkPacketInfoAntiXray) chunkPacketInfo).setNearbyChunks(
            new LevelChunk[]{
                level.getChunkIfLoaded(x - 1, z),
                level.getChunkIfLoaded(x + 1, z),
                level.getChunkIfLoaded(x, z - 1),
                level.getChunkIfLoaded(x, z + 1)
            }
        );
        executor.execute((Runnable) chunkPacketInfo);
    }

    public void obfuscate(ChunkPacketInfoAntiXray chunkPacketInfoAntiXray) {
        obfuscateInternal(chunkPacketInfoAntiXray, null, null);
    }

    /**
     * Deterministic entrypoint using a custom per-block replacement index supplier (invoked once per
     * obfuscated block in exact (section, y, z, x) order), or default RNG if {@code blockRandom == null}.
     */
    public void obfuscate(ChunkPacketInfoAntiXray chunkPacketInfoAntiXray, IntSupplier blockRandom) {
        obfuscateInternal(chunkPacketInfoAntiXray, null, blockRandom);
    }

    /**
     * Deterministic entrypoint seeding Paper's xorshift RNG from {@code seedSupplier} instead of
     * {@link ThreadLocalRandom}.
     */
    public void obfuscateWithSeed(ChunkPacketInfoAntiXray chunkPacketInfoAntiXray, IntSupplier seedSupplier) {
        obfuscateInternal(chunkPacketInfoAntiXray, seedSupplier, null);
    }

    private void obfuscateInternal(ChunkPacketInfoAntiXray chunkPacketInfoAntiXray, IntSupplier seedSupplier, IntSupplier customBlockRandom) {
        final ObfuscateContext ctx = CONTEXT.get();
        final int numberOfBlocks = getPresetBlockStatesFullLength();
        final int[] presetBlockStateBits = ctx.ensurePresetBits(numberOfBlocks);
        final BitStorageReader bitStorageReader = ctx.reader;
        final BitStorageWriter bitStorageWriter = ctx.writer;
        int[] current = ctx.current;
        int[] next = ctx.next;
        int[] nextNext = ctx.nextNext;

        final LevelChunk chunk = chunkPacketInfoAntiXray.getChunk();
        final Level level = chunk.getLevel();
        final LevelChunkSection[] chunkSections = chunk.getSections();
        final int sectionsCount = chunk.getSectionsCount();
        final int minSectionY = chunk.getMinSectionY();
        final int maxChunkSectionIndex = Math.min((maxBlockHeight >> 4) - minSectionY, sectionsCount) - 1;

        // RNG mode (initialized before early-exit so even ThreadLocalRandom draw count matches Paper when maxChunkSectionIndex < 0):
        // 0 = single replacement block (constant index 0, zero RNG draws)
        // 2 = EngineMode.OBFUSCATE (xorshift draw per obfuscated block)
        // 3 = EngineMode.OBFUSCATE_LAYER (xorshift draw once per nextLayer(), constant within layer)
        // 4 = custom IntSupplier passed directly
        final int rngMode;
        int rngState = 0;
        int layerRandomIndex = 0;
        if (customBlockRandom != null) {
            rngMode = 4;
        } else if (numberOfBlocks == 1) {
            rngMode = 0;
        } else if (engineMode == EngineMode.OBFUSCATE_LAYER) {
            rngMode = 3;
            if (seedSupplier != null) {
                while ((rngState = seedSupplier.getAsInt()) == 0) ;
            } else {
                while ((rngState = ThreadLocalRandom.current().nextInt()) == 0) ;
            }
        } else {
            rngMode = 2;
            if (seedSupplier != null) {
                while ((rngState = seedSupplier.getAsInt()) == 0) ;
            } else {
                while ((rngState = ThreadLocalRandom.current().nextInt()) == 0) ;
            }
        }

        if (maxChunkSectionIndex < 0) {
            chunkPacketInfoAntiXray.getChunkPacket().setReady(true);
            return;
        }

        final byte[] buffer = chunkPacketInfoAntiXray.getBuffer();
        bitStorageReader.setBuffer(buffer);
        bitStorageWriter.setBuffer(buffer);

        final LevelChunk[] nearbyChunks = chunkPacketInfoAntiXray.getNearbyChunks();
        final LevelChunk nearby0 = nearbyChunks[0];
        final LevelChunk nearby1 = nearbyChunks[1];
        final LevelChunk nearby2 = nearbyChunks[2];
        final LevelChunk nearby3 = nearbyChunks[3];
        final LevelChunkSection[] nearbySections0 = nearby0 == null ? null : nearby0.getSections();
        final LevelChunkSection[] nearbySections1 = nearby1 == null ? null : nearby1.getSections();
        final LevelChunkSection[] nearbySections2 = nearby2 == null ? null : nearby2.getSections();
        final LevelChunkSection[] nearbySections3 = nearby3 == null ? null : nearby3.getSections();

        byte[] flagsTemp = null;

        for (int chunkSectionIndex = 0; chunkSectionIndex <= maxChunkSectionIndex; chunkSectionIndex++) {
            if (chunkPacketInfoAntiXray.isWritten(chunkSectionIndex) && chunkPacketInfoAntiXray.getPresetValues(chunkSectionIndex) != null) {
                final boolean belowNotObfuscated = chunkSectionIndex == 0
                    || !chunkPacketInfoAntiXray.isWritten(chunkSectionIndex - 1)
                    || chunkPacketInfoAntiXray.getPresetValues(chunkSectionIndex - 1) == null;

                if (belowNotObfuscated) {
                    flagsTemp = readPaletteFlags(chunkPacketInfoAntiXray.getPalette(chunkSectionIndex), ctx);
                }

                final boolean aboveNotObfuscated = chunkSectionIndex == maxChunkSectionIndex
                    || !chunkPacketInfoAntiXray.isWritten(chunkSectionIndex + 1)
                    || chunkPacketInfoAntiXray.getPresetValues(chunkSectionIndex + 1) == null;

                // Fast path: section palette contains zero obfuscatable block states (very common in HIDE mode).
                // Zero blocks in this section can ever be written or trigger block-level RNG draws; we only preserve
                // exact layer-RNG advancement and (if section S + 1 is obfuscated) prime S + 1 from layer y = 15.
                if (!ctx.paletteHasObfuscatable) {
                    if (rngMode == 3) {
                        for (int y = 0; y < 15; y++) {
                            rngState ^= rngState << 13;
                            rngState ^= rngState >>> 17;
                            rngState ^= rngState << 5;
                        }
                    } else if (rngMode == 4 && customBlockRandom instanceof LayeredIntSupplier layered) {
                        for (int y = 0; y < 15; y++) {
                            layered.nextLayer();
                        }
                    }

                    if (aboveNotObfuscated) {
                        if (chunkSectionIndex != sectionsCount - 1 && chunkSections[chunkSectionIndex + 1] != EMPTY_SECTION) {
                            if (rngMode == 3) {
                                rngState ^= rngState << 13;
                                rngState ^= rngState >>> 17;
                                rngState ^= rngState << 5;
                                layerRandomIndex = (int) ((Integer.toUnsignedLong(rngState) * numberOfBlocks) >>> 32);
                            } else if (rngMode == 4 && customBlockRandom instanceof LayeredIntSupplier layered) {
                                layered.nextLayer();
                            }
                        }
                    } else {
                        // Read only layer y = 15 of the current section to obtain its transparency mask for S + 1.
                        int sBits = chunkPacketInfoAntiXray.getBits(chunkSectionIndex);
                        if (sBits > 0) {
                            int vpl = 64 / sBits;
                            bitStorageReader.setBits(sBits);
                            bitStorageReader.setPosition(chunkPacketInfoAntiXray.getIndex(chunkSectionIndex) + ((3840 / vpl) << 3), 3840 % vpl);
                            for (int z = 0; z < 16; z++) {
                                next[z] = bitStorageReader.readRowFlags(flagsTemp) & 0xFFFF;
                            }
                        } else {
                            int t = (flagsTemp[0] & FLAG_TRANSPARENT) != 0 ? 0xFFFF : 0;
                            Arrays.fill(next, t);
                        }

                        bitStorageReader.setBits(chunkPacketInfoAntiXray.getBits(chunkSectionIndex + 1));
                        bitStorageReader.setIndex(chunkPacketInfoAntiXray.getIndex(chunkSectionIndex + 1));
                        flagsTemp = readPaletteFlags(chunkPacketInfoAntiXray.getPalette(chunkSectionIndex + 1), ctx);
                        if (rngMode == 3) {
                            rngState ^= rngState << 13;
                            rngState ^= rngState >>> 17;
                            rngState ^= rngState << 5;
                            layerRandomIndex = (int) ((Integer.toUnsignedLong(rngState) * numberOfBlocks) >>> 32);
                        } else if (rngMode == 4 && customBlockRandom instanceof LayeredIntSupplier layered) {
                            layered.nextLayer();
                        }
                        if (ctx.paletteHasObfuscatable) {
                            primeLayerFromReader(bitStorageReader, flagsTemp, next, nextNext);
                        }
                    }
                    continue;
                }

                int[] presetBlockStateBitsTemp;
                Palette<BlockState> sectionPalette = chunkPacketInfoAntiXray.getPalette(chunkSectionIndex);
                if (sectionPalette instanceof GlobalPalette) {
                    if (engineMode == EngineMode.HIDE) {
                        presetBlockStateBitsTemp = switch (level.getWorld().getEnvironment()) {
                            case NETHER -> presetBlockStateBitsNetherrackGlobal;
                            case THE_END -> presetBlockStateBitsEndStoneGlobal;
                            default -> chunkSectionIndex + minSectionY < 0 ? presetBlockStateBitsDeepslateGlobal : presetBlockStateBitsStoneGlobal;
                        };
                    } else {
                        presetBlockStateBitsTemp = presetBlockStateBitsGlobal;
                    }
                } else {
                    // If it's presetBlockStates, use this.presetBlockStatesFull instead
                    BlockState[] presetFull = chunkPacketInfoAntiXray.getPresetValues(chunkSectionIndex) == presetBlockStates
                        ? this.presetBlockStatesFull
                        : chunkPacketInfoAntiXray.getPresetValues(chunkSectionIndex);
                    presetBlockStateBitsTemp = presetBlockStateBits;

                    for (int i = 0; i < numberOfBlocks; i++) {
                        presetBlockStateBitsTemp[i] = sectionPalette.idFor(presetFull[i], PaletteResize.noResizeExpected());
                    }
                }

                bitStorageWriter.setIndex(chunkPacketInfoAntiXray.getIndex(chunkSectionIndex));

                if (belowNotObfuscated) {
                    bitStorageReader.setBits(chunkPacketInfoAntiXray.getBits(chunkSectionIndex));
                    bitStorageReader.setIndex(chunkPacketInfoAntiXray.getIndex(chunkSectionIndex));
                    LevelChunkSection belowChunkSection = chunkSectionIndex == 0 ? EMPTY_SECTION : chunkSections[chunkSectionIndex - 1];
                    if (belowChunkSection == EMPTY_SECTION || belowChunkSection.hasOnlyAir()) {
                        Arrays.fill(next, 0xFFFF);
                    } else {
                        for (int z = 0; z < 16; z++) {
                            int rowMask = 0;
                            for (int x = 0; x < 16; x++) {
                                if (isTransparent(belowChunkSection, x, 15, z)) {
                                    rowMask |= 1 << x;
                                }
                            }
                            next[z] = rowMask;
                        }
                    }
                    primeLayerFromReader(bitStorageReader, flagsTemp, next, nextNext);
                }

                bitStorageWriter.setBits(chunkPacketInfoAntiXray.getBits(chunkSectionIndex));
                LevelChunkSection s0 = nearbySections0 == null ? EMPTY_SECTION : nearbySections0[chunkSectionIndex];
                LevelChunkSection s1 = nearbySections1 == null ? EMPTY_SECTION : nearbySections1[chunkSectionIndex];
                LevelChunkSection s2 = nearbySections2 == null ? EMPTY_SECTION : nearbySections2[chunkSectionIndex];
                LevelChunkSection s3 = nearbySections3 == null ? EMPTY_SECTION : nearbySections3[chunkSectionIndex];
                if (s0 != EMPTY_SECTION && s0.hasOnlyAir()) s0 = EMPTY_SECTION;
                if (s1 != EMPTY_SECTION && s1.hasOnlyAir()) s1 = EMPTY_SECTION;
                if (s2 != EMPTY_SECTION && s2.hasOnlyAir()) s2 = EMPTY_SECTION;
                if (s3 != EMPTY_SECTION && s3.hasOnlyAir()) s3 = EMPTY_SECTION;

                // Obfuscate layers y = 0..14
                for (int y = 0; y < 15; y++) {
                    int[] temp = current;
                    current = next;
                    next = nextNext;
                    nextNext = temp;
                    if (rngMode == 3) {
                        rngState ^= rngState << 13;
                        rngState ^= rngState >>> 17;
                        rngState ^= rngState << 5;
                        layerRandomIndex = (int) ((Integer.toUnsignedLong(rngState) * numberOfBlocks) >>> 32);
                    } else if (rngMode == 4 && customBlockRandom instanceof LayeredIntSupplier layered) {
                        layered.nextLayer();
                    }
                    rngState = obfuscateLayerBitmask(
                        y, bitStorageReader, bitStorageWriter, flagsTemp, presetBlockStateBitsTemp, numberOfBlocks,
                        current, next, nextNext, s0, s1, s2, s3, rngMode, rngState, layerRandomIndex, customBlockRandom
                    );
                }

                // Obfuscate upper layer y = 15
                if (aboveNotObfuscated) {
                    LevelChunkSection aboveChunkSection;
                    if (chunkSectionIndex != sectionsCount - 1 && (aboveChunkSection = chunkSections[chunkSectionIndex + 1]) != EMPTY_SECTION) {
                        if (rngMode == 3) {
                            rngState ^= rngState << 13;
                            rngState ^= rngState >>> 17;
                            rngState ^= rngState << 5;
                            layerRandomIndex = (int) ((Integer.toUnsignedLong(rngState) * numberOfBlocks) >>> 32);
                        } else if (rngMode == 4 && customBlockRandom instanceof LayeredIntSupplier layered) {
                            layered.nextLayer();
                        }

                        if (!aboveChunkSection.hasOnlyAir()) {
                            int[] temp = current;
                            current = next;
                            next = nextNext;
                            nextNext = temp;

                            for (int z = 0; z < 16; z++) {
                                int candidates = (~current[z]) & 0xFFFF;
                                while (candidates != 0) {
                                    int x = Integer.numberOfTrailingZeros(candidates);
                                    if (isTransparent(aboveChunkSection, x, 0, z)) {
                                        current[z] |= 1 << x;
                                    }
                                    candidates &= candidates - 1;
                                }

                                int writeMask = (~current[z]) & 0xFFFF;
                                if (writeMask == 0) {
                                    bitStorageWriter.skip(16);
                                } else {
                                    writeMask = filterBorders(15, z, writeMask, s0, s1, s2, s3);
                                    if (writeMask == 0) {
                                        bitStorageWriter.skip(16);
                                    } else {
                                        rngState = writeRowObfuscated(
                                            bitStorageWriter, writeMask, presetBlockStateBitsTemp, numberOfBlocks,
                                            rngMode, rngState, layerRandomIndex, customBlockRandom
                                        );
                                    }
                                }
                            }
                        }
                    }
                } else {
                    bitStorageReader.setBits(chunkPacketInfoAntiXray.getBits(chunkSectionIndex + 1));
                    bitStorageReader.setIndex(chunkPacketInfoAntiXray.getIndex(chunkSectionIndex + 1));
                    flagsTemp = readPaletteFlags(chunkPacketInfoAntiXray.getPalette(chunkSectionIndex + 1), ctx);
                    int[] temp = current;
                    current = next;
                    next = nextNext;
                    nextNext = temp;
                    if (rngMode == 3) {
                        rngState ^= rngState << 13;
                        rngState ^= rngState >>> 17;
                        rngState ^= rngState << 5;
                        layerRandomIndex = (int) ((Integer.toUnsignedLong(rngState) * numberOfBlocks) >>> 32);
                    } else if (rngMode == 4 && customBlockRandom instanceof LayeredIntSupplier layered) {
                        layered.nextLayer();
                    }
                    rngState = obfuscateLayerBitmask(
                        15, bitStorageReader, bitStorageWriter, flagsTemp, presetBlockStateBitsTemp, numberOfBlocks,
                        current, next, nextNext, s0, s1, s2, s3, rngMode, rngState, layerRandomIndex, customBlockRandom
                    );
                }

                bitStorageWriter.flush();
            }
        }

        ctx.current = current;
        ctx.next = next;
        ctx.nextNext = nextNext;
        chunkPacketInfoAntiXray.getChunkPacket().setReady(true);
    }

    private static void primeLayerFromReader(BitStorageReader reader, byte[] flags, int[] next, int[] nextNext) {
        for (int z = 0; z < 16; z++) {
            int packed = reader.readRowFlags(flags);
            int tMask = packed & 0xFFFF;
            int nMask = packed >>> 16;
            nextNext[z] = tMask;
            next[z] |= nMask | (tMask >>> 1) | ((tMask << 1) & 0xFFFF);
            if (z > 0) {
                next[z - 1] |= tMask;
            }
            if (z < 15) {
                next[z + 1] |= tMask;
            }
        }
    }

    private int obfuscateLayerBitmask(
        int y,
        BitStorageReader reader,
        BitStorageWriter writer,
        byte[] flags,
        int[] presetBlockStateBits,
        int numberOfBlocks,
        int[] current,
        int[] next,
        int[] nextNext,
        LevelChunkSection s0,
        LevelChunkSection s1,
        LevelChunkSection s2,
        LevelChunkSection s3,
        int rngMode,
        int rngState,
        int layerRandomIndex,
        IntSupplier customBlockRandom
    ) {
        for (int z = 0; z < 16; z++) {
            int packed = reader.readRowFlags(flags);
            int tMask = packed & 0xFFFF;
            int nMask = packed >>> 16;
            nextNext[z] = tMask;
            next[z] |= nMask | (tMask >>> 1) | ((tMask << 1) & 0xFFFF);
            if (z > 0) {
                next[z - 1] |= tMask;
            }
            if (z < 15) {
                next[z + 1] |= tMask;
            }

            int writeMask = (~(tMask | current[z])) & 0xFFFF;
            if (writeMask == 0) {
                writer.skip(16);
                continue;
            }

            writeMask = filterBorders(y, z, writeMask, s0, s1, s2, s3);
            if (writeMask == 0) {
                writer.skip(16);
                continue;
            }

            rngState = writeRowObfuscated(
                writer, writeMask, presetBlockStateBits, numberOfBlocks,
                rngMode, rngState, layerRandomIndex, customBlockRandom
            );
        }
        return rngState;
    }

    private static int writeRowObfuscated(
        BitStorageWriter writer,
        int writeMask,
        int[] presetBlockStateBits,
        int numberOfBlocks,
        int rngMode,
        int rngState,
        int layerRandomIndex,
        IntSupplier customBlockRandom
    ) {
        int cursor = 0;
        if (rngMode == 0) {
            int constantValue = presetBlockStateBits[0];
            while (writeMask != 0) {
                int x = Integer.numberOfTrailingZeros(writeMask);
                if (x > cursor) {
                    writer.skip(x - cursor);
                }
                writer.write(constantValue);
                cursor = x + 1;
                writeMask &= writeMask - 1;
            }
        } else if (rngMode == 3) {
            int constantValue = presetBlockStateBits[layerRandomIndex];
            while (writeMask != 0) {
                int x = Integer.numberOfTrailingZeros(writeMask);
                if (x > cursor) {
                    writer.skip(x - cursor);
                }
                writer.write(constantValue);
                cursor = x + 1;
                writeMask &= writeMask - 1;
            }
        } else if (rngMode == 2) {
            while (writeMask != 0) {
                int x = Integer.numberOfTrailingZeros(writeMask);
                if (x > cursor) {
                    writer.skip(x - cursor);
                }
                rngState ^= rngState << 13;
                rngState ^= rngState >>> 17;
                rngState ^= rngState << 5;
                int idx = (int) ((Integer.toUnsignedLong(rngState) * numberOfBlocks) >>> 32);
                writer.write(presetBlockStateBits[idx]);
                cursor = x + 1;
                writeMask &= writeMask - 1;
            }
        } else {
            while (writeMask != 0) {
                int x = Integer.numberOfTrailingZeros(writeMask);
                if (x > cursor) {
                    writer.skip(x - cursor);
                }
                int idx = Math.floorMod(customBlockRandom.getAsInt(), numberOfBlocks);
                writer.write(presetBlockStateBits[idx]);
                cursor = x + 1;
                writeMask &= writeMask - 1;
            }
        }
        if (cursor < 16) {
            writer.skip(16 - cursor);
        }
        return rngState;
    }

    private int filterBorders(
        int y,
        int z,
        int writeMask,
        LevelChunkSection s0,
        LevelChunkSection s1,
        LevelChunkSection s2,
        LevelChunkSection s3
    ) {
        if (z == 0) {
            if (s2 == EMPTY_SECTION) {
                return 0;
            }
            int m = writeMask;
            while (m != 0) {
                int x = Integer.numberOfTrailingZeros(m);
                if (isTransparent(s2, x, y, 15)) {
                    writeMask &= ~(1 << x);
                }
                m &= m - 1;
            }
            if ((writeMask & 1) != 0 && isTransparent(s0, 15, y, 0)) {
                writeMask &= ~1;
            }
            if ((writeMask & 0x8000) != 0 && isTransparent(s1, 0, y, 0)) {
                writeMask &= ~0x8000;
            }
            return writeMask;
        }

        if (z == 15) {
            if (s3 == EMPTY_SECTION) {
                return 0;
            }
            int m = writeMask;
            while (m != 0) {
                int x = Integer.numberOfTrailingZeros(m);
                if (isTransparent(s3, x, y, 0)) {
                    writeMask &= ~(1 << x);
                }
                m &= m - 1;
            }
            if ((writeMask & 1) != 0 && isTransparent(s0, 15, y, 15)) {
                writeMask &= ~1;
            }
            if ((writeMask & 0x8000) != 0 && isTransparent(s1, 0, y, 15)) {
                writeMask &= ~0x8000;
            }
            return writeMask;
        }

        if ((writeMask & 1) != 0 && isTransparent(s0, 15, y, z)) {
            writeMask &= ~1;
        }
        if ((writeMask & 0x8000) != 0 && isTransparent(s1, 0, y, z)) {
            writeMask &= ~0x8000;
        }
        return writeMask;
    }

    private boolean isTransparent(LevelChunkSection chunkSection, int x, int y, int z) {
        if (chunkSection == EMPTY_SECTION || chunkSection.hasOnlyAir()) {
            return true;
        }

        try {
            return (flagsGlobal[stateId(chunkSection.getBlockState(x, y, z))] & FLAG_TRANSPARENT) != 0;
        } catch (MissingPaletteEntryException e) {
            // Race condition / visibility issue / no happens-before relationship
            // We don't care and treat the block as transparent
            return true;
        }
    }

    private byte[] readPaletteFlags(Palette<BlockState> palette, ObfuscateContext ctx) {
        if (palette instanceof GlobalPalette) {
            ctx.paletteHasObfuscatable = this.anyGlobalObfuscatable;
            return this.flagsGlobal;
        }

        byte[] temp = ctx.paletteFlags;
        byte[] global = this.flagsGlobal;
        int combinedAnd = FLAG_NON_OBFUSCATE;
        try {
            int size = palette.getSize();
            for (int i = 0; i < size; i++) {
                byte f = global[stateId(palette.valueFor(i))];
                temp[i] = f;
                combinedAnd &= f;
            }
            ctx.paletteHasObfuscatable = (combinedAnd & FLAG_NON_OBFUSCATE) == 0;
        } catch (MissingPaletteEntryException e) {
            // Race condition / visibility issue: fall back safely to full scan for this section
            ctx.paletteHasObfuscatable = true;
        }
        return temp;
    }

    @Override
    public void onBlockChange(Level level, BlockPos blockPos, BlockState newBlockState, BlockState oldBlockState, @Block.UpdateFlags int flags, int maxUpdateDepth) {
        if (oldBlockState != null
            && (flagsGlobal[stateId(oldBlockState)] & FLAG_TRANSPARENT) == 0
            && (flagsGlobal[stateId(newBlockState)] & FLAG_TRANSPARENT) != 0
            && blockPos.getY() <= maxBlockHeightUpdatePosition) {
            updateNearbyBlocks(level, blockPos);
        }
    }

    @Override
    public void onPlayerLeftClickBlock(Level level, BlockPos blockPos, ServerboundPlayerActionPacket.Action action, Direction direction, int worldHeight, int sequence) {
        if (blockPos.getY() <= maxBlockHeightUpdatePosition) {
            updateNearbyBlocks(level, blockPos);
        }
    }

    private void updateNearbyBlocks(Level level, BlockPos blockPos) {
        if (updateRadius <= 0) {
            return;
        }
        if (level.captureTreeGeneration) {
            updateNearbyBlocksFallback(level, blockPos);
            return;
        }

        final ServerChunkCache chunkSource = ((ServerLevel) level).getChunkSource();
        final int bx = blockPos.getX();
        final int by = blockPos.getY();
        final int bz = blockPos.getZ();
        final int minY = level.getMinY();
        final int maxY = level.getMaxY();
        final int minSectionY = level.getMinSectionY();
        final int centerCx = bx >> 4;
        final int centerCz = bz >> 4;
        final LevelChunk centerChunk = chunkSource.getChunkAtIfLoadedImmediately(centerCx, centerCz);
        final int lx = bx & 15;
        final int lz = bz & 15;

        if (updateRadius >= 2) {
            if (lx >= 2 && lx <= 13 && lz >= 2 && lz <= 13) {
                if (centerChunk == null) {
                    return;
                }
                LevelChunkSection[] sections = centerChunk.getSections();
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx - 1, by, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx - 2, by, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx - 1, by - 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx - 1, by + 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx - 1, by, bz - 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx - 1, by, bz + 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx + 1, by, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx + 2, by, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx + 1, by - 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx + 1, by + 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx + 1, by, bz - 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx + 1, by, bz + 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by - 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by - 2, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by - 1, bz - 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by - 1, bz + 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by + 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by + 2, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by + 1, bz - 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by + 1, bz + 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by, bz - 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by, bz - 2);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by, bz + 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by, bz + 2);
                return;
            }

            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx - 1, by, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx - 2, by, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx - 1, by - 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx - 1, by + 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx - 1, by, bz - 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx - 1, by, bz + 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx + 1, by, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx + 2, by, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx + 1, by - 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx + 1, by + 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx + 1, by, bz - 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx + 1, by, bz + 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by - 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by - 2, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by - 1, bz - 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by - 1, bz + 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by + 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by + 2, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by + 1, bz - 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by + 1, bz + 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by, bz - 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by, bz - 2);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by, bz + 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by, bz + 2);
        } else {
            // updateRadius == 1
            if (lx >= 1 && lx <= 14 && lz >= 1 && lz <= 14) {
                if (centerChunk == null) {
                    return;
                }
                LevelChunkSection[] sections = centerChunk.getSections();
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx - 1, by, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx + 1, by, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by - 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by + 1, bz);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by, bz - 1);
                updateInChunk(chunkSource, sections, minY, maxY, minSectionY, bx, by, bz + 1);
                return;
            }

            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx - 1, by, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx + 1, by, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by - 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by + 1, bz);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by, bz - 1);
            updateBorder(chunkSource, centerCx, centerCz, centerChunk, minY, maxY, minSectionY, bx, by, bz + 1);
        }
    }

    private void updateInChunk(
        ServerChunkCache chunkSource,
        LevelChunkSection[] sections,
        int minY,
        int maxY,
        int minSectionY,
        int x,
        int y,
        int z
    ) {
        if (y < minY || y > maxY) {
            return;
        }
        LevelChunkSection section = sections[(y >> 4) - minSectionY];
        if (section == EMPTY_SECTION || section.hasOnlyAir()) {
            return;
        }
        BlockState blockState = section.getBlockState(x & 15, y & 15, z & 15);
        if ((flagsGlobal[stateId(blockState)] & FLAG_NON_OBFUSCATE) == 0) {
            chunkSource.blockChanged(new BlockPos(x, y, z));
        }
    }

    private void updateBorder(
        ServerChunkCache chunkSource,
        int centerCx,
        int centerCz,
        LevelChunk centerChunk,
        int minY,
        int maxY,
        int minSectionY,
        int x,
        int y,
        int z
    ) {
        if (y < minY || y > maxY) {
            return;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        LevelChunk chunk = (cx == centerCx && cz == centerCz)
            ? centerChunk
            : chunkSource.getChunkAtIfLoadedImmediately(cx, cz);
        if (chunk == null) {
            return;
        }
        LevelChunkSection section = chunk.getSections()[(y >> 4) - minSectionY];
        if (section == EMPTY_SECTION || section.hasOnlyAir()) {
            return;
        }
        BlockState blockState = section.getBlockState(x & 15, y & 15, z & 15);
        if ((flagsGlobal[stateId(blockState)] & FLAG_NON_OBFUSCATE) == 0) {
            chunkSource.blockChanged(new BlockPos(x, y, z));
        }
    }

    private void updateNearbyBlocksFallback(Level level, BlockPos blockPos) {
        if (updateRadius >= 2) {
            BlockPos temp = blockPos.west();
            updateBlock(level, temp);
            updateBlock(level, temp.west());
            updateBlock(level, temp.below());
            updateBlock(level, temp.above());
            updateBlock(level, temp.north());
            updateBlock(level, temp.south());
            updateBlock(level, temp = blockPos.east());
            updateBlock(level, temp.east());
            updateBlock(level, temp.below());
            updateBlock(level, temp.above());
            updateBlock(level, temp.north());
            updateBlock(level, temp.south());
            updateBlock(level, temp = blockPos.below());
            updateBlock(level, temp.below());
            updateBlock(level, temp.north());
            updateBlock(level, temp.south());
            updateBlock(level, temp = blockPos.above());
            updateBlock(level, temp.above());
            updateBlock(level, temp.north());
            updateBlock(level, temp.south());
            updateBlock(level, temp = blockPos.north());
            updateBlock(level, temp.north());
            updateBlock(level, temp = blockPos.south());
            updateBlock(level, temp.south());
        } else if (updateRadius == 1) {
            updateBlock(level, blockPos.west());
            updateBlock(level, blockPos.east());
            updateBlock(level, blockPos.below());
            updateBlock(level, blockPos.above());
            updateBlock(level, blockPos.north());
            updateBlock(level, blockPos.south());
        }
    }

    private void updateBlock(Level level, BlockPos blockPos) {
        BlockState blockState = level.getBlockStateIfLoaded(blockPos);

        if (blockState != null && (flagsGlobal[stateId(blockState)] & FLAG_NON_OBFUSCATE) == 0) {
            ((ServerLevel) level).getChunkSource().blockChanged(blockPos);
        }
    }

    private static final class ObfuscateContext {
        final BitStorageReader reader = new BitStorageReader();
        final BitStorageWriter writer = new BitStorageWriter();
        final byte[] paletteFlags = new byte[Block.BLOCK_STATE_REGISTRY.size()];
        int[] current = new int[16];
        int[] next = new int[16];
        int[] nextNext = new int[16];
        int[] presetBlockStateBits = new int[64];
        boolean paletteHasObfuscatable;

        int[] ensurePresetBits(int length) {
            int[] arr = this.presetBlockStateBits;
            if (arr.length < length) {
                arr = new int[length];
                this.presetBlockStateBits = arr;
            }
            return arr;
        }
    }

    @FunctionalInterface
    private interface LayeredIntSupplier extends IntSupplier {
        default void nextLayer() {

        }
    }
}
