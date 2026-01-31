package it.gstella.roaring.container;

import it.gstella.roaring.iterators.ContainerIterator;
/**
 * Base interface for Roaring Bitmap containers.
 * A container stores 16-bit unsigned integers (0 to 65535) 
 * and maintains its own cardinality for high-performance set operations.
 */
public interface Container extends Cloneable {

    /** * Maximum cardinality of an ArrayContainer. 
    * Beyond this point, a BitmapContainer is more space-efficient.
    */
    int ARRAY_MAX_SIZE = 4096; 
    
    /** * Number of 64-bit words required to represent 65536 bits (1024 * 64).
     */
    int BITMAP_LENGTH = 1024; 

    /** * Returns the number of stored values.
     * @return number of stored values
     */
    int getCardinality();

    /** * Checks for the presence of a value.
     * Complexity: O(log N) for ArrayContainer, O(1) for BitmapContainer[cite: 124, 125, 126].
     * @param value 16-bit value to check
     * @return true if the value exists in the container
     */
    boolean contains(short value);

    /**
     * Adds a value to the container.
     * Complexity: O(N) for ArrayContainer, O(1) for BitmapContainer[cite: 128, 129, 130].
     * @param value 16-bit value to add
     * @return the (possibly new) container if a type conversion occurred [cite: 130]
     */
    Container add(short value);

    /**
     * Remove a value from the container.
     * @return the (possibly new) container
     */
    Container remove(short value);

    /**
     * Logical OR between containers.
     */
    Container or(Container other);

    /**
     * Logical AND between containers.
     */
    Container and(Container other);

    /**
     * @return a deep copy of this container
     */
    Container clone();

    /**
     * @return true if this container is empty
     */
    default boolean isEmpty() {
        return getCardinality() == 0;
    }

    ContainerType type();

    Container optimize();

    ContainerIterator getIterator();

}

