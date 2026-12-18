package club.doki7.adze.ch02.core;


import club.doki7.adze.ann.Closed;
import club.doki7.adze.ch02.core.Checker;
import club.doki7.adze.ch02.core.Context;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;


public final class Reduce {
    /// Computes the weak head normal form.
    ///
    /// A term is in weak head normal form when its irreducible head is exposed: the outermost
    /// form is a universe, a binder, or a neutral application headed by a variable that has no
    /// definition to unfold. Arguments of a neutral application and bodies of binders are left
    /// unreduced.
    ///
    /// By stopping at weak head normal form instead of reducing to normal form,
    /// {@link Checker#defEq} can detect mismatching heads as soon as possible, without computing
    /// both terms in full.
    ///
    /// @throws IllegalArgumentException if `term` contains a `Bound` variable or mentions a
    ///         constant or local variable that is not registered in `cx`.
    public static @Closed Term whnf(Context cx, @Closed Term term) {
        return switch (term) {
            case Term.Binder<?> _, Term.Univ _ -> term;
            case Term.NamedVar var -> {
                if (var instanceof Term.Const(String name, _) && cx.lookupBuiltin(name) != null) {
                    yield term;
                }

                Context.Entry entry = cx.expect(var);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield whnf(cx, entry.value());
                }
            }
            case Term.Bound _ ->
                throw new IllegalArgumentException("Bound variable in @Closed term: " + term);
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term head = whnf(cx, func);
                int index = 0;
                while (index < args.size()) {
                    if (head instanceof Term.Lam lam) {
                        head = whnf(cx, inst(lam, args.get(index)));
                        index++;
                    }
                    else if (head instanceof Term.Const konst
                             && cx.lookupBuiltin(konst.name()) instanceof Context.Builtin builtin) {
                        if (builtin.arity() > args.size() - index) {
                            break;
                        }

                        @Nullable Term reduct =
                            builtin.reduce(cx, konst, args.drop(index).take(builtin.arity()));
                        if (reduct == null) {
                            break;
                        }

                        head = whnf(cx, reduct);
                        index += builtin.arity();
                    }
                    else {
                        break;
                    }
                }
                yield index == args.size() ? head : Term.app(head, args.drop(index), loc);
            }
        };
    }

    /// Computes the β-normal form: the term obtained by repeatedly contracting β-redexes until
    /// no more remain.
    public static @Closed Term nf(Context cx, @Closed Term term) {
        return switch (term) {
            case Term.Univ _ -> term;
            case Term.NamedVar var -> {
                if (var instanceof Term.Const(String name, _) && cx.lookupBuiltin(name) != null) {
                    yield term;
                }

                Context.Entry entry = cx.expect(var);
                if (entry.value() == null) {
                    yield term;
                } else {
                    yield nf(cx, entry.value());
                }
            }
            case Term.Bound _ ->
                throw new IllegalArgumentException("Bound variable in @Closed term: " + term);
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term iter = nf(cx, func);
                ImmutableSeq<Term> newArgs = args.map(arg -> nf(cx, arg));
                int index = 0;
                while (index < newArgs.size()) {
                    if (iter instanceof Term.Lam lam) {
                        iter = nf(cx, inst(lam, newArgs.get(index)));
                        index++;
                    }
                    else if (iter instanceof Term.Const konst
                             && cx.lookupBuiltin(konst.name()) instanceof Context.Builtin builtin) {
                        if (builtin.arity() > newArgs.size() - index) {
                            break;
                        }

                        @Nullable Term reduct =
                            builtin.reduce(cx, konst, newArgs.drop(index).take(builtin.arity()));
                        if (reduct == null) {
                            break;
                        }

                        iter = nf(cx, reduct);
                        index += builtin.arity();
                    }
                    else {
                        break;
                    }
                }
                yield index == newArgs.size() ? iter : Term.app(iter, newArgs.drop(index), loc);
            }
            case Term.Binder<?> binder -> {
                Term newType = nf(cx, binder.type());
                Term.LocalId var = Term.localId(binder.varName());
                Context cxBody = cx.fork().register(var, newType);
                Term newBody = close(nf(cxBody, open(binder, var)), var);
                yield binder.recreate(newType, newBody);
            }
        };
    }

    /// Computes the βη-normal form: the {@linkplain #nf β-normal form} with every η-redex
    /// {@linkplain #etaContract contracted}.
    ///
    /// Two well-typed terms of the same type are {@linkplain Checker#defEq definitionally equal}
    /// iff their βη-normal forms are α-equivalent ({@link Term#equals}. Only makes sense for
    /// well-typed terms; see {@link #etaContract}.
    public static @Closed Term nfEta(Context cx, @Closed Term term) {
        return etaContract(nf(cx, term));
    }

    /// Contracts every η-redex `λx:A. f a₁ … aₙ x` (where `x` does not occur in
    /// `f a₁ … aₙ`) to `f a₁ … aₙ`, bottom-up.
    ///
    /// Intended to be applied to the result of {@link #nf}, yielding a βη-normal form usable as
    /// a reference for {@link Checker#defEq}. In a β-normal term every application head is rigid,
    /// so contraction never creates new β-redexes and a single bottom-up pass suffices.
    ///
    /// Contraction discards the domain annotation `A`, so the result only makes sense
    /// for well-typed terms.
    public static @Closed Term etaContract(@Closed Term term) {
        return switch (term) {
            case Term.Var _, Term.Univ _ -> term;
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) ->
                Term.app(etaContract(func), args.map(Reduce::etaContract), loc);
            case Term.Binder<?> binder -> {
                Term newType = etaContract(binder.type());
                Term.LocalId var = Term.localId(binder.varName());
                Term newBody = etaContract(open(binder, var));
                if (binder instanceof Term.Lam
                    && newBody instanceof Term.App(Term func,
                                                   ImmutableSeq<Term> args,
                                                   SourceLoc loc)
                    && args.getLast() instanceof Term.Local(Term.LocalId last, _)
                    && last == var)
                {
                    Term rest = args.size() == 1
                        ? func
                        : Term.app(func, args.dropLast(1), loc);
                    if (!occurs(rest, var)) {
                        yield rest;
                    }
                }
                yield binder.recreate(newType, close(newBody, var));
            }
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

    /// Applies `trans` to every variable matched by `pred`, tracking binder depth.
    public static Term subst(Term term, SubstPred pred, SubstTransform trans) {
        return subst(term, pred, trans, 0);
    }

    /// Opens the body of `binder` by replacing references to its bound variable with `id`.
    ///
    /// `id` must be fresh for `binder`. The returned term is locally closed.
    public static @Closed Term open(Term.@Closed Binder<?> binder, Term.LocalId id) {
        SubstPred pred = (var, depth) -> var instanceof Term.Bound(int dbi, _) && dbi == depth;
        SubstTransform trans = (var, _) -> Term.local(id, var.loc());
        return subst(binder.body(), pred, trans);
    }

    /// Closes `term` over `id`, replacing occurrences of `id` with the bound variable
    /// corresponding to its binder.
    ///
    /// The returned term is a binder body and is not locally closed, its outermost bound variable
    /// refers to the expected enclosing binder. The common use pattern is to immediately rebuild
    /// the body into a binder: `close` followed by `recreate` is the dual of {@link #open}.
    public static Term close(@Closed Term term, Term.LocalId id) {
        SubstPred pred = (var, _) -> var instanceof Term.Local(Term.LocalId id1, _) && id1 == id;
        SubstTransform trans = (var, depth) -> Term.bound(depth, var.loc());
        return subst(term, pred, trans);
    }

    /// Instantiates the outermost bound variable of `binder` with the locally closed `image`.
    public static @Closed Term inst(Term.@Closed Binder<?> binder, @Closed Term image) {
        SubstPred pred = (var, depth) -> var instanceof Term.Bound(int dbi, _) && dbi == depth;
        SubstTransform trans = (_, _) -> image;
        return subst(binder.body(), pred, trans);
    }

    private static Term subst(Term term, SubstPred pred, SubstTransform trans, int depth) {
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

    private static boolean occurs(Term term, Term.LocalId id) {
        return switch (term) {
            case Term.Local(Term.LocalId id1, _) -> id1 == id;
            case Term.Const _, Term.Bound _, Term.Univ _ -> false;
            case Term.App(Term func, ImmutableSeq<Term> args, _) ->
                occurs(func, id) || args.anyMatch(arg -> occurs(arg, id));
            case Term.Binder<?> binder ->
                occurs(binder.type(), id) || occurs(binder.body(), id);
        };
    }

    private Reduce() {
        throw new AssertionError("No " + Reduce.class.getSimpleName() + " instances");
    }
}
