package club.doki7.adze.util;

import club.doki7.adze.ann.PreferFactory;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;


@PreferFactory({"snoc", "nil", "of", "from"})
public sealed interface SnocList<T> {
    T revGet(int index);

    int length();

    List<T> toList();

    boolean anyOf(Predicate<T> predicate);

    record Snoc<T>(SnocList<T> init, T last, int len)
        implements SnocList<T>
    {
        @Override
        public T revGet(int index) {
            if (index == 0) {
                return last;
            }

            SnocList<T> current = init;
            int currentIndex = index - 1;
            while (current instanceof Snoc<T>(SnocList<T> init1, T last1, _)) {
                if (currentIndex == 0) {
                    return last1;
                }
                current = init1;
                currentIndex--;
            }

            throw new IndexOutOfBoundsException(index);
        }

        @Override
        public int length() {
            return len;
        }

        @Override
        public List<T> toList() {
            List<T> elements = new ArrayList<>(len);
            SnocList<T> current = this;
            while (current instanceof Snoc<T>(SnocList<T> init1, T last1, _)) {
                elements.add(last1);
                current = init1;
            }
            return elements.reversed();
        }

        @Override
        public boolean anyOf(Predicate<T> predicate) {
            SnocList<T> current = this;
            while (current instanceof Snoc<T>(SnocList<T> init1, T last1, _)) {
                if (predicate.test(last1)) {
                    return true;
                }
                current = init1;
            }
            return false;
        }

        @Override
        public @NotNull String toString() {
            List<String> elements = new ArrayList<>(len);
            SnocList<T> current = this;
            while (current instanceof Snoc<T>(SnocList<T> init1, T last1, _)) {
                elements.add(last1.toString());
                current = init1;
            }

            StringBuilder sb = new StringBuilder();
            sb.append('[');
            for (int i = elements.size() - 1; i >= 0; i--) {
                sb.append(elements.get(i));
                if (i != 0) {
                    sb.append(", ");
                }
            }
            sb.append(']');
            return sb.toString();
        }
    }

    final class Nil<T> implements SnocList<T> {
        @Override
        public T revGet(int index) {
            throw new IndexOutOfBoundsException(index);
        }

        @Override
        public int length() {
            return 0;
        }

        @Override
        public List<T> toList() {
            return List.of();
        }

        @Override
        public boolean anyOf(Predicate<T> predicate) {
            return false;
        }

        @Override
        public String toString() {
            return "[]";
        }

        private Nil() {}

        private static final Nil<?> INSTANCE = new Nil<>();
    }

    static <T> Snoc<T> snoc(SnocList<T> head, T tail) {
        return new Snoc<>(head, tail, head.length() + 1);
    }

    static <T> Nil<T> nil() {
        @SuppressWarnings("unchecked")
        Nil<T> instance = (Nil<T>) Nil.INSTANCE;
        return instance;
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    static <T> SnocList<T> of(T... elements) {
        return from(elements);
    }

    static <T> SnocList<T> from(T[] array) {
        SnocList<T> list = nil();
        for (T element : array) {
            list = snoc(list, element);
        }
        return list;
    }

    static <T> SnocList<T> from(List<T> list) {
        SnocList<T> snocList = nil();
        for (T element : list) {
            snocList = snoc(snocList, element);
        }
        return snocList;
    }
}
