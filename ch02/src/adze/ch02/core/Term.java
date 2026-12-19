package adze.ch02.core;

import adze.ann.ObjectIdentity;
import adze.ann.PreferFactory;
import adze.util.ILocated;
import adze.util.SourceLoc;
import adze.util.TextUtil;
import adze.util.ToString;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.TestOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


/// Core terms in locally nameless representation.
@PreferFactory({"konst", "local", "bound", "meta", "app", "lam", "pi", "univ"})
public sealed interface Term extends ILocated, ToString<List<String>> {
    /// A variable term refers to a global constant, a local variable, or a bound variable.
    sealed interface Var extends Term permits NamedVar, Bound {}

    /// A named variable term refers to a global constant or a local variable.
    ///
    /// Named variables are identified by their "name"s in locally nameless representation, and can
    /// enter contexts (and elaborator scopes).
    sealed interface NamedVar<T extends NamedVar<T>> extends Var permits Const, Local {
        T updateLoc(SourceLoc loc);
    }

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

    /// Unique {@link Local} variable identifier utilizing JVM object identity.
    @ObjectIdentity
    @PreferFactory("Term.id")
    final class Id {
        public String name() {
            return name;
        }

        @Override
        public String toString() {
            return name;
        }

        private Id(String name) {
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

    record Const(String name, SourceLoc loc) implements NamedVar<Const> {
        @Override
        public Const updateLoc(SourceLoc loc) {
            return new Const(name, loc);
        }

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

    record Local(Id id, SourceLoc loc) implements NamedVar<Local> {
        @Override
        public Local updateLoc(SourceLoc loc) {
            return new Local(id, loc);
        }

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
            return o instanceof Local(Id id1, _) && id == id1;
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

    record Meta(Id id, SourceLoc loc) implements Term {
        @Override
        public void toString(List<String> strings, StringBuilder sb) {
            sb.append("?").append(id);
        }

        @Override
        public String toString() {
            return "?" + id;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Meta(Id id1, _) && id == id1;
        }

        @Override
        public int hashCode() {
            return id.hashCode();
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

    static Id id(String name) {
        return new Id(name);
    }

    static Const konst(String name, SourceLoc loc) {
        return new Const(name, loc);
    }

    static Local local(Id id, SourceLoc loc) {
        return new Local(id, loc);
    }

    static Bound bound(int dbi, SourceLoc loc) {
        return new Bound(dbi, loc);
    }

    static Meta meta(Id id, SourceLoc loc) {
        return new Meta(id, loc);
    }

    static Term app(Term func, ImmutableSeq<Term> spine, SourceLoc loc) {
        return func instanceof App(Term func1, ImmutableSeq<Term> spine1, _)
            ? new App(func1, spine1.concat(spine), loc)
            : new App(func, spine, loc);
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
    static Local local(Id id) {
        return local(id, SourceLoc.NIL);
    }

    @TestOnly
    static Local local(String name) {
        return local(id(name), SourceLoc.NIL);
    }

    @TestOnly
    static Const konst(String name) {
        return konst(name, SourceLoc.NIL);
    }

    @TestOnly
    static Meta meta(Id id) {
        return meta(id, SourceLoc.NIL);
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
