package it.gstella.roaring.iterators;

import it.gstella.roaring.container.BitmapContainer;

/**
 * Iterates set bits using Algorithm 2 (w & -w).
 */
public final class BitmapContainerIterator implements ContainerIterator {

    private static final int BITMAP_LENGTH = 1024;

    private final long[] bitmap;
    private int wordIndex = 0;
    private long currentWord = 0;

    public BitmapContainerIterator(BitmapContainer container) {
        this.bitmap = container.cloneBitmap();
        advance();
    }

    private void advance() {
        while (wordIndex < BITMAP_LENGTH && (currentWord = bitmap[wordIndex]) == 0) {
            wordIndex++;
        }
    }

    @Override
    public boolean hasNext() {
        return wordIndex < BITMAP_LENGTH;
    }

    @Override
    public short next() {
        long t = currentWord & -currentWord;
        int bit = Long.bitCount(t - 1);
        short value = (short) ((wordIndex << 6) + bit);

        currentWord &= (currentWord - 1);

        if (currentWord == 0) {
            wordIndex++;
            advance();
        }

        return value;
    }
    @Override
    public short peekNext() {
        long t = currentWord & -currentWord;
        int bit = Long.bitCount(t - 1);
        return (short) ((wordIndex << 6) + bit);
    }
}
