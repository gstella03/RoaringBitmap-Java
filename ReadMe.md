## Compilazione e Packaging
Prima di eseguire qualsiasi test, è necessario compilare il progetto e generare il "fat-jar" contenente tutte le dipendenze:

```Bash
mvn clean package -DskipTests
```
Questo comando genererà il file target/benchmarks.jar.

## Benchmark della Compressione (Space)
Questi runner misurano l'efficienza di memorizzazione in Bits/Item.

### A. Dataset Sintetici (Uniforme e Clustered)
Valuta l'efficacia dei RunContainer su diverse densità. I risultati verranno salvati in `results/synthetic_size_results.csv`.

```Bash
java -cp target/benchmarks.jar it.gstella.roaring.benchmarks.SyntheticSizeRunner
```

### B. Dataset Reali
Riproduce le Tabelle I e II(a) del paper utilizzando i file in ./datasets/. I risultati verranno salvati in `results/real_data_size_results.csv`.

```Bash
java -cp target/benchmarks.jar it.gstella.roaring.benchmarks.RealDataSizeRunner
```

## Benchmark delle Prestazioni (JMH)
Questi test misurano il tempo medio di esecuzione per le operazioni logiche (AND, OR).

### A. Prestazioni su Dati Sintetici
Esegue micro-benchmark su distribuzioni Uniforme, Beta e Clustered.

```Bash
java -jar target/benchmarks.jar SyntheticRoaringBenchmark -rf csv -rff results/jmh_synthetic.csv
```

### B. Prestazioni su Dati Reali
Misura la velocità di intersezione e unione su coppie di bitmap estratte dai dataset reali.

```Bash
java -jar target/benchmarks.jar RealDataRoaringBenchmark -rf csv -rff results/jmh_real.csv
```