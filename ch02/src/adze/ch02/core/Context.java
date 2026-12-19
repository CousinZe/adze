package adze.ch02.core;

import adze.ann.Closed;
import adze.ann.PreferFactory;
import adze.util.IdentityMap;
import kala.collection.immutable.ImmutableSeq;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;

import static adze.ann.Closed.Scope.GLOBAL;


/// Type checking context.
@PreferFactory("make")
public final class Context {
    public sealed interface LookupResult permits Entry, Builtin {
        Term type();
    }

    /// Variable's type and definition, if any.
    ///
    /// `value` is `null` for constants that were only declared (e.g., via postulating) and for
    /// locals introduced by binders, which makes them neutral.
    @PreferFactory("Context.register")
    public record Entry(Term type, @Nullable Term value) implements LookupResult {}

    /// A builtin intrinsic: a constant whose value is computed by host code instead of being
    /// given by a definition.
    ///
    /// Builtins let primitives such as natural number arithmetic reduce without an inductive type
    /// and its eliminator.
    ///
    /// Builtins form part of the kernel's trusted computing base (TCB): the kernel trusts both
    /// {@link #type()} and the reduct returned by {@link #reduce} without type checking either.
    /// Consequentially a builtin is only as sound as its implementation, and this interface must
    /// only be implemented inside this package.
    ///
    /// An implementation must ensure that:
    /// - {@link #type()} is a well-formed, globally closed type;
    /// - {@link #reduce} receives a well-typed, fully applied application of this builtin (see its
    ///   contract);
    /// - whenever {@link #reduce} returns a term, that term is well-typed in the same context and
    ///   definitionally equal to the original application.
    @PreferFactory("Context.register")
    public non-sealed interface Builtin extends LookupResult {
        /// The type of the builtin, which must be a well-formed, globally closed type.
        @Closed(GLOBAL) Term type();

        /// The expected length of the argument list for this builtin, must be positive.
        ///
        /// For zero-arity builtins, use a constant without value instead.
        int arity();

        /// Reduces an application of this builtin.
        ///
        /// The application `head args...` is expected to be well-typed in `cx`, and `args` has
        /// exactly {@link #arity()} elements. Arguments are passed as they appear in the
        /// application, unreduced; an implementation that matches on their shape should reduce
        /// them with {@link Reduce#whnf(Context, MContextR, Term)} first.
        ///
        /// The reduct is used as is, without type checking.
        ///
        /// @return the reduct, or `null` if an argument is not of a shape this builtin can reduce.
        @Nullable @Closed Term reduce(Context cx, MContextR mcx, Term.Const head,
                                      ImmutableSeq<Term> args);
    }

    /// Retrieves the builtin intrinsic with `name`.
    ///
    /// @return the registered builtin, or `null` if no builtin with `name` is registered.
    /// @see register(String, Builtin)
    /// @see expectBuiltin
    public @Nullable Builtin lookupBuiltin(String name) {
        return builtins.get(name);
    }

    /// Retrieves the builtin intrinsic with `name`, asserting that it is registered.
    ///
    /// @throws IllegalArgumentException when no builtin with `name` is registered.
    /// @see register(String, Builtin)
    /// @see lookupBuiltin(String)
    public Builtin expectBuiltin(String name) {
        @Nullable Builtin builtin = lookupBuiltin(name);
        if (builtin == null) {
            throw new IllegalArgumentException("Builtin not registered: " + name);
        }
        return builtin;
    }

    /// Retrieves the entry for a named variable, or `null` if it is not registered.
    ///
    /// @see expect
    /// @see lookupConst(String)
    /// @see lookupLocal(Term.Id)
    public @Nullable Entry lookup(Term.NamedVar<?> var) {
        return switch (var) {
            case Term.Const konst -> lookupConst(konst.name());
            case Term.Local local -> lookupLocal(local.id());
        };
    }

    public @Nullable Entry lookupConst(String name) {
        return consts.get(name);
    }

    public @Nullable Entry lookupLocal(Term.Id id) {
        return locals.get(id);
    }

    /// Retrieves the entry for a named variable, asserting that it is registered.
    ///
    /// @throws IllegalArgumentException when the named variable is not registered.
    /// @see lookup
    /// @see expectConst(String)
    /// @see expectLocal(Term.Id)
    public Entry expect(Term.NamedVar<?> var) {
        return switch (var) {
            case Term.Const konst -> expectConst(konst.name());
            case Term.Local local -> expectLocal(local.id());
        };
    }

