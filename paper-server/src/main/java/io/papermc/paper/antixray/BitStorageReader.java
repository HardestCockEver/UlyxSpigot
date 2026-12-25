package io.papermc.paper.antixray;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;

public final class BitStorageReader {

    private static final VarHandle LONG_BE = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.BIG_ENDIAN);

    private byte[] buffer;
    private int bits;
    private int mask;
    private int longInBufferIndex;
    private int bitInLongIndex;
    private long current;

    public void setBuffer(byte[] buffer) {
        this.buffer = buffer;
    }

    public void setBits(int bits) {
        this.bits = bits;
        mask = (1 << bits) - 1;
    }

    public void setIndex(int index) {
        longInBufferIndex = index;
        bitInLongIndex = 0;
        init();
    }

    void setPosition(int longIndex, int entryInLong) {
        this.longInBufferIndex = longIndex;
        this.bitInLongIndex = entryInLong * this.bits;
        init();
    }

    private void init() {
        if (longInBufferIndex <= buffer.length - 8) {
            current = (long) LONG_BE.get(buffer, longInBufferIndex);
        }
    }

    public int read() {
        if (bitInLongIndex + bits > 64) {
            bitInLongIndex = 0;
            longInBufferIndex += 8;
            init();
        }

        int value = (int) (current >>> bitInLongIndex) & mask;
        bitInLongIndex += bits;
        return value;
    }

    /**
     * Reads one 16-block X-row and returns packed 16-bit row masks:
     * bits 0..15 = transparent mask (!solid), bits 16..31 = non-obfuscate mask (!obfuscate).
     */
    int readRowFlags(byte[] flags) {
        final int bits = this.bits;
        if (bits == 4) {
            final int limit = this.buffer.length - 8;
            long word;
            if (this.bitInLongIndex == 0 && this.longInBufferIndex <= limit) {
                word = this.current;
                this.bitInLongIndex = 64;
            } else if (this.bitInLongIndex == 64 && this.longInBufferIndex + 8 <= limit) {
                int nextIdx = this.longInBufferIndex + 8;
                this.longInBufferIndex = nextIdx;
                word = (long) LONG_BE.get(this.buffer, nextIdx);
                this.current = word;
                this.bitInLongIndex = 64;
            } else {
                return readRowFlagsGeneric(flags, bits);
            }
            int tMask = 0;
            int nMask2 = 0;
            for (int x = 0; x < 16; x++) {
                int f = flags[(int) (word >>> (x << 2)) & 15];
                tMask |= (f & 1) << x;
                nMask2 |= (f & 2) << x;
            }
            return tMask | (nMask2 << 15);
        }
        if (bits == 0) {
            int f = flags[0];
            int tMask = (f & 1) != 0 ? 0xFFFF : 0;
            int nMask = (f & 2) != 0 ? 0xFFFF : 0;
            return tMask | (nMask << 16);
        }
        return readRowFlagsGeneric(flags, bits);
    }

    private int readRowFlagsGeneric(byte[] flags, int bits) {
        final byte[] buf = this.buffer;
        final int bufLimit = buf.length - 8;
        final int mask = this.mask;
        int bitIdx = this.bitInLongIndex;
        int longIdx = this.longInBufferIndex;
        long cur = this.current;
        int tMask = 0;
        int nMask2 = 0;

        for (int x = 0; x < 16; x++) {
            if (bitIdx + bits > 64) {
                bitIdx = 0;
                longIdx += 8;
                if (longIdx <= bufLimit) {
                    cur = (long) LONG_BE.get(buf, longIdx);
                }
            }
            int f = flags[(int) (cur >>> bitIdx) & mask];
            bitIdx += bits;
            tMask |= (f & 1) << x;
            nMask2 |= (f & 2) << x;
        }

        this.bitInLongIndex = bitIdx;
        this.longInBufferIndex = longIdx;
        this.current = cur;
        return tMask | (nMask2 << 15);
    }
}
