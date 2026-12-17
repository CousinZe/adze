package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.ObjectIdentity;
import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.SourceLoc;
import club.doki7.adze.util.TextUtil;
import club.doki7.adze.util.ToString;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.TestOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


/// Core terms in locally nameless representation.
@PreferFactory({"konst", "local", "bound", "app", "lam", "pi", "univ"})
public sealed interface Term extends ILocated, ToString<List<String>> {
    /// A variable term refers to a global constant, a local variable, or a bound variable.
    ///
    /// Variables are the only nodes inspected during substitution, opening, and closing; every
    /// other node is rebuilt unchanged, except that descending under a binder shifts the
    /// de Bruijn depth.
    sealed interface Var extends Term permits NamedVar, Bound {}

    /// A named variable term refers to a global constant or a local variable.
    ///
    /// Named variables are identified by their "name"s in locally nameless representation, and can
    /// enter contexts (and elaborator scopes).
    sealed interface NamedVar extends Var permits Const, Local {}

    /// A binder term binds a variable of specific type in its body.
    ///
    /// There are two kinds of binders: lambda abstractions and dependent function types (Π-types).
    /// Locally nameless representation operations manipulates binders in similar way: bind a、
    /// variable of specific type in the context, opens the body with the newly bound variable, and
    /// then operate on the opened body.
    sealed interface Binder<T extends Binder<T>> extends Term permits Lam, Pi {
        String varName();

        Term type();

        Term body();

        T recreate(String varName, Term type, Term body, SourceLoc loc);
    }

    /// An unique {@link Local} variable identifier utilizing JVM object identity.
    @ObjectIdentity
    @PreferFactory("Term.localId")
    final class LocalId {
        public String name() {
            return name;
        }

        @Override
        public String toString() {
            return name;
        }

        private LocalId(String name) {
            this.name = name;
        }

        private final String name;
    }

    /// Compare two terms by syntactic α-equivalence.
    ///
    /// Bound variables are compared by their de Bruijn indices, free variables by object identity,
    /// whilst binder names and source locations are ignored. This deliberately departs from the
    /// default Java `record` contract, which compares all components.
    boolean equals(Object o);

    record Const(String name, SourceLoc loc) implements NamedVar {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            sb.append(name);
        }

        @Override
        public String toString() {
            return name;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Const(String name1, _) && name.equals(name1);
        }

        @Override
        public int hashCode() {
            return name.hashCode();
        }
    }

    record Local(LocalId id, SourceLoc loc) implements NamedVar {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            sb.append(id);
        }

        @Override
        public String toString() {
            return id.toString();
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Local(LocalId id1, _) && id == id1;
        }

        @Override
        public int hashCode() {
            return id.hashCode();
        }
    }

    record Bound(int dbi, SourceLoc loc) implements Var {
        public Bound {
            assert dbi >= 0;
        }

        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            int idx = cx.size() - dbi - 1;
            if (idx < 0 || idx >= cx.size()) {
                sb.append(TextUtil.subscriptNum("D", dbi));
            } else {
                sb.append(TextUtil.subscriptNum(cx.get(idx), dbi));
            }
        }

        @Override
        public String toString() {
            return TextUtil.subscriptNum("D", dbi);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Bound(int dbi1, _) && dbi == dbi1;
        }

        @Override
        public int hashCode() {
            return Integer.hashCode(dbi);
        }
    }

    record App(Term func, ImmutableSeq<Term> spine, SourceLoc loc) implements Term {
        public App {
            assert !(func instanceof App) : "App must be flattened";
            assert !spine.isEmpty() : "Spine must not be empty";
        }

        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            if (func instanceof Lam || func instanceof Pi) {
                sb.append('(');
                func.toString(cx, sb);
                sb.append(')');
            } else {
                func.toString(cx, sb);
            }

            for (Term arg : spine) {
                sb.append(' ');
                if (arg instanceof Lam || arg instanceof Pi || arg instanceof App) {
                    sb.append('(');
                    arg.toString(cx, sb);
                    sb.append(')');
                } else {
                    arg.toString(cx, sb);
                }
            }
        }

        @Override
        public String toString() {
            return ToString.toString(new ArrayList<>(), this);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof App(Term func1, ImmutableSeq<Term> spine1, _)
                   && func.equals(func1)
                   && spine.equals(spine1);
        }

        @Override
        public int hashCode() {
            return Objects.hash(func, spine);
        }
    }

    record Lam(String varName, Term type, Term body, SourceLoc loc) implements Binder<Lam> {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            sb.append("λ(").append(varName).append(" : ");
            type.toString(cx, sb);
            sb.append("). ");
            cx.add(varName);
            body.toString(cx, sb);
            cx.removeLast();
        }

        @Override
        public Lam recreate(String varName, Term type, Term body, SourceLoc loc) {
            return new Lam(varName, type, body, loc);
        }

        @Override
        public String toString() {
            return ToString.toString(new ArrayList<>(), this);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Lam(_, Term type1, Term body1, _)
                   && type.equals(type1)
                   && body.equals(body1);
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, body);
        }
    }

    record Pi(String varName, Term type, Term body, SourceLoc loc) implements Binder<Pi> {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            sb.append("∀(").append(varName).append(" : ");
            type.toString(cx, sb);
            sb.append("). ");
            cx.add(varName);
            body.toString(cx, sb);
            cx.removeLast();
        }

        @Override
        public Pi recreate(String varName, Term type, Term body, SourceLoc loc) {
            return new Pi(varName, type, body, loc);
        }

        @Override
        public String toString() {
            return ToString.toString(new ArrayList<>(), this);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Pi(_, Term type1, Term body1, _)
                   && type.equals(type1)
                   && body.equals(body1);
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, body);
        }
    }

    record Univ(SourceLoc loc) implements Term {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            sb.append("Type");
        }

        @Override
        public String toString() {
            return "Type";
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Univ;
        }

        @Override
        public int hashCode() {
            return Univ.class.hashCode();
        }
    }

    static LocalId localId(String name) {
        return new LocalId(name);
    }

    static Const konst(String name, SourceLoc loc) {
        return new Const(name, loc);
    }

    static Local local(LocalId id, SourceLoc loc) {
        return new Local(id, loc);
    }

    static Bound bound(int dbi, SourceLoc loc) {
        return new Bound(dbi, loc);
    }

    static Term app(Term func, ImmutableSeq<Term> spine, SourceLoc loc) {
        return func instanceof Term.App(Term func1, ImmutableSeq<Term> spine1, _)
            ? new Term.App(func1, spine1.concat(spine), loc)
            : new Term.App(func, spine, loc);
    }

    static Term app(Term func, Term arg, SourceLoc loc) {
        return app(func, ImmutableSeq.of(arg), loc);
    }

    static Lam lam(String varName, Term type, Term body, SourceLoc loc) {
        return new Lam(varName, type, body, loc);
    }

    static Pi pi(String varName, Term type, Term body, SourceLoc loc) {
        return new Pi(varName, type, body, loc);
    }

    static Univ univ(SourceLoc loc) {
        return new Univ(loc);
    }

    Univ UNIV = univ(SourceLoc.NIL);

    @TestOnly
    static Local local(LocalId id) {
        return local(id, SourceLoc.NIL);
    }

    @TestOnly
    static Local local(String name) {
        return local(localId(name), SourceLoc.NIL);
    }

    @TestOnly
    static Const konst(String name) {
        return konst(name, SourceLoc.NIL);
    }

    @TestOnly
    static Bound bound(int dbi) {
        return bound(dbi, SourceLoc.NIL);
    }

    @TestOnly
    static Lam lam(String varName, Term type, Term body) {
        return new Lam(varName, type, body, SourceLoc.NIL);
    }

    @TestOnly
    static Pi pi(String varName, Term type, Term body) {
        return new Pi(varName, type, body, SourceLoc.NIL);
    }

    @TestOnly
    static Term app(Term func, Term ...spine) {
        assert spine.length > 0 : "Should not call app with empty spine";
        Term lastSpine = spine[spine.length - 1];
        return app(func, ImmutableSeq.of(spine), SourceLoc.span(func.loc(), lastSpine.loc()));
    }
}
