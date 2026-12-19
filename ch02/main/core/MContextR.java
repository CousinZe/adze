package club.doki7.adze.ch02.core;

import club.doki7.adze.ann.Closed;
import org.jetbrains.annotations.Nullable;

import static club.doki7.adze.ann.Closed.Scope.GLOBAL;


/// Read-only view of meta variable context.
public interface MContextR {
    record Entry(@Closed(GLOBAL) Term type, @Closed(GLOBAL) @Nullable Term term) {}

    @Nullable Entry lookup(Term.Id id);

    default Entry expect(Term.Id id) throws IllegalArgumentException {
        var entry = lookup(id);
        if (entry == null) {
            throw new IllegalArgumentException("Meta variable not in context: ?" + id);
        }
        return entry;
    }

    enum Reject implements MContextR {
        REJECT;

        @Override
        public @Nullable MContextR.Entry lookup(Term.Id id) {
            throw new IllegalStateException("Meta variable should not occur here: ?" + id);
        }
    }

    Reject RejectMeta = Reject.REJECT;
}
