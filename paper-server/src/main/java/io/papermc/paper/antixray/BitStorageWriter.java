package io.papermc.paper.antixray;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;

public final class BitStorageWriter {

    private static final VarHandle LONG_BE = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.BIG_ENDIAN);

    private byte[] buffer;
    private int bits;
    private long mask;
    private int valuesPerLong;
    private int entryInLong;
    private int longInBufferIndex;
    private int bitInLongIndex;
    private long current;
    private boolean dirty;

    public void setBuffer(byte[] buffer) {
        this.buffer = buffer;
    }

    public void setBits(int bits) {
        this.bits = bits;
        mask = (1L << bits) - 1;
        valuesPerLong = bits == 0 ? 0 : 64 / bits;
        entryInLong = bits == 0 ? 0 : bitInLongIndex / bits;
    }

    public void setIndex(int index) {
        longInBufferIndex = index;
        bitInLongIndex = 0;
        entryInLong = 0;
        init();
    }

    private void init() {
        if (longInBufferIndex <= buffer.length - 8) {
            current = (long) LONG_BE.get(buffer, longInBufferIndex);
        }

        dirty = false;
    }

    public void flush() {
        if (dirty && longInBufferIndex <= buffer.length - 8) {
            LONG_BE.set(buffer, longInBufferIndex, current);
            dirty = false;
        }
    }

    public void write(int value) {
        if (bitInLongIndex + bits > 64) {
            flush();
            bitInLongIndex = 0;
            entryInLong = 0;
            longInBufferIndex += 8;
            init();
        }

        current = current & ~(mask << bitInLongIndex) | (value & mask) << bitInLongIndex;
        dirty = true;
        bitInLongIndex += bits;
        entryInLong++;
    }

    public void skip() {
        bitInLongIndex += bits;
        entryInLong++;

        if (bitInLongIndex > 64) {
            flush();
            bitInLongIndex = bits;
            entryInLong = 1;
            longInBufferIndex += 8;
            init();
        }
    }

    void skip(int count) {
        if (count <= 0 || bits == 0) {
            return;
        }
        int remaining = valuesPerLong - entryInLong;
        if (count <= remaining) {
            entryInLong += count;
            bitInLongIndex += count * bits;
            return;
        }
        flush();
        int afterCurrent = count - remaining;
        int fullLongsSkipped = (afterCurrent - 1) / valuesPerLong;
        int newEntry = ((afterCurrent - 1) % valuesPerLong) + 1;
        longInBufferIndex += (1 + fullLongsSkipped) << 3;
        entryInLong = newEntry;
        bitInLongIndex = newEntry * bits;
        init();
    }
}
