package it.gstella.roaring.iterators;

import it.gstella.roaring.container.ArrayContainer;

public final class ArrayContainerIterator implements ContainerIterator {

    private final short[] values;
    private final int cardinality;
    private int pos = 0;

    public ArrayContainerIterator(ArrayContainer container) {
        this.values = container.cloneValues();
        this.cardinality = values.length;
    }

    @Override
    public boolean hasNext() {
        return pos < cardinality;
    }

    @Override
    public short next() {
        return values[pos++];
    }
    @Override
    public short peekNext() {
        return values[pos];
    }
}
