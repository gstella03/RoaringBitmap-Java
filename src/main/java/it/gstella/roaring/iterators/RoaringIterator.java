package it.gstella.roaring.iterators;

import java.util.NoSuchElementException;

import it.gstella.roaring.RoaringBitmap;

/**
 * Iterator over all 32-bit integers in a RoaringBitmap.
 */
public final class RoaringIterator {
    final RoaringBitmap rb;
    private int containerIdx = 0;
    private ContainerIterator currentIterator;
    private short currentKey;

    public RoaringIterator(RoaringBitmap rb) {
        this.rb = rb;
        this.currentIterator = null;
        moveToNextAvailable();
    }

    /**
     * Sposta l'iteratore al prossimo contenitore che ha effettivamente dei dati.
     */
    private void moveToNextAvailable() {
        while (containerIdx < rb.size()) {
            currentKey = rb.getKey(containerIdx);
            currentIterator = rb.getContainer(containerIdx).getIterator();
            containerIdx++;
            
            // Se l'iteratore del contenitore ha dati, ci fermiamo qui
            if (currentIterator.hasNext()) {
                return;
            }
        }
        // Se arriviamo qui, non ci sono più dati
        currentIterator = null;
    }

    public boolean hasNext() {
        // Se l'iteratore corrente è finito, cerchiamo nel prossimo contenitore
        if (currentIterator != null && !currentIterator.hasNext()) {
            moveToNextAvailable();
        }
        return currentIterator != null && currentIterator.hasNext();
    }

    public int next() {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }

        // 1. Estraiamo il valore a 16 bit
        short low = currentIterator.next();

        // 2. Componiamo l'intero a 32 bit usando la chiave "congelata"
        // L'operazione & 0xFFFF è fondamentale per trattare i short come unsigned
        return ((currentKey & 0xFFFF) << 16) | (low & 0xFFFF);
    }
}
