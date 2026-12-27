package net.pinkcats.createlazytick.helper;

import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * FIFO-friendly List backed by an ArrayDeque.
 * Eliminates O(N^2) shifting when BFS loops call list.remove(0) while adding to the tail.
 * Supports full List contract (including bounds checking, modCount, and set) for compatibility.
 */
public final class DequeBackedList<E> extends AbstractList<E> {
    private final ArrayDeque<E> deque = new ArrayDeque<>();

    @Override
    public boolean add(E e) {
        deque.addLast(e);
        modCount++;
        return true;
    }

    @Override
    public void add(int index, E element) {
        int size = deque.size();
        if (index < 0 || index > size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + size);
        }
        if (index == size) {
            deque.addLast(element);
            modCount++;
            return;
        }
        if (index == 0) {
            deque.addFirst(element);
            modCount++;
            return;
        }
        ArrayDeque<E> rebuilt = new ArrayDeque<>(size + 1);
        int i = 0;
        for (E existing : deque) {
            if (i == index) {
                rebuilt.addLast(element);
            }
            rebuilt.addLast(existing);
            i++;
        }
        deque.clear();
        deque.addAll(rebuilt);
        modCount++;
    }

    @Override
    public E set(int index, E element) {
        int size = deque.size();
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + size);
        }
        ArrayDeque<E> rebuilt = new ArrayDeque<>(size);
        E old = null;
        int i = 0;
        for (E existing : deque) {
            if (i == index) {
                old = existing;
                rebuilt.addLast(element);
            } else {
                rebuilt.addLast(existing);
            }
            i++;
        }
        deque.clear();
        deque.addAll(rebuilt);
        return old;
    }

    @Override
    public E remove(int index) {
        if (index == 0) {
            if (deque.isEmpty()) {
                throw new IndexOutOfBoundsException("Index 0 out of bounds for length 0");
            }
            modCount++;
            return deque.pollFirst();
        }
        int size = deque.size();
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + size);
        }
        if (index == size - 1) {
            modCount++;
            return deque.pollLast();
        }
        Iterator<E> it = deque.iterator();
        for (int i = 0; i < index; i++) {
            it.next();
        }
        E removed = it.next();
        it.remove();
        modCount++;
        return removed;
    }

    @Override
    public E get(int index) {
        int size = deque.size();
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + size);
        }
        if (index == 0) {
            return deque.peekFirst();
        }
        if (index == size - 1) {
            return deque.peekLast();
        }
        Iterator<E> it = deque.iterator();
        for (int i = 0; i < index; i++) {
            it.next();
        }
        return it.next();
    }

    @Override
    public int size() {
        return deque.size();
    }

    @Override
    public boolean isEmpty() {
        return deque.isEmpty();
    }

    @Override
    public void clear() {
        deque.clear();
        modCount++;
    }

    @Override
    public Iterator<E> iterator() {
        return deque.iterator();
    }
}
