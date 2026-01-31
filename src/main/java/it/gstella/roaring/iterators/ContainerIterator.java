package it.gstella.roaring.iterators;

/**
 * Iterator over 16-bit unsigned values stored in a Container.
 *
 * Values are returned in increasing order.
 */
public interface ContainerIterator {

    /** @return true if another value is available */
    boolean hasNext();

    /**
     * @return next value as an unsigned 16-bit integer (stored in a short)
     */
    short next();

    short peekNext();
}
