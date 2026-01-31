package it.gstella.roaring.benchmarks;

import com.googlecode.javaewah.EWAHCompressedBitmap;

import org.apache.druid.extendedset.intset.ConciseSet;
import it.gstella.roaring.RoaringBitmap;
import java.io.FileWriter;
import java.io.IOException;
import java.util.BitSet;
import java.util.Locale;

/**
 * Standalone Runner per misurare la compressione sui dataset reali.
 * Valida i risultati della Tabella I e II(a) del paper.
 */
public class RealDataSizeRunner {

    public static void main(String[] args) throws IOException {
        // Percorsi dei dataset (assumendo che i file siano estratti o gestiti dal DatasetLoader)
        String[] datasets = {
            "datasets/census1881.zip", 
            "datasets/wikileaks-noquotes.zip", 
            "datasets/weather_sept_85.zip",
            "datasets/census-income.zip"
        };

        
        String outputFilePath = "results/real_data_size_results.csv";
        System.out.println("Starting real data compression (Bits/Item) calculation with RLE optimization...");
        
        try (FileWriter writer = new FileWriter(outputFilePath)) {
            writer.write("dataset,cardinality,bitset_BPI,my_roaring_BPI,roaring_official_BPI,wah_BPI,concise_BPI\n");

            for (String path : datasets) {
                System.out.println("Elaborazione: " + path);
                
                // 1. Caricamento dati reali tramite il DatasetLoader esistente
                int[] data = DatasetLoader.loadFromZip(path);
                int n = data.length;

                // 2. Popolamento delle strutture
                RoaringBitmap myRoaring = new RoaringBitmap();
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

                // 3. Ottimizzazione (Essenziale per i RunContainer su Wikileaks)
                myRoaring.runOptimize();

                // 4. Calcolo Bits/Item
                // Per BitSet usiamo la dimensione allocata diviso n
                double bitsetBPI = (double) bitset.size() / n;
                
                // Per Roaring e WAH convertiamo i byte in bit
                double myRoaringBPI = (myRoaring.getSerializedSizeInBytes() * 8.0) / n;
                double officialBPI = (officialRoaring.getSizeInBytes() * 8.0) / n;
                double wahBPI = (ewah.sizeInBytes() * 8.0) / n;
                double conciseBPI = (con.getWords().length * 4 * 8.0) / n;


                // 5. Scrittura Risultati
                String datasetName = path.substring(path.lastIndexOf("/") + 1).replace(".zip", "");
                String line = String.format(Locale.US, "%s,%d,%.3f,%.3f,%.3f,%.3f,%.3f\n", 
                                datasetName, n, bitsetBPI, myRoaringBPI, officialBPI, wahBPI, conciseBPI);
                
                writer.write(line);
                System.out.print(line);
            }
        }
        System.out.println("Results saved to " + outputFilePath);
    }
}