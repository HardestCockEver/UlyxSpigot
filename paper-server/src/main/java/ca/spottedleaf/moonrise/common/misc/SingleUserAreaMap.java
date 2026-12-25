package ca.spottedleaf.moonrise.common.misc;

import org.ulyxspigot.ulyxspigot.UlyxConfig;

public abstract class SingleUserAreaMap<T> {
    public static final int NOT_SET = Integer.MIN_VALUE;
    private final T parameter;
    private int lastChunkX = Integer.MIN_VALUE;
    private int lastChunkZ = Integer.MIN_VALUE;
    private int distance = Integer.MIN_VALUE;

    public SingleUserAreaMap(T parameter) {
        this.parameter = parameter;
    }

    public final T getParameter() {
        return this.parameter;
    }

    public final int getLastChunkX() {
        return this.lastChunkX;
    }

    public final int getLastChunkZ() {
        return this.lastChunkZ;
    }

    public final int getLastDistance() {
        return this.distance;
    }

    protected static int sign(int val) {
        return 1 | val >> 31;
    }

    protected abstract void addCallback(T var1, int var2, int var3);

    protected abstract void removeCallback(T var1, int var2, int var3);

    private void addToNew(T parameter, int chunkX, int chunkZ, int distance) {
        int maxX = chunkX + distance;
        int maxZ = chunkZ + distance;

        for (int cx = chunkX - distance; cx <= maxX; cx++) {
            for (int cz = chunkZ - distance; cz <= maxZ; cz++) {
                this.addCallback(parameter, cx, cz);
            }
        }
    }

    private void removeFromOld(T parameter, int chunkX, int chunkZ, int distance) {
        int maxX = chunkX + distance;
        int maxZ = chunkZ + distance;

        for (int cx = chunkX - distance; cx <= maxX; cx++) {
            for (int cz = chunkZ - distance; cz <= maxZ; cz++) {
                this.removeCallback(parameter, cx, cz);
            }
        }
    }

    public final boolean add(int chunkX, int chunkZ, int distance) {
        if (distance < 0) {
            throw new IllegalArgumentException(Integer.toString(distance));
        } else if (this.lastChunkX != Integer.MIN_VALUE) {
            return false;
        } else {
            this.lastChunkX = chunkX;
            this.lastChunkZ = chunkZ;
            this.distance = distance;
            this.addToNew(this.parameter, chunkX, chunkZ, distance);
            return true;
        }
    }

    public final boolean update(int toX, int toZ, int newViewDistance) {
        if (newViewDistance < 0) {
            throw new IllegalArgumentException(Integer.toString(newViewDistance));
        } else {
            int fromX = this.lastChunkX;
            int fromZ = this.lastChunkZ;
            int oldViewDistance = this.distance;
            if (fromX == Integer.MIN_VALUE) {
                return false;
            } else if (UlyxConfig.isPerformanceOptimisePlayerMovement() && fromX == toX && fromZ == toZ && oldViewDistance == newViewDistance) {
                return true;
            } else {
                this.lastChunkX = toX;
                this.lastChunkZ = toZ;
                this.distance = newViewDistance;
                T parameter = this.parameter;
                int dx = toX - fromX;
                int dz = toZ - fromZ;
                int totalX = Math.abs(fromX - toX);
                int totalZ = Math.abs(fromZ - toZ);
                if (Math.max(totalX, totalZ) > 2 * Math.max(newViewDistance, oldViewDistance)) {
                    this.removeFromOld(parameter, fromX, fromZ, oldViewDistance);
                    this.addToNew(parameter, toX, toZ, newViewDistance);
                    return true;
                } else if (oldViewDistance != newViewDistance) {
                    int oldMinX = fromX - oldViewDistance;
                    int oldMinZ = fromZ - oldViewDistance;
                    int oldMaxX = fromX + oldViewDistance;
                    int oldMaxZ = fromZ + oldViewDistance;

                    for (int currX = oldMinX; currX <= oldMaxX; currX++) {
                        for (int currZ = oldMinZ; currZ <= oldMaxZ; currZ++) {
                            if (Math.max(Math.abs(currX - toX), Math.abs(currZ - toZ)) > newViewDistance) {
                                this.removeCallback(parameter, currX, currZ);
                            }
                        }
                    }

                    int newMinX = toX - newViewDistance;
                    int newMinZ = toZ - newViewDistance;
                    int newMaxX = toX + newViewDistance;
                    int newMaxZ = toZ + newViewDistance;

                    for (int currX = newMinX; currX <= newMaxX; currX++) {
                        for (int currZx = newMinZ; currZx <= newMaxZ; currZx++) {
                            if (Math.max(Math.abs(currX - fromX), Math.abs(currZx - fromZ)) > oldViewDistance) {
                                this.addCallback(parameter, currX, currZx);
                            }
                        }
                    }

                    return true;
                } else {
                    int up = sign(dz);
                    int right = sign(dx);
                    if (dx != 0) {
                        int maxX = toX + oldViewDistance * right + right;
                        int minX = fromX + oldViewDistance * right + right;
                        int maxZ = fromZ + oldViewDistance * up + up;
                        int minZ = toZ - oldViewDistance * up;

                        for (int currX = minX; currX != maxX; currX += right) {
                            for (int currZxx = minZ; currZxx != maxZ; currZxx += up) {
                                this.addCallback(parameter, currX, currZxx);
                            }
                        }
                    }

                    if (dz != 0) {
                        int maxX = toX + oldViewDistance * right + right;
                        int minX = toX - oldViewDistance * right;
                        int maxZ = toZ + oldViewDistance * up + up;
                        int minZ = fromZ + oldViewDistance * up + up;

                        for (int currX = minX; currX != maxX; currX += right) {
                            for (int currZxx = minZ; currZxx != maxZ; currZxx += up) {
                                this.addCallback(parameter, currX, currZxx);
                            }
                        }
                    }

                    if (dx != 0) {
                        int maxX = toX - oldViewDistance * right;
                        int minX = fromX - oldViewDistance * right;
                        int maxZ = fromZ + oldViewDistance * up + up;
                        int minZ = toZ - oldViewDistance * up;

                        for (int currX = minX; currX != maxX; currX += right) {
                            for (int currZxx = minZ; currZxx != maxZ; currZxx += up) {
                                this.removeCallback(parameter, currX, currZxx);
                            }
                        }
                    }

                    if (dz != 0) {
                        int maxX = fromX + oldViewDistance * right + right;
                        int minX = fromX - oldViewDistance * right;
                        int maxZ = toZ - oldViewDistance * up;
                        int minZ = fromZ - oldViewDistance * up;

                        for (int currX = minX; currX != maxX; currX += right) {
                            for (int currZxx = minZ; currZxx != maxZ; currZxx += up) {
                                this.removeCallback(parameter, currX, currZxx);
                            }
                        }
                    }

                    return true;
                }
            }
        }
    }

    public final boolean remove() {
        int chunkX = this.lastChunkX;
        int chunkZ = this.lastChunkZ;
        int distance = this.distance;
        if (chunkX == Integer.MIN_VALUE) {
            return false;
        } else {
            this.lastChunkX = this.lastChunkZ = this.distance = Integer.MIN_VALUE;
            this.removeFromOld(this.parameter, chunkX, chunkZ, distance);
            return true;
        }
    }
}
