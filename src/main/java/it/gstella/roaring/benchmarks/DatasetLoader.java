package it.gstella.roaring.benchmarks;

import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class DatasetLoader {

    /**
     * Carica gli interi da un file ZIP contenente ID numerici.
     */
    @SuppressWarnings("resource")
    public static int[] loadFromZip(String zipPath) throws IOException {
        List<Integer> list = new ArrayList<>();
        
        // Lo stream principale 'zis' viene aperto e CHIUSO automaticamente qui
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipPath))) {
            ZipEntry entry;
            
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory() && entry.getName().endsWith(".txt")) {
                    // Creiamo lo scanner per l'entry corrente
                    Scanner sc = new Scanner(zis);
                    sc.useDelimiter("[^0-9]+"); 
                    
                    while (sc.hasNextInt()) {
                        list.add(sc.nextInt());
                    }
                    // NON chiudere sc qui, altrimenti zis.getNextEntry() fallirà
                    zis.closeEntry(); 
                }
            }
        } // <--- Lo scanner non ha più accesso ai dati perché 'zis' viene chiuso qui definitivamente
        
        int[] data = list.stream().mapToInt(i -> i).toArray();
        Arrays.sort(data);
        return handleDuplicates(data);
    }

    /**
     * Rimuove i duplicati da un array ordinato.
     */
    private static int[] handleDuplicates(int[] data) {
        if (data.length == 0) return data;
        int j = 0;
        for (int i = 1; i < data.length; i++) {
            if (data[i] != data[j]) {
                j++;
                data[j] = data[i];
            }
        }
        return Arrays.copyOf(data, j + 1);
    }
}