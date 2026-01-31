package it.gstella.roaring.container;

import java.util.Arrays;
import it.gstella.roaring.iterators.*;
/**
 * ArrayContainer stores values in a sorted short[] array.
 * It is used for sparse chunks with a cardinality less than or equal to 4096.
 * In this format, each integer occupies exactly 16 bits of memory.
 */
public final class ArrayContainer implements Container {

    private short[] values;
    private int cardinality;

    /* =========================================================================
       CONSTRUCTORS
       ========================================================================= */

    public ArrayContainer() {
        this.values = new short[4];
        this.cardinality = 0;
    }

    public ArrayContainer(short[] values, int cardinality) {
        this.values = values;
        this.cardinality = cardinality;
    }

    /* =========================================================================
       ACCESS METHODS
       ========================================================================= */
    
    @Override
    public int getCardinality() {
        return cardinality;
    }
    /**
     * Checks if a value is present in the container using binary search.
     * Complexity: O(log N).
     */
    @Override
    public boolean contains(short value) {
        return Arrays.binarySearch(values, 0, cardinality, value) >= 0;
    }

    public short getValue(int index) {
        return this.values[index];
    }

    public short[] getValues() {
        return this.values;
    }

    /* =========================================================================
       MODIFICATION OPERATIONS
       ========================================================================= */

    /**
     * Adds a value to the container. If the value is already present, no changes are made.
     * If the cardinality exceeds 4096, the container is converted to a BitmapContainer.
     * Complexity: O(N) due to potential array shift/copy.
     */
    @Override
    public Container add(short value) {
        int idx = Arrays.binarySearch(values, 0, cardinality, value);

        if (idx >= 0) return this; // Value already exists

        idx = -idx - 1; // Insertion point calculation

        // Dynamic array resizing
        if (cardinality == values.length) {
            values = Arrays.copyOf(values, values.length * 2);
        }

        // Shift elements to the right to make room for the new value
        System.arraycopy(values, idx, values, idx + 1, cardinality - idx);
        values[idx] = value;
        cardinality++;

        // Threshold-based conversion to BitmapContainer
        if (cardinality > ARRAY_MAX_SIZE) {
            return toBitmapContainer();
        }
        return this;
    }
    /**
     * Removes a value from the container.
     * Complexity: O(N) due to array shift.
     */
    @Override
    public Container remove(short value) {
        int idx = Arrays.binarySearch(values, 0, cardinality, value);

        if (idx < 0) {
            return this; // Value not found
        }

        System.arraycopy(values, idx + 1, values, idx, cardinality - idx - 1);
        cardinality--;

        return this;
    }

    /* =========================================================================
       LOGICAL OPERATIONS (UNION / INTERSECTION)
       ========================================================================= */

    @Override
    public Container or(Container other) {
        if (other instanceof ArrayContainer) return or((ArrayContainer) other);
        if (other instanceof RunContainer) return other.or(this);
        if (other instanceof BitmapContainer) return other.or(this);
        throw new UnsupportedOperationException();
    }
    /**
     * Computes the union between two ArrayContainers using a linear merge sort approach.
     * Complexity: O(N + M) where N and M are the respective cardinalities.
     */
    private Container or(ArrayContainer other) {
        int newSize = this.cardinality + other.cardinality;

        // If the resulting size might exceed the threshold, convert to bitmap first
        if (newSize > ARRAY_MAX_SIZE) {
            return toBitmapContainer().or(other);
        }

        short[] buffer = new short[newSize];
        int i = 0, j = 0, k = 0;

        while (i < this.cardinality && j < other.cardinality) {
            short a = this.values[i];
            short b = other.values[j];

            if (a == b) {
                buffer[k++] = a;
                i++;
                j++;
            } else if ((a & 0xFFFF) < (b & 0xFFFF)) {
                buffer[k++] = a;
                i++;
            } else {
                buffer[k++] = b;
                j++;
            }
        }

        while (i < this.cardinality) buffer[k++] = this.values[i++];
        while (j < other.cardinality) buffer[k++] = other.values[j++];

        return new ArrayContainer(Arrays.copyOf(buffer, k), k);
    }

    @Override
    public Container and(Container other) {
        if (other instanceof ArrayContainer) return and((ArrayContainer) other);
        if (other instanceof RunContainer) return other.and(this);
        if (other instanceof BitmapContainer) return other.and(this);
        throw new UnsupportedOperationException();
    }
    /**
     * Computes the intersection between two ArrayContainers.
     * Uses Galloping optimization if the cardinalities are significantly different.
     * Complexity: O(N + M) for linear merge, or O(N log M) for Galloping.
     */    
    private Container and(ArrayContainer other) {
        int n1 = this.cardinality;
        int n2 = other.cardinality;
        short[] buffer = new short[Math.min(n1, n2)];
        int i = 0, j = 0, k = 0;

        // Galloping threshold: one array is at least 64 times larger than the other
        if (n1 * 64 < n2) {
            while (i < n1 && j < n2) {
                j = advanceUntil(other.values, j, n2, this.values[i]);
                if (j < n2 && other.values[j] == this.values[i]) {
                    buffer[k++] = this.values[i];
                    j++;
                }
                i++;
            }
        } else if (n2 * 64 < n1) {
            while (i < n1 && j < n2) {
                i = advanceUntil(this.values, i, n1, other.values[j]);
                if (i < n1 && this.values[i] == other.values[j]) {
                    buffer[k++] = other.values[j];
                    i++;
                }
                j++;
            }
        } else {
            // Standard linear merge for similar cardinalities
            while (i < n1 && j < n2) {
                short a = this.values[i];
                short b = other.values[j];
                if (a == b) {
                    buffer[k++] = a;
                    i++;
                    j++;
                } else if ((a & 0xFFFF) < (b & 0xFFFF)) {
                    i++;
                } else {
                    j++;
                }
            }
        }

        return new ArrayContainer(Arrays.copyOf(buffer, k), k);
    }

    /**
     * Support function for Galloping: finds the first element >= target.
     * Complexity: O(log(span)) through exponential and binary search.
     */
    private int advanceUntil(short[] array, int pos, int limit, short target) {
        int t = target & 0xFFFF;
        if (pos >= limit || (array[pos] & 0xFFFF) >= t) return pos;

        // 1. Exponential jump to find the range 
        int span = 1;
        while (pos + span < limit && (array[pos + span] & 0xFFFF) < t) {
            span *= 2;
        }

        // 2. Binary search within the identified range for precision
        int low = pos + span / 2;
        int high = Math.min(pos + span, limit - 1);
        
        while (low <= high) {
            int mid = (low + high) >>> 1;
            int midVal = array[mid] & 0xFFFF;
            if (midVal < t) low = mid + 1;
            else if (midVal > t) high = mid - 1;
            else return mid;
        }
        return low;
    }

    /* =========================================================================
       CONVERSION AND OPTIMIZATION
       ========================================================================= */

    /**
     * Converts the ArrayContainer into a BitmapContainer.
     * Complexity: O(N) where N is the cardinality.
     */
    private Container toBitmapContainer() {
        long[] bitmap = new long[1024];
        for (int i = 0; i < cardinality; i++) {
            int v = values[i] & 0xFFFF;
            bitmap[v >>> 6] |= (1L << (v & 63));
        }
        return new BitmapContainer(bitmap, cardinality);
    }

    /**
     * Heuristic-based optimization to determine the most space-efficient container type.
     * It compares the memory footprint of Array vs Run vs Bitmap.
     * Complexity: O(N) to count runs.
     */
    @Override
    public Container optimize() {
        // Small cardinality threshold to avoid unnecessary RLE scanning
        if (this.cardinality < 16) return this;

        // Count runs within the sorted array
        int runsNeeded = 1;
        for (int i = 1; i < cardinality; i++) {
            if ((values[i] & 0xFFFF) != (values[i - 1] & 0xFFFF) + 1) {
                runsNeeded++;
            }
        }

        // Cost Analysis (in bytes):
        // Array: 2 * cardinality
        // Run: 4 * runsNeeded
        // Bitmap: 8192 (Fixed)
        int bytesRun = 4 * runsNeeded;
        int bytesArray = 2 * cardinality;

        if (bytesRun < bytesArray && bytesRun < 8192) {
            return RunContainer.fromArray(this, runsNeeded);
        }
        
        return this;
    }

    /* =========================================================================
       UTILITY
       ========================================================================= */

    @Override
    public Container clone() {
        return new ArrayContainer(
                Arrays.copyOf(values, cardinality),
                cardinality
        );
    }

    public short[] cloneValues() {
        return Arrays.copyOf(values, cardinality);
    }

    @Override
    public ContainerType type() {
        return ContainerType.ARRAY;
    }

    @Override
    public ContainerIterator getIterator() {
        return new ArrayContainerIterator(this);
    }
}
