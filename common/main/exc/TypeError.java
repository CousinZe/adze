package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;


@PreferFactory({"make", "expectedGot"})
@SuppressWarnings({"serial", "RedundantSuppression"})
public final class TypeError extends AdzeException {
    @Override
    public TypeError addTrace(SourceLoc traceLoc, String template, Object ...args) {
        addTraceImpl(traceLoc, template, args);
        return this;
    }

    @Override
    public TypeError addTrace(String template, Object ...args) {
        addTraceImpl(SourceLoc.NIL, template, args);
        return this;
    }

    public static TypeError make(SourceLoc loc, String message, Object ...args) {
        return new TypeError(String.format(message, args), loc);
    }

    private TypeError(String message, SourceLoc loc) {
        super(loc, message);
    }
}
