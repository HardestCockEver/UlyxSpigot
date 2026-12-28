package org.ulyxspigot.ulyxspigot.util;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.util.Arrays;
import java.util.Collection;
import net.minecraft.world.level.block.entity.TickingBlockEntity;

/**
 * Specialized {@link ReferenceArrayList} for {@code ServerLevel}'s blockEntityTickers.
 *
 * <p>Supports deferred index-based removal via {@link #markAsRemoved(int)} followed by
 * {@link #removeMarkedEntries()}, handling duplicate, unsorted, and out-of-range tail indices
 * without resizing on each individual removal.
 */
public final class BlockEntityTickersList extends ReferenceArrayList<TickingBlockEntity> {

    private final IntArrayList toRemove = new IntArrayList();

    private int minRemovalIndex = Integer.MAX_VALUE;
    private int lastAddedRemoveIndex = -1;
    private boolean isSorted = true;

    public BlockEntityTickersList() {
        super();
    }

    public BlockEntityTickersList(final Collection<? extends TickingBlockEntity> c) {
        super(c);
    }

    /**
     * Marks an entry index to be removed on the next {@link #removeMarkedEntries()} call.
     */
    public void markAsRemoved(final int index) {
        if (index < 0) {
            throw new IndexOutOfBoundsException("Index: " + index);
        }

        if (index < this.minRemovalIndex) {
            this.minRemovalIndex = index;
        }

        if (index < this.lastAddedRemoveIndex) {
            this.isSorted = false;
        }

        this.lastAddedRemoveIndex = index;
        this.toRemove.add(index);
    }

    /**
     * Compacts the backing array by removing all marked indices and clears trailing GC references.
     */
    public void removeMarkedEntries() {
        if (this.toRemove.isEmpty()) {
            return;
        }

        if (!this.isSorted) {
            IntArrays.quickSort(this.toRemove.elements(), 0, this.toRemove.size());
            this.minRemovalIndex = this.toRemove.getInt(0);
        }

        removeBySortedIndices();

        this.toRemove.clear();
        this.minRemovalIndex = Integer.MAX_VALUE;
        this.lastAddedRemoveIndex = -1;
        this.isSorted = true;
    }

    private void removeBySortedIndices() {
        if (this.minRemovalIndex >= this.size) {
            return;
        }

        final int[] removeIndices = this.toRemove.elements();
        final int removeCount = this.toRemove.size();
        final Object[] backingArray = this.a;

        int writeIndex = this.minRemovalIndex;
        int prevRemoveIndex = this.minRemovalIndex;

        for (int i = 1; i < removeCount; i++) {
            final int currRemoveIndex = removeIndices[i];
            if (currRemoveIndex >= this.size) {
                break;
            }
            if (currRemoveIndex == prevRemoveIndex) {
                continue;
            }

            final int length = currRemoveIndex - (prevRemoveIndex + 1);
            if (length > 0) {
                System.arraycopy(backingArray, prevRemoveIndex + 1, backingArray, writeIndex, length);
                writeIndex += length;
            }
            prevRemoveIndex = currRemoveIndex;
        }

        final int tailLength = this.size - (prevRemoveIndex + 1);
        if (tailLength > 0) {
            System.arraycopy(backingArray, prevRemoveIndex + 1, backingArray, writeIndex, tailLength);
            writeIndex += tailLength;
        }

        Arrays.fill(backingArray, writeIndex, this.size, null);
        this.size = writeIndex;
    }

    @Override
    public void clear() {
        super.clear();
        this.toRemove.clear();
        this.minRemovalIndex = Integer.MAX_VALUE;
        this.lastAddedRemoveIndex = -1;
        this.isSorted = true;
    }
}
