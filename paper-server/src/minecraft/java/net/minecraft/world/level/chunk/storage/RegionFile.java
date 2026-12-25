package net.minecraft.world.level.chunk.storage;

import ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO.RegionDataController.WriteData;
import ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO.RegionDataController.WriteData.WriteResult;
import ca.spottedleaf.moonrise.patches.chunk_system.storage.ChunkSystemChunkBuffer;
import ca.spottedleaf.moonrise.patches.chunk_system.storage.ChunkSystemRegionFile;
import ca.spottedleaf.moonrise.patches.chunk_system.util.stream.ExternalChunkStreamMarker;
import com.destroystokyo.paper.exception.ServerInternalException;
import com.google.common.annotations.VisibleForTesting;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.InflaterInputStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.profiling.jfr.JvmProfiler;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFileStorage.RegionFileSizeException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class RegionFile implements AutoCloseable, ChunkSystemRegionFile {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int MAX_CHUNK_SIZE = 524288000;
    private static final int SECTOR_BYTES = 4096;
    private static final int DEFAULT_CHUNK_BUFFER_SIZE = 8096;
    @VisibleForTesting
    protected static final int SECTOR_INTS = 1024;
    private static final int CHUNK_HEADER_SIZE = 5;
    private static final int HEADER_OFFSET = 0;
    private static final ByteBuffer PADDING_BUFFER = ByteBuffer.allocateDirect(1);
    private static final String EXTERNAL_FILE_EXTENSION = ".mcc";
    private static final int EXTERNAL_STREAM_FLAG = 128;
    private static final int EXTERNAL_CHUNK_THRESHOLD = 256;
    private static final int CHUNK_NOT_PRESENT = 0;
    final RegionStorageInfo info;
    private final Path path;
    private final FileChannel file;
    private final Path externalFileDir;
    final RegionFileVersion version;
    private final ByteBuffer header = ByteBuffer.allocateDirect(8192);
    private final IntBuffer offsets;
    private final IntBuffer timestamps;
    @VisibleForTesting
    protected final RegionBitmap usedSectors = new RegionBitmap();
    private static final CompoundTag OVERSIZED_COMPOUND = new CompoundTag();
    private final AtomicInteger recalculateCount = new AtomicInteger();
    final boolean canRecalcHeader;
    private final byte[] oversized = new byte[1024];
    private int oversizedCount;
    // Moonrise can compress the next chunk on another thread. Share only a bounded size hint.
    private volatile int chunkBufferSizeHint = DEFAULT_CHUNK_BUFFER_SIZE;

    private static long roundToSectors(long bytes) {
        long sectors = bytes >>> 12;
        long remainingBytes = bytes & 4095L;
        long sign = -remainingBytes;
        return sectors + (sign >>> 63);
    }

    private @Nullable CompoundTag attemptRead(long sector, int chunkDataLength, long fileLength) throws IOException {
        try {
            if (chunkDataLength < 0) {
                return null;
            } else {
                long offset = sector * 4096L + 4L;
                if (offset + chunkDataLength > fileLength) {
                    return null;
                } else {
                    ByteBuffer chunkData = ByteBuffer.allocate(chunkDataLength);
                    if (chunkDataLength != this.file.read(chunkData, offset)) {
                        return null;
                    } else {
                        ((Buffer)chunkData).flip();
                        byte compressionType = chunkData.get();
                        if (compressionType < 0) {
                            return OVERSIZED_COMPOUND;
                        } else {
                            RegionFileVersion compression = RegionFileVersion.fromId(compressionType);
                            if (compression == null) {
                                return null;
                            } else {
                                InputStream input = compression.wrap(
                                    new ByteArrayInputStream(chunkData.array(), chunkData.position(), chunkDataLength - chunkData.position())
                                );
                                return NbtIo.read(new DataInputStream(input));
                            }
                        }
                    }
                }
            }
        } catch (Exception var12) {
            return null;
        }
    }

    private int getLength(long sector) throws IOException {
        ByteBuffer length = ByteBuffer.allocate(4);
        return 4 != this.file.read(length, sector * 4096L) ? -1 : length.getInt(0);
    }

    private void backupRegionFile() {
        Path backup = this.path.getParent().resolve(this.path.getFileName() + "." + new Random().nextLong() + ".backup");
        this.backupRegionFile(backup);
    }

    private void backupRegionFile(Path to) {
        try {
            this.file.force(true);
            LOGGER.warn("Backing up regionfile \"" + this.path.toAbsolutePath() + "\" to " + to.toAbsolutePath());
            Files.copy(this.path, to, StandardCopyOption.COPY_ATTRIBUTES);
            LOGGER.warn("Backed up the regionfile to " + to.toAbsolutePath());
        } catch (IOException var3) {
            LOGGER.error("Failed to backup to " + to.toAbsolutePath(), var3);
        }
    }

    private static boolean inSameRegionfile(ChunkPos first, ChunkPos second) {
        return (first.x & -32) == (second.x & -32) && (first.z & -32) == (second.z & -32);
    }

    public int getRecalculateCount() {
        return this.recalculateCount.get();
    }

    boolean recalculateHeader() throws IOException {
        if (!this.canRecalcHeader) {
            return false;
        } else {
            ChunkPos ourLowerLeftPosition = RegionFileStorage.getRegionFileCoordinates(this.path);
            if (ourLowerLeftPosition == null) {
                LOGGER.error("Unable to get chunk location of regionfile " + this.path.toAbsolutePath() + ", cannot recover header");
                return false;
            } else {
                synchronized (this) {
                    this.recalculateCount.getAndIncrement();
                    LOGGER.warn(
                        "Corrupt regionfile header detected! Attempting to re-calculate header offsets for regionfile " + this.path.toAbsolutePath(),
                        new Throwable()
                    );
                    this.backupRegionFile();
                    CompoundTag[] compounds = new CompoundTag[1024];
                    int[] rawLengths = new int[1024];
                    int[] sectorOffsets = new int[1024];
                    boolean[] hasAikarOversized = new boolean[1024];
                    long fileLength = this.file.size();
                    long totalSectors = roundToSectors(fileLength);
                    long i = 2L;

                    for (long maxSector = Math.min(8388607L, totalSectors); i < maxSector; i++) {
                        int chunkDataLength = this.getLength(i);
                        CompoundTag compound = this.attemptRead(i, chunkDataLength, fileLength);
                        if (compound != null && compound != OVERSIZED_COMPOUND) {
                            ChunkPos chunkPos = SerializableChunkData.getChunkCoordinate(compound);
                            if (!inSameRegionfile(ourLowerLeftPosition, chunkPos)) {
                                if (!UlyxConfig.isDeveloperRecalculateChunksOutOfBounds()) {
                                    LOGGER.error(
                                        "Ignoring absolute chunk "
                                            + chunkPos
                                            + " in regionfile as it is not contained in the bounds of the regionfile '"
                                            + this.path.toAbsolutePath()
                                            + "'. It should be in regionfile ("
                                            + (chunkPos.x >> 5)
                                            + ","
                                            + (chunkPos.z >> 5)
                                            + ")"
                                    );
                                    continue;
                                }

                                chunkPos = new ChunkPos(ourLowerLeftPosition.x + (chunkPos.x & 31), ourLowerLeftPosition.z + (chunkPos.z & 31));
                                compound.put("xPos", IntTag.valueOf(chunkPos.x));
                                compound.put("zPos", IntTag.valueOf(chunkPos.z));
                            }

                            int location = chunkPos.x & 31 | (chunkPos.z & 31) << 5;
                            CompoundTag otherCompound = compounds[location];
                            if (otherCompound == null
                                || SerializableChunkData.getLastWorldSaveTime(otherCompound) <= SerializableChunkData.getLastWorldSaveTime(compound)) {
                                Path aikarOversizedFile = this.getOversizedFile(chunkPos.x, chunkPos.z);
                                boolean isAikarOversized = false;
                                if (Files.exists(aikarOversizedFile)) {
                                    try {
                                        CompoundTag aikarOversizedCompound = this.getOversizedData(chunkPos.x, chunkPos.z);
                                        if (SerializableChunkData.getLastWorldSaveTime(compound)
                                            == SerializableChunkData.getLastWorldSaveTime(aikarOversizedCompound)) {
                                            isAikarOversized = true;
                                        }
                                    } catch (Exception var35) {
                                        LOGGER.error(
                                            "Failed to read aikar oversized data for absolute chunk ("
                                                + chunkPos.x
                                                + ","
                                                + chunkPos.z
                                                + ") in regionfile "
                                                + this.path.toAbsolutePath()
                                                + ", oversized data for this chunk will be lost",
                                            var35
                                        );
                                    }
                                }

                                hasAikarOversized[location] = isAikarOversized;
                                compounds[location] = compound;
                                rawLengths[location] = chunkDataLength + 4;
                                sectorOffsets[location] = (int)i;
                                int chunkSectorLength = (int)roundToSectors(rawLengths[location]);
                                i += chunkSectorLength;
                                i--;
                            }
                        }
                    }

                    Path containingFolder = this.externalFileDir;
                    Path[] regionFiles = Files.list(containingFolder).toArray(Path[]::new);
                    boolean[] oversized = new boolean[1024];
                    RegionFileVersion[] oversizedCompressionTypes = new RegionFileVersion[1024];
                    if (regionFiles != null) {
                        int lowerXBound = ourLowerLeftPosition.x;
                        int lowerZBound = ourLowerLeftPosition.z;
                        int upperXBound = lowerXBound + 32 - 1;
                        int upperZBound = lowerZBound + 32 - 1;

                        for (Path regionFile : regionFiles) {
                            ChunkPos oversizedCoords = getOversizedChunkPair(regionFile);
                            if (oversizedCoords != null
                                && oversizedCoords.x >= lowerXBound
                                && oversizedCoords.x <= upperXBound
                                && oversizedCoords.z >= lowerZBound
                                && oversizedCoords.z <= upperZBound) {
                                int location = oversizedCoords.x & 31 | (oversizedCoords.z & 31) << 5;

                                byte[] chunkData;
                                try {
                                    chunkData = Files.readAllBytes(regionFile);
                                } catch (Exception var36) {
                                    LOGGER.error("Failed to read oversized chunk data in file " + regionFile.toAbsolutePath() + ", data will be lost", var36);
                                    continue;
                                }

                                CompoundTag compound = null;
                                RegionFileVersion compression = null;
                                ObjectIterator var28 = RegionFileVersion.VERSIONS.values().iterator();

                                while (var28.hasNext()) {
                                    RegionFileVersion compressionType = (RegionFileVersion)var28.next();

                                    try {
                                        DataInputStream in = new DataInputStream(compressionType.wrap(new ByteArrayInputStream(chunkData)));
                                        compound = NbtIo.read(in);
                                        compression = compressionType;
                                        break;
                                    } catch (Exception var37) {
                                    }
                                }

                                if (compound == null) {
                                    LOGGER.error(
                                        "Failed to read oversized chunk data in file " + regionFile.toAbsolutePath() + ", it's corrupt. Its data will be lost"
                                    );
                                } else if (!SerializableChunkData.getChunkCoordinate(compound).equals(oversizedCoords)) {
                                    LOGGER.error(
                                        "Can't use oversized chunk stored in "
                                            + regionFile.toAbsolutePath()
                                            + ", got absolute chunkpos: "
                                            + SerializableChunkData.getChunkCoordinate(compound)
                                            + ", expected "
                                            + oversizedCoords
                                    );
                                } else if (compounds[location] == null
                                    || SerializableChunkData.getLastWorldSaveTime(compound) > SerializableChunkData.getLastWorldSaveTime(compounds[location])) {
                                    oversized[location] = true;
                                    oversizedCompressionTypes[location] = compression;
                                }
                            }
                        }
                    }

                    int[] calculatedOffsets = new int[1024];
                    RegionBitmap newSectorAllocations = new RegionBitmap();
                    newSectorAllocations.force(0, 2);

                    for (int chunkX = 0; chunkX < 32; chunkX++) {
                        for (int chunkZ = 0; chunkZ < 32; chunkZ++) {
                            int location = chunkX | chunkZ << 5;
                            if (!oversized[location]) {
                                int rawLength = rawLengths[location];
                                int sectorOffset = sectorOffsets[location];
                                int sectorLength = (int)roundToSectors(rawLength);
                                if (newSectorAllocations.tryAllocate(sectorOffset, sectorLength)) {
                                    calculatedOffsets[location] = sectorOffset << 8 | (sectorLength > 255 ? 255 : sectorLength);
                                } else {
                                    LOGGER.error(
                                        "Failed to allocate space for local chunk (overlapping data??) at ("
                                            + chunkX
                                            + ","
                                            + chunkZ
                                            + ") in regionfile "
                                            + this.path.toAbsolutePath()
                                            + ", chunk will be regenerated"
                                    );
                                }
                            }
                        }
                    }

                    for (int chunkX = 0; chunkX < 32; chunkX++) {
                        for (int chunkZx = 0; chunkZx < 32; chunkZx++) {
                            int location = chunkX | chunkZx << 5;
                            if (oversized[location]) {
                                int sectorOffset = newSectorAllocations.allocate(1);
                                int sectorLength = 1;

                                try {
                                    this.file.write(this.createExternalStub(oversizedCompressionTypes[location]), sectorOffset * 4096);
                                    calculatedOffsets[location] = sectorOffset << 8 | (sectorLength > 255 ? 255 : sectorLength);
                                } catch (IOException var34) {
                                    newSectorAllocations.free(sectorOffset, sectorLength);
                                    LOGGER.error(
                                        "Failed to write new oversized chunk data holder, local chunk at ("
                                            + chunkX
                                            + ","
                                            + chunkZx
                                            + ") in regionfile "
                                            + this.path.toAbsolutePath()
                                            + " will be regenerated"
                                    );
                                }
                            }
                        }
                    }

                    this.oversizedCount = 0;

                    for (int chunkX = 0; chunkX < 32; chunkX++) {
                        for (int chunkZxx = 0; chunkZxx < 32; chunkZxx++) {
                            int location = chunkX | chunkZxx << 5;
                            int isAikarOversized = hasAikarOversized[location] ? 1 : 0;
                            this.oversizedCount += isAikarOversized;
                            this.oversized[location] = (byte)isAikarOversized;
                        }
                    }

                    if (this.oversizedCount > 0) {
                        try {
                            this.writeOversizedMeta();
                        } catch (Exception var33) {
                            LOGGER.error(
                                "Failed to write aikar oversized chunk meta, all aikar style oversized chunk data will be lost for regionfile "
                                    + this.path.toAbsolutePath(),
                                var33
                            );
                            Files.deleteIfExists(this.getOversizedMetaFile());
                        }
                    } else {
                        Files.deleteIfExists(this.getOversizedMetaFile());
                    }

                    this.usedSectors.copyFrom(newSectorAllocations);
                    LOGGER.info("Starting summary of changes for regionfile " + this.path.toAbsolutePath());

                    for (int chunkX = 0; chunkX < 32; chunkX++) {
                        for (int chunkZxx = 0; chunkZxx < 32; chunkZxx++) {
                            int location = chunkX | chunkZxx << 5;
                            int oldOffset = this.offsets.get(location);
                            int newOffset = calculatedOffsets[location];
                            if (oldOffset != newOffset) {
                                this.offsets.put(location, newOffset);
                                if (oldOffset == 0) {
                                    LOGGER.info(
                                        "Found missing data for local chunk (" + chunkX + "," + chunkZxx + ") in regionfile " + this.path.toAbsolutePath()
                                    );
                                } else if (newOffset == 0) {
                                    LOGGER.warn(
                                        "Data for local chunk ("
                                            + chunkX
                                            + ","
                                            + chunkZxx
                                            + ") could not be recovered in regionfile "
                                            + this.path.toAbsolutePath()
                                            + ", it will be regenerated"
                                    );
                                } else {
                                    LOGGER.info(
                                        "Local chunk ("
                                            + chunkX
                                            + ","
                                            + chunkZxx
                                            + ") changed to point to newer data or correct chunk in regionfile "
                                            + this.path.toAbsolutePath()
                                    );
                                }
                            }
                        }
                    }

                    LOGGER.info("End of change summary for regionfile " + this.path.toAbsolutePath());

                    for (int ix = 0; ix < 1024; ix++) {
                        this.timestamps.put(ix, calculatedOffsets[ix] != 0 ? getTimestamp() : 0);
                    }

                    try {
                        this.flush();
                        this.file.force(true);
                        LOGGER.info("Successfully wrote new header to disk for regionfile " + this.path.toAbsolutePath());
                    } catch (IOException var32) {
                        LOGGER.error("Failed to write new header to disk for regionfile " + this.path.toAbsolutePath(), var32);
                    }

                    return true;
                }
            }
        }
    }

    public final WriteData moonrise$startWrite(CompoundTag data, ChunkPos pos) throws IOException {
        RegionFile.ChunkBuffer buffer = new ChunkBuffer(pos);
        buffer.moonrise$setWriteOnClose(false);
        DataOutputStream out = new DataOutputStream(this.version.wrap(buffer));
        return new WriteData(data, WriteResult.WRITE, out, buffer::moonrise$write);
    }

    public RegionFile(RegionStorageInfo info, Path path, Path externalFileDir, boolean sync) throws IOException {
        this(info, path, externalFileDir, RegionFileVersion.getCompressionFormat(), sync);
    }

    public RegionFile(RegionStorageInfo info, Path path, Path externalFileDir, RegionFileVersion version, boolean sync) throws IOException {
        this.info = info;
        this.path = path;
        this.version = version;
        this.initOversizedState();
        if (!Files.isDirectory(externalFileDir)) {
            throw new IllegalArgumentException("Expected directory, got " + externalFileDir.toAbsolutePath());
        } else {
            this.externalFileDir = externalFileDir;
            this.canRecalcHeader = RegionFileStorage.isChunkDataFolder(this.externalFileDir);
            this.offsets = this.header.asIntBuffer();
            this.offsets.limit(1024);
            this.header.position(4096);
            this.timestamps = this.header.asIntBuffer();
            if (sync) {
                this.file = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE, StandardOpenOption.DSYNC);
            } else {
                this.file = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
            }

            this.usedSectors.force(0, 2);
            this.header.position(0);
            int i = this.file.read(this.header, 0L);
            if (i != -1) {
                if (i != 8192) {
                    LOGGER.warn("Region file {} has truncated header: {}", path, i);
                }

                long size = Files.size(path);
                boolean needsHeaderRecalc = false;
                boolean hasBackedUp = false;

                for (int i1 = 0; i1 < 1024; i1++) {
                    int i2 = this.offsets.get(i1);
                    if (i2 != 0) {
                        int sectorNumber = getSectorNumber(i2);
                        int numSectors = getNumSectors(i2);
                        if (numSectors == 255) {
                            ByteBuffer realLen = ByteBuffer.allocate(4);
                            this.file.read(realLen, sectorNumber * 4096);
                            numSectors = (realLen.getInt(0) + 4) / 4096 + 1;
                        }

                        if (sectorNumber < 2) {
                            LOGGER.warn("Region file {} has invalid sector at index: {}; sector {} overlaps with header", new Object[]{path, i1, sectorNumber});
                        } else if (numSectors == 0) {
                            LOGGER.warn("Region file {} has an invalid sector at index: {}; size has to be > 0", path, i1);
                        } else if (sectorNumber * 4096L > size) {
                            LOGGER.warn("Region file {} has an invalid sector at index: {}; sector {} is out of bounds", new Object[]{path, i1, sectorNumber});
                        }

                        if (sectorNumber >= 2 && numSectors > 0 && sectorNumber * 4096L <= size) {
                            boolean failedToAllocate = !this.usedSectors.tryAllocate(sectorNumber, numSectors);
                            if (failedToAllocate) {
                                LOGGER.error(
                                    "Overlapping allocation by local chunk (" + (i1 & 31) + "," + (i1 >>> 5) + ") in regionfile " + this.path.toAbsolutePath()
                                );
                            }

                            if (failedToAllocate & !this.canRecalcHeader) {
                                LOGGER.error(
                                    "Detected invalid header for regionfile "
                                        + this.path.toAbsolutePath()
                                        + "! Cannot recalculate, removing local chunk ("
                                        + (i1 & 31)
                                        + ","
                                        + (i1 >>> 5)
                                        + ") from header"
                                );
                                if (!hasBackedUp) {
                                    hasBackedUp = true;
                                    this.backupRegionFile();
                                }

                                this.timestamps.put(i1, 0);
                                this.offsets.put(i1, 0);
                            } else {
                                needsHeaderRecalc |= failedToAllocate;
                            }
                        } else {
                            if (this.canRecalcHeader) {
                                LOGGER.error("Detected invalid header for regionfile " + this.path.toAbsolutePath() + "! Recalculating header...");
                                needsHeaderRecalc = true;
                                break;
                            }

                            LOGGER.error(
                                "Detected invalid header for regionfile "
                                    + this.path.toAbsolutePath()
                                    + "! Cannot recalculate, removing local chunk ("
                                    + (i1 & 31)
                                    + ","
                                    + (i1 >>> 5)
                                    + ") from header"
                            );
                            if (!hasBackedUp) {
                                hasBackedUp = true;
                                this.backupRegionFile();
                            }

                            this.timestamps.put(i1, 0);
                            this.offsets.put(i1, 0);
                        }
                    }
                }

                if (needsHeaderRecalc) {
                    LOGGER.error("Recalculating regionfile " + this.path.toAbsolutePath() + ", header gave erroneous offsets & locations");
                    this.recalculateHeader();
                }
            }
        }
    }

    public Path getPath() {
        return this.path;
    }

    private Path getExternalChunkPath(ChunkPos chunkPos) {
        String string = "c." + chunkPos.x + "." + chunkPos.z + ".mcc";
        return this.externalFileDir.resolve(string);
    }

    private static @Nullable ChunkPos getOversizedChunkPair(Path file) {
        String fileName = file.getFileName().toString();
        if (fileName.startsWith("c.") && fileName.endsWith(".mcc")) {
            String[] split = fileName.split("\\.");
            if (split.length != 4) {
                return null;
            } else {
                try {
                    int x = Integer.parseInt(split[1]);
                    int z = Integer.parseInt(split[2]);
                    return new ChunkPos(x, z);
                } catch (NumberFormatException var5) {
                    return null;
                }
            }
        } else {
            return null;
        }
    }

    public synchronized @Nullable DataInputStream getChunkDataInputStream(ChunkPos chunkPos) throws IOException {
        int offset = this.getOffset(chunkPos);
        if (offset == 0) {
            return null;
        } else {
            int sectorNumber = getSectorNumber(offset);
            int numSectors = getNumSectors(offset);
            if (numSectors == 255) {
                ByteBuffer realLen = ByteBuffer.allocate(4);
                this.file.read(realLen, sectorNumber * 4096);
                numSectors = (realLen.getInt(0) + 4) / 4096 + 1;
            }

            int i = numSectors * 4096;
            ByteBuffer byteBuffer = ByteBuffer.allocate(i);
            this.file.read(byteBuffer, sectorNumber * 4096);
            byteBuffer.flip();
            if (byteBuffer.remaining() < 5) {
                LOGGER.error("Chunk {} header is truncated: expected {} but read {}", new Object[]{chunkPos, i, byteBuffer.remaining()});
                return this.canRecalcHeader && this.recalculateHeader() ? this.getChunkDataInputStream(chunkPos) : null;
            } else {
                int _int = byteBuffer.getInt();
                byte b = byteBuffer.get();
                if (_int == 0) {
                    LOGGER.warn("Chunk {} is allocated, but stream is missing", chunkPos);
                    return this.canRecalcHeader && this.recalculateHeader() ? this.getChunkDataInputStream(chunkPos) : null;
                } else {
                    int i1 = _int - 1;
                    if (isExternalStreamChunk(b)) {
                        if (i1 != 0) {
                            LOGGER.warn("Chunk has both internal and external streams");
                            if (this.canRecalcHeader && this.recalculateHeader()) {
                                return this.getChunkDataInputStream(chunkPos);
                            }
                        }

                        DataInputStream ret = this.createExternalChunkInputStream(chunkPos, getExternalChunkVersion(b));
                        return ret == null && this.canRecalcHeader && this.recalculateHeader() ? this.getChunkDataInputStream(chunkPos) : ret;
                    } else if (i1 > byteBuffer.remaining()) {
                        LOGGER.error("Chunk {} stream is truncated: expected {} but read {}", new Object[]{chunkPos, i1, byteBuffer.remaining()});
                        return this.canRecalcHeader && this.recalculateHeader() ? this.getChunkDataInputStream(chunkPos) : null;
                    } else if (i1 < 0) {
                        LOGGER.error("Declared size {} of chunk {} is negative", _int, chunkPos);
                        return this.canRecalcHeader && this.recalculateHeader() ? this.getChunkDataInputStream(chunkPos) : null;
                    } else {
                        JvmProfiler.INSTANCE.onRegionFileRead(this.info, chunkPos, this.version, i1);
                        DataInputStream ret = this.createChunkInputStream(chunkPos, b, createStream(byteBuffer, i1));
                        return ret == null && this.canRecalcHeader && this.recalculateHeader() ? this.getChunkDataInputStream(chunkPos) : ret;
                    }
                }
            }
        }
    }

    private static int getTimestamp() {
        return (int)(Util.getEpochMillis() / 1000L);
    }

    private static boolean isExternalStreamChunk(byte versionByte) {
        return (versionByte & 128) != 0;
    }

    private static byte getExternalChunkVersion(byte versionByte) {
        return (byte)(versionByte & -129);
    }

    private @Nullable DataInputStream createChunkInputStream(ChunkPos chunkPos, byte versionByte, InputStream inputStream) throws IOException {
        RegionFileVersion regionFileVersion = RegionFileVersion.fromId(versionByte);
        if (regionFileVersion == RegionFileVersion.VERSION_CUSTOM) {
            String utf = new DataInputStream(inputStream).readUTF();
            Identifier identifier = Identifier.tryParse(utf);
            if (identifier != null) {
                LOGGER.error("Unrecognized custom compression {}", identifier);
                return null;
            } else {
                LOGGER.error("Invalid custom compression id {}", utf);
                return null;
            }
        } else if (regionFileVersion == null) {
            LOGGER.error("Chunk {} has invalid chunk stream version {}", chunkPos, versionByte);
            return null;
        } else {
            return new DataInputStream(regionFileVersion.wrap(inputStream));
        }
    }

    private @Nullable DataInputStream createExternalChunkInputStream(ChunkPos chunkPos, byte versionByte) throws IOException {
        DataInputStream is = this.createExternalChunkInputStream0(chunkPos, versionByte);
        return (DataInputStream)(is == null ? is : new ExternalChunkStreamMarker(is));
    }

    private @Nullable DataInputStream createExternalChunkInputStream0(ChunkPos chunkPos, byte versionByte) throws IOException {
        Path externalChunkPath = this.getExternalChunkPath(chunkPos);
        if (!Files.isRegularFile(externalChunkPath)) {
            LOGGER.error("External chunk path {} is not file", externalChunkPath);
            return null;
        } else {
            return this.createChunkInputStream(chunkPos, versionByte, Files.newInputStream(externalChunkPath));
        }
    }

    private static ByteArrayInputStream createStream(ByteBuffer sourceBuffer, int length) {
        return new ByteArrayInputStream(sourceBuffer.array(), sourceBuffer.position(), length);
    }

    private int packSectorOffset(int sectorOffset, int sectorCount) {
        return sectorOffset << 8 | sectorCount;
    }

    private static int getNumSectors(int packedSectorOffset) {
        return packedSectorOffset & 0xFF;
    }

    private static int getSectorNumber(int packedSectorOffset) {
        return packedSectorOffset >> 8 & 16777215;
    }

    private static int sizeToSectors(int size) {
        return (size + 4096 - 1) / 4096;
    }

    public boolean doesChunkExist(ChunkPos chunkPos) {
        int offset = this.getOffset(chunkPos);
        if (offset == 0) {
            return false;
        } else {
            int sectorNumber = getSectorNumber(offset);
            int numSectors = getNumSectors(offset);
            ByteBuffer byteBuffer = ByteBuffer.allocate(5);

            try {
                this.file.read(byteBuffer, sectorNumber * 4096);
                byteBuffer.flip();
                if (byteBuffer.remaining() != 5) {
                    return false;
                } else {
                    int _int = byteBuffer.getInt();
                    byte b = byteBuffer.get();
                    if (isExternalStreamChunk(b)) {
                        if (!RegionFileVersion.isValidVersion(getExternalChunkVersion(b))) {
                            return false;
                        }

                        if (!Files.isRegularFile(this.getExternalChunkPath(chunkPos))) {
                            return false;
                        }
                    } else {
                        if (!RegionFileVersion.isValidVersion(b)) {
                            return false;
                        }

                        if (_int == 0) {
                            return false;
                        }

                        int i = _int - 1;
                        if (i < 0 || i > 4096 * numSectors) {
                            return false;
                        }
                    }

                    return true;
                }
            } catch (IOException var91) {
                ServerInternalException.reportInternalException(var91);
                return false;
            }
        }
    }

    public DataOutputStream getChunkDataOutputStream(ChunkPos chunkPos) throws IOException {
        return new DataOutputStream(this.version.wrap(new RegionFile.ChunkBuffer(chunkPos)));
    }

    public void flush() throws IOException {
        this.file.force(true);
    }

    public void clear(ChunkPos chunkPos) throws IOException {
        int offsetIndex = getOffsetIndex(chunkPos);
        int i = this.offsets.get(offsetIndex);
        if (i != 0) {
            this.offsets.put(offsetIndex, 0);
            this.timestamps.put(offsetIndex, getTimestamp());
            this.writeHeader();
            Files.deleteIfExists(this.getExternalChunkPath(chunkPos));
            this.usedSectors.free(getSectorNumber(i), getNumSectors(i));
        }
    }

    protected synchronized void write(ChunkPos chunkPos, ByteBuffer chunkData) throws IOException {
        int offsetIndex = getOffsetIndex(chunkPos);
        int i = this.offsets.get(offsetIndex);
        int sectorNumber = getSectorNumber(i);
        int numSectors = getNumSectors(i);
        int i1 = chunkData.remaining();
        int i2 = sizeToSectors(i1);
        int i3;
        RegionFile.CommitOp commitOp;
        if (i2 >= 256) {
            Path externalChunkPath = this.getExternalChunkPath(chunkPos);
            LOGGER.warn("Saving oversized chunk {} ({} bytes} to external file {}", new Object[]{chunkPos, i1, externalChunkPath});
            i2 = 1;
            i3 = this.usedSectors.allocate(i2);
            commitOp = this.writeToExternalFile(externalChunkPath, chunkData);
            ByteBuffer byteBuffer = this.createExternalStub();
            this.file.write(byteBuffer, i3 * 4096);
        } else {
            i3 = this.usedSectors.allocate(i2);
            commitOp = () -> Files.deleteIfExists(this.getExternalChunkPath(chunkPos));
            this.file.write(chunkData, i3 * 4096);
        }

        this.offsets.put(offsetIndex, this.packSectorOffset(i3, i2));
        this.timestamps.put(offsetIndex, getTimestamp());
        this.writeHeader();
        commitOp.run();
        // Use the committed sector count to reduce array growth on similar writes, capped at 32 KiB.
        this.chunkBufferSizeHint = Math.max(DEFAULT_CHUNK_BUFFER_SIZE, Math.min(i2, 8) * SECTOR_BYTES);
        if (sectorNumber != 0) {
            this.usedSectors.free(sectorNumber, numSectors);
        }
    }

    private ByteBuffer createExternalStub() {
        return this.createExternalStub(this.version);
    }

    private ByteBuffer createExternalStub(RegionFileVersion version) {
        ByteBuffer byteBuffer = ByteBuffer.allocate(5);
        byteBuffer.putInt(1);
        byteBuffer.put((byte)(version.getId() | 128));
        byteBuffer.flip();
        return byteBuffer;
    }

    private RegionFile.CommitOp writeToExternalFile(Path externalChunkFile, ByteBuffer chunkData) throws IOException {
        Path path = Files.createTempFile(this.externalFileDir, "tmp", null);

        try (FileChannel fileChannel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
            chunkData.position(5);
            fileChannel.write(chunkData);
        } catch (Throwable var9) {
            ServerInternalException.reportInternalException(var9);
            throw var9;
        }

        return () -> Files.move(path, externalChunkFile, StandardCopyOption.REPLACE_EXISTING);
    }

    private void writeHeader() throws IOException {
        this.header.position(0);
        this.file.write(this.header, 0L);
    }

    private int getOffset(ChunkPos chunkPos) {
        return this.offsets.get(getOffsetIndex(chunkPos));
    }

    public boolean hasChunk(ChunkPos chunkPos) {
        return this.getOffset(chunkPos) != 0;
    }

    private static int getOffsetIndex(ChunkPos chunkPos) {
        return chunkPos.getRegionLocalX() + chunkPos.getRegionLocalZ() * 32;
    }

    @Override
    public void close() throws IOException {
        try {
            this.padToFullSector();
        } finally {
            try {
                this.file.force(true);
            } finally {
                this.file.close();
            }
        }
    }

    private void padToFullSector() throws IOException {
        int i = (int)this.file.size();
        int i1 = sizeToSectors(i) * 4096;
        if (i != i1) {
            ByteBuffer byteBuffer = PADDING_BUFFER.duplicate();
            byteBuffer.position(0);
            this.file.write(byteBuffer, i1 - 1);
        }
    }

    private synchronized void initOversizedState() throws IOException {
        Path metaFile = this.getOversizedMetaFile();
        if (Files.exists(metaFile)) {
            byte[] read = Files.readAllBytes(metaFile);
            System.arraycopy(read, 0, this.oversized, 0, this.oversized.length);

            for (byte temp : this.oversized) {
                this.oversizedCount += temp;
            }
        }
    }

    private static int getChunkIndex(int x, int z) {
        return (x & 31) + (z & 31) * 32;
    }

    synchronized boolean isOversized(int x, int z) {
        return this.oversized[getChunkIndex(x, z)] == 1;
    }

    synchronized void setOversized(int x, int z, boolean oversized) throws IOException {
        int offset = getChunkIndex(x, z);
        boolean previous = this.oversized[offset] == 1;
        this.oversized[offset] = (byte)(oversized ? 1 : 0);
        if (!previous && oversized) {
            this.oversizedCount++;
        } else if (!oversized && previous) {
            this.oversizedCount--;
        }

        if (previous && !oversized) {
            Path oversizedFile = this.getOversizedFile(x, z);
            if (Files.exists(oversizedFile)) {
                Files.delete(oversizedFile);
            }
        }

        if (this.oversizedCount > 0) {
            if (previous != oversized) {
                this.writeOversizedMeta();
            }
        } else if (previous) {
            Path oversizedMetaFile = this.getOversizedMetaFile();
            if (Files.exists(oversizedMetaFile)) {
                Files.delete(oversizedMetaFile);
            }
        }
    }

    private void writeOversizedMeta() throws IOException {
        Files.write(this.getOversizedMetaFile(), this.oversized);
    }

    private Path getOversizedMetaFile() {
        return this.path.getParent().resolve(this.path.getFileName().toString().replaceAll("\\.mca$", "") + ".oversized.nbt");
    }

    private Path getOversizedFile(int x, int z) {
        return this.path.getParent().resolve(this.path.getFileName().toString().replaceAll("\\.mca$", "") + "_oversized_" + x + "_" + z + ".nbt");
    }

    synchronized CompoundTag getOversizedData(int x, int z) throws IOException {
        Path file = this.getOversizedFile(x, z);

        CompoundTag var5;
        try (DataInputStream out = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file))))) {
            var5 = NbtIo.read(out);
        }

        return var5;
    }

    class ChunkBuffer extends ByteArrayOutputStream implements ChunkSystemChunkBuffer {
        private final ChunkPos pos;
        private boolean writeOnClose = true;

        public final boolean moonrise$getWriteOnClose() {
            return this.writeOnClose;
        }

        public final void moonrise$setWriteOnClose(boolean value) {
            this.writeOnClose = value;
        }

        public final void moonrise$write(RegionFile regionFile) throws IOException {
            regionFile.write(this.pos, ByteBuffer.wrap(super.buf, 0, super.count));
        }

        public ChunkBuffer(final ChunkPos pos) {
            super(UlyxConfig.isOptimiseChunkWriting() ? RegionFile.this.chunkBufferSizeHint : DEFAULT_CHUNK_BUFFER_SIZE);
            super.write(0);
            super.write(0);
            super.write(0);
            super.write(0);
            super.write(RegionFile.this.version.getId());
            this.pos = pos;
        }

        @Override
        public void write(int b) {
            if (super.count > 524288000) {
                throw new RegionFileSizeException("Region file too large: " + super.count);
            } else {
                super.write(b);
            }
        }

        @Override
        public void write(byte[] b, int off, int len) {
            if (super.count + len > 524288000) {
                throw new RegionFileSizeException("Region file too large: " + (super.count + len));
            } else {
                super.write(b, off, len);
            }
        }

        @Override
        public void close() throws IOException {
            ByteBuffer byteBuffer = ByteBuffer.wrap(super.buf, 0, super.count);
            int i = super.count - 5 + 1;
            JvmProfiler.INSTANCE.onRegionFileWrite(RegionFile.this.info, this.pos, RegionFile.this.version, i);
            byteBuffer.putInt(0, i);
            if (this.writeOnClose) {
                RegionFile.this.write(this.pos, byteBuffer);
            }
        }
    }

    interface CommitOp {
        void run() throws IOException;
    }
}
