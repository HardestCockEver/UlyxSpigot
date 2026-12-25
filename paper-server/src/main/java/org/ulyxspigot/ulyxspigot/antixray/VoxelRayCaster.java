package org.ulyxspigot.ulyxspigot.antixray;

import java.util.Arrays;

/**
 * Stateless 3D Amanatides-Woo DDA voxel ray-caster operating exclusively on
 * {@link ImmutableOcclusionVolume} snapshots on daemon worker threads.
 */
public final class VoxelRayCaster {
    public static final int MIN_RAYS_PER_BLOCK = 1;
    public static final int MAX_RAYS_PER_BLOCK = 14;
    private static final double TARGET_INSET = 0.05;
    private static final double CLOSE_TOUCH_HALF_EXTENT = 1.05;
    private static final double CORNER_TIE_EPS = 1.0E-11;

    private VoxelRayCaster() {
    }

    /**
     * Evaluates line-of-sight visibility for every candidate block in {@code volume}.
     * For each occluded candidate, records the exact blocking voxel coordinates in CSR
     * arrays so the owning thread can verify in O(1) that no blocking wall was broken
     * between snapshot capture and packet application.
     */
    public static RayCastResult evaluate(ImmutableOcclusionVolume volume, int configuredRaysPerBlock) {
        int raysPerBlock = Math.clamp(configuredRaysPerBlock, MIN_RAYS_PER_BLOCK, MAX_RAYS_PER_BLOCK);
        int count = volume.candidateCount();
        int[] candidatePos = new int[count];
        int[] candidateStates = new int[count];
        long[] occludedBits = new long[(count + 63) >>> 6];
        int[] blockerOffsets = new int[count + 1];
        int[] blockerBuf = new int[Math.min(Math.max(16, count * Math.min(raysPerBlock, 4)), Math.max(16, count * raysPerBlock))];
        int blockerCount = 0;

        int[] scratchBlockers = new int[raysPerBlock];
        double eyeX = volume.eyeX();
        double eyeY = volume.eyeY();
        double eyeZ = volume.eyeZ();
        int originX = volume.originX();
        int originY = volume.originY();
        int originZ = volume.originZ();

        for (int i = 0; i < count; i++) {
            int packedLocal = volume.candidatePackedLocal(i);
            candidatePos[i] = packedLocal;
            candidateStates[i] = volume.candidateExpectedStateId(i);
            blockerOffsets[i] = blockerCount;

            int bx = originX + ImmutableOcclusionVolume.unpackLocalX(packedLocal);
            int by = originY + ImmutableOcclusionVolume.unpackLocalY(packedLocal);
            int bz = originZ + ImmutableOcclusionVolume.unpackLocalZ(packedLocal);

            int recordedBlockers = checkCandidateBlockers(
                volume, eyeX, eyeY, eyeZ, bx, by, bz, raysPerBlock, scratchBlockers
            );
            if (recordedBlockers > 0) {
                occludedBits[i >>> 6] |= (1L << (i & 63));
                if (blockerCount + recordedBlockers > blockerBuf.length) {
                    blockerBuf = Arrays.copyOf(blockerBuf, Math.max(blockerBuf.length << 1, blockerCount + recordedBlockers));
                }
                for (int b = 0; b < recordedBlockers; b++) {
                    blockerBuf[blockerCount++] = scratchBlockers[b];
                }
            }
        }
        blockerOffsets[count] = blockerCount;
        int[] finalBlockers = blockerCount == blockerBuf.length ? blockerBuf : Arrays.copyOf(blockerBuf, blockerCount);
        return new RayCastResult(
            volume.epoch(),
            eyeX,
            eyeY,
            eyeZ,
            originX,
            originY,
            originZ,
            candidatePos,
            candidateStates,
            occludedBits,
            blockerOffsets,
            finalBlockers
        );
    }

    /**
     * Returns {@code true} if at least one ray from {@code (eyeX, eyeY, eyeZ)} reaches
     * voxel {@code (bx, by, bz)} without hitting an opaque full-cube occluder.
     */
    public static boolean hasLineOfSight(
        ImmutableOcclusionVolume volume,
        double eyeX,
        double eyeY,
        double eyeZ,
        int bx,
        int by,
        int bz,
        int configuredRaysPerBlock
    ) {
        int raysPerBlock = Math.clamp(configuredRaysPerBlock, MIN_RAYS_PER_BLOCK, MAX_RAYS_PER_BLOCK);
        return checkCandidateBlockers(volume, eyeX, eyeY, eyeZ, bx, by, bz, raysPerBlock, null) == 0;
    }

