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
        
        switch (distribution.toLowerCase()) {
            case "clustered_runs":
                return generateClusteredOptimized(n, density, 80);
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
    /**
 * Versione ottimizzata per benchmark massivi.
 * Riduce l'uso della memoria e permette un controllo granulare sulle "run".
 */
    public static int[] generateClusteredOptimized(int n, double density, int avgRunLength) {
        long maxRange = (long) (n / density);
        int[] data = new int[n];
        int count = 0;

        // 1. Generazione dei Cluster (Runs)
        // Distribuiamo circa l'80% dei punti in run per testare la compressione RLE
        int targetClustered = (int) (n * 0.8);
        
        while (count < targetClustered) {
            // Scegliamo un punto di inizio casuale nell'universo
            int start = RAND.nextInt((int) Math.max(1, maxRange - avgRunLength));
            // Lunghezza variabile della run attorno alla media fornita
            int currentRunLength = avgRunLength / 2 + RAND.nextInt(avgRunLength);
            
            for (int i = 0; i < currentRunLength && count < targetClustered; i++) {
                data[count++] = start + i;
            }
        }

        // 2. Riempimento Uniforme
        // Il restante 20% viene sparso per simulare rumore o dati non clusterizzati
        while (count < n) {
            data[count++] = RAND.nextInt((int) maxRange);
        }

        Arrays.sort(data);
        return data;
    }




}