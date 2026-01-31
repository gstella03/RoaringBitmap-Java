package it.gstella.roaring;

import it.gstella.roaring.container.*;
import it.gstella.roaring.iterators.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class RunContainerTest {
    @Test
    @DisplayName("Test Add: Creazione di run e merge automatico")
    void testAddAndMerge() {
        Container rc = new RunContainer();
        
        // Creiamo il primo run: [10, 11, 12]
        rc = rc.add((short) 10);
        rc = rc.add((short) 12);
        rc = rc.add((short) 11);
        
        assertEquals(3, rc.getCardinality());
        assertEquals(1, ((RunContainer)rc).getNbrRuns());

        // Aggiungiamo un run separato: [15, 16]
        rc = rc.add((short) 15);
        rc = rc.add((short) 16);
        assertEquals(2, ((RunContainer)rc).getNbrRuns());

        // Colmiamo il buco: aggiungiamo 13 e 14 per unire i due run
        rc = rc.add((short) 13);
        rc = rc.add((short) 14);
        
        assertEquals(7, rc.getCardinality());
        assertEquals(1, ((RunContainer)rc).getNbrRuns(), "I run dovrebbero essersi fusi in uno solo [10-16]");
    }

    @Test
    @DisplayName("Test Remove: Accorciamento e Split di run")
    void testRemoveAndSplit() {
        Container rc = new RunContainer();
        // Creiamo un run [100-110]
        for (int i = 100; i <= 110; i++) rc = rc.add((short) i);
        
        // Rimuoviamo l'inizio
        rc = rc.remove((short) 100);
        assertFalse(rc.contains((short) 100));
        assertTrue(rc.contains((short) 101));

        // Rimuoviamo la fine
        rc = rc.remove((short) 110);
        assertFalse(rc.contains((short) 110));

        // SPLIT: Rimuoviamo un valore centrale (105)
        rc = rc.remove((short) 105);
        assertEquals(2, ((RunContainer)rc).getNbrRuns(), "Il run dovrebbe essersi diviso in due");
        assertTrue(rc.contains((short) 104));
        assertFalse(rc.contains((short) 105));
        assertTrue(rc.contains((short) 106));
    }

    @Test
    @DisplayName("Test Operazioni Logiche: OR tra RunContainer")
    void testOr() {
        RunContainer rc1 = new RunContainer();
        rc1.add((short) 10); rc1.add((short) 11); rc1.add((short) 12); // [10-12]

        RunContainer rc2 = new RunContainer();
        rc2.add((short) 12); rc2.add((short) 13); rc2.add((short) 14); // [12-14]

        Container result = rc1.or(rc2);
        assertEquals(5, result.getCardinality()); // 10, 11, 12, 13, 14
        assertTrue(result.contains((short) 12));
    }

    @Test
    @DisplayName("Test Operazioni Logiche: AND tra RunContainer")
    void testAnd() {
        RunContainer rc1 = new RunContainer();
        for (int i = 10; i <= 20; i++) rc1.add((short) i); // [10-20]

        RunContainer rc2 = new RunContainer();
        for (int i = 15; i <= 25; i++) rc2.add((short) i); // [15-25]

        Container result = rc1.and(rc2);
        assertEquals(6, result.getCardinality()); // [15-20]
        assertTrue(result.contains((short) 15));
        assertTrue(result.contains((short) 20));
        assertFalse(result.contains((short) 21));
    }

    @Test
    @DisplayName("Test Factory: Conversione da ArrayContainer")
    void testFromFactory() {
        ArrayContainer ac = new ArrayContainer();
        ac.add((short) 1); ac.add((short) 2); ac.add((short) 3);
        ac.add((short) 10); ac.add((short) 11);

        RunContainer rc = RunContainer.fromArray(ac, 2);
        assertEquals(5, rc.getCardinality());
        assertEquals(2, rc.getNbrRuns());
    }

    @Test
    @DisplayName("Test Iteratore: Scorrimento run con gestione unsigned")
    void testIterator() {
        RunContainer rc = new RunContainer();
        rc.add((short) 500);
        rc.add((short) 60000); // Valore alto per testare unsigned
        rc.add((short) 60001);

        RunContainerIterator it = rc.getIterator();
        assertTrue(it.hasNext());
        assertEquals(500, it.next() & 0xFFFF);
        assertEquals(60000, it.next() & 0xFFFF);
        assertEquals(60001, it.next() & 0xFFFF);
        assertFalse(it.hasNext());
    }
}
