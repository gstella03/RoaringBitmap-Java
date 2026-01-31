package it.gstella.roaring;

import org.junit.jupiter.api.Test;

import it.gstella.roaring.iterators.RoaringIterator;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;

class RoaringBitmapTest {

    @Test
    @DisplayName("Dovrebbe gestire correttamente i confini dei chunk (2^16)")
    void testChunkBoundaries() {
        RoaringBitmap rb = new RoaringBitmap();
        
        // Inseriamo l'ultimo valore del primo chunk e il primo del secondo
        rb.add(65535);      // High: 0, Low: 65535
        rb.add(65536);      // High: 1, Low: 0
        
        assertEquals(2, rb.getCardinality());
        assertEquals(2, rb.size(), "Dovrebbero esserci 2 contenitori distinti");
        
        assertTrue(rb.contains(65535));
        assertTrue(rb.contains(65536));
    }

    @Test
    @DisplayName("Test addMany: Inserimento massivo e ordinamento")
    void testAddMany() {
        RoaringBitmap rb = new RoaringBitmap();
        // Inseriamo dati disordinati
        rb.addMany(100000, 10, 500, 100000, 20); 
        
        assertEquals(4, rb.getCardinality(), "I duplicati dovrebbero essere ignorati");
        assertTrue(rb.contains(10));
        assertTrue(rb.contains(100000));
    }

    @Test
    @DisplayName("Test OR: Unione di bitmap con chunk parzialmente sovrapposti")
    void testOrOperations() {
        RoaringBitmap rb1 = new RoaringBitmap();
        rb1.add(1); rb1.add(70000); // Chunk 0 e Chunk 1
        
        RoaringBitmap rb2 = new RoaringBitmap();
        rb2.add(1); rb2.add(80000); // Chunk 0 e Chunk 1 (diverso)
        
        RoaringBitmap result = rb1.or(rb2);
        
        assertEquals(3, result.getCardinality()); // {1, 70000, 80000}
        assertTrue(result.contains(1));
        assertTrue(result.contains(70000));
        assertTrue(result.contains(80000));
    }

    @Test
    @DisplayName("Test AND: Intersezione tra bitmap")
    void testAndOperations() {
        RoaringBitmap rb1 = new RoaringBitmap();
        rb1.addMany(1, 2, 3, 70000);
        
        RoaringBitmap rb2 = new RoaringBitmap();
        rb2.addMany(2, 3, 4, 70000);
        
        RoaringBitmap result = rb1.and(rb2);
        
        assertEquals(3, result.getCardinality()); // {2, 3, 70000}
        assertFalse(result.contains(1));
        assertTrue(result.contains(70000));
    }

    @Test
    @DisplayName("Test Remove: Eliminazione di valori e pulizia chunk")
    void testRemoveAndCleanup() {
        RoaringBitmap rb = new RoaringBitmap();
        rb.add(10);
        rb.add(70000);
        
        assertEquals(2, rb.size());
        
        rb.remove(70000);
        assertEquals(1, rb.getCardinality());
        assertEquals(1, rb.size(), "Il contenitore vuoto dovrebbe essere stato rimosso");
        assertFalse(rb.contains(70000));
    }

    @Test
    @DisplayName("Test Iteratore: Scorrimento completo su più chunk")
    void testGlobalIterator() {
        RoaringBitmap rb = new RoaringBitmap();
        rb.add(1);
        rb.add(2);
        rb.add(70000);
        
        RoaringIterator it = rb.getIntIterator();
        assertTrue(it.hasNext());
        assertEquals(1, it.next());
        assertEquals(2, it.next());
        assertEquals(70000, it.next());
        assertFalse(it.hasNext());
    }
}

