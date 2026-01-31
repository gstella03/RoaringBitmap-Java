package it.gstella.roaring.benchmarks;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.util.concurrent.TimeUnit;
import com.googlecode.javaewah.EWAHCompressedBitmap;
import org.apache.druid.extendedset.intset.ConciseSet;

@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(value = 1, jvmArgs = {"-Xms2G", "-Xmx2G"})
public class RealDataRoaringBenchmark {

    // Liste di bitmap per simulare le colonne di un database
    private List<it.gstella.roaring.RoaringBitmap> myBitmaps;
    private List<org.roaringbitmap.RoaringBitmap> officialBitmaps;
    private List<java.util.BitSet> bitSets;
    private List<EWAHCompressedBitmap> wahBitmaps;
    private List<ConciseSet> conciseBitmaps;

    // Struttura per memorizzare le coppie campionate
    private List<int[]> testPairs;

    @Param({
        "datasets/census1881.zip", 
        "datasets/wikileaks-noquotes.zip", 
        "datasets/weather_sept_85.zip",
        "datasets/census-income.zip"
    })
    public String zipPath;


    @Setup(Level.Trial)
    public void setup() throws IOException {
        myBitmaps = new ArrayList<>();
        officialBitmaps = new ArrayList<>();
        bitSets = new ArrayList<>();
        wahBitmaps = new ArrayList<>();
        conciseBitmaps = new ArrayList<>();
        testPairs = new ArrayList<>();

        File zipFile = new File(zipPath);
        if (!zipFile.exists()) {
            throw new FileNotFoundException("Dataset non trovato: " + zipPath);
        }

        // Analizziamo ogni file .txt contenuto nello ZIP come una bitmap separata
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;

                BufferedReader reader = new BufferedReader(new InputStreamReader(zis));
                String line = reader.readLine();
                if (line == null || line.isEmpty()) continue;

                String[] parts = line.split(",");
                
                it.gstella.roaring.RoaringBitmap m = new it.gstella.roaring.RoaringBitmap();
                org.roaringbitmap.RoaringBitmap o = new org.roaringbitmap.RoaringBitmap();
                java.util.BitSet b = new java.util.BitSet();
                EWAHCompressedBitmap w = new EWAHCompressedBitmap();
                ConciseSet c = new ConciseSet();

                for (String part : parts) {
                    int val = Integer.parseInt(part.trim());
                    m.add(val);
                    o.add(val);
                    b.set(val);
                    w.set(val);
                    c.add(val);
                }

                // Ottimizzazione RLE fondamentale per i risultati del paper
                m.runOptimize();
                o.runOptimize();
                o.trim();

                myBitmaps.add(m);
                officialBitmaps.add(o);
                bitSets.add(b);
                wahBitmaps.add(w);
                conciseBitmaps.add(c);
            }
        }
        // Metodologia Paper: Campionamento stratificato di 100 coppie [cite: 343, 345]
        Random rand = new Random(42);
        int totalAvailable = myBitmaps.size();
        for (int i = 0; i < 100; i++) {
            testPairs.add(new int[]{rand.nextInt(totalAvailable), rand.nextInt(totalAvailable)});
        }

        // Stampa le statistiche di compressione prima di iniziare i test di velocità
        printSizeStatistics();
    }

    private void printSizeStatistics() {
        
        double totalBitsMy = 0, totalBitsOfficial = 0, totalBitsBS = 0, totalBitsWAH = 0, totalBitsConcise = 0;
        long totalElements = 0;

        for (int i = 0; i < myBitmaps.size(); i++) {
            long cardinality = officialBitmaps.get(i).getCardinality();
            if (cardinality == 0) continue;
            
            totalElements += cardinality;

            // 1. Official Roaring: metodo nativo
            totalBitsOfficial += officialBitmaps.get(i).getSizeInBytes() * 8.0;

            // 2. WAH (EWAH): metodo nativo
            totalBitsWAH += wahBitmaps.get(i).sizeInBytes() * 8.0;

            // 3. Java BitSet: dimensione dell'array interno (capacità allocata)
            // Il paper nota che BitSet è meno efficiente perché raddoppia l'array [cite: 1, 224]
            totalBitsBS += bitSets.get(i).size(); 

            // 4. Tuo Roaring: assumendo che tu abbia implementato getSizeInBytes()
            // Se non lo hai, vedi la nota sotto su come calcolarlo.
            totalBitsMy += myBitmaps.get(i).getSerializedSizeInBytes() * 8.0;

            // 5. ConciseSet: metodo nativo
            totalBitsConcise += conciseBitmaps.get(i).getWords().length * 4 * 8.0;
        }

       double myResult = totalBitsMy / totalElements;
    double offResult = totalBitsOfficial / totalElements;
    double bsResult = totalBitsBS / totalElements;
    double wahResult = totalBitsWAH / totalElements;
    double conResult = totalBitsConcise / totalElements;

    // Stampa a video come prima
    System.out.printf("My Roaring: %.2f bits/item\n", myResult);
    // ... ecc ...

    // Salva su file CSV
    saveSizeToCSV(this.zipPath, myResult, offResult, bsResult, wahResult, conResult);    
}
    private void saveSizeToCSV(String zipPath, double myR, double offR, double bs, double wah, double con) {
    try (FileWriter fw = new FileWriter("compression_results_real.csv", true)) {
        File f = new File("compression_results_real.csv");
        // Scrive l'intestazione solo se il file è nuovo
        if (f.length() == 0) {
            fw.write("dataset,my_roaring,official_roaring,bitset,wah,concise\n");
        }
        String line = String.format(Locale.US, "%s,%.2f,%.2f,%.2f,%.2f,%.2f\n", 
                                    zipPath, myR, offR, bs, wah, con);
        fw.write(line);
    } catch (IOException e) {
        e.printStackTrace();
    }
}

    /* === BENCHMARK DI PRESTAZIONE (AND) === */
    // Esegue intersezioni successive tra bitmap adiacenti nella lista

    @Benchmark
    public void intersect_MyRoaring(Blackhole bh) {
        for (int[] pair : testPairs) {
            bh.consume(myBitmaps.get(pair[0]).and(myBitmaps.get(pair[1])).getCardinality());
        }
    }

    @Benchmark
    public void intersect_OfficialRoaring(Blackhole bh) {
        for (int[] pair : testPairs) {
            bh.consume(org.roaringbitmap.RoaringBitmap.and(officialBitmaps.get(pair[0]), officialBitmaps.get(pair[1])).getCardinality());
        }
    }

    @Benchmark
    public void intersect_BitSet(Blackhole bh) {
        for (int[] pair : testPairs) {
            java.util.BitSet copy = (java.util.BitSet) bitSets.get(pair[0]).clone(); // Obbligatorio clonare [cite: 296]
            copy.and(bitSets.get(pair[1]));
            bh.consume(copy.cardinality());
        }
    }

    @Benchmark
    public void intersect_WAH(Blackhole bh) {
        for (int[] pair : testPairs) {
            bh.consume(wahBitmaps.get(pair[0]).and(wahBitmaps.get(pair[1])).cardinality());
        }
    }

    @Benchmark
    public void intersect_Concise(Blackhole bh) {
        for (int[] pair : testPairs) {
            bh.consume(conciseBitmaps.get(pair[0]).intersection(conciseBitmaps.get(pair[1])).size());
        }
    }

    /* === BENCHMARK DI PRESTAZIONE (OR) === */

    @Benchmark
    public void union_MyRoaring(Blackhole bh) {
        for (int[] pair : testPairs) {
            bh.consume(myBitmaps.get(pair[0]).or(myBitmaps.get(pair[1])).getCardinality());
        }
    }

    @Benchmark
    public void union_OfficialRoaring(Blackhole bh) {
        for (int[] pair : testPairs) {
            bh.consume(org.roaringbitmap.RoaringBitmap.or(officialBitmaps.get(pair[0]), officialBitmaps.get(pair[1])).getCardinality());
        }
    }

    @Benchmark
    public void union_BitSet(Blackhole bh) {
        for (int[] pair : testPairs) {
            java.util.BitSet copy = (java.util.BitSet) bitSets.get(pair[0]).clone();
            copy.or(bitSets.get(pair[1]));
            bh.consume(copy.cardinality());
        }
    }

    @Benchmark
    public void union_WAH(Blackhole bh) {
        for (int[] pair : testPairs) {
            bh.consume(wahBitmaps.get(pair[0]).or(wahBitmaps.get(pair[1])).cardinality());
        }
    }

    @Benchmark
    public void union_Concise(Blackhole bh) {
        for (int[] pair : testPairs) {
            ConciseSet copy = conciseBitmaps.get(pair[0]).clone();
            copy.addAll(conciseBitmaps.get(pair[1])); 
            bh.consume(copy.size());
        }
    }

}