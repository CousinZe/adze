package club.doki7.adze.ch02.core;


import club.doki7.adze.ann.Closed;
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
    public static @Closed Term whnf(Context cx, MContextR mcx, @Closed Term term) {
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
                    yield whnf(cx, mcx, entry.value());
                }
            }
            case Term.Bound _ ->
                throw new IllegalArgumentException("Bound variable in @Closed term: " + term);
            case Term.Meta(Term.Id id, _) ->
                (mcx.expect(id).term() instanceof Term t) ? whnf(cx, mcx, t) : term;
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) -> {
                Term head = whnf(cx, mcx, func);
                int index = 0;
                while (index < args.size()) {
                    if (head instanceof Term.Lam lam) {
                        head = whnf(cx, mcx, inst(lam, args.get(index)));
                        index++;
                    }
                    else if (head instanceof Term.Const konst
                             && cx.lookupBuiltin(konst.name()) instanceof Context.Builtin builtin) {
                        if (builtin.arity() > args.size() - index) {
                            break;
                        }

                        @Nullable Term reduct =
                            builtin.reduce(cx, mcx, konst, args.drop(index).take(builtin.arity()));
                        if (reduct == null) {
                            break;
                        }

                        head = whnf(cx, mcx, reduct);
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
    public static @Closed Term open(Term.@Closed Binder<?> binder, Term.Id id) {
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
    public static Term close(@Closed Term term, Term.Id id) {
        SubstPred pred = (var, _) -> var instanceof Term.Local(Term.Id id1, _) && id1 == id;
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

    private Reduce() {
        throw new AssertionError("No " + Reduce.class.getSimpleName() + " instances");
    }
}
