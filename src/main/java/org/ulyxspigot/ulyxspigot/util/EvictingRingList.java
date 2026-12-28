package org.ulyxspigot.ulyxspigot.util;

import java.lang.reflect.Array;
import java.util.AbstractList;
import java.util.Arrays;
import java.util.Collection;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.function.Consumer;

/**
 * A size-limited, circular power-of-two array-backed list that automatically evicts the oldest
 * element when adding at full capacity. Dynamically grows up to its rounded-up maximum capacity.
 */
@SuppressWarnings({"unchecked", "unused"})
public final class EvictingRingList<E> extends AbstractList<E> implements RandomAccess {

    private static final int DEFAULT_INITIAL_CAPACITY = 16;
    private static final int MAXIMUM_CAPACITY = 1 << 30;

    private Object[] elements;
    private final int maxCapacity;
    private int head = 0;
    private int size = 0;
    private int tail = 0;
    private int mask;

    public EvictingRingList(int requestedMaxCapacity) {
        if (requestedMaxCapacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.maxCapacity = tableSizeFor(requestedMaxCapacity);

        int initialCapacity = Math.min(DEFAULT_INITIAL_CAPACITY, this.maxCapacity);
        this.elements = new Object[initialCapacity];
        this.mask = initialCapacity - 1;
    }

    private static int tableSizeFor(int cap) {
        if (cap <= 1) {
            return 1;
        }
        int n = -1 >>> Integer.numberOfLeadingZeros(cap - 1);
        return (n >= MAXIMUM_CAPACITY) ? MAXIMUM_CAPACITY : n + 1;
    }

    public EvictingRingList(Collection<? extends E> c) {
        this(Math.max(1, c.size()));
        addAll(c);
    }

    public EvictingRingList(int requestedMaxCapacity, Collection<? extends E> c) {
        this(requestedMaxCapacity);
        addAll(c);
    }

    private void grow() {
        int oldCapacity = this.elements.length;
        int newCapacity = oldCapacity << 1;

        Object[] newElements = new Object[newCapacity];

        int firstPart = oldCapacity - this.head;
        System.arraycopy(this.elements, this.head, newElements, 0, firstPart);
        System.arraycopy(this.elements, 0, newElements, firstPart, this.head);

        this.elements = newElements;
        this.mask = newCapacity - 1;
        this.head = 0;
        this.tail = oldCapacity;
    }

    @Override
    public boolean add(E e) {
        this.modCount++;

        if (this.size < this.elements.length) {
            this.size++;
        } else if (this.elements.length < this.maxCapacity) {
            grow();
            this.size++;
        } else {
            this.head = (this.head + 1) & this.mask;
        }

        this.elements[this.tail] = e;
        this.tail = (this.tail + 1) & this.mask;

        return true;
    }

    @Override
    public E get(int index) {
        Objects.checkIndex(index, this.size);
        return (E) this.elements[(this.head + index) & this.mask];
    }

    @Override
    public E set(int index, E element) {
        Objects.checkIndex(index, this.size);
        int realIndex = (this.head + index) & this.mask;
        E oldValue = (E) this.elements[realIndex];
        this.elements[realIndex] = element;
        return oldValue;
    }

    @Override
    public E remove(int index) {
        Objects.checkIndex(index, this.size);
        this.modCount++;
        int realIndex = (this.head + index) & this.mask;
        E oldValue = (E) this.elements[realIndex];

        for (int i = index; i < this.size - 1; i++) {
            int current = (this.head + i) & this.mask;
            int next = (this.head + i + 1) & this.mask;
            this.elements[current] = this.elements[next];
        }

        int lastIndex = (this.head + this.size - 1) & this.mask;
        this.elements[lastIndex] = null;

        this.tail = (this.tail - 1) & this.mask;
        this.size--;

        return oldValue;
    }

    @Override
    public int indexOf(Object o) {
        for (int i = 0; i < this.size; i++) {
            if (Objects.equals(o, get(i))) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public int lastIndexOf(Object o) {
        for (int i = this.size - 1; i >= 0; i--) {
            if (Objects.equals(o, get(i))) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean contains(Object o) {
        return indexOf(o) >= 0;
    }

    @Override
    public int size() {
        return this.size;
    }

    @Override
    public boolean isEmpty() {
        return this.size == 0;
    }

    @Override
    public void clear() {
        this.modCount++;
        if (this.size == 0) {
            return;
        }

        if (this.head < this.tail) {
            Arrays.fill(this.elements, this.head, this.tail, null);
        } else {
            Arrays.fill(this.elements, this.head, this.elements.length, null);
            if (this.tail > 0) {
                Arrays.fill(this.elements, 0, this.tail, null);
            }
        }
        this.head = this.tail = this.size = 0;
    }

    @Override
    public void forEach(Consumer<? super E> action) {
        Objects.requireNonNull(action);
        final int expectedModCount = this.modCount;
        final int currentSize = this.size;
        int i = this.head;

        for (int count = 0; count < currentSize; count++) {
            action.accept((E) this.elements[i]);
            i = (i + 1) & this.mask;
        }

        if (this.modCount != expectedModCount) {
            throw new ConcurrentModificationException();
        }
    }

    @Override
    public Object[] toArray() {
        Object[] result = new Object[this.size];
        if (this.size > 0) {
            if (this.head < this.tail) {
                System.arraycopy(this.elements, this.head, result, 0, this.size);
            } else {
                int firstPart = this.elements.length - this.head;
                System.arraycopy(this.elements, this.head, result, 0, firstPart);
                System.arraycopy(this.elements, 0, result, firstPart, this.tail);
            }
        }
        return result;
    }

    @Override
    public <T> T[] toArray(T[] a) {
        if (a.length < this.size) {
            a = (T[]) Array.newInstance(a.getClass().getComponentType(), this.size);
        }
        if (this.size > 0) {
            if (this.head < this.tail) {
                System.arraycopy(this.elements, this.head, a, 0, this.size);
            } else {
                int firstPart = this.elements.length - this.head;
                System.arraycopy(this.elements, this.head, a, 0, firstPart);
                System.arraycopy(this.elements, 0, a, firstPart, this.tail);
            }
        }
        if (a.length > this.size) {
            a[this.size] = null;
        }
        return a;
    }

    @Override
    public Iterator<E> iterator() {
        return new RingIterator();
    }

    private final class RingIterator implements Iterator<E> {
        private int cursor;
        private int remaining;
        private int lastRet = -1;
        private int expectedModCount;

        private RingIterator() {
            this.cursor = EvictingRingList.this.head;
            this.remaining = EvictingRingList.this.size;
            this.expectedModCount = EvictingRingList.this.modCount;
        }

        @Override
        public boolean hasNext() {
            return this.remaining > 0;
        }

        @Override
        public E next() {
            checkForComodification();
            if (this.remaining <= 0) {
                throw new NoSuchElementException();
            }

            this.lastRet = this.cursor;
            E e = (E) EvictingRingList.this.elements[this.cursor];
            this.cursor = (this.cursor + 1) & EvictingRingList.this.mask;
            this.remaining--;
            return e;
        }

        @Override
        public void remove() {
            if (this.lastRet < 0) {
                throw new IllegalStateException();
            }
            checkForComodification();

            try {
                int logicalIndex = (this.lastRet - EvictingRingList.this.head) & EvictingRingList.this.mask;
                EvictingRingList.this.remove(logicalIndex);
                this.cursor = this.lastRet;
                this.lastRet = -1;
                this.expectedModCount = EvictingRingList.this.modCount;
            } catch (IndexOutOfBoundsException e) {
                throw new ConcurrentModificationException();
            }
        }

        private void checkForComodification() {
            if (EvictingRingList.this.modCount != this.expectedModCount) {
                throw new ConcurrentModificationException();
            }
        }
    }
}
