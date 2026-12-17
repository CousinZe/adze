package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.IdentityMap;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;

import static club.doki7.adze.ann.Closed.Scope.GLOBAL;


/// Type checking context.
@PreferFactory("make")
public final class Context {
    @PreferFactory("Context.register")
    public record Entry(Term type, @Nullable Term value) {}

    /// Retrieves the entry for a named variable, asserting that it is registered.
    ///
    /// @throws IllegalArgumentException when the named variable is not registered.
    /// @see expectConst(String)
    /// @see expectLocal(Term.LocalId)
    public Entry expect(Term.NamedVar var) {
        return switch (var) {
            case Term.Const konst -> expectConst(konst.name());
            case Term.Local local -> expectLocal(local.id());
        };
    }

    /// Retrieves the entry for a constant with `name`, asserting that it is registered.
    ///
    /// @throws IllegalArgumentException when the constant with `name` is not registered.
    public Entry expectConst(String name) {
        @Nullable Entry entry = consts.get(name);
        if (entry == null) {
            throw new IllegalArgumentException("Constant not registered: " + name);
        }
        return entry;
    }

    /// Retrieves the entry for a local variable with `id`, asserting that it is registered.
    ///
    /// @throws IllegalArgumentException when the local variable with `id` is not registered.
    public Entry expectLocal(Term.LocalId id) {
        @Nullable Entry entry = locals.get(id);
        if (entry == null) {
            throw new IllegalArgumentException("Local variable not registered: " + id);
        }
        return entry;
    }

    /// Creates a fork of the current context.
    ///
    /// The constant table is shared by reference: constants registered in either context after
    /// forking are visible in both. Local variable entries use a persistent map, so locals added
    /// to the fork do not affect the original.
    ///
    /// Typical use: fork, register a bound variable as a local, type-check the body, then
    /// discard the fork.
    public Context fork() {
        return new Context(consts, locals);
    }

    public static Context make() {
        return new Context();
    }

    Context register(String name, @Closed(GLOBAL) Term type) {
        if (consts.containsKey(name)) {
            throw new IllegalArgumentException("Constant already registered in context: " + name);
        }
        consts.put(name, new Entry(type, null));
        return this;
    }

    Context register(String name, @Closed(GLOBAL) Term type, @Closed(GLOBAL) Term value) {
        if (consts.containsKey(name)) {
            throw new IllegalArgumentException("Constant already registered in context: " + name);
        }
        consts.put(name, new Entry(type, value));
        return this;
    }

    Context register(Term.LocalId id, @Closed Term type) {
        if (locals.containsKey(id)) {
            throw new IllegalArgumentException("Local variable already registered in context: " + id);
        }
        locals = locals.put(id, new Entry(type, null));
        return this;
    }

    Context register(Term.LocalId id, @Closed Term type, @Closed Term value) {
        if (locals.containsKey(id)) {
            throw new IllegalArgumentException("Local variable already registered in context: " + id);
        }
        locals = locals.put(id, new Entry(type, value));
        return this;
    }

    private Context() {
        HashMap<String, Entry> consts = new HashMap<>();
        this(consts, IdentityMap.empty());
    }

    private Context(HashMap<String, Entry> consts, IdentityMap<Term.LocalId, Entry> locals) {
        this.consts = consts;
        this.locals = locals;
    }

    private final HashMap<String, @Closed(GLOBAL) Entry> consts;
    private IdentityMap<Term.LocalId, @Closed Entry> locals;
}
