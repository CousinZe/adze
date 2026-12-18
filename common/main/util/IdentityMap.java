package club.doki7.adze.util;

import club.doki7.adze.ann.PreferFactory;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;


/// Immutable persistent hash array mapped prefix tree indexed by object identity.
///
/// All update and remove methods return a new instance, supporting constant time snapshot
/// derivation through structural sharing. Kala's `ImmutableChampMap` has some bug so until Glavo
/// fix it, this class is used instead.
@NotNullByDefault
@PreferFactory("empty")
public final class IdentityMap<K, V> {
    private static final IdentityMap<?, ?> EMPTY = new IdentityMap<>(Empty.emptyNode());

    private final Node<K, V> root;

    private IdentityMap(Node<K, V> root) {
        this.root = root;
    }

    @SuppressWarnings("unchecked")
    public static <K, V> IdentityMap<K, V> empty() {
        return (IdentityMap<K, V>) EMPTY;
    }

    public int size() {
        return root.size();
    }

    public boolean isEmpty() {
        return root instanceof Empty<?, ?>;
    }

    public boolean containsKey(K key) {
        return get(key) != null;
    }

    public @Nullable V get(K key) {
        Objects.requireNonNull(key);
        return getWithHash(key, mixHash(System.identityHashCode(key)));
    }

    public IdentityMap<K, V> put(K key, V value) {
        Objects.requireNonNull(key);
        Objects.requireNonNull(value);
        return putWithHash(key, value, mixHash(System.identityHashCode(key)));
    }

    public IdentityMap<K, V> remove(K key) {
        Objects.requireNonNull(key);
        return removeWithHash(key, mixHash(System.identityHashCode(key)));
    }

    @SuppressWarnings("unchecked")
    @Nullable V getWithHash(K key, int hash) {
        Node<K, V> node = root;
        int shift = 0;
        while (true) {
            switch (node) {
                case Empty<K, V> _ -> {
                    return null;
                }
                case Leaf<K, V> leaf -> {
                    return leaf.key == key ? leaf.value : null;
                }
                case Collision<K, V> col -> {
                    if (col.hash != hash) {
                        return null;
                    }
                    Object[] kvs = col.kvs;
                    for (int i = 0; i < kvs.length; i += 2) {
                        if (kvs[i] == key) {
                            return (V) kvs[i + 1];
                        }
                    }
                    return null;
                }
                case Branch<K, V> branch -> {
                    int bit = 1 << ((hash >>> shift) & 31);
                    if ((branch.bitmap & bit) == 0) {
                        return null;
                    }
                    int idx = Integer.bitCount(branch.bitmap & (bit - 1));
                    node = branch.children[idx];
                    shift += 5;
                }
            }
        }
    }

    IdentityMap<K, V> putWithHash(K key, V value, int hash) {
        Node<K, V> nextRoot = putNode(root, key, value, hash, 0);
        return nextRoot == root ? this : new IdentityMap<>(nextRoot);
    }

    IdentityMap<K, V> removeWithHash(K key, int hash) {
        Node<K, V> nextRoot = removeNode(root, key, hash, 0);
        if (nextRoot == root) {
            return this;
        }
        return nextRoot instanceof Empty<?, ?> ? empty() : new IdentityMap<>(nextRoot);
    }

    private static int mixHash(int h) {
        h ^= h >>> 16;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        h *= 0xc2b2ae35;
        h ^= h >>> 16;
        return h;
    }

    private static <K, V> Node<K, V> putNode(Node<K, V> node,
                                             K key,
                                             V value,
                                             int hash,
                                             int shift)
    {
        return switch (node) {
            case Empty<K, V> _ -> new Leaf<>(hash, key, value);
            case Leaf<K, V> leaf -> {
                if (leaf.key == key) {
                    yield leaf.value == value ? leaf : new Leaf<>(hash, key, value);
                }
                if (leaf.hash == hash) {
                    yield new Collision<>(hash, new Object[]{leaf.key, leaf.value, key, value});
                }
                yield mergeTwoNodes(leaf, leaf.hash, new Leaf<>(hash, key, value), hash, shift);
            }
            case Collision<K, V> col -> {
                if (col.hash != hash) {
                    yield mergeTwoNodes(col, col.hash, new Leaf<>(hash, key, value), hash, shift);
                }
                Object[] kvs = col.kvs;
                for (int i = 0; i < kvs.length; i += 2) {
                    if (kvs[i] == key) {
                        if (kvs[i + 1] == value) {
                            yield col;
                        }
                        Object[] next = kvs.clone();
                        next[i + 1] = value;
                        yield new Collision<>(hash, next);
                    }
                }
                Object[] next = Arrays.copyOf(kvs, kvs.length + 2);
                next[kvs.length] = key;
                next[kvs.length + 1] = value;
                yield new Collision<>(hash, next);
            }
            case Branch<K, V> branch -> {
                int bit = 1 << ((hash >>> shift) & 31);
                int idx = Integer.bitCount(branch.bitmap & (bit - 1));
                Node<K, V>[] children = branch.children;
                if ((branch.bitmap & bit) == 0) {
                    @SuppressWarnings("unchecked")
                    Node<K, V>[] nextChildren =
                        (Node<K, V>[]) new Node<?, ?>[children.length + 1];
                    System.arraycopy(children, 0, nextChildren, 0, idx);
                    nextChildren[idx] = new Leaf<>(hash, key, value);
                    System.arraycopy(children, idx, nextChildren, idx + 1, children.length - idx);
                    yield new Branch<>(branch.bitmap | bit, nextChildren, branch.size + 1);
                }
                Node<K, V> child = children[idx];
                Node<K, V> nextChild = putNode(child, key, value, hash, shift + 5);
                if (nextChild == child) {
                    yield branch;
                }
                Node<K, V>[] nextChildren = children.clone();
                nextChildren[idx] = nextChild;
                int nextSize = branch.size - child.size() + nextChild.size();
                yield new Branch<>(branch.bitmap, nextChildren, nextSize);
            }
        };
    }