    /**
     * Casts up to {@code raysPerBlock} rays toward front faces and silhouette corners
     * of candidate voxel {@code (bx, by, bz)}.
     *
     * @return {@code 0} if ANY ray reaches the candidate (visible!), or the number of
     *         distinct blocking voxels ({@code >= 1}) written to {@code blockersOut}
     *         when ALL rays are occluded.
     */
    private static int checkCandidateBlockers(
        ImmutableOcclusionVolume volume,
        double eyeX,
        double eyeY,
        double eyeZ,
        int bx,
        int by,
        int bz,
        int raysPerBlock,
        int[] blockersOut
    ) {
        double centerX = bx + 0.5;
        double centerY = by + 0.5;
        double centerZ = bz + 0.5;
        double dx = eyeX - centerX;
        double dy = eyeY - centerY;
        double dz = eyeZ - centerZ;

        // Fail-open when the player's eye is inside or immediately touching the candidate block.
        if (Math.abs(dx) <= CLOSE_TOUCH_HALF_EXTENT
            && Math.abs(dy) <= CLOSE_TOUCH_HALF_EXTENT
            && Math.abs(dz) <= CLOSE_TOUCH_HALF_EXTENT) {
            return 0;
        }

        double nearX = dx >= 0.0 ? (1.0 - TARGET_INSET) : TARGET_INSET;
        double farX = 1.0 - nearX;
        double nearY = dy >= 0.0 ? (1.0 - TARGET_INSET) : TARGET_INSET;
        double farY = 1.0 - nearY;
        double nearZ = dz >= 0.0 ? (1.0 - TARGET_INSET) : TARGET_INSET;
        double farZ = 1.0 - nearZ;
        double horizY = Math.abs(dy) < 0.5 ? 0.5 : nearY;

        double absDx = Math.abs(dx);
        double absDy = Math.abs(dy);
        double absDz = Math.abs(dz);

        int uniqueBlockers = 0;
        for (int r = 0; r < raysPerBlock; r++) {
            double ox;
            double oy;
            double oz;
            switch (r) {
                case 0 -> {
                    // Dominant eye-facing face center: hits straight tunnels & 1x1 pinholes immediately.
                    if (absDx >= absDy && absDx >= absDz) {
                        ox = nearX;
                        oy = 0.5;
                        oz = 0.5;
                    } else if (absDz >= absDy) {
                        ox = 0.5;
                        oy = 0.5;
                        oz = nearZ;
                    } else {
                        ox = 0.5;
                        oy = nearY;
                        oz = 0.5;
                    }
                }
                case 1 -> {
                    // Horizontal silhouette corner along X (peeking around X-aligned walls).
                    ox = farX;
                    oy = horizY;
                    oz = nearZ;
                }
                case 2 -> {
                    // Horizontal silhouette corner along Z (peeking around Z-aligned walls).
                    ox = nearX;
                    oy = horizY;
                    oz = farZ;
                }
                case 3 -> {
                    // Vertical silhouette corner (peeking over floor ledges / under ceiling lips).
                    ox = nearX;
                    oy = farY;
                    oz = nearZ;
                }
                case 4 -> {
                    ox = nearX;
                    oy = nearY;
                    oz = nearZ;
                }
                case 5 -> {
                    ox = farX;
                    oy = farY;
                    oz = nearZ;
                }
                case 6 -> {
                    ox = nearX;
                    oy = farY;
                    oz = farZ;
                }
                case 7 -> {
                    ox = farX;
                    oy = nearY;
                    oz = farZ;
                }
                case 8 -> {
                    ox = nearX;
                    oy = 0.5;
                    oz = 0.5;
                }
                case 9 -> {
                    ox = 0.5;
                    oy = nearY;
                    oz = 0.5;
                }
                case 10 -> {
                    ox = 0.5;
                    oy = 0.5;
                    oz = nearZ;
                }
                case 11 -> {
                    ox = farX;
                    oy = 0.5;
                    oz = 0.5;
                }
                case 12 -> {
                    ox = 0.5;
                    oy = farY;
                    oz = 0.5;
                }
                default -> {
                    ox = 0.5;
                    oy = 0.5;
                    oz = 0.5;
                }
            }

            int blocker = castSingleRay(
                volume,
                eyeX,
                eyeY,
                eyeZ,
                bx + ox,
                by + oy,
                bz + oz,
                bx,
                by,
                bz
            );
            if (blocker < 0) {
                // Early exit: at least one unobstructed sightline reaches the candidate block!
                return 0;
            }
            if (blockersOut != null) {
                boolean duplicate = false;
                for (int j = 0; j < uniqueBlockers; j++) {
                    if (blockersOut[j] == blocker) {
                        duplicate = true;
                        break;
                    }
                }
                if (!duplicate) {
                    blockersOut[uniqueBlockers++] = blocker;
                }
            } else {
                uniqueBlockers = 1;
            }
        }
        return Math.max(1, uniqueBlockers);
    }

