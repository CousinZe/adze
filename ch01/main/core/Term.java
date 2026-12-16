package club.doki7.adze.ch01.core;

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
@PreferFactory({"var", "app", "lam", "pi", "univ"})
public sealed interface Term extends ILocated, ToString<List<String>> {
    /// A binder term binds a variable of specific type in its body.
    ///
    /// There are basically two kinds of binders: lambda abstractions and dependent function types
    /// (Π-types or forall-types). Locally nameless representation operations manipulates these
    /// two kinds of binders in similar ways: bind a variable of specific type in the context,
    /// opens the body with the newly bound variable, and then operate on the opened body.
    sealed interface Binder<T extends Binder<T>> extends Term permits Lam, Pi {
        String varName();

        Term type();

        Term body();

        T recreate(String varName, Term type, Term body, SourceLoc loc);
    }

    /// Compare two terms by syntactic α-equivalence.
    ///
    /// Bound variables are compared by their de Bruijn indices, free variables by object identity,
    /// whilst binder names and source locations are ignored. This deliberately departs from the
    /// default Java `record` contract, which compares all components.
    boolean equals(Object o);

    record Var(Name name, SourceLoc loc) implements Term {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            if (name instanceof Name.Bound(int dbi)) {
                int idx = cx.size() - dbi - 1;
                if (idx < 0 || idx >= cx.size()) {
                    sb.append(TextUtil.subscriptNum("D", dbi));
                } else {
                    sb.append(TextUtil.subscriptNum(cx.get(idx), dbi));
                }
            } else {
                sb.append(name);
            }
        }

        @Override
        public String toString() {
            return name.toString();
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Var(Name name1, _) && name.equals(name1);
        }

        @Override
        public int hashCode() {
            return name.hashCode();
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

    static Var var(Name name, SourceLoc loc) {
        return new Var(name, loc);
    }

    static Term app(Term func, ImmutableSeq<Term> spine, SourceLoc loc) {
        return func instanceof Term.App(Term func1, ImmutableSeq<Term> spine1, SourceLoc loc1)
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
    static Var var(int dbi) {
        return var(Name.bound(dbi), SourceLoc.NIL);
    }

    @TestOnly
    static Var free(String name) {
        return var(Name.free(name), SourceLoc.NIL);
    }

    @TestOnly
    static Var konst(String varName) {
        return var(Name.konst(varName), SourceLoc.NIL);
    }

    @TestOnly
    static Var bound(int dbi) {
        return var(Name.bound(dbi), SourceLoc.NIL);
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
