package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;


@PreferFactory({"make", "expectedGot"})
@SuppressWarnings({"serial", "RedundantSuppression"})
public final class TypeError extends AdzeException {
    public static TypeError make(String message, SourceLoc loc) {
        return new TypeError(message, loc);
    }

    @Override
    public TypeError addTrace(String message, SourceLoc traceLoc) {
        super.addTraceImpl(message, traceLoc);
        return this;
    }

    @Override
    public TypeError addTrace(String message) {
        return addTrace(message, SourceLoc.NIL);
    }

    private TypeError(String message, SourceLoc loc) {
        super(message, loc);
    }
}
