package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.util.Pair;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;


public enum Checker {
    ;

    public enum DefEq {
        YES, NO;

        public static DefEq from(boolean b) {
            return b ? YES : NO;
        }
    }

    public static DefEq defEq(Context cx, @Closed Term term1, @Closed Term term2) {
        term1 = whnf(cx, term1);
        term2 = whnf(cx, term2);

        return switch (Pair.of(term1, term2)) {
            case Pair(Term.Univ _, Term.Univ _) -> DefEq.YES;
            case Pair(Term.Var(Name name1, _), Term.Var(Name name2, _)) -> {
                assert !(name1 instanceof Name.Bound) : "Bound variable in @Closed term: " + term1;
                assert !(name2 instanceof Name.Bound) : "Bound variable in @Closed term: " + term2;
                yield DefEq.from(name1.equals(name2));
            }
            case Pair(Term.App(Term func1, ImmutableSeq<Term> spine1, _),
                      Term.App(Term func2, ImmutableSeq<Term> spine2, _)) -> {
                if (spine1.size() != spine2.size() || defEq(cx, func1, func2) == DefEq.NO) {
                    yield DefEq.NO;
                }

                for (int i = 0; i < spine1.size(); i++) {
                    if (defEq(cx, spine1.get(i), spine2.get(i)) == DefEq.NO) {
                        yield DefEq.NO;
                    }
                }

                yield DefEq.YES;
            }
            case Pair(Term.Binder<?> binder1, Term.Binder<?> binder2) -> {
                if (binder1.getClass() != binder2.getClass()) {
                    yield DefEq.NO;
                }

                if (defEq(cx, binder1.type(), binder2.type()) == DefEq.NO) {
                    yield DefEq.NO;
                }

                Name.Free var = Name.free(binder1.varName());
                Context cxBody = cx.fork().register(var, binder1.type());
                yield defEq(cxBody, open(binder1.body(), var), open(binder2.body(), var));
            }
            case Pair(Term.Lam(String varName, Term type, Term body, _), Term other) -> {
                Name.Free var = Name.free(varName);
                Context cxBody = cx.fork().register(var, type);
                yield defEq(cxBody,
                            open(body, var),
                            Term.app(other, Term.var(var, other.loc()), other.loc()));
            }
            case Pair(Term other, Term.Lam lam) -> defEq(cx, lam, other);
            default -> DefEq.NO;
        };
    }

