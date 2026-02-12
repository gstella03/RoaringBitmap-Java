# RoaringBitmap: Implementation and Benchmarks

This repository contains a **"from scratch"** Java implementation of **RoaringBitmap**, an efficient compressed bitset data structure.

> **Project for the Information Retrieval Exam**
> *University of Pisa, Master's Degree in Computer Science*

The project was developed as a **faithful reimplementation** of the structure described in the paper:
> **"Better Bitmap Performance with Roaring Bitmaps"**
> *S. Chambi, D. Lemire, O. Kaser, R. Godin (2016)*

Furthermore, the project **extends** the base implementation by introducing support for **RunContainers**, as proposed in the *Future Work* section of the original paper.

The goal is to provide a solid baseline for comparison, replicating the original benchmarks on both synthetic and real data.

## Key Features

*   **Hybrid Structure**: Implementation of `ArrayContainer` and `BitmapContainer` with automatic conversion based on cardinality (threshold 4096).
*   **RunContainer Extension**: Support for RLE (Run-Length Encoding) compression for consecutive bit sequences, improving efficiency on very dense or sequential data.
*   **Compression Benchmarks**: Reproduction of the paper's experiments to measure storage efficiency (Bits/Item) on real and synthetic datasets.
*   **Performance Benchmarks (JMH)**: Complete suite to measure execution times of logical operations (AND, OR) and compare them with the reference implementation.
*   **Results Analysis**: Python notebook included for automatic generation of comparative charts and tables.
*   **Comparison**: Comparative benchmarks with various compression implementations (`Concise`, `WAH`) and the standard `java.util.BitSet`, in addition to the reference `RoaringBitmap` implementation.

## Repository Structure

*   `src/`: Java source code for implementation and benchmarks.
*   `datasets/`: Directory containing real datasets used for tests (e.g., census-income, weather).
*   `analysis_results.ipynb`: Jupyter Notebook for statistical analysis and result visualization.
*   `pom.xml`: Maven configuration file with project dependencies.

## Prerequisites

*   **Java**: JDK 17 or higher.
*   **Maven**: Apache Maven 3.8 or higher.
*   **Python**: Python 3.8+ (for running the analysis notebook).

## Installation and Build

1.  **Clone the repository**:
    ```bash
    git clone https://github.com/gstella03/RoaringBitmap-Java.git
    cd roaring-bitmap
    ```

2.  **Compile the project**:
    To run the benchmarks, you need to create a "fat-jar" including all dependencies.
    ```bash
    mvn clean package -DskipTests
    ```
    The executable file will be generated in `target/benchmarks.jar`.

3.  **Configure Python environment (Optional)**:
    If you want to run the results analysis:
    ```bash
    python3 -m venv venv
    source venv/bin/activate
    pip install -r requirements.txt
    ```

## Benchmark Execution Guide

The benchmarks are divided into two main categories: **Compression (Space)** and **Performance (Time)**.

### 1. Compression Benchmarks (Space)

These runners measure storage efficiency in *Bits/Item*.

*   **Synthetic Data (Uniform and Clustered)**:
    Evaluates the effectiveness of `RunContainer` on various densities.
    ```bash
    java -cp target/benchmarks.jar it.gstella.roaring.benchmarks.SyntheticSizeRunner
    ```
    *Output*: `results/synthetic_size_results.csv`

*   **Real Data**:
    Reproduces Tables I and II(a) of the original paper using files in `datasets/`.
    ```bash
    java -cp target/benchmarks.jar it.gstella.roaring.benchmarks.RealDataSizeRunner
    ```
    *Output*: `results/real_data_size_results.csv`

### 2. Performance Benchmarks (JMH)

These tests use **JMH (Java Microbenchmark Harness)** to measure throughput and average execution time of operations.

*   **Performance on Synthetic Data**:
    Runs micro-benchmarks on Uniform, Beta, and Clustered distributions.
    ```bash
    java -jar target/benchmarks.jar SyntheticRoaringBenchmark -rf csv -rff results/jmh_synthetic.csv
    ```

*   **Performance on Real Data**:
    Measures intersection and union speed on bitmap pairs extracted from real datasets.
    ```bash
    java -jar target/benchmarks.jar RealDataRoaringBenchmark -rf csv -rff results/jmh_real.csv
    ```

## Results Analysis

To visualize charts and summary tables:

1.  Ensure you have generated the CSV files in the `results/` folder by running the benchmarks described above.
2.  Start Jupyter Notebook:
    ```bash
    jupyter notebook analysis_results.ipynb
    ```
3.  Run all cells in the notebook to generate the reports.

## Authors

*   **Giuseppe Stella** - *Development and Analysis* - [gstella03](https://github.com/gstella03)

## License

This project is distributed under the MIT license. See the `LICENSE` file for more details.