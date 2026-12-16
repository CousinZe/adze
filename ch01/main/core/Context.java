package club.doki7.adze.ch01.core;

import club.doki7.adze.ann.Closed;
import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.IdentityMap;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static club.doki7.adze.ann.Closed.Scope.GLOBAL;


@PreferFactory("make")
public final class Context {
    @PreferFactory("Context.register")
    public record Entry(Term type, @Nullable Term value) {}

    public Map<Name.Const, Entry> consts() {
        return constsView;
    }

    public IdentityMap<Name.Free, Entry> freeVars() {
        return freeVars;
    }

    public Entry expectConst(Name.Const name) {
        @Nullable Entry entry = consts.get(name);
        assert entry != null : "Constant not previously registered in context: " + name;
        return entry;
    }

    public Entry expectFree(Name.Free name) {
        @Nullable Entry entry = freeVars.get(name);
        assert entry != null : "Free variable not previously registered in context: " + name;
        return entry;
    }

    public Context register(Name.Const name, @Closed(GLOBAL) Term type) {
        assert !consts.containsKey(name) : "Constant already registered in context: " + name;
        consts.put(name, new Entry(type, null));
        return this;
    }

    public Context register(Name.Const name, @Closed(GLOBAL) Term type,
                            @Closed(GLOBAL) Term value)
    {
        assert !consts.containsKey(name) : "Constant already registered in context: " + name;
        consts.put(name, new Entry(type, value));
        return this;
    }

    public Context register(Name.Free name, @Closed Term type) {
        assert !freeVars.containsKey(name) : "Free variable already registered in context: " + name;
        freeVars = freeVars.put(name, new Entry(type, null));
        return this;
    }

    public Context register(Name.Free name, @Closed Term type, @Closed Term value) {
        assert !freeVars.containsKey(name) : "Free variable already registered in context: " + name;
        freeVars = freeVars.put(name, new Entry(type, value));
        return this;
    }

    public Context fork() {
        return new Context(consts, constsView, freeVars);
    }

    public static Context make() {
        return new Context();
    }

    private Context() {
        HashMap<Name.Const, Entry> consts = new HashMap<>();
        this(consts, Collections.unmodifiableMap(consts), IdentityMap.empty());
    }

    private Context(HashMap<Name.Const, Entry> consts, Map<Name.Const, Entry> constsView,
                    IdentityMap<Name.Free, Entry> freeVars) {
        this.consts = consts;
        this.constsView = constsView;
        this.freeVars = freeVars;
    }

    private final HashMap<Name.Const, @Closed(GLOBAL) Entry> consts;
    private final Map<Name.Const, @Closed(GLOBAL) Entry> constsView;
    private IdentityMap<Name.Free, @Closed Entry> freeVars;
}
