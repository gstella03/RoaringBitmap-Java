package it.gstella.roaring.container;

import java.util.Arrays;
import it.gstella.roaring.iterators.*;

/**
 * Container based on Run-Length Encoding (RLE).
 * Stores ranges of consecutive values as [start, length] pairs.
 * Highly space-efficient when data contains long contiguous sequences.
 */
public final class RunContainer implements Container {

    private short[] valuesLength; // Interleaved array: [s0, l0, s1, l1, ...]
    private int nbrRuns;
    private int cardinality;

    /* =========================================================================
       CONSTRUCTORS & FACTORY METHODS
       ========================================================================= */

    public RunContainer() {
        this.valuesLength = new short[8];
        this.nbrRuns = 0;
        this.cardinality = 0;
    }

    private RunContainer(short[] valuesLength, int nbrRuns, int cardinality) {
        this.valuesLength = valuesLength;
        this.nbrRuns = nbrRuns;
        this.cardinality = cardinality;
    }

    /**
     * Creates a RunContainer from an ArrayContainer.
     * Typically used during optimization when consecutive values are detected.
     * Complexity: O(N) where N is the array cardinality.
     */
    public static RunContainer fromArray(ArrayContainer array, int numRuns) {
        short[] vl = new short[numRuns * 2];
        short[] vals = array.getValues();
        int card = array.getCardinality();
        
        int r = 0;
        vl[0] = vals[0]; // First start
        for (int i = 1; i < card; i++) {
            if ((vals[i] & 0xFFFF) != (vals[i - 1] & 0xFFFF) + 1) {
                // Close current run and calculate length
                vl[2 * r + 1] = (short) ((vals[i - 1] & 0xFFFF) - (vl[2 * r] & 0xFFFF));
                r++;
                vl[2 * r] = vals[i]; // New start
            }
        }
        // Close final run
        vl[2 * r + 1] = (short) ((vals[card - 1] & 0xFFFF) - (vl[2 * r] & 0xFFFF));

        return new RunContainer(vl, numRuns, card);
    }

    /**
     * Creates a RunContainer by scanning a BitmapContainer.
     * Complexity: O(W) where W is the number of words in the bitmap.
     */
    public static RunContainer fromBitmap(BitmapContainer bitmapContainer, int numRuns) {
        int card = bitmapContainer.getCardinality();
        if (card == 0) return new RunContainer();

        short[] vl = new short[numRuns * 2];
        int runIdx = 0;
        boolean inRun = false;
        long[] bitmap = bitmapContainer.cloneBitmap();

        for (int i = 0; i < 1024; i++) {
            long word = bitmap[i];
            if (word == 0) {
                if (inRun) {
                    inRun = false;
                    runIdx++;
                }
                continue;
            }

            for (int b = 0; b < 64; b++) {
                boolean bitSet = (word & (1L << b)) != 0;
                int currentValue = (i << 6) + b;

                if (!inRun && bitSet) {
                    inRun = true;
                    vl[2 * runIdx] = (short) currentValue;
                    vl[2 * runIdx + 1] = 0; 
                } else if (inRun && !bitSet) {
                    inRun = false;
                    int start = vl[2 * runIdx] & 0xFFFF;
                    vl[2 * runIdx + 1] = (short) (currentValue - 1 - start);
                    runIdx++;
                } else if (inRun && bitSet) {
                    int start = vl[2 * runIdx] & 0xFFFF;
                    vl[2 * runIdx + 1] = (short) (currentValue - start);
                }
            }
        }
        
        return new RunContainer(vl, numRuns, card);
    }

    /* =========================================================================
       ACCESS METHODS
       ========================================================================= */

    /**
     * Checks if a value is contained within any run using binary search.
     * Complexity: O(log R) where R is the number of runs.
     */
    @Override
    public boolean contains(short x) {
        int ux = x & 0xFFFF;
        int low = 0;
        int high = nbrRuns - 1;

        while (low <= high) {
            int mid = (low + high) >>> 1;
            int start = valuesLength[2 * mid] & 0xFFFF;
            
            if (ux >= start) {
                int length = valuesLength[2 * mid + 1] & 0xFFFF;
                if (ux <= start + length) return true;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return false;
    }

    @Override
    public int getCardinality() {
        return cardinality;
    }

    /* =========================================================================
       MODIFICATION OPERATIONS
       ========================================================================= */

    /**
     * Adds a value to the container. Merges adjacent runs if necessary.
     * Complexity: O(R) due to potential run shifts.
     */
    @Override
    public Container add(short value) {
        int x = value & 0xFFFF;
        if (nbrRuns == 0) {
            insertRun(0, value, (short) 0);
            cardinality = 1;
            return this;
        }

        int pos = binarySearch(x);
        if (pos >= 0) return this; 

        int idx = -pos - 2;
        if (idx >= 0) {
            int start = valuesLength[2 * idx] & 0xFFFF;
            int len   = valuesLength[2 * idx + 1] & 0xFFFF;
            if (x <= start + len) return this;
        }

        boolean extendedPrev = (idx >= 0 && x == (valuesLength[2 * idx] & 0xFFFF) + (valuesLength[2 * idx + 1] & 0xFFFF) + 1);
        boolean extendedNext = (idx + 1 < nbrRuns && x + 1 == (valuesLength[2 * (idx + 1)] & 0xFFFF));

        if (extendedPrev && extendedNext) {
            // Merge two existing runs
            int prevStart = valuesLength[2 * idx] & 0xFFFF;
            int nextStart = valuesLength[2 * (idx + 1)] & 0xFFFF;
            int nextLen   = valuesLength[2 * (idx + 1) + 1] & 0xFFFF;
            valuesLength[2 * idx + 1] = (short) (nextStart + nextLen - prevStart);
            removeRun(idx + 1);
        } else if (extendedPrev) {
            valuesLength[2 * idx + 1]++;
        } else if (extendedNext) {
            valuesLength[2 * (idx + 1)]--;
            valuesLength[2 * (idx + 1) + 1]++;
        } else {
            insertRun(idx + 1, value, (short) 0);
            cardinality--;
        }

        cardinality++;
        return this;
    }
    /**
     * Removes a value from the container. May split a run into two.
     * Complexity: O(R).
     */
    @Override
    public Container remove(short value) {
        int ux = value & 0xFFFF;
        int pos = binarySearch(ux);

        if (pos < 0) {
            pos = -pos - 2;
            if (pos < 0) return this;
        }

        int start = valuesLength[2 * pos] & 0xFFFF;
        int len   = valuesLength[2 * pos + 1] & 0xFFFF;
        int end   = start + len;

        if (start == end) {
            removeRun(pos);
        } else if (ux == start) {
            valuesLength[2 * pos]++;
            valuesLength[2 * pos + 1]--;
        } else if (ux == end) {
            valuesLength[2 * pos + 1] = (short) (len - 1);
        } else {
            // Split run: [start, ux-1] and [ux+1, end]
            int newLeftLen = ux - start - 1;
            valuesLength[2 * pos + 1] = (short) newLeftLen;
            int newRightStart = ux + 1;
            int newRightLen = end - newRightStart;
            insertRun(pos + 1, (short) newRightStart, (short) newRightLen);
        }

        cardinality--;
        return optimize();
    }

    /* =========================================================================
       LOGICAL OPERATIONS
       ========================================================================= */
    @Override
    public Container or(Container other) {
        if (other instanceof RunContainer) return or((RunContainer) other);
        if (other instanceof ArrayContainer) return or((ArrayContainer) other);
        if (other instanceof BitmapContainer) return other.or(this);
        throw new UnsupportedOperationException();
    }
    /**
     * Union between two RunContainers using a merge-and-compress approach.
     * Complexity: O(R1 + R2) where R is the number of runs.
     */
    public Container or(RunContainer other) {
        RunContainer result = new RunContainer();
        int i = 0, j = 0;
        int curStart = -1, curEnd = -1;

        while (i < this.nbrRuns || j < other.nbrRuns) {
            int s, e;
            if (j >= other.nbrRuns ||
                (i < this.nbrRuns &&
                (this.valuesLength[2 * i] & 0xFFFF) <
                (other.valuesLength[2 * j] & 0xFFFF))) {

                s = this.valuesLength[2 * i] & 0xFFFF;
                e = s + (this.valuesLength[2 * i + 1] & 0xFFFF);
                i++;
            } else {
                s = other.valuesLength[2 * j] & 0xFFFF;
                e = s + (other.valuesLength[2 * j + 1] & 0xFFFF);
                j++;
            }

            if (curStart == -1) {
                curStart = s;
                curEnd = e;
            } else if (s <= curEnd + 1) {
                curEnd = Math.max(curEnd, e);
            } else {
                result.insertRun(
                    result.nbrRuns,
                    (short) curStart,
                    (short) (curEnd - curStart)
                );
                curStart = s;
                curEnd = e;
            }
        }

        if (curStart != -1) {
            result.insertRun(
                result.nbrRuns,
                (short) curStart,
                (short) (curEnd - curStart)
            );
        }

        return result.optimize();
    }

    /**
     * Union with an ArrayContainer.
     * Complexity: O(N + R)
     */
    public Container or(ArrayContainer array) {
        RunContainer result = new RunContainer();

        short[] vals = array.getValues();
        int n = array.getCardinality();

        int i = 0, j = 0;
        int curStart = -1, curEnd = -1;

        while (i < nbrRuns || j < n) {
            int s, e;

            if (j >= n ||
               (i < nbrRuns &&
               (valuesLength[2 * i] & 0xFFFF) <= (vals[j] & 0xFFFF))) {

                int base = 2 * i++;
                s = valuesLength[base] & 0xFFFF;
                e = s + (valuesLength[base + 1] & 0xFFFF);
            } else {
                s = vals[j] & 0xFFFF;
                e = s;
                j++;
            }

            if (curStart == -1) {
                curStart = s;
                curEnd   = e;
            } else if (s <= curEnd + 1) {
                curEnd = Math.max(curEnd, e);
            } else {
                result.insertRun(result.nbrRuns,
                        (short) curStart,
                        (short) (curEnd - curStart));
                curStart = s;
                curEnd   = e;
            }
        }

        if (curStart != -1) {
            result.insertRun(result.nbrRuns,
                    (short) curStart,
                    (short) (curEnd - curStart));
        }

        return result.optimize();
    }

    @Override
    public Container and(Container other) {
        if (other instanceof RunContainer) return and((RunContainer) other);
        if (other instanceof ArrayContainer) return and((ArrayContainer) other);
        if (other instanceof BitmapContainer) return and((BitmapContainer) other);
        throw new UnsupportedOperationException();
    }

    /**
     * Intersection between two RunContainers.
     * Complexity: O(R1 + R2).
     */
    public Container and(RunContainer other) {
        RunContainer result = new RunContainer();

        int i = 0, j = 0;

        while (i < this.nbrRuns && j < other.nbrRuns) {
            int s1 = valuesLength[2 * i] & 0xFFFF;
            int e1 = s1 + (valuesLength[2 * i + 1] & 0xFFFF);

            int s2 = other.valuesLength[2 * j] & 0xFFFF;
            int e2 = s2 + (other.valuesLength[2 * j + 1] & 0xFFFF);

            if (e1 < s2) {
                i = advanceUntilRunEnd(i + 1, s2, valuesLength, nbrRuns);
                continue;
            }
            if (e2 < s1) {
                j = advanceUntilRunEnd(j + 1, s1, other.valuesLength, other.nbrRuns);
                continue;
            }

            int start = Math.max(s1, s2);
            int end   = Math.min(e1, e2);

            if (start <= end) {
                result.insertRun(
                    result.nbrRuns,
                    (short) start,
                    (short) (end - start)
                );
            }

            if (e1 < e2) i++;
            else j++;
        }

        return result.optimize();
    }


    private int advanceUntilRunEnd(int idx, int target, short[] vl, int nbrRuns) {
        int step = 1;
        int pos = idx;

        while (pos < nbrRuns &&
            ((vl[2 * pos] & 0xFFFF) +
                (vl[2 * pos + 1] & 0xFFFF)) < target) {
            pos += step;
            step <<= 1;
        }

        int low = idx + (step >> 1);
        int high = Math.min(pos, nbrRuns - 1);

        while (low <= high) {
            int mid = (low + high) >>> 1;
            int end = (vl[2 * mid] & 0xFFFF) +
                    (vl[2 * mid + 1] & 0xFFFF);
            if (end < target) low = mid + 1;
            else high = mid - 1;
        }
        return low;
    }


    /**
     * Intersection with an ArrayContainer.
     * Complexity: O(N + R).
     */
    public Container and(ArrayContainer array) {
        ArrayContainer result = new ArrayContainer();

        short[] vals = array.getValues();
        int n = array.getCardinality();

        int i = 0;

        for (int j = 0; j < n && i < nbrRuns; j++) {
            int v = vals[j] & 0xFFFF;

            i = advanceUntilRunEnd(i, v, valuesLength, nbrRuns);
            if (i >= nbrRuns) break;

            int start = valuesLength[2 * i] & 0xFFFF;
            int end   = start + (valuesLength[2 * i + 1] & 0xFFFF);

            if (v >= start && v <= end) {
                result.add(vals[j]);
            }
        }

        return result.optimize();
    }


/**
 * Versione ottimizzata: Intersezione tra Run e Bitmap utilizzando operazioni bitwise.
 * Invece di ciclare sui singoli interi, operiamo sui "long" della bitmap.
 */
public Container and(BitmapContainer bitmap) {
    RunContainer result = new RunContainer();
    long[] bitmapArray = bitmap.getBitmap(); // Assumiamo esista un getter per l'array long[]

    for (int i = 0; i < nbrRuns; i++) {
        int start = valuesLength[2 * i] & 0xFFFF;
        int end = start + (valuesLength[2 * i + 1] & 0xFFFF);

        int firstWord = start >> 6;  // start / 64
        int lastWord = end >> 6;    // end / 64

        int runStart = -1;

        for (int w = firstWord; w <= lastWord; w++) {
            long word = bitmapArray[w];
            
            // Applichiamo una maschera per considerare solo i bit del run all'interno della word
            if (w == firstWord) {
                word &= (0xFFFFFFFFFFFFFFFFL << (start % 64));
            }
            if (w == lastWord) {
                word &= (0xFFFFFFFFFFFFFFFFL >>> (63 - (end % 64)));
            }

            // Se la word risultante non è zero, estraiamo i set bit come nuovi run
            if (word != 0) {
                // Algoritmo veloce per estrarre run da una word (simile all'Algoritmo 2 del paper)
                for (int b = 0; b < 64; b++) {
                    boolean bitSet = (word & (1L << b)) != 0;
                    int currentValue = (w << 6) + b;

                    if (runStart == -1 && bitSet) {
                        runStart = currentValue;
                    } else if (runStart != -1 && !bitSet) {
                        result.insertRun(result.nbrRuns, (short) runStart, (short) (currentValue - 1 - runStart));
                        runStart = -1;
                    }
                }
            } else if (runStart != -1) {
                // Se la word è zero e avevamo un run aperto, lo chiudiamo
                result.insertRun(result.nbrRuns, (short) runStart, (short) ((w << 6) - 1 - runStart));
                runStart = -1;
            }
        }
        if (runStart != -1) {
            result.insertRun(result.nbrRuns, (short) runStart, (short) (end - runStart));
        }
    }
    return result.optimize();
}
    /* =========================================================================
       INTERNAL UTILITIES
       ========================================================================= */

    /**
     * Determines if the container should remain as RLE or switch to Bitmap.
     * Complexity: O(1).
     */
    @Override
    public Container optimize() {
        if (4 * nbrRuns > 8192) { 
            return toBitmapContainer();
        }
        return this;
    }

    private BitmapContainer toBitmapContainer() {
        BitmapContainer bm = new BitmapContainer();
        for (int i = 0; i < nbrRuns; i++) {
            int s = valuesLength[2 * i] & 0xFFFF;
            int e = s + (valuesLength[2 * i + 1] & 0xFFFF);
            for (int v = s; v <= e; v++) {
                bm.add((short) v);
            }
        }
        return bm;
    }

    @Override
    public Container clone() {
        return new RunContainer(Arrays.copyOf(valuesLength, nbrRuns * 2), nbrRuns, cardinality);
    }

    @Override public ContainerType type() { return ContainerType.RUN; }

    private void ensureCapacity(int runs) {
        if (valuesLength.length < runs * 2) {
            valuesLength = Arrays.copyOf(valuesLength, Math.max(valuesLength.length * 2, runs * 2));
        }
    }

    private void insertRun(int index, short start, short length) {
        ensureCapacity(nbrRuns + 1);
        System.arraycopy(valuesLength, 2 * index,
                        valuesLength, 2 * (index + 1),
                        2 * (nbrRuns - index));
        valuesLength[2 * index] = start;
        valuesLength[2 * index + 1] = length;
        nbrRuns++;
        this.cardinality += (length & 0xFFFF) + 1;
    }

    private void removeRun(int index) {
        System.arraycopy(valuesLength, 2 * (index + 1),
                        valuesLength, 2 * index,
                        2 * (nbrRuns - index - 1));
        nbrRuns--;
    }

    private int binarySearch(int x) {
        int low = 0;
        int high = nbrRuns - 1;

        while (low <= high) {
            int mid = (low + high) >>> 1;
            int start = valuesLength[2 * mid] & 0xFFFF;
            if (start == x) return mid;
            if (start < x) low = mid + 1;
            else high = mid - 1;
        }
        return -(low + 1);
    }

    public int getNbrRuns() {
        return nbrRuns;
    }  
    public short[] getValuesLength() {
        return valuesLength;
    }
    @Override
    public RunContainerIterator getIterator() {
        return new RunContainerIterator(this);
    }
}