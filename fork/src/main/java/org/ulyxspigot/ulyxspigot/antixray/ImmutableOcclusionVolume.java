package org.ulyxspigot.ulyxspigot.antixray;

import java.util.Arrays;

/**
 * Immutable, pure-primitive 3D snapshot of opaque full-cube occluders and
 * air-exposed {@code hidden-blocks} candidates around a player's eye.
 *
 * <p>Folia-safety invariant: This object intentionally holds ONLY primitives
 * and primitive arrays ({@code long[]}, {@code int[]}). It never retains any
 * reference to {@code LevelChunk}, {@code LevelChunkSection}, {@code ServerLevel},
 * {@code ServerPlayer}, {@code BlockPos}, or {@code BlockState}, so it can be
 * traversed safely on background daemon worker threads.
 */
public final class ImmutableOcclusionVolume {
    private static final int LOCAL_COORD_MASK_XZ = 0x3FF;
    private static final int LOCAL_COORD_MASK_Y = 0xFFF;

    private final long epoch;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final double eyeX;
    private final double eyeY;
    private final double eyeZ;
    private final int radius;
    private final long[] occluderBits;
    private final int[] candidatePackedLocalPos;
    private final int[] candidateExpectedStateIds;

    ImmutableOcclusionVolume(
        long epoch,
        int originX,
        int originY,
        int originZ,
        int sizeX,
        int sizeY,
        int sizeZ,
        double eyeX,
        double eyeY,
        double eyeZ,
        int radius,
        long[] occluderBits,
        int[] candidatePackedLocalPos,
        int[] candidateExpectedStateIds
    ) {
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) {
            throw new IllegalArgumentException("Volume dimensions must be positive: " + sizeX + "x" + sizeY + "x" + sizeZ);
        }
        if (sizeX > LOCAL_COORD_MASK_XZ || sizeZ > LOCAL_COORD_MASK_XZ || sizeY > LOCAL_COORD_MASK_Y) {
            throw new IllegalArgumentException("Volume dimensions exceed packed local bounds: " + sizeX + "x" + sizeY + "x" + sizeZ);
        }
        if (candidatePackedLocalPos.length != candidateExpectedStateIds.length) {
            throw new IllegalArgumentException("Candidate arrays length mismatch");
        }
        this.epoch = epoch;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.eyeX = eyeX;
        this.eyeY = eyeY;
        this.eyeZ = eyeZ;
        this.radius = radius;
        this.occluderBits = occluderBits;
        this.candidatePackedLocalPos = candidatePackedLocalPos;
        this.candidateExpectedStateIds = candidateExpectedStateIds;
    }

    public long epoch() {
        return this.epoch;
    }

    public int originX() {
        return this.originX;
    }

    public int originY() {
        return this.originY;
    }

    public int originZ() {
        return this.originZ;
    }

    public int sizeX() {
        return this.sizeX;
    }

    public int sizeY() {
        return this.sizeY;
    }

    public int sizeZ() {
        return this.sizeZ;
    }

    public double eyeX() {
        return this.eyeX;
    }

    public double eyeY() {
        return this.eyeY;
    }

    public double eyeZ() {
        return this.eyeZ;
    }

    public int radius() {
        return this.radius;
    }

    public int candidateCount() {
        return this.candidatePackedLocalPos.length;
    }

    public int candidatePackedLocal(int index) {
        return this.candidatePackedLocalPos[index];
    }

    public int candidateExpectedStateId(int index) {
        return this.candidateExpectedStateIds[index];
    }

    public int candidateWorldX(int index) {
        return this.originX + unpackLocalX(this.candidatePackedLocalPos[index]);
    }

    public int candidateWorldY(int index) {
        return this.originY + unpackLocalY(this.candidatePackedLocalPos[index]);
    }

    public int candidateWorldZ(int index) {
        return this.originZ + unpackLocalZ(this.candidatePackedLocalPos[index]);
    }

    /**
     * Checks whether local coordinate {@code (lx, ly, lz)} is marked as a full-cube
     * opaque sight occluder. Out-of-bounds coordinates fail open ({@code false}).
     */
    public boolean isOccluderLocal(int lx, int ly, int lz) {
        if (lx < 0 || lx >= this.sizeX || ly < 0 || ly >= this.sizeY || lz < 0 || lz >= this.sizeZ) {
            return false;
        }
        int bitIndex = (ly * this.sizeZ + lz) * this.sizeX + lx;
        return (this.occluderBits[bitIndex >>> 6] & (1L << (bitIndex & 63))) != 0L;
    }

    /**
     * Checks whether world coordinate {@code (wx, wy, wz)} is marked as a full-cube
     * opaque sight occluder. Out-of-bounds coordinates fail open ({@code false}).
     */
    public boolean isOccluderWorld(int wx, int wy, int wz) {
        return this.isOccluderLocal(wx - this.originX, wy - this.originY, wz - this.originZ);
    }

    public static boolean isBitSet(long[] bits, int sizeX, int sizeY, int sizeZ, int lx, int ly, int lz) {
        if (lx < 0 || lx >= sizeX || ly < 0 || ly >= sizeY || lz < 0 || lz >= sizeZ) {
            return false;
        }
        int bitIndex = (ly * sizeZ + lz) * sizeX + lx;
        return (bits[bitIndex >>> 6] & (1L << (bitIndex & 63))) != 0L;
    }

    public static boolean hasNonOccluderNeighbor(long[] bits, int sizeX, int sizeY, int sizeZ, int lx, int ly, int lz) {
        return !isBitSet(bits, sizeX, sizeY, sizeZ, lx - 1, ly, lz)
            || !isBitSet(bits, sizeX, sizeY, sizeZ, lx + 1, ly, lz)
            || !isBitSet(bits, sizeX, sizeY, sizeZ, lx, ly - 1, lz)
            || !isBitSet(bits, sizeX, sizeY, sizeZ, lx, ly + 1, lz)
            || !isBitSet(bits, sizeX, sizeY, sizeZ, lx, ly, lz - 1)
            || !isBitSet(bits, sizeX, sizeY, sizeZ, lx, ly, lz + 1);
    }

    public static void setBit(long[] bits, int bitIndex) {
        bits[bitIndex >>> 6] |= (1L << (bitIndex & 63));
    }

    /**
     * Sets {@code count} ({@code 1 <= count <= 63}) contiguous bits starting at {@code startBitIndex}.
     */
    public static void setBitSpan(long[] bits, int startBitIndex, int count) {
        if (count <= 0) {
            return;
        }
        int wordIdx = startBitIndex >>> 6;
        int bitOffset = startBitIndex & 63;
        long mask = (1L << count) - 1L;
        bits[wordIdx] |= (mask << bitOffset);
        if (bitOffset + count > 64) {
            bits[wordIdx + 1] |= (mask >>> (64 - bitOffset));
        }
    }

    /**
     * Bitwise-ORs an arbitrary {@code count}-bit {@code mask} ({@code 1 <= count <= 63})
     * into {@code bits} starting at {@code startBitIndex}.
     */
    public static void orBitMask(long[] bits, int startBitIndex, long mask, int count) {
        if (mask == 0L || count <= 0) {
            return;
        }
        int wordIdx = startBitIndex >>> 6;
        int bitOffset = startBitIndex & 63;
        bits[wordIdx] |= (mask << bitOffset);
        if (bitOffset + count > 64) {
            bits[wordIdx + 1] |= (mask >>> (64 - bitOffset));
        }
    }

    public static int packLocal(int lx, int ly, int lz) {
        return (lx & LOCAL_COORD_MASK_XZ)
            | ((lz & LOCAL_COORD_MASK_XZ) << 10)
            | ((ly & LOCAL_COORD_MASK_Y) << 20);
    }

    public static int unpackLocalX(int packed) {
        return packed & LOCAL_COORD_MASK_XZ;
    }

    public static int unpackLocalZ(int packed) {
        return (packed >>> 10) & LOCAL_COORD_MASK_XZ;
    }

    public static int unpackLocalY(int packed) {
        return (packed >>> 20) & LOCAL_COORD_MASK_Y;
    }

    public static long packWorldPos(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38)
            | ((long) (z & 0x3FFFFFF) << 12)
            | ((long) (y & 0xFFF));
    }

    public static int unpackWorldX(long packed) {
        return (int) (packed >> 38);
    }

    public static int unpackWorldZ(long packed) {
        return (int) ((packed << 26) >> 38);
    }

    public static int unpackWorldY(long packed) {
        return (int) ((packed << 52) >> 52);
    }

    /**
     * Builder for constructing immutable volumes in tests or custom adapters.
     */
    public static final class Builder {
        private final long epoch;
        private final int originX;
        private final int originY;
        private final int originZ;
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final double eyeX;
        private final double eyeY;
        private final double eyeZ;
        private final int radius;
        private final long[] occluderBits;
        private int[] candidatePos = new int[16];
        private int[] candidateStates = new int[16];
        private int candidateCount;

        public Builder(
            long epoch,
            int originX,
            int originY,
            int originZ,
            int sizeX,
            int sizeY,
            int sizeZ,
            double eyeX,
            double eyeY,
            double eyeZ,
            int radius
        ) {
            this.epoch = epoch;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
            this.eyeX = eyeX;
            this.eyeY = eyeY;
            this.eyeZ = eyeZ;
            this.radius = radius;
            long totalBits = (long) sizeX * (long) sizeY * (long) sizeZ;
            this.occluderBits = new long[(int) ((totalBits + 63L) >>> 6)];
        }

        public Builder setOccluderWorld(int wx, int wy, int wz) {
            int lx = wx - this.originX;
            int ly = wy - this.originY;
            int lz = wz - this.originZ;
            if (lx >= 0 && lx < this.sizeX && ly >= 0 && ly < this.sizeY && lz >= 0 && lz < this.sizeZ) {
                int bitIndex = (ly * this.sizeZ + lz) * this.sizeX + lx;
                setBit(this.occluderBits, bitIndex);
            }
            return this;
        }

        public Builder addCandidateWorld(int wx, int wy, int wz, int expectedStateId) {
            int lx = wx - this.originX;
            int ly = wy - this.originY;
            int lz = wz - this.originZ;
            if (lx < 0 || lx >= this.sizeX || ly < 0 || ly >= this.sizeY || lz < 0 || lz >= this.sizeZ) {
                throw new IllegalArgumentException("Candidate outside volume bounds: " + wx + "," + wy + "," + wz);
            }
            if (this.candidateCount == this.candidatePos.length) {
                int nextCap = this.candidatePos.length << 1;
                this.candidatePos = Arrays.copyOf(this.candidatePos, nextCap);
                this.candidateStates = Arrays.copyOf(this.candidateStates, nextCap);
            }
            this.candidatePos[this.candidateCount] = packLocal(lx, ly, lz);
            this.candidateStates[this.candidateCount] = expectedStateId;
            this.candidateCount++;
            return this;
        }

        public ImmutableOcclusionVolume build(boolean filterBuriedCandidates) {
            int[] finalPos;
            int[] finalStates;
            if (!filterBuriedCandidates) {
                finalPos = Arrays.copyOf(this.candidatePos, this.candidateCount);
                finalStates = Arrays.copyOf(this.candidateStates, this.candidateCount);
            } else {
                int[] tmpPos = new int[this.candidateCount];
                int[] tmpStates = new int[this.candidateCount];
                int kept = 0;
                for (int i = 0; i < this.candidateCount; i++) {
                    int packed = this.candidatePos[i];
                    int lx = unpackLocalX(packed);
                    int ly = unpackLocalY(packed);
                    int lz = unpackLocalZ(packed);
                    if (hasNonOccluderNeighbor(this.occluderBits, this.sizeX, this.sizeY, this.sizeZ, lx, ly, lz)) {
                        tmpPos[kept] = packed;
                        tmpStates[kept] = this.candidateStates[i];
                        kept++;
                    }
                }
                finalPos = kept == tmpPos.length ? tmpPos : Arrays.copyOf(tmpPos, kept);
                finalStates = kept == tmpStates.length ? tmpStates : Arrays.copyOf(tmpStates, kept);
            }
            return new ImmutableOcclusionVolume(
                this.epoch,
                this.originX,
                this.originY,
                this.originZ,
                this.sizeX,
                this.sizeY,
                this.sizeZ,
                this.eyeX,
                this.eyeY,
                this.eyeZ,
                this.radius,
                this.occluderBits.clone(),
                finalPos,
                finalStates
            );
        }
    }
}