    /// Retrieves the entry for a constant with `name`, asserting that it is registered.
    ///
    /// @throws IllegalArgumentException when the constant with `name` is not registered.
    public Entry expectConst(String name) {
        @Nullable Entry entry = lookupConst(name);
        if (entry == null) {
            throw new IllegalArgumentException("Constant not registered: " + name);
        }
        return entry;
    }

    /// Retrieves the entry for a local variable with `id`, asserting that it is registered.
    ///
    /// @throws IllegalArgumentException when the local variable with `id` is not registered.
    public Entry expectLocal(Term.Id id) {
        @Nullable Entry entry = lookupLocal(id);
        if (entry == null) {
            throw new IllegalArgumentException("Local variable not registered: " + id);
        }
        return entry;
    }

    /// Creates a fork of the current context.
    ///
    /// The builtin table and constant table are shared by reference: builtins and constants
    /// registered in either context after forking are visible in both. Locals added to the forked
    /// context do not affect the original.
    ///
    /// Typical use: fork, register a bound variable as a local, type-check the body, then
    /// discard the fork.
    public Context fork() {
        return new Context(builtins, consts, locals);
    }

    /// Creates an empty context.
    public static Context make() {
        return new Context(new HashMap<>(), new HashMap<>(), IdentityMap.empty());
    }

    /// Registers a builtin intrinsic `builtin` with `name`.
    ///
    /// This function is deliberately not public: builtin types and reducers are trusted and
    /// bypass the kernel's type checking, so only code in this package may register them.
    ///
    /// @throws IllegalArgumentException if `name` is already registered as a builtin or constant,
    ///         or if `builtin` has non-positive arity.
    Context register(String name, Builtin builtin) {
        if (builtin.arity() <= 0) {
            throw new IllegalArgumentException("Builtin must have positive arity: " + name);
        }

        checkBuiltinsAndConstants(name);
        builtins.put(name, builtin);
        return this;
    }

    /// Declares a constant `name` of type `type`, without a definition.
    ///
    /// @throws IllegalArgumentException if `name` is already registered as a builtin or constant.
    Context register(String name, @Closed(GLOBAL) Term type) {
        checkBuiltinsAndConstants(name);
        consts.put(name, new Entry(type, null));
        return this;
    }

    /// Defines a constant `name` of type `type` with value `value`.
    ///
    /// @throws IllegalArgumentException if `name` is already registered as a builtin or constant.
    Context register(String name, @Closed(GLOBAL) Term type, @Closed(GLOBAL) Term value) {
        checkBuiltinsAndConstants(name);
        consts.put(name, new Entry(type, value));
        return this;
    }

    /// Registers a local variable `id` of type `type`, without a definition.
    ///
    /// @throws IllegalArgumentException if `id` is already registered.
    Context register(Term.Id id, @Closed Term type) {
        checkLocals(id);
        locals = locals.put(id, new Entry(type, null));
        return this;
    }

    /// Registers a local variable `id` of type `type` with value `value`.
    ///
    /// @throws IllegalArgumentException if `id` is already registered.
    Context register(Term.Id id, @Closed Term type, @Closed Term value) {
        checkLocals(id);
        locals = locals.put(id, new Entry(type, value));
        return this;
    }

    private Context(HashMap<String, Builtin> builtins,
                    HashMap<String, Entry> consts,
                    IdentityMap<Term.Id, Entry> locals) {
        this.builtins = builtins;
        this.consts = consts;
        this.locals = locals;
    }

    private void checkBuiltinsAndConstants(String name) throws IllegalArgumentException {
        if (builtins.containsKey(name)) {
            throw new IllegalArgumentException("Builtin already registered: " + name);
        }
        if (consts.containsKey(name)) {
            throw new IllegalArgumentException("Constant already registered in: " + name);
        }
    }

    private void checkLocals(Term.Id id) throws IllegalArgumentException {
        if (locals.containsKey(id)) {
            throw new IllegalArgumentException("Local variable already registered: " + id);
        }
    }

    private final HashMap<String, Builtin> builtins;
    private final HashMap<String, @Closed(GLOBAL) Entry> consts;
    private IdentityMap<Term.Id, @Closed Entry> locals;
}