    /**
     * 3D Amanatides-Woo DDA voxel traversal from {@code (startX, startY, startZ)}
     * to {@code (endX, endY, endZ)} inside {@code (targetBx, targetBy, targetBz)}.
     *
     * @return {@code -1} if unobstructed, or packed local coordinates of the first
     *         opaque full-cube occluder hit along the segment.
     */
    static int castSingleRay(
        ImmutableOcclusionVolume volume,
        double startX,
        double startY,
        double startZ,
        double endX,
        double endY,
        double endZ,
        int targetBx,
        int targetBy,
        int targetBz
    ) {
        int vx = fastFloor(startX);
        int vy = fastFloor(startY);
        int vz = fastFloor(startZ);
        if (vx == targetBx && vy == targetBy && vz == targetBz) {
            return -1;
        }

        double dx = endX - startX;
        double dy = endY - startY;
        double dz = endZ - startZ;

        int stepX = dx > 0.0 ? 1 : (dx < 0.0 ? -1 : 0);
        int stepY = dy > 0.0 ? 1 : (dy < 0.0 ? -1 : 0);
        int stepZ = dz > 0.0 ? 1 : (dz < 0.0 ? -1 : 0);

        double tDeltaX = stepX == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dx);
        double tDeltaY = stepY == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dy);
        double tDeltaZ = stepZ == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dz);

        double tMaxX;
        if (stepX == 0) {
            tMaxX = Double.POSITIVE_INFINITY;
        } else if (stepX < 0 && startX == (double) vx) {
            vx--;
            tMaxX = tDeltaX;
        } else {
            double nextX = stepX > 0 ? (vx + 1.0) : (double) vx;
            tMaxX = (nextX - startX) / dx;
        }

        double tMaxY;
        if (stepY == 0) {
            tMaxY = Double.POSITIVE_INFINITY;
        } else if (stepY < 0 && startY == (double) vy) {
            vy--;
            tMaxY = tDeltaY;
        } else {
            double nextY = stepY > 0 ? (vy + 1.0) : (double) vy;
            tMaxY = (nextY - startY) / dy;
        }

        double tMaxZ;
        if (stepZ == 0) {
            tMaxZ = Double.POSITIVE_INFINITY;
        } else if (stepZ < 0 && startZ == (double) vz) {
            vz--;
            tMaxZ = tDeltaZ;
        } else {
            double nextZ = stepZ > 0 ? (vz + 1.0) : (double) vz;
            tMaxZ = (nextZ - startZ) / dz;
        }

        if (vx == targetBx && vy == targetBy && vz == targetBz) {
            return -1;
        }

        int originX = volume.originX();
        int originY = volume.originY();
        int originZ = volume.originZ();
        int maxSteps = Math.abs(targetBx - vx) + Math.abs(targetBy - vy) + Math.abs(targetBz - vz) + 3;

        for (int step = 0; step < maxSteps; step++) {
            // Handle exact edge/corner ties cleanly: an open corner passes through the air side,
            // whereas a closed diagonal wall (both sides solid) blocks the ray.
            if (stepX != 0 && stepZ != 0 && Math.abs(tMaxX - tMaxZ) <= CORNER_TIE_EPS && tMaxX < tMaxY) {
                boolean occX = volume.isOccluderLocal(vx + stepX - originX, vy - originY, vz - originZ)
                    && !(vx + stepX == targetBx && vy == targetBy && vz == targetBz);
                boolean occZ = volume.isOccluderLocal(vx - originX, vy - originY, vz + stepZ - originZ)
                    && !(vx == targetBx && vy == targetBy && vz + stepZ == targetBz);
                if (occX && !occZ) {
                    vz += stepZ;
                    tMaxZ += tDeltaZ;
                } else {
                    vx += stepX;
                    tMaxX += tDeltaX;
                }
            } else if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    vx += stepX;
                    tMaxX += tDeltaX;
                } else {
                    vz += stepZ;
                    tMaxZ += tDeltaZ;
                }
            } else {
                if (tMaxY < tMaxZ) {
                    vy += stepY;
                    tMaxY += tDeltaY;
                } else {
                    vz += stepZ;
                    tMaxZ += tDeltaZ;
                }
            }

            if (vx == targetBx && vy == targetBy && vz == targetBz) {
                return -1;
            }

            // Stop and fail-open if numerical drift ever steps past the target voxel on any axis.
            if ((stepX > 0 && vx > targetBx) || (stepX < 0 && vx < targetBx)
                || (stepY > 0 && vy > targetBy) || (stepY < 0 && vy < targetBy)
                || (stepZ > 0 && vz > targetBz) || (stepZ < 0 && vz < targetBz)) {
                return -1;
            }

            int lx = vx - originX;
            int ly = vy - originY;
            int lz = vz - originZ;
            if (volume.isOccluderLocal(lx, ly, lz)) {
                return ImmutableOcclusionVolume.packLocal(lx, ly, lz);
            }
        }
        return -1;
    }

    private static int fastFloor(double value) {
        int i = (int) value;
        return value < (double) i ? i - 1 : i;
    }

    /**
     * Pure-primitive immutable worker output published back to the player's owning thread.
     */
    public static final class RayCastResult {
        private final long epoch;
        private final double eyeX;
        private final double eyeY;
        private final double eyeZ;
        private final int originX;
        private final int originY;
        private final int originZ;
        private final int[] candidatePackedLocalPos;
        private final int[] candidateExpectedStateIds;
        private final long[] occludedCandidateBits;
        private final int[] blockerOffsets;
        private final int[] blockerPackedLocalPos;

        RayCastResult(
            long epoch,
            double eyeX,
            double eyeY,
            double eyeZ,
            int originX,
            int originY,
            int originZ,
            int[] candidatePackedLocalPos,
            int[] candidateExpectedStateIds,
            long[] occludedCandidateBits,
            int[] blockerOffsets,
            int[] blockerPackedLocalPos
        ) {
            this.epoch = epoch;
            this.eyeX = eyeX;
            this.eyeY = eyeY;
            this.eyeZ = eyeZ;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
            this.candidatePackedLocalPos = candidatePackedLocalPos;
            this.candidateExpectedStateIds = candidateExpectedStateIds;
            this.occludedCandidateBits = occludedCandidateBits;
            this.blockerOffsets = blockerOffsets;
            this.blockerPackedLocalPos = blockerPackedLocalPos;
        }

        public long epoch() {
            return this.epoch;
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

        public int originX() {
            return this.originX;
        }

        public int originY() {
            return this.originY;
        }

        public int originZ() {
            return this.originZ;
        }

        public int candidateCount() {
            return this.candidatePackedLocalPos.length;
        }

        public int candidatePackedLocal(int index) {
            return this.candidatePackedLocalPos[index];
        }

        public int candidateWorldX(int index) {
            return this.originX + ImmutableOcclusionVolume.unpackLocalX(this.candidatePackedLocalPos[index]);
        }

        public int candidateWorldY(int index) {
            return this.originY + ImmutableOcclusionVolume.unpackLocalY(this.candidatePackedLocalPos[index]);
        }

        public int candidateWorldZ(int index) {
            return this.originZ + ImmutableOcclusionVolume.unpackLocalZ(this.candidatePackedLocalPos[index]);
        }

        public int candidateExpectedStateId(int index) {
            return this.candidateExpectedStateIds[index];
        }

        public boolean isOccluded(int index) {
            return (this.occludedCandidateBits[index >>> 6] & (1L << (index & 63))) != 0L;
        }

        public int blockerOffsetStart(int index) {
            return this.blockerOffsets[index];
        }

        public int blockerOffsetEnd(int index) {
            return this.blockerOffsets[index + 1];
        }

        public int blockerWorldX(int blockerIndex) {
            return this.originX + ImmutableOcclusionVolume.unpackLocalX(this.blockerPackedLocalPos[blockerIndex]);
        }

        public int blockerWorldY(int blockerIndex) {
            return this.originY + ImmutableOcclusionVolume.unpackLocalY(this.blockerPackedLocalPos[blockerIndex]);
        }

        public int blockerWorldZ(int blockerIndex) {
            return this.originZ + ImmutableOcclusionVolume.unpackLocalZ(this.blockerPackedLocalPos[blockerIndex]);
        }
    }
}
