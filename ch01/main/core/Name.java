package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.ObjectIdentity;
import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.TextUtil;

import java.util.List;


@PreferFactory({"free", "bound", "konst"})
public sealed interface Name {
    @ObjectIdentity
    final class Free implements Name {
        public Free(String name) {
            this.name = name;
        }

        public String name() {
            return name;
        }

        @Override
        public String toString() {
            return name;
        }

        private final String name;
    }

    record Bound(int dbi) implements Name {
        public Bound {
            assert dbi >= 0;
        }

        @Override
        public String toString() {
            return TextUtil.subscriptNum("D", dbi);
        }

        private static final Name.Bound[] BOUND_NAMES = new Name.Bound[128];

        static {
            for (int i = 0; i < BOUND_NAMES.length; i++) {
                BOUND_NAMES[i] = new Name.Bound(i);
            }
        }
    }

    record Const(String name, List<String> quals) implements Name {
        @Override
        public String toString() {
            if (quals.isEmpty()) {
                return name;
            } else {
                StringBuilder sb = new StringBuilder();
                for (String qual : quals) {
                    sb.append(qual).append('.');
                }
                sb.append(name);
                return sb.toString();
            }
        }
    }

    static Name.Free free(String name) {
        return new Name.Free(name);
    }

    static Name.Bound bound(int dbi) {
        if (dbi < Bound.BOUND_NAMES.length) {
            return Bound.BOUND_NAMES[dbi];
        } else {
            return new Name.Bound(dbi);
        }
    }

    static Name.Const konst(String name, List<String> quals) {
        return new Name.Const(name, quals);
    }
}
