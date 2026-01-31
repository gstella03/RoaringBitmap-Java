package it.gstella.roaring.benchmarks;

import com.googlecode.javaewah.EWAHCompressedBitmap;

import org.apache.druid.extendedset.intset.ConciseSet;
import java.util.BitSet;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Locale;

public class SizeBenchmarkRunner {

    public static void main(String[] args) throws IOException {
        int cardinality = 100000;
        double[] densities = {
            0.0009765625, 0.001953125, 0.00390625, 0.0078125, 
            0.015625, 0.03125, 0.0625, 0.125, 0.25, 0.5
        };
        
        // Ampliato per includere le nuove distribuzioni che evidenziano l'RLE
        String[] distributions = {"uniform", "beta", "clustered_runs"};

        System.out.println("Avvio calcolo compressione (Bits/Int) con ottimizzazione RLE...");
        
        try (FileWriter writer = new FileWriter("compression_results_optimized.csv")) {
            writer.write("distribution,density,cardinality,bitset_bitsPerInt,roaring_my_optimized_BPI,roaring_official_BPI,wah_bitsPerInt,concise_BPI\n");

            for (String dist : distributions) {
                for (double d : densities) {
                    // 1. Generazione Dataset utilizzando i nuovi metodi ampliati
                    int[] data = DatasetGenerator.generate(cardinality, d, dist);
                    int actualN = data.length;

                    // 2. Popolamento strutture
                    it.gstella.roaring.RoaringBitmap myRoaring = new it.gstella.roaring.RoaringBitmap();
                    org.roaringbitmap.RoaringBitmap officialRoaring = new org.roaringbitmap.RoaringBitmap();
                    BitSet bitset = new BitSet();
                    EWAHCompressedBitmap ewah = new EWAHCompressedBitmap();
                    ConciseSet con = new ConciseSet();

                    for (int v : data) {
                        myRoaring.add(v);
                        officialRoaring.add(v);
                        bitset.set(v);
                        ewah.set(v);
                        con.add(v);
                    }
                    
                    // ATTIIVA l'ottimizzazione per la tua versione
                    // Questo permette di convertire sequenze consecutive in RunContainers
                    myRoaring.runOptimize();
                    

                    // 3. Calcolo Bits/Int (Dimensione Serializzata)
                    double maxRange = (double) cardinality / d;
                    double bitsetBPI = maxRange / actualN; 

                    // MyRoaring Ottimizzato
                    double myRoaringBPI = (myRoaring.getSerializedSizeInBytes() * 8.0) / actualN;

                    // Official Roaring
                    double officialBPI = (officialRoaring.getSizeInBytes() * 8.0) / actualN;

                    // WAH (EWAH)
                    double wahBPI = (ewah.sizeInBytes() * 8.0) / actualN;

                    // ConciseSet
                    double conciseBPI = (con.getWords().length * 4 * 8.0) / actualN;

                    // 4. Output
                String line = String.format(Locale.US, "%s,%f,%d,%.3f,%.3f,%.3f,%.3f,%.3f\n", 
                    dist, d, actualN, bitsetBPI, myRoaringBPI, officialBPI, wahBPI, conciseBPI);
                writer.write(line);
                System.out.print(line);
                }
            }
        }
        System.out.println("Risultati salvati in compression_results_optimized.csv");
    }
}