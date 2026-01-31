package it.gstella.roaring;


import it.gstella.roaring.container.*;
import it.gstella.roaring.iterators.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Main structure for the Roaring Bitmap.
 * Manages an ordered mapping between 16-bit keys (High Bits) and 
 * dynamic containers (Array, Bitmap, Run) for the 16 least significant bits.
 */
public final class RoaringBitmap implements Cloneable {

    private short[] keys;
    private Container[] containers;
    private int size;

    /** Initializes an empty bitmap with an initial capacity of 4 chunks. */
    public RoaringBitmap() {
        this.keys = new short[4];
        this.containers = new Container[4];
        this.size = 0;
    }

    /* =========================================================================
       METRICS AND ACCESS
       ========================================================================= */

    /**
     * Returns the total number of integers in the bitmap.
     * Complexity: O(size) - iterates through all active containers.
     * @return total cardinality.
     */
    public int getCardinality() {
        int sum = 0;
        for (int i = 0; i < size; i++) {
            sum += containers[i].getCardinality();
        }
        return sum;
    }
    
    /**
     * Checks if a 32-bit integer exists in the set.
     * Complexity: O(log size + log container_cardinality).
     */
    public boolean contains(int value) {
        short key = high16(value);
        int idx = indexOfKey(key);
        if (idx < 0) {
            return false;
        }
        return containers[idx].contains(low16(value));
    }
    /** @return number of active containers (chunks). */
    public int size() {
        return size;
    }
    /* =========================================================================
       MODIFICATION OPERATIONS
       ========================================================================= */

    /**
     * Adds a 32-bit integer to the bitmap.
     * Complexity: O(log size + cost_of_container_add).
     */
    public void add(int value) {
        short key = high16(value);
        short low = low16(value);
        int idx = indexOfKey(key);

        if (idx >= 0) {
            containers[idx] = containers[idx].add(low);
        } else {
            // New chunk required: convert negative bitSearch result to insertion point
            insertContainer(-idx - 1, key, low);
        }
    }

    /**
     * Inserimento massivo ottimizzato (Bulk Insert).
     * Riduce il numero di riallocazioni e ricerche binarie.
     */
    public void addMany(int... data) {
        if (data.length == 0) return;
        Arrays.sort(data); // Ordinamento per processare i dati per chunk [cite: 136]

        for (int value : data) {
            add(value); 
        }
    }

    /**
     * Removes a 32-bit integer from the bitmap.
     * Complexity: O(log size + cost_of_container_remove).
     */
    public void remove(int value) {
        short key = high16(value);
        int idx = indexOfKey(key);
        if (idx < 0) return;

        containers[idx] = containers[idx].remove(low16(value));
        if (containers[idx].isEmpty()) {
            removeContainer(idx);
        }
    }

    /* =========================================================================
       LOGICAL OPERATIONS (SET OPERATIONS)
       ========================================================================= */

    /** * Logical OR (Union) between two bitmaps. 
     * Complexity: O(n + m) where n, m are the number of containers[cite: 143]. 
     */
    public RoaringBitmap or(RoaringBitmap other) {
        RoaringBitmap result = new RoaringBitmap();
        int i = 0, j = 0;

        while (i < this.size && j < other.size) {
            short k1 = this.keys[i];
            short k2 = other.keys[j];

            if (k1 == k2) {
                Container c = this.containers[i].or(other.containers[j]);
                if (!c.isEmpty()) {
                    result.append(k1, c);
                }
                i++;
                j++;
            } else if ((k1 & 0xFFFF) < (k2 & 0xFFFF)) {
                result.append(k1, this.containers[i].clone());
                i++;
            } else {
                result.append(k2, other.containers[j].clone());
                j++;
            }
        }
        // Append remaining containers
        while (i < this.size) result.append(this.keys[i++], this.containers[i-1].clone());
        while (j < other.size) result.append(other.keys[j++], other.containers[j-1].clone());

        return result;
    }

    /**
     * Logical AND between two Roaring bitmaps.
     * Complexity: O(n + m) where n, m are the number of containers.
     */
    public RoaringBitmap and(RoaringBitmap other) {
        RoaringBitmap result = new RoaringBitmap();
        int i = 0, j = 0;

        while (i < this.size && j < other.size) {
            short k1 = this.keys[i];
            short k2 = other.keys[j];
            if (k1 == k2) {
                Container c = this.containers[i].and(other.containers[j]);
                if (!c.isEmpty()) {
                    result.append(k1, c);
                }
                i++;
                j++;
            } else if ((k1 & 0xFFFF) < (k2 & 0xFFFF)) {
                i++;
            } else {
                j++;
            }
        }
        return result;
    }

    /**
     * Implementation of Algorithm 4: Optimized union of multiple Roaring Bitmaps.
     * Uses a Priority Queue to group and process containers by key[cite: 193, 206].
     * Complexity: O(N log K) where N is total containers and K is number of bitmaps.
     */
    public static RoaringBitmap fastOr(RoaringBitmap... bitmaps) {
        if (bitmaps.length == 0) return new RoaringBitmap();
        if (bitmaps.length == 1) return bitmaps[0].clone();

        RoaringBitmap result = new RoaringBitmap();
        PriorityQueue<ContainerWithKey> pq = new PriorityQueue<>(
            (a, b) -> Integer.compare(a.key & 0xFFFF, b.key & 0xFFFF)
        );

        for (RoaringBitmap rb : bitmaps) {
            if (rb.size() > 0) {
                pq.add(new ContainerWithKey(rb, 0));
            }
        }

        while (!pq.isEmpty()) {
            short currentKey = pq.peek().key;
            List<Container> sameKeyContainers = new ArrayList<>();

            while (!pq.isEmpty() && pq.peek().key == currentKey) {
                ContainerWithKey cwk = pq.poll();
                sameKeyContainers.add(cwk.rb.getContainer(cwk.index));
                if (cwk.index + 1 < cwk.rb.size()) {
                    pq.add(new ContainerWithKey(cwk.rb, cwk.index + 1));
                }
            }

            // Optimization: sort by descending cardinality to use the densest as base (Q1) [cite: 206]
            sameKeyContainers.sort((c1, c2) -> Integer.compare(c2.getCardinality(), c1.getCardinality()));
            Container mainContainer = sameKeyContainers.get(0).clone(); // Clone di Q1 [cite: 206]

            for (int i = 1; i < sameKeyContainers.size(); i++) {
                Container next = sameKeyContainers.get(i);
                if (mainContainer instanceof BitmapContainer) {
                    ((BitmapContainer) mainContainer).orInPlace(next);
                } else {
                    mainContainer = mainContainer.or(next);
                }
            }

            if (mainContainer instanceof BitmapContainer) {
                ((BitmapContainer) mainContainer).computeCardinality();
            }

            result.append(currentKey, mainContainer); 
        }
        return result;
    }

    /**
     * Returns an iterator over all integers in the bitmap.
     */
    public RoaringIterator getIntIterator() {
        return new RoaringIterator(this);
    }
    /**
     * Compresses all containers to their most efficient form (Array, Bitmap, or Run).
     * Should be called after bulk updates to minimize memory footprint.
     */
    public void runOptimize() {
        for (int i = 0; i < size; i++) {
            containers[i] = containers[i].optimize();
        }
    }
    /* ===================== INTERNAL UTILITIES ===================== */

    private static class ContainerWithKey {
        final RoaringBitmap rb;
        final int index;
        final short key;

        ContainerWithKey(RoaringBitmap rb, int index) {
            this.rb = rb;
            this.index = index;
            this.key = rb.getKey(index);
        }
    }
    

    @Override
    public RoaringBitmap clone() {
        RoaringBitmap copy = new RoaringBitmap();
        for (int i = 0; i < size; i++) {
            copy.append(keys[i], containers[i].clone());
        }
        return copy;
    }
    private int indexOfKey(short key) {
        return Arrays.binarySearch(keys, 0, size, key);
    }

    private void append(short key, Container container) {
        if (size == keys.length) {
            grow();
        }
        keys[size] = key;
        containers[size] = container;
        size++;
    }

    private void insertContainer(int idx, short key, short low) {
        if (size == keys.length) {
            grow();
        }

        System.arraycopy(keys, idx, keys, idx + 1, size - idx);
        System.arraycopy(containers, idx, containers, idx + 1, size - idx);

        keys[idx] = key;
        containers[idx] = containers[idx] = newContainerWithValue(low);
        size++;
    }

    private Container newContainerWithValue(short low) {
        Container c = new it.gstella.roaring.container.ArrayContainer();
        c = c.add(low);
        return c;
    }

    private void removeContainer(int idx) {
        System.arraycopy(keys, idx + 1, keys, idx, size - idx - 1);
        System.arraycopy(containers, idx + 1, containers, idx, size - idx - 1);
        size--;
    }

    private void grow() {
        int newSize = keys.length * 2;
        keys = Arrays.copyOf(keys, newSize);
        containers = Arrays.copyOf(containers, newSize);
    }

    private static short high16(int x) {
        return (short) (x >>> 16);
    }

    private static short low16(int x) {
        return (short) x;
    }

    public short[] cloneKeys() {
        return Arrays.copyOf(keys, size);
    }

    public Container[] cloneContainers() {
        Container[] copy = new Container[size];
        for (int i = 0; i < size; i++) {
            copy[i] = containers[i].clone();
        }
        return copy;
    }
    public Container getContainer(int index) {
        return containers[index];
    }
    public short getKey(int index) {
        return keys[index];
    }

    /** Estimates the memory footprint for serialization**/
    public long getSerializedSizeInBytes() {
        long total = 4; // Header: number of containers
        total += (long) size * 4; // Container headers (Key + Cardinality)
        for (int i = 0; i < size; i++) {
            Container c = containers[i];
            if (c instanceof ArrayContainer) total += (long) c.getCardinality() * 2;
            else if (c instanceof BitmapContainer) total += 8192;
            else if (c instanceof RunContainer) total += (long) ((RunContainer) c).getNbrRuns() * 4;
        }
        return total;
    }

}

