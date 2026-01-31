package it.gstella.roaring.benchmarks;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import com.googlecode.javaewah.EWAHCompressedBitmap;
import org.apache.druid.extendedset.intset.ConciseSet;
import java.util.concurrent.TimeUnit;

@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 3, time = 1)
@Fork(1)
public class SyntheticRoaringBenchmark {

    // Istanze primarie (Set A) e secondarie (Set B) per operazioni logiche reali
    private it.gstella.roaring.RoaringBitmap myRoaring1, myRoaring2;
    private org.roaringbitmap.RoaringBitmap officialRoaring1, officialRoaring2;
    private java.util.BitSet javaBitSet1, javaBitSet2;
    private EWAHCompressedBitmap wahBitmap1, wahBitmap2;
    private ConciseSet conBitmap1, conBitmap2;

    @Param({"100000"})
    public int cardinality;

    // Range completo di densità (d) da 2^-10 a 0.5 
    @Param({
        "0.0009765625", "0.001953125", "0.00390625", "0.0078125", 
        "0.015625", "0.03125", "0.0625", "0.125", "0.25", "0.5"
    })
    public double density;

    @Param({"uniform", "beta", "clustered_runs"}) 
    public String distribution;

    @Setup(Level.Trial)
    public void setup() {
        int[] data1 = DatasetGenerator.generate(cardinality, density, distribution);
        int[] data2 = DatasetGenerator.generate(cardinality, density, distribution);
        

        myRoaring1 = new it.gstella.roaring.RoaringBitmap();
        officialRoaring1 = new org.roaringbitmap.RoaringBitmap();
        javaBitSet1 = new java.util.BitSet();
        wahBitmap1 = new EWAHCompressedBitmap();
        conBitmap1 = new ConciseSet();

        myRoaring2 = new it.gstella.roaring.RoaringBitmap();
        officialRoaring2 = new org.roaringbitmap.RoaringBitmap();
        javaBitSet2 = new java.util.BitSet();
        wahBitmap2 = new EWAHCompressedBitmap();
        conBitmap2 = new ConciseSet();

        for (int v : data1) { myRoaring1.add(v); officialRoaring1.add(v); javaBitSet1.set(v); wahBitmap1.set(v); conBitmap1.add(v);}
        for (int v : data2) { myRoaring2.add(v); officialRoaring2.add(v); javaBitSet2.set(v); wahBitmap2.set(v); conBitmap2.add(v);}

        myRoaring1.runOptimize(); myRoaring2.runOptimize();
    
    }

    /* ===================== TEST DI UNIONE (OR) ===================== */

    @Benchmark
    public void unionMyRoaring(Blackhole bh) {
        bh.consume(myRoaring1.or(myRoaring2));
    }

    @Benchmark
    public void unionOfficialRoaring(Blackhole bh) {
        bh.consume(org.roaringbitmap.RoaringBitmap.or(officialRoaring1, officialRoaring2));
    }

    @Benchmark
    public void unionBitSet(Blackhole bh) {
        java.util.BitSet copy = (java.util.BitSet) javaBitSet1.clone();
        copy.or(javaBitSet2);
        bh.consume(copy);
    }

    @Benchmark
    public void unionWAH(Blackhole bh) {
        bh.consume(wahBitmap1.or(wahBitmap2));
    }

    @Benchmark
    public void unionConcise(Blackhole bh) {
        ConciseSet copy = conBitmap1.clone();
        copy.addAll(conBitmap2); // addAll esegue l'unione (OR)
        bh.consume(copy);
    }

    /* ===================== TEST DI INTERSEZIONE (AND) ===================== */

    @Benchmark
    public void intersectMyRoaring(Blackhole bh) {
        bh.consume(myRoaring1.and(myRoaring2));
    }

    @Benchmark
    public void intersectOfficialRoaring(Blackhole bh) {
        bh.consume(org.roaringbitmap.RoaringBitmap.and(officialRoaring1, officialRoaring2));
    }

    @Benchmark
    public void intersectBitSet(Blackhole bh) {
        java.util.BitSet copy = (java.util.BitSet) javaBitSet1.clone();
        copy.and(javaBitSet2);
        bh.consume(copy);
    }

    @Benchmark
    public void intersectWAH(Blackhole bh) {
        bh.consume(wahBitmap1.and(wahBitmap2));
    }

    @Benchmark
    public void intersectConcise(Blackhole bh) {
        bh.consume(conBitmap1.intersection(conBitmap2));
    }
}