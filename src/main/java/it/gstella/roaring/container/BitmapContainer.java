package it.gstella.roaring.container;

import java.util.Arrays;
import it.gstella.roaring.iterators.*;

/**
 * BitmapContainer stores 16-bit values using a fixed-size bitmap of 65536 bits.
 * Internally represented by 1024 longs (64 bits each).
 * Best suited for high-density chunks with cardinality > 4096.
 */
public final class BitmapContainer implements Container {

    private final long[] bitmap;
    private int cardinality;

    /* =========================================================================
       COSTRUCTORS
       ========================================================================= */

    public BitmapContainer() {
        this.bitmap = new long[BITMAP_LENGTH];
        this.cardinality = 0;
    }

    public BitmapContainer(long[] bitmap, int cardinality) {
        this.bitmap = bitmap;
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
     * Checks if a 16-bit value exists in the bitmap.
     * Complexity: O(1) - constant time bitwise access.
     */
    @Override
    public boolean contains(short value) {
        int v = value & 0xFFFF;
        int word = v >>> 6;
        int bit = v & 63;
        return (bitmap[word] & (1L << bit)) != 0;
    }

    /**
     * Recomputes the total cardinality by counting set bits across all words.
     * Uses the optimized Long.bitCount (POPCNT) instruction.
     * Complexity: O(W) where W is the number of 64-bit words (fixed at 1024).
     */
    public void computeCardinality() {
        int c = 0;
        for (int i = 0; i < 1024; i++) {
            c += Long.bitCount(this.bitmap[i]);
        }
        this.cardinality = c;
    }

    public long[] getBitmap() {
        return bitmap;
    }

    /* =========================================================================
       MODIFICATION OPERATIONS
       ========================================================================= */

    /**
     * Adds a value to the bitmap. Updates cardinality if the bit was not already set.
     * Complexity: O(1).
     */
    @Override
    public Container add(short value) {
        int v = value & 0xFFFF;
        int word = v >>> 6;
        long mask = 1L << (v & 63);

        if ((bitmap[word] & mask) == 0) {
            bitmap[word] |= mask;
            cardinality++;
        }
        return this;
    }
    /**
     * Removes a value from the bitmap. If cardinality drops below 4096,
     * it converts the container back to an ArrayContainer.
     * Complexity: O(1) for removal, O(W) if conversion to ArrayContainer occurs.
     */
    @Override
    public Container remove(short value) {
        int v = value & 0xFFFF;
        int word = v >>> 6;
        long mask = 1L << (v & 63);

        if ((bitmap[word] & mask) != 0) {
            bitmap[word] &= ~mask;
            cardinality--;
        }

        // Automatic demotion to ArrayContainer for low-density chunks
        if (cardinality <= ARRAY_MAX_SIZE) {
            return toArrayContainer();
        }

        return this;
    }

    /* =========================================================================
       LOGICAL OPERATIONS (AND, OR)
       ========================================================================= */

    @Override
        public Container or(Container other) {
        if (other instanceof ArrayContainer) return or((ArrayContainer) other);
        if (other instanceof RunContainer) return or((RunContainer) other);
        if (other instanceof BitmapContainer) return or((BitmapContainer) other);
        throw new UnsupportedOperationException();
    }

    /**
     * Computes the union between two BitmapContainers (Algorithm 1).
     * Complexity: O(W) - iterates over 1024 words.
     */
    private Container or(BitmapContainer other) {
        long[] result = new long[BITMAP_LENGTH];
        int c = 0;

        for (int i = 0; i < BITMAP_LENGTH; i++) {
            long w = this.bitmap[i] | other.bitmap[i];
            result[i] = w;
            c += Long.bitCount(w);
        }

        return new BitmapContainer(result, c);
    }
    public Container or(RunContainer run) {
        // Cloniamo la bitmap attuale (operazione veloce)
        BitmapContainer result = (BitmapContainer) this.clone();
        short[] valuesLength = run.getValuesLength();
        int nbrRuns = run.getNbrRuns();

        for (int i = 0; i < nbrRuns; i++) {
            int start = valuesLength[2 * i] & 0xFFFF;
            int length = valuesLength[2 * i + 1] & 0xFFFF;
            int end = start + length;

            // Utilizziamo un metodo helper per impostare un range di bit
            // Questo è ordini di grandezza più veloce di un ciclo for element-by-element
            result.setRange(start, end + 1); 
        }
        
        // Aggiorniamo la cardinalità una sola volta alla fine se possibile, 
        // o lasciamo che optimize() la ricalcoli in modo efficiente
        return result.optimize();
    }

    public void setRange(int start, int end) {
        int firstWord = start >> 6;
        int lastWord = (end - 1) >> 6;

        if (firstWord == lastWord) {
            // Il range è contenuto in una sola parola da 64 bit
            long mask = (0xFFFFFFFFFFFFFFFFL << (start % 64)) & (0xFFFFFFFFFFFFFFFFL >>> (64 - (end % 64)));
            bitmap[firstWord] |= mask;
        } else {
            // Copriamo la prima parola parziale
            bitmap[firstWord] |= (0xFFFFFFFFFFFFFFFFL << (start % 64));

            // Riempiamo tutte le parole complete nel mezzo (velocità massima!)
            for (int i = firstWord + 1; i < lastWord; i++) {
                bitmap[i] = -1L; // -1L equivale a tutti i bit a 1 (0xFFFFFFFFFFFFFFFFL)
            }

            // Copriamo l'ultima parola parziale
            bitmap[lastWord] |= (0xFFFFFFFFFFFFFFFFL >>> (64 - (end % 64)));
        }
    }

    /**
     * Computes the union with an ArrayContainer.
     * Complexity: O(N) where N is the array cardinality.
     */
    public Container or(ArrayContainer arrayContainer) {
        Container result = this.clone();
        short[] otherValues = arrayContainer.getValues(); 

        for (int i = 0; i < arrayContainer.getCardinality(); i++) {
            short value = otherValues[i];
            
            result.add(value); 
        }
        return result;
    }

    /**
     * Performs a bitwise OR in-place. Note: cardinality is NOT immediately 
     * updated for performance reasons in multi-bitmap aggregations.
     * Complexity: O(W) or O(N) depending on 'other' type.
     */
    public void orInPlace(Container other) {
        if (other instanceof BitmapContainer) {
            long[] otherBitmap = ((BitmapContainer) other).getBitmap();
            for (int i = 0; i < 1024; i++) {
                this.bitmap[i] |= otherBitmap[i];
            }
        } else if (other instanceof ArrayContainer) {
            short[] otherValues = ((ArrayContainer) other).getValues();
            for (int i = 0; i < other.getCardinality(); i++) {
                int v = otherValues[i] & 0xFFFF;
                this.bitmap[v >>> 6] |= (1L << (v & 63));
            }
        }
    }

    @Override
    public Container and(Container other) {
        if (other instanceof ArrayContainer) return and((ArrayContainer) other);
        if (other instanceof RunContainer) return other.and(this);
        if (other instanceof BitmapContainer) return and((BitmapContainer) other);
        throw new UnsupportedOperationException();
    }
    /**
     * Computes the intersection between two BitmapContainers (Algorithm 3).
     * If the result is sparse, it returns an ArrayContainer.
     * Complexity: O(W).
     */
    private Container and(BitmapContainer other) {
        int c = 0;

        // First pass: compute resulting cardinality only
        for (int i = 0; i < BITMAP_LENGTH; i++) {
            c += Long.bitCount(this.bitmap[i] & other.bitmap[i]);
        }
        // dense result → BitmapContainer
        if (c > ARRAY_MAX_SIZE) {
            long[] result = new long[BITMAP_LENGTH];
            for (int i = 0; i < BITMAP_LENGTH; i++) {
                result[i] = this.bitmap[i] & other.bitmap[i];
            }
            return new BitmapContainer(result, c);
        }

        // sparse result → ArrayContainer
        return toArrayContainer(this.bitmap, other.bitmap);
    }

    /**
     * Computes the intersection with an ArrayContainer.
     * Complexity: O(N) where N is the array cardinality.
     */
    public Container and(ArrayContainer arrayContainer) {
        short[] buffer = new short[arrayContainer.getCardinality()];
        int newCardinality = 0;
        short[] otherValues = arrayContainer.getValues(); 

        for (int i = 0; i < arrayContainer.getCardinality(); i++) {
            short value = otherValues[i];
            if (this.contains(value)) {
                buffer[newCardinality++] = value;
            }
        }

        return new ArrayContainer(Arrays.copyOf(buffer, newCardinality), newCardinality);
    }

    /* =========================================================================
       CONVERSION AND OPTIMIZATION
       ========================================================================= */

    /**
     * Optimized algorithm to convert set bits into a sorted list of integers (Algorithm 2).
     * Uses bit-manipulation (w & -w) to find set bits quickly.
     * Complexity: O(N) where N is the cardinality.
     */
    private ArrayContainer toArrayContainer() {
        short[] values = new short[cardinality];
        int pos = 0;

        for (int i = 0; i < BITMAP_LENGTH; i++) {
            long w = bitmap[i];
            while (w != 0) {
                long t = w & -w; // isolate lowest set bit
                int bit = Long.bitCount(t - 1);
                values[pos++] = (short) ((i << 6) + bit);
                w &= (w - 1); // clear lowest set bit
            }
        }

        return new ArrayContainer(values, pos);
    }

    /**
     * Optimized intersection-and-conversion to ArrayContainer (Algorithm 2).
     * Complexity: O(W).
     */
    private ArrayContainer toArrayContainer(long[] a, long[] b) {
        short[] values = new short[ARRAY_MAX_SIZE];
        int pos = 0;

        for (int i = 0; i < BITMAP_LENGTH; i++) {
            long w = a[i] & b[i];
            while (w != 0) {
                long t = w & -w;
                int bit = Long.bitCount(t - 1);
                values[pos++] = (short) ((i << 6) + bit);
                w &= (w - 1);
            }
        }
        return new ArrayContainer(Arrays.copyOf(values, pos), pos);
    }

    /**
     * Heuristic-based optimization. Converts to RunContainer if RLE is more space-efficient.
     * Complexity: O(W).
     */
    @Override
    public Container optimize() {
        int runs = countRuns(); 
        int bytesRun = 4 * runs;
        
        // A RunContainer is better if it uses less than 8192 bytes and less than the array format
        if (bytesRun < 8192 && bytesRun < (2 * cardinality)) {
            return RunContainer.fromBitmap(this,runs);
        }
        
        return this;
    }
    /* =========================================================================
       UTILITY AND ITERATORS
       ========================================================================= */

    @Override
    public Container clone() {
        return new BitmapContainer(Arrays.copyOf(bitmap, bitmap.length), cardinality);
    }

    public long[] cloneBitmap() {
        return Arrays.copyOf(bitmap, bitmap.length);
    }

    
    @Override
    public ContainerType type() {
        return ContainerType.BITMAP;
    }
    /**
     * High-performance run counting using bitwise operations.
     * Identifies run starts by finding bits that are 1 and have a 0 to their right.
     * Complexity: O(W).
     */
    private int countRuns() {
        int runs = 0;
        long prevWord = 0;

        for (int i = 0; i < BITMAP_LENGTH; i++) {
            long word = bitmap[i];
            // Bits that are 1 but the previous bit (left shift) is 0
            long hosts = word & ~(word << 1);
            runs += Long.bitCount(hosts);

            // Correct overlap between 64-bit words: if previous word ended with 1 
            // and current word starts with 1, they belong to the same run.
            if ((prevWord < 0) && ((word & 1L) != 0)) {
                runs--;
            }
            prevWord = word;
        }
        return runs;
    }
    
    @Override
    public BitmapContainerIterator getIterator() {
        return new BitmapContainerIterator(this);
    }
}
