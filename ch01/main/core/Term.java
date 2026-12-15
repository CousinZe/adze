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


@PreferFactory({"var", "app", "lam", "pi", "univ"})
public sealed interface Term extends ILocated, ToString<List<String>> {
    record Var(Name name, SourceLoc loc) implements Term {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            if (name instanceof Name.Bound(int dbi)) {
                int idx = cx.size() - dbi - 1;
                if (idx < 0 || idx >= cx.size()) {
                    sb.append(TextUtil.subscriptNum("D", dbi));
                } else {
                    sb.append(cx.get(idx));
                }
            } else {
                sb.append(name);
            }
        }

        @Override
        public String toString() {
            return name.toString();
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
    }

    record Lam(String varName, Term type, Term body, SourceLoc loc) implements Term {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            sb.append("λ").append(varName).append(":");
            type.toString(cx, sb);
            sb.append(". ");
            cx.add(varName);
            body.toString(cx, sb);
            cx.removeLast();
        }

        @Override
        public String toString() {
            return ToString.toString(new ArrayList<>(), this);
        }
    }

    record Pi(String varName, Term type, Term body, SourceLoc loc) implements Term {
        @Override
        public void toString(List<String> cx, StringBuilder sb) {
            sb.append("∀").append(varName).append(":");
            type.toString(cx, sb);
            sb.append(". ");
            cx.add(varName);
            body.toString(cx, sb);
            cx.removeLast();
        }

        @Override
        public String toString() {
            return ToString.toString(new ArrayList<>(), this);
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
    }

    static Var var(Name name, SourceLoc loc) {
        return new Var(name, loc);
    }

    static Term app(Term func, ImmutableSeq<Term> spine) {
        return func instanceof Term.App(Term func1, ImmutableSeq<Term> spine1, SourceLoc loc)
            ? new Term.App(func1, spine1.concat(spine), SourceLoc.span(loc, spine.getLast().loc()))
            : new Term.App(func, spine, SourceLoc.span(func.loc(), spine.getLast().loc()));
    }

    static Term app(Term func, Term ...spine) {
        assert spine.length > 0 : "Should not call app with empty spine";
        return app(func, ImmutableSeq.of(spine));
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
    static Var var(Name name) {
        return new Var(name, SourceLoc.NIL);
    }

    @TestOnly
    static Lam lam(String varName, Term type, Term body) {
        return new Lam(varName, type, body, SourceLoc.NIL);
    }

    @TestOnly
    static Pi pi(String varName, Term type, Term body) {
        return new Pi(varName, type, body, SourceLoc.NIL);
    }
}
