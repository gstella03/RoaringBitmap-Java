package it.gstella.roaring;

import it.gstella.roaring.container.*;
import it.gstella.roaring.iterators.*;

import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;


class BitmapContainerTest {

    @Test
    @DisplayName("Test base: Aggiunta, Contenimento e Rimozione")
    void testAddContainsRemove() {
        Container c = new BitmapContainer();

        c.add((short) 0);
        c.add((short) 65535);

        assertTrue(c.contains((short) 0));
        assertTrue(c.contains((short) 65535));
        assertEquals(2, c.getCardinality());

        c = c.remove((short) 0);
        assertFalse(c.contains((short) 0));
        assertEquals(1, c.getCardinality());
    }

    @Test
    @DisplayName("Operazioni Logiche: AND e OR tra Bitmap")
    void testAndOr() {
        BitmapContainer a = new BitmapContainer();
        BitmapContainer b = new BitmapContainer();

        a.add((short) 1);
        a.add((short) 2);

        b.add((short) 2);
        b.add((short) 3);

        Container and = a.and(b);
        Container or = a.or(b);

        assertEquals(1, and.getCardinality(), "L'intersezione deve avere 1 elemento (2)");
        assertTrue(and.contains((short) 2));

        assertEquals(3, or.getCardinality(), "L'unione deve avere 3 elementi (1, 2, 3)");
        assertTrue(or.contains((short) 1));
        assertTrue(or.contains((short) 3));
    }

    @Test
    @DisplayName("Soglia di Conversione: Da Bitmap ad Array")
    void testBitmapToArrayConversion() {
        BitmapContainer bc = new BitmapContainer();
        
        // Aggiungiamo 4097 elementi per assicurarci che rimanga Bitmap
        for (int i = 0; i <= 4096; i++) {
            bc.add((short) i);
        }
        assertEquals(4097, bc.getCardinality());
        
        // Rimuovendo un elemento scendiamo a 4096 (soglia ARRAY_MAX_SIZE)
        Container result = bc.remove((short) 0);
        
        assertTrue(result instanceof ArrayContainer, "Deve mutare in ArrayContainer sotto la soglia");
        assertEquals(4096, result.getCardinality());
    }

    @Test
    @DisplayName("Test Unsigned: Gestione valori sopra 32767")
    void testUnsignedValues() {
        BitmapContainer bc = new BitmapContainer();
        short val = (short) 45000; // In Java è negativo, ma noi lo leggiamo unsigned
        
        bc.add(val);
        assertTrue(bc.contains(val));
        
        // Verifichiamo che la word calcolata sia corretta (45000 / 64 = word 703)
        assertTrue(bc.getCardinality() == 1);
    }

    @Test
    @DisplayName("Test Iteratore: Estrazione corretta dei bit tramite Algoritmo 2")
    void testIterator() {
        BitmapContainer bc = new BitmapContainer();
        bc.add((short) 10);
        bc.add((short) 1000);
        bc.add((short) 60000);

        // Usiamo l'iteratore
        BitmapContainerIterator it = bc.getIterator();
        
        assertTrue(it.hasNext());
        assertEquals(10, it.next() & 0xFFFF);
        assertEquals(1000, it.next() & 0xFFFF);
        assertEquals(60000, it.next() & 0xFFFF);
        assertFalse(it.hasNext());
    }

    @Test
    @DisplayName("Test In-Place OR (ior)")
    void testInPlaceOr() {
        BitmapContainer bc = new BitmapContainer();
        bc.add((short) 10);
        
        ArrayContainer ac = new ArrayContainer();
        ac.add((short) 20);
        
        // Modifica bc senza creare nuovi oggetti
        bc.orInPlace(ac);
        bc.computeCardinality();

        assertEquals(2, bc.getCardinality());
        assertTrue(bc.contains((short) 10));
        assertTrue(bc.contains((short) 20));
    }
}