    public static @Closed Term whnf(Context cx, @Closed Term term) {
        return switch (term) {
            case Term.Binder<?> _, Term.Univ _ -> term;
            case Term.Var(Name.Free name, _) -> {
                Context.Entry entry = cx.expectFree(name);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield whnf(cx, entry.value());
                }
            }
            case Term.Var(Name.Const name, _) -> {
                Context.Entry entry = cx.expectConst(name);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield whnf(cx, entry.value());
                }
            }
            case Term.Var(Name.Bound _, _) ->
                throw new AssertionError("Bound variable in @Closed term: " + term);
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term head = whnf(cx, func);
                int index = 0;
                while (index < args.size() && head instanceof Term.Lam lam) {
                    head = whnf(cx, instBinder(lam, args.get(index)));
                    index++;
                }
                yield index == args.size() ? head : Term.app(head, args.drop(index), loc);
            }
        };
    }

    public static @Closed Term nf(Context cx, @Closed Term term) {
        return switch (term) {
            case Term.Univ _ -> term;
            case Term.Var(Name.Free name, _) -> {
                Context.Entry entry = cx.expectFree(name);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield nf(cx, entry.value());
                }
            }
            case Term.Var(Name.Const name, _) -> {
                Context.Entry entry = cx.expectConst(name);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield nf(cx, entry.value());
                }
            }
            case Term.Var(Name.Bound _, _) ->
                throw new AssertionError("Bound variable in @Closed term: " + term);
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term iter = nf(cx, func);
                ImmutableSeq<Term> newArgs = args.map(arg -> nf(cx, arg));
                int index = 0;
                while (index < newArgs.size() && iter instanceof Term.Lam lam) {
                    iter = nf(cx, instBinder(lam, newArgs.get(index)));
                    index++;
                }
                yield index == newArgs.size() ? iter : Term.app(iter, newArgs.drop(index), loc);
            }
            case Term.Binder<?> binder -> {
                Term newType = nf(cx, binder.type());
                Name.Free var = Name.free(binder.varName());
                Context cxBody = cx.fork().register(var, newType);
                Term newBody = close(nf(cxBody, open(binder.body(), var)), var);
                yield binder.recreate(binder.varName(), newType, newBody, binder.loc());
            }
        };
    }

    /// Computes the βη-normal form: the {@linkplain #nf β-normal form} with every η-redex
    /// {@linkplain #etaContract contracted}.
    ///
    /// Two well-typed terms of the same type are {@linkplain #defEq definitionally equal} iff
    /// their βη-normal forms are α-equivalent ({@link Term#equals}. Only makes sense for
    /// well-typed terms; see {@link #etaContract}.
    public static @Closed Term nfEta(Context cx, @Closed Term term) {
        return etaContract(nf(cx, term));
    }

    /// Contracts every η-redex `λx:A. f a₁ … aₙ x` (where `x` does not occur in
    /// `f a₁ … aₙ`) to `f a₁ … aₙ`, bottom-up.
    ///
    /// Intended to be applied to the result of {@link #nf}, yielding a βη-normal form usable as
    /// a reference for {@link #defEq}. In a β-normal term every application head is rigid, so
    /// contraction never creates new β-redexes and a single bottom-up pass suffices.
    ///
    /// Contraction discards the domain annotation `A`, so the result only makes sense
    /// for well-typed terms.
    public static @Closed Term etaContract(@Closed Term term) {
        return switch (term) {
            case Term.Var _, Term.Univ _ -> term;
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) ->
                Term.app(etaContract(func), args.map(Checker::etaContract), loc);
            case Term.Binder<?> binder -> {
                Term newType = etaContract(binder.type());
                Name.Free var = Name.free(binder.varName());
                Term newBody = etaContract(open(binder.body(), var));
                if (binder instanceof Term.Lam
                    && newBody instanceof Term.App(Term func,
                                                   ImmutableSeq<Term> args,
                                                   SourceLoc loc)
                    && args.getLast() instanceof Term.Var(Name.Free last, _)
                    && last == var)
                {
                    Term rest = args.size() == 1
                        ? func
                        : Term.app(func, args.dropLast(1), loc);
                    if (!occurs(rest, var)) {
                        yield rest;
                    }
                }
                yield binder.recreate(binder.varName(), newType, close(newBody, var), binder.loc());
            }
        };
    }

    private static boolean occurs(Term term, Name.Free name) {
        return switch (term) {
            case Term.Var(Name name1, _) -> name1 == name;
            case Term.Univ _ -> false;
            case Term.App(Term func, ImmutableSeq<Term> args, _) ->
                occurs(func, name) || args.anyMatch(arg -> occurs(arg, name));
            case Term.Binder<?> binder ->
                occurs(binder.type(), name) || occurs(binder.body(), name);
        };
    }

    @FunctionalInterface
    public interface SubstPred {
        boolean test(Term.Var var, int depth);
    }

    @FunctionalInterface
    public interface SubstTransform {
        Term apply(Term.Var var, int depth);
    }

    public static @Closed Term subst(@Closed Term term, SubstPred pred, SubstTransform trans) {
        return subst(term, pred, trans, 0);
    }

    public static @Closed Term open(@Closed Term term, Name.Free name) {
        SubstPred pred = (var, depth) -> var.name() instanceof Name.Bound(int dbi) && dbi == depth;
        SubstTransform trans = (var, _) -> Term.var(name, var.loc());
        return subst(term, pred, trans);
    }

    public static @Closed Term close(@Closed Term term, Name.Free name) {
        SubstPred pred = (var, _) -> var.name() instanceof Name.Free name1 && name1 == name;
        SubstTransform trans = (var, depth) -> Term.var(Name.bound(depth), var.loc());
        return subst(term, pred, trans);
    }

    public static @Closed Term inst(Term body, @Closed Term image) {
        SubstPred pred = (var, depth) -> var.name() instanceof Name.Bound(int dbi) && dbi == depth;
        SubstTransform trans = (_, _) -> image;
        return subst(body, pred, trans);
    }

    public static @Closed Term instBinder(Term.Binder<?> binder, @Closed Term image) {
        return inst(binder.body(), image);
    }

    private static @Closed Term subst(Term term, SubstPred pred, SubstTransform trans, int depth) {
        return switch (term) {
            case Term.Var var -> {
                if (pred.test(var, depth)) {
                    yield trans.apply(var, depth);
                } else {
                    yield term;
                }
            }
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term newFunc = subst(func, pred, trans, depth);
                ImmutableSeq<Term> newArgs = args.map(arg -> subst(arg, pred, trans, depth));
                yield Term.app(newFunc, newArgs, loc);
            }
            case Term.Binder<?> binder -> {
                Term newType = subst(binder.type(), pred, trans, depth);
                Term newBody = subst(binder.body(), pred, trans, depth + 1);
                yield binder.recreate(binder.varName(), newType, newBody, binder.loc());
            }
            default -> term;
        };
    }
}
