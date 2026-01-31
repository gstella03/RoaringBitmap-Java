package it.gstella.roaring.benchmarks;

import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** 
 * Utility class to load datasets from compressed ZIP files.
 */
public class DatasetLoader {

    @SuppressWarnings("resource")
    public static int[] loadFromZip(String zipPath) throws IOException {
        List<Integer> list = new ArrayList<>();
        
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipPath))) {
            ZipEntry entry;
            
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory() && entry.getName().endsWith(".txt")) {
                    Scanner sc = new Scanner(zis);
                    sc.useDelimiter("[^0-9]+"); 
                    while (sc.hasNextInt()) {
                        list.add(sc.nextInt());
                    }
                    zis.closeEntry(); 
                }
            }
        } 
        
        int[] data = list.stream().mapToInt(i -> i).toArray();
        Arrays.sort(data);
        return handleDuplicates(data);
    }
    /*  
     * Removes duplicates from a sorted array of integers.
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