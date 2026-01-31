// package it.gstella.roaring.benchmarks;

// import java.util.*;

// /**
//  * Generatore di dataset basato sulla metodologia di Chambi et al. (2016) [cite: 2].
//  * Riproduce gli esperimenti sintetici di Colantonio e Di Pietro[cite: 210, 219].
//  */
// public class DatasetGenerator {

//     private static final Random RAND = new Random(42);

//     /**
//      * Genera un array di interi unici e ordinati.
//      * * @param n La cardinalità desiderata (es. 10^5 come nel paper).
//      * @param density La densità 'd' (es. da 2^-10 a 0.5)[cite: 214].
//      * @param distribution "uniform" o "beta".
//      * @return Array di interi pronti per il benchmark.
//      */
//     public static int[] generate(int n, double density, String distribution) {
//         // Il valore 'max' rappresenta il rapporto tra n e la densità desiderata[cite: 217].
//         long maxRange = (long) (n / density); 
        
//         // Utilizziamo un TreeSet per garantire:
//         // 1. Unicità (fondamentale per rappresentare un set di interi)[cite: 15].
//         // 2. Ordinamento (necessario per molti formati compressi)[cite: 104, 144].
//         // 3. Cardinalità esatta n (compensando i duplicati della discretizzazione).
//         TreeSet<Integer> set = new TreeSet<>();

//         boolean isBeta = "beta".equalsIgnoreCase(distribution);

//         while (set.size() < n) {
//             double y = RAND.nextDouble(); // Numero pseudo-casuale in [0, 1)[cite: 215].
//             int val;
            
//             if (isBeta) {
//                 // Distribuzione Beta(0.5, 1) discretizzata: floor(y^2 * max)[cite: 217].
//                 // Nota: Colantonio e Di Pietro la descrivono come Zipfiana[cite: 214].
//                 val = (int) (Math.pow(y, 2) * maxRange);
//             } else {
//                 // Distribuzione Uniforme: floor(y * max)[cite: 216].
//                 val = (int) (y * maxRange);
//             }
            
//             // Gestione del limite superiore per sicurezza numerica
//             if (val >= 0) {
//                 set.add(val);
//             }
            
//             // Fail-safe per densità estreme dove n > maxRange
//             if (set.size() < n && set.size() >= maxRange) {
//                 break; 
//             }
//         }

//         // Conversione in array di int primitivi
//         return set.stream().mapToInt(Integer::intValue).toArray();
//     }

// }
package it.gstella.roaring.benchmarks;

import java.util.*;

/**
 * Generatore di dataset basato sulla metodologia di Chambi et al. (2016) [cite: 2].
 * Riproduce gli esperimenti sintetici di Colantonio e Di Pietro [cite: 210, 219]
 * e include distribuzioni specifiche per testare l'ottimizzazione RLE.
 */
public class DatasetGenerator {

    private static final Random RAND = new Random(42);

    /**
     * Genera un array di interi unici e ordinati[cite: 104, 144].
     * @param n La cardinalità desiderata (es. 10^5 come nel paper)[cite: 213].
     * @param density La densità 'd' (es. da 2^-10 a 0.5)[cite: 214].
     * @param distribution "uniform", "beta", "clustered_runs" o "highly_dense".
     * @return Array di interi pronti per il benchmark.
     */
    public static int[] generate(int n, double density, String distribution) {
        long maxRange = (long) (n / density); 
        
        switch (distribution.toLowerCase()) {
            case "clustered_runs":
                // Genera sequenze consecutive per evidenziare l'efficacia dei RunContainer.
                return generateWithRuns(n, maxRange);
            case "beta":
            case "uniform":
            default:
                return generateStandard(n, density, distribution);
        }
    }

    /** Riproduce la metodologia standard del paper[cite: 215, 216, 217]. */
    private static int[] generateStandard(int n, double density, String distribution) {
        long maxRange = (long) (n / density); 
        TreeSet<Integer> set = new TreeSet<>();
        boolean isBeta = "beta".equalsIgnoreCase(distribution);

        while (set.size() < n) {
            double y = RAND.nextDouble(); // [cite: 215]
            int val;
            if (isBeta) {
                // Beta(0.5, 1) discretizzata: floor(y^2 * max)[cite: 217].
                val = (int) (Math.pow(y, 2) * maxRange);
            } else {
                // Distribuzione Uniforme: floor(y * max)[cite: 216].
                val = (int) (y * maxRange);
            }
            if (val >= 0) set.add(val);
            if (set.size() < n && set.size() >= maxRange) break; 
        }
        return set.stream().mapToInt(Integer::intValue).toArray();
    }

    /** * Genera dati con sequenze consecutive (Runs).
     * Evidenzia l'efficacia dell'ottimizzazione RLE rispetto a ArrayContainer.
     */
    private static int[] generateWithRuns(int n, long maxRange) {
        TreeSet<Integer> set = new TreeSet<>();
        // Definiamo un numero di run e la loro lunghezza
        int numRuns = n / 100; // Esempio: 1% dei punti sono l'inizio di una run
        int runLength = 80;    // Ogni run copre 80 interi consecutivi

        for (int i = 0; i < numRuns && set.size() < n; i++) {
            int startValue = RAND.nextInt((int) Math.max(1, maxRange - runLength));
            for (int j = 0; j < runLength && set.size() < n; j++) {
                set.add(startValue + j);
            }
        }

        // Riempie il resto con distribuzione uniforme per raggiungere n
        while (set.size() < n) {
            set.add(RAND.nextInt((int) maxRange));
        }
        return set.stream().mapToInt(Integer::intValue).toArray();
    }


}