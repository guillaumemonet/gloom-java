package gloom.engine;

import java.util.function.Supplier;

/**
 * Liste doublement chaînée à capacité fixe, avec réserve d'éléments libres — la structure de toutes
 * les listes du jeu (objets, portes, sang, morceaux au sol, polygones tournants).
 *
 * <p>Comme dans l'original, un élément rendu à la réserve garde ses valeurs : le prochain élément
 * alloué hérite des champs que son créateur ne pose pas. La réserve est une pile (le dernier libéré
 * est le premier réutilisé). Parcours : {@code for (T n = first(); n != null; n = next(n))}.</p>
 */
public final class Pool<T extends Pool.Node> {

    /** Maillon de liste. */
    public static class Node {
        Node next, prev;
    }

    private final Node head = new Node();   // head.next = premier
    private final Node tail = new Node();   // tail.prev = dernier ; tail.next = null
    private Node free;

    public Pool(int capacity, Supplier<T> factory) {
        head.next = tail;
        tail.prev = head;
        Node last = null;
        for (int i = 0; i < capacity; i++) {
            Node n = factory.get();
            if (last == null) free = n; else last.next = n;
            last = n;
        }
    }

    @SuppressWarnings("unchecked")
    public T first() {
        return head.next == tail ? null : (T) head.next;
    }

    /** Sentinelle de fin de parcours. */

    @SuppressWarnings("unchecked")
    public T next(T n) {
        return n.next == tail ? null : (T) n.next;
    }

    public boolean isEmpty() {
        return head.next == tail;
    }

    /** Ajoute en tête ; null si la réserve est vide. */
    @SuppressWarnings("unchecked")
    public T addFirst() {
        Node n = free;
        if (n == null) return null;
        free = n.next;
        Node first = head.next;
        n.next = first;
        first.prev = n;
        head.next = n;
        n.prev = head;
        return (T) n;
    }

    /** Ajoute en queue ; null si la réserve est vide. */
    @SuppressWarnings("unchecked")
    public T addLast() {
        Node n = free;
        if (n == null) return null;
        free = n.next;
        Node last = tail.prev;
        last.next = n;
        n.prev = last;
        tail.prev = n;
        n.next = tail;
        return (T) n;
    }

    /** Retire l'élément et le rend à la réserve. */
    public void remove(T n) {
        Node after = n.next, before = n.prev;
        after.prev = before;
        before.next = after;
        n.next = free;
        free = n;
    }

    /** Vide la liste (tous les éléments retournent à la réserve). */
    @SuppressWarnings("unchecked")
    public void clear() {
        while (head.next != tail) remove((T) head.next);
    }
}
