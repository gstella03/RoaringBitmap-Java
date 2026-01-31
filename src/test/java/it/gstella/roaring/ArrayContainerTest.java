package it.gstella.roaring;

import it.gstella.roaring.container.*;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

class ArrayContainerTest {

    @Test
    void testAddContainsRemove() {
        Container c = new ArrayContainer();

        c = c.add((short) 10);
        c = c.add((short) 20);

        assertTrue(c.contains((short) 10));
        assertTrue(c.contains((short) 20));
        assertFalse(c.contains((short) 30));

        c = c.remove((short) 10);
        assertFalse(c.contains((short) 10));
        assertEquals(1, c.getCardinality());
    }

    @Test
    void testNoDuplicates() {
        Container c = new ArrayContainer();
        c = c.add((short) 5);
        c = c.add((short) 5);

        assertEquals(1, c.getCardinality());
    }

    @Test
    void testOrAnd() {
        Container a = new ArrayContainer();
        Container b = new ArrayContainer();

        a = a.add((short) 1).add((short) 3);
        b = b.add((short) 3).add((short) 4);

        Container or = a.or(b);
        Container and = a.and(b);

        assertEquals(3, or.getCardinality());
        assertEquals(1, and.getCardinality());
        assertTrue(and.contains((short) 3));
    }

    @Test
    @DisplayName("Dovrebbe gestire correttamente i valori unsigned (sopra 32767)")
    void testUnsignedHandling() {
        Container c = new ArrayContainer();
        // In Java, (short)40000 è negativo, ma noi lo trattiamo come 40000 unsigned
        short val = (short) 40000; 
        
        c = c.add(val);
        assertTrue(c.contains(val), "Dovrebbe contenere 40000");
        assertEquals(1, c.getCardinality());
        
        // Test ordine: 40000 deve venire dopo 10
        c = c.add((short) 10);
        // L'iteratore o l'accesso diretto dovrebbe mostrare [10, 40000]
    }

    @Test
    @DisplayName("Dovrebbe convertirsi in BitmapContainer oltre la soglia 4096")
    void testThresholdSwitch() {
        Container c = new ArrayContainer();
        for (int i = 0; i < 4096; i++) {
            c = c.add((short) i);
            assertTrue(c instanceof ArrayContainer);
        }
        
        // L'aggiunta del 4097-esimo elemento deve triggerare lo switch
        c = c.add((short) 4096);
        assertTrue(c instanceof BitmapContainer, "Dovrebbe essere diventato un BitmapContainer");
        assertEquals(4097, c.getCardinality());
    }

    @Test
    @DisplayName("Test Galloping: Intersezione tra array di dimensioni molto diverse")
    void testGallopingIntersection() {
        Container large = new ArrayContainer();
        for (int i = 0; i < 1000; i++) {
            large = large.add((short) (i * 2)); // Solo pari: 0, 2, 4... 1998
        }
        
        Container small = new ArrayContainer();
        small = small.add((short) 2).add((short) 1998).add((short) 5000);
        
        // L'intersezione deve usare il galloping internamente
        Container result = small.and(large);
        
        assertEquals(2, result.getCardinality());
        assertTrue(result.contains((short) 2));
        assertTrue(result.contains((short) 1998));
        assertFalse(result.contains((short) 5000));
    }

    @Test
    @DisplayName("Dovrebbe ottimizzare sequenze in RunContainer")
    void testOptimizeToRun() {
        Container c = new ArrayContainer();
        // Creiamo un range consecutivo (molto comprimibile)
        for (int i = 100; i < 200; i++) {
            c = c.add((short) i);
        }
        
        // Prima dell'ottimizzazione è Array
        assertTrue(c instanceof ArrayContainer);
        
        // Eseguiamo l'ottimizzazione
        Container optimized = c.optimize();
        
        assertTrue(optimized instanceof RunContainer, "Dovrebbe convertirsi in RunContainer");
        assertEquals(100, optimized.getCardinality());
        assertTrue(optimized.contains((short) 150));
    }

    @Test
    @DisplayName("Test di regressione: Rimozione di un elemento inesistente")
    void testRemoveNonExistent() {
        Container c = new ArrayContainer();
        c = c.add((short) 10).add((short) 20);
        
        int initialSize = c.getCardinality();
        c = c.remove((short) 30); // Non c'è
        
        assertEquals(initialSize, c.getCardinality(), "La cardinalità non deve cambiare");
    }

    @Test
    @DisplayName("Test Clone: La modifica del clone non deve influenzare l'originale")
    void testDeepClone() {
        Container original = new ArrayContainer();
        original = original.add((short) 10);
        
        Container cloned = original.clone();
        cloned = cloned.add((short) 20);
        
        assertFalse(original.contains((short) 20), "L'originale non deve essere modificato");
        assertTrue(cloned.contains((short) 20), "Il clone deve avere il nuovo valore");
    }
}

