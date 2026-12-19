package adze.ch01.core;

import org.jetbrains.annotations.Nullable;

import adze.ann.Closed;
import adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;

import static adze.ch01.core.Reduce.close;
import static adze.ch01.core.Reduce.inst;
import static adze.ch01.core.Reduce.open;


/// Full β- and βη-normalisation helpers used as test oracles for core tests.
final class NormalForm {
    /// Computes the β-normal form: the term obtained by repeatedly contracting β-redexes until
    /// no more remain.
    static @Closed Term nf(Context cx, @Closed Term term) {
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
                Term.Id var = Term.id(binder.varName());
                Context cxBody = cx.fork().register(var, newType);
                Term newBody = close(nf(cxBody, open(binder, var)), var);
                yield binder.recreate(binder.varName(), newType, newBody, binder.loc());
            }
        };
    }

    /// Computes the βη-normal form: the {@linkplain #nf β-normal form} with every η-redex
    /// {@linkplain #etaContract contracted}.
    ///
    /// Two well-typed terms of the same type are {@linkplain Checker#defEq definitionally equal}
    /// iff their βη-normal forms are α-equivalent ({@link Term#equals}). Only makes sense for
    /// well-typed terms; see {@link #etaContract}.
    static @Closed Term nfEta(Context cx, @Closed Term term) {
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
    static @Closed Term etaContract(@Closed Term term) {
        return switch (term) {
            case Term.Var _, Term.Univ _ -> term;
            case Term.App(Term func, ImmutableSeq<Term> args, SourceLoc loc) ->
                Term.app(etaContract(func), args.map(NormalForm::etaContract), loc);
            case Term.Binder<?> binder -> {
                Term newType = etaContract(binder.type());
                Term.Id var = Term.id(binder.varName());
                Term newBody = etaContract(open(binder, var));
                if (binder instanceof Term.Lam
                    && newBody instanceof Term.App(Term func,
                                                   ImmutableSeq<Term> args,
                                                   SourceLoc loc)
                    && args.getLast() instanceof Term.Local(Term.Id last, _)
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

    private static boolean occurs(Term term, Term.Id id) {
        return switch (term) {
            case Term.Local(Term.Id id1, _) -> id1 == id;
            case Term.Const _, Term.Bound _, Term.Univ _ -> false;
            case Term.App(Term func, ImmutableSeq<Term> args, _) ->
                occurs(func, id) || args.anyMatch(arg -> occurs(arg, id));
            case Term.Binder<?> binder ->
                occurs(binder.type(), id) || occurs(binder.body(), id);
        };
    }

    private NormalForm() {
        throw new AssertionError("No " + NormalForm.class.getCanonicalName() + " instances");
    }
}
