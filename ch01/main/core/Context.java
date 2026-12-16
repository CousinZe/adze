package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.IdentityMap;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;

import static club.doki7.adze.ann.Closed.Scope.GLOBAL;


@PreferFactory("make")
public final class Context {
    @PreferFactory("Context.register")
    public record Entry(Term type, @Nullable Term value) {}

    public Entry expectConst(String name) {
        @Nullable Entry entry = consts.get(name);
        assert entry != null : "Constant not previously registered in context: " + name;
        return entry;
    }

    public Entry expectLocal(Term.LocalId id) {
        @Nullable Entry entry = locals.get(id);
        assert entry != null : "Local variable not previously registered in context: " + id;
        return entry;
    }

    public Context register(String name, @Closed(GLOBAL) Term type) {
        assert !consts.containsKey(name) : "Constant already registered in context: " + name;
        consts.put(name, new Entry(type, null));
        return this;
    }

    public Context register(String name, @Closed(GLOBAL) Term type,
                            @Closed(GLOBAL) Term value)
    {
        assert !consts.containsKey(name) : "Constant already registered in context: " + name;
        consts.put(name, new Entry(type, value));
        return this;
    }

    public Context register(Term.LocalId id, @Closed Term type) {
        assert !locals.containsKey(id) : "Local variable already registered in context: " + id;
        locals = locals.put(id, new Entry(type, null));
        return this;
    }

    public Context register(Term.LocalId id, @Closed Term type, @Closed Term value) {
        assert !locals.containsKey(id) : "Local variable already registered in context: " + id;
        locals = locals.put(id, new Entry(type, value));
        return this;
    }

    public Context fork() {
        return new Context(consts, locals);
    }

    public static Context make() {
        return new Context();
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
