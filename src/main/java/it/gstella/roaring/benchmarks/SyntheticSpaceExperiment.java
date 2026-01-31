package it.gstella.roaring.benchmarks;

import org.roaringbitmap.RoaringBitmap;
import com.googlecode.javaewah.EWAHCompressedBitmap;

import java.util.BitSet;
import java.util.Locale;

public class SyntheticSpaceExperiment {

    static final int UNIVERSE_SIZE = 1_000_000;
    static final int CHUNK_SIZE = 1 << 16; // 65536

    static final double[] DENSITIES = {
        1.0 / 1024, 1.0 / 512, 1.0 / 256, 1.0 / 128,
        1.0 / 64, 1.0 / 32, 1.0 / 16, 1.0 / 8,
        1.0 / 4, 1.0 / 2
    };

    static final String[] DISTRIBUTIONS = {
        "uniform",
        "clustered"
    };

    public static void main(String[] args) {

        Locale.setDefault(Locale.US);

        System.out.println(
            "distribution,density,cardinality," +
            "bitset_bitsPerInt,roaring_bitsPerInt,ewah_bitsPerInt"
        );

        for (String dist : DISTRIBUTIONS) {
            for (double density : DENSITIES) {

                int cardinality = (int) (UNIVERSE_SIZE * density);

                int[] data = DatasetGenerator.generate(
                        UNIVERSE_SIZE,
                        cardinality,
                        dist
                );

                BitSet bitSet = new BitSet(UNIVERSE_SIZE);
                RoaringBitmap roaring = new RoaringBitmap();
                EWAHCompressedBitmap ewah = new EWAHCompressedBitmap();

                for (int v : data) {
                    bitSet.set(v);
                    roaring.add(v);
                    ewah.set(v);
                }

                roaring.runOptimize();

                /* ===== SPACE MEASUREMENTS ===== */

                double bitsetBitsPerInt =
                        ((double) bitSet.size()) / cardinality;

                double roaringBitsPerInt =
                        (roaring.getSizeInBytes() * 8.0)
                                / cardinality;

                double ewahBitsPerInt =
                        (ewah.sizeInBytes() * 8.0) / cardinality;

                System.out.printf(
                        "%s,%.6f,%d,%.3f,%.3f,%.3f%n",
                        dist,
                        density,
                        cardinality,
                        bitsetBitsPerInt,
                        roaringBitsPerInt,
                        ewahBitsPerInt
                );
            }
        }
    }


}
