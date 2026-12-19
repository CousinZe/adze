package club.doki7.adze.ch01.elab;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.ch01.core.Builtins;
import club.doki7.adze.ch01.core.Term;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;


@PreferFactory({"create", "enter"})
public sealed interface Scope<T extends Term.NamedVar> {
    String name();

    Root root();

    @Nullable Term.NamedVar lookup(String name);

    @Nullable T lookupLocal(String name);

    @Nullable T insert(String name, T var);

    record Root(HashMap<String, Term.Const> consts) implements Scope<Term.Const> {
        @Override
        public String name() {
            return "root";
        }

        @Override
        public Root root() {
            return this;
        }

        @Override
        public @Nullable Term.NamedVar lookup(String name) {
            return lookupLocal(name);
        }

        @Override
        public @Nullable Term.Const lookupLocal(String name) {
            return consts.get(name);
        }

        @Override
        public @Nullable Term.Const insert(String name, Term.Const var) {
            @Nullable Term.Const existing = consts.get(name);
            if (existing != null) {
                return existing;
            }
            consts.put(name, var);
            return null;
        }
    }

    record Local(String name, Root root, Scope<?> parent, HashMap<String, Term.Local> locals)
        implements Scope<Term.Local>
    {
        @Override
        public @Nullable Term.NamedVar lookup(String name) {
            Term.Local local = lookupLocal(name);
            if (local != null) {
                return local;
            }
            return parent.lookup(name);
        }

        @Override
        public @Nullable Term.Local lookupLocal(String name) {
            return locals.get(name);
        }

        @Override
        public @Nullable Term.Local insert(String name, Term.Local var) {
            @Nullable Term.Local existing = locals.get(name);
            if (existing != null) {
                return existing;
            }
            locals.put(name, var);
            return null;
        }
    }

    default Local enter(String name) {
        return new Local(name, this.root(), this, new HashMap<>());
    }

    static Root create() {
        return new Root(new HashMap<>());
    }

    static void installBuiltins(Root root) {
        for (Term.Const c : Builtins.BUILTIN_CONSTANTS) {
            root.insert(c.name(), c);
        }
    }
}
