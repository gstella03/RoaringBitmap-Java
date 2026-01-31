# Design Notes – Roaring Bitmap (from scratch)

Questo documento descrive **la struttura dati Roaring Bitmap** implementata in questo progetto, seguendo fedelmente il paper:

> *Better Bitmap Performance with Roaring Bitmaps*
> Chambi, Lemire, Kaser, Godin (2016)

L'obiettivo è fornire una spiegazione **concettuale + pratica**, con esempi concreti, utile sia per sviluppo sia per documentazione (tesi / report).

---

## 1. Problema di base

Vogliamo rappresentare un insieme di **interi a 32 bit**:

```
S ⊆ [0, 2³²)
```

con le seguenti operazioni efficienti:

* `contains(x)`
* `add(x)` / `remove(x)`
* `AND` (intersezione)
* `OR` (unione)
* `cardinality`

Un semplice bitmap di 2³² bit è impraticabile in memoria. Le bitmap compresse RLE (WAH, Concise) sacrificano:

* accesso random
* velocità delle operazioni logiche

Roaring Bitmap risolve il problema **senza RLE**, usando una struttura *a due livelli*.

---

## 2. Idea chiave: partizionamento a 16 bit

Ogni intero a 32 bit `x` viene diviso in:

```
+----------------+----------------+
|  high 16 bit   |   low 16 bit   |
+----------------+----------------+
```

Formalmente:

```java
high = x >>> 16
low  = x & 0xFFFF
```

* `high` identifica un **chunk** di 2¹⁶ = 65 536 valori
* `low` è la posizione interna al chunk

---

## 3. Struttura dati globale (primo livello)

Il `RoaringBitmap` mantiene:

```text
short[]     keys        // high 16-bit, ordinati
Container[] containers  // uno per ogni key
```

Invariante:

```
keys[i] < keys[i+1]
containers[i] contiene tutti i low associati a keys[i]
```

Il numero di container è **tipicamente piccolo** (cache-friendly).

---

## 4. Tipi di container (secondo livello)

Ogni chunk è rappresentato da un `Container`, che può essere di due tipi:

### 4.1 ArrayContainer (sparse)

Usato quando:

```
cardinality ≤ 4096
```

Struttura:

```java
short[] values   // ordinato
int cardinality
```

Caratteristiche:

* 16 bit per valore
* binary search
* merge lineare per AND / OR

---

### 4.2 BitmapContainer (dense)

Usato quando:

```
cardinality > 4096
```

Struttura:

```java
long[1024] bitmap  // 1024 * 64 = 65536 bit
int cardinality
```

Caratteristiche:

* accesso O(1)
* AND / OR con istruzioni bitwise
* `Long.bitCount()` → POPCNT hardware

---

## 5. Conversione tra container

La conversione avviene **automaticamente**:

* `Array → Bitmap` quando si supera 4096 elementi
* `Bitmap → Array` quando si scende a ≤ 4096

Questo garantisce:

```
≤ 16 bit per intero (in media)
```

come dimostrato nel paper.

---

## 6. Esempio completo

Consideriamo l'insieme:

```
S = { 1, 2, 3, 70000, 70001, 2^20 }
```

### 6.1 Scomposizione

| Valore          | High 16 bit | Low 16 bit |
| --------------- | ----------- | ---------- |
| 1               | 0           | 1          |
| 2               | 0           | 2          |
| 3               | 0           | 3          |
| 70000           | 1           | 4464       |
| 70001           | 1           | 4465       |
| 2²⁰ = 1 048 576 | 16          | 0          |

---

### 6.2 Struttura interna

```
RoaringBitmap
│
├── key = 0
│   └── ArrayContainer [1, 2, 3]
│
├── key = 1
│   └── ArrayContainer [4464, 4465]
│
└── key = 16
    └── ArrayContainer [0]
```

Ogni container è sparso → `ArrayContainer`.

---

## 7. Operazioni

### 7.1 contains(x)

1. binary search su `keys`
2. lookup nel container

Costo:

```
O(log C + log K)
```

(dove C = numero di container, K = cardinalità del container)

---

### 7.2 AND / OR

Operazioni eseguite in **due livelli**:

1. merge ordinato dei `keys`
2. AND / OR dei container corrispondenti

Casi gestiti:

* Bitmap vs Bitmap
* Bitmap vs Array
* Array vs Array

La scelta del tipo di container risultato è **data-driven** (cardinalità).

---

## 8. Iterazione

L'iterazione è sempre **ordinata**:

1. per `key` crescente
2. per `low` crescente nel container

Valore ricostruito come:

```java
value = (key << 16) | low
```

Nessun boxing, nessuna allocazione superflua.

---

## 9. Invarianti fondamentali

* container sempre coerente con la soglia 4096
* cardinalità sempre aggiornata
* `keys[]` sempre ordinato
* AND / OR **non modificano** gli operandi

---

## 10. Perché Roaring è veloce

* no RLE → no branch misprediction
* uso massivo di bitwise ops
* POPCNT hardware
* cache locality
* strutture semplici

---

## 11. Limiti noti

* non comprime run lunghi di 1
* overhead per set ultra-sparsi (< 0.1%)
* non SIMD (volutamente)

---

## 12. Estensioni future

* galloping intersection
* rank / select
* Vector API (Java ≥ 21)
* container specializzati

---

**Questo documento descrive esattamente la struttura implementata nel codice.**
