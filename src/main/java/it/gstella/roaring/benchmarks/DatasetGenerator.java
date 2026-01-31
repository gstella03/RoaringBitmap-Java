package it.gstella.roaring.benchmarks;

import java.util.*;

/** 
 * Utility class to generate synthetic datasets for benchmarking.
 */
public class DatasetGenerator {

    private static final Random RAND = new Random(42);

    /**
     * Generates a sorted array of unique integers.
     * @param n           The desired cardinality (e.g., 10^5 as used in the paper).
     * @param density     The density 'd' (typically ranging from 2^-10 to 0.5).
     * @param distribution The distribution type: "uniform", "beta", or "clustered_runs".
     * @return A sorted array of primitive integers ready for benchmarking.
     */
    public static int[] generate(int n, double density, String distribution) {
        long maxRange = (long) (n / density); 
        
        switch (distribution.toLowerCase()) {
            case "clustered_runs":
                return generateWithRuns(n, maxRange);
            default:
                return generateStandard(n, density, distribution);
        }
    }

    /** 
    * Generates data based on standard distributions: Uniform or Beta.
    */
    private static int[] generateStandard(int n, double density, String distribution) {
        long maxRange = (long) (n / density); 
        // TreeSet ensures uniqueness and natural ordering, which is required for 
        // Roaring storage and efficient logical operations.
        TreeSet<Integer> set = new TreeSet<>();
        boolean isBeta = "beta".equalsIgnoreCase(distribution);

        while (set.size() < n) {
            // Generate a pseudo-random floating-point number in [0, 1)
            double y = RAND.nextDouble(); 
            int val;
            if (isBeta) {
                // Discretized Beta(0.5, 1) distribution: floor(y^2 * maxRange).
                val = (int) (Math.pow(y, 2) * maxRange);
            } else {
                // Uniform distribution: floor(y * maxRange).
                val = (int) (y * maxRange);
            }
            if (val >= 0) set.add(val);
            if (set.size() < n && set.size() >= maxRange) break; 
        }
        return set.stream().mapToInt(Integer::intValue).toArray();
    }

    /** * Generates data containing consecutive sequences (Runs).
     * Specifically designed to test RLE optimization effectiveness compared 
     * to standard ArrayContainers or BitmapContainers.
     */
    private static int[] generateWithRuns(int n, long maxRange) {
        TreeSet<Integer> set = new TreeSet<>();
        // Define number of runs and their length to simulate clustered data.
        int numRuns = n / 100; // Approximately 1% of points act as run starts.
        int runLength = 80;    // Each run covers 80 consecutive integers.

        for (int i = 0; i < numRuns && set.size() < n; i++) {
            int startValue = RAND.nextInt((int) Math.max(1, maxRange - runLength));
            for (int j = 0; j < runLength && set.size() < n; j++) {
                set.add(startValue + j);
            }
        }

        // Fill remaining cardinality with uniform distribution to reach target 'n'.
        while (set.size() < n) {
            set.add(RAND.nextInt((int) maxRange));
        }
        return set.stream().mapToInt(Integer::intValue).toArray();
    }


}