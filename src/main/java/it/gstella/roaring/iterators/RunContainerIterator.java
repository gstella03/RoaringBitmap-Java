package it.gstella.roaring.iterators;

import it.gstella.roaring.container.RunContainer;

public final class RunContainerIterator implements ContainerIterator {
    private final short[] vl; // Array interlacciato [s, l, s, l...]
    private final int nbrRuns;
    private int runIdx = 0;
    private int currentOffset = 0;

    public RunContainerIterator(RunContainer container) {
        this.vl = container.getValuesLength();
        this.nbrRuns = container.getNbrRuns();
    }

    public boolean hasNext() { return runIdx < nbrRuns; }

    public short next() {
        int start = vl[2 * runIdx] & 0xFFFF;
        int len = vl[2 * runIdx + 1] & 0xFFFF;
        short val = (short) (start + currentOffset);

        if (currentOffset < len) {
            currentOffset++;
        } else {
            currentOffset = 0;
            runIdx++;
        }
        return val;
    }

    @Override
    public short peekNext() {
        int start = vl[2 * runIdx] & 0xFFFF;
        return (short) (start + currentOffset);
    }
}