    private static <K, V> Node<K, V> mergeTwoNodes(Node<K, V> n1,
                                                   int h1,
                                                   Node<K, V> n2,
                                                   int h2,
                                                   int shift)
    {
        int m1 = (h1 >>> shift) & 31;
        int m2 = (h2 >>> shift) & 31;
        int totalSize = n1.size() + n2.size();
        if (m1 == m2) {
            Node<K, V> child = mergeTwoNodes(n1, h1, n2, h2, shift + 5);
            @SuppressWarnings("unchecked")
            Node<K, V>[] children = (Node<K, V>[]) new Node<?, ?>[]{child};
            return new Branch<>(1 << m1, children, totalSize);
        }
        int bitmap = (1 << m1) | (1 << m2);
        @SuppressWarnings("unchecked")
        Node<K, V>[] children = m1 < m2
            ? (Node<K, V>[]) new Node<?, ?>[]{n1, n2}
            : (Node<K, V>[]) new Node<?, ?>[]{n2, n1};
        return new Branch<>(bitmap, children, totalSize);
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Node<K, V> removeNode(Node<K, V> node, K key, int hash, int shift) {
        return switch (node) {
            case Empty<K, V> _ -> node;
            case Leaf<K, V> leaf -> leaf.key == key ? Empty.emptyNode() : leaf;
            case Collision<K, V> col -> {
                if (col.hash != hash) {
                    yield col;
                }
                Object[] kvs = col.kvs;
                int found = -1;
                for (int i = 0; i < kvs.length; i += 2) {
                    if (kvs[i] == key) {
                        found = i;
                        break;
                    }
                }
                if (found < 0) {
                    yield col;
                }
                if (kvs.length == 4) {
                    int keep = found == 0 ? 2 : 0;
                    yield new Leaf<>(hash, (K) kvs[keep], (V) kvs[keep + 1]);
                }
                Object[] next = new Object[kvs.length - 2];
                System.arraycopy(kvs, 0, next, 0, found);
                System.arraycopy(kvs, found + 2, next, found, kvs.length - found - 2);
                yield new Collision<>(hash, next);
            }
            case Branch<K, V> branch -> {
                int bit = 1 << ((hash >>> shift) & 31);
                if ((branch.bitmap & bit) == 0) {
                    yield branch;
                }
                int idx = Integer.bitCount(branch.bitmap & (bit - 1));
                Node<K, V>[] children = branch.children;
                Node<K, V> child = children[idx];
                Node<K, V> nextChild = removeNode(child, key, hash, shift + 5);
                if (nextChild == child) {
                    yield branch;
                }
                int nextSize = branch.size - child.size() + nextChild.size();
                if (nextChild instanceof Empty<?, ?>) {
                    if (children.length == 1) {
                        yield Empty.emptyNode();
                    }
                    if (children.length == 2) {
                        Node<K, V> remaining = children[1 - idx];
                        if (isInlineable(remaining)) {
                            yield remaining;
                        }
                    }
                    Node<K, V>[] nextChildren =
                        (Node<K, V>[]) new Node<?, ?>[children.length - 1];
                    System.arraycopy(children, 0, nextChildren, 0, idx);
                    System.arraycopy(children, idx + 1, nextChildren, idx,
                                     children.length - idx - 1);
                    yield new Branch<>(branch.bitmap ^ bit, nextChildren, nextSize);
                }
                if (children.length == 1 && isInlineable(nextChild)) {
                    yield nextChild;
                }
                Node<K, V>[] nextChildren = children.clone();
                nextChildren[idx] = nextChild;
                yield new Branch<>(branch.bitmap, nextChildren, nextSize);
            }
        };
    }

    private static boolean isInlineable(Node<?, ?> node) {
        return node instanceof Leaf<?, ?> || node instanceof Collision<?, ?>;
    }

    private sealed interface Node<K, V> {
        int size();
    }

    private static final class Empty<K, V> implements Node<K, V> {
        private static final Empty<?, ?> INSTANCE = new Empty<>();

        @SuppressWarnings("unchecked")
        static <K, V> Empty<K, V> emptyNode() {
            return (Empty<K, V>) INSTANCE;
        }

        @Override
        public int size() {
            return 0;
        }
    }

    private record Leaf<K, V>(int hash, K key, V value) implements Node<K, V> {
        @Override
        public int size() {
            return 1;
        }
    }

    private record Collision<K, V>(int hash, Object[] kvs) implements Node<K, V> {
        @Override
        public int size() {
            return kvs.length >>> 1;
        }
    }

    private record Branch<K, V>(int bitmap, Node<K, V>[] children, int size)
        implements Node<K, V>
    {}
}
