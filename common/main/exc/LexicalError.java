package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;


@PreferFactory("make")
@SuppressWarnings({"serial", "RedundantSuppression"})
public final class LexicalError extends SyntaxError {
    @Override
    public LexicalError addTrace(String message, SourceLoc traceLoc) {
        super.addTraceImpl(message, traceLoc);
        return this;
    }

    @Override
    public LexicalError addTrace(String message) {
        return addTrace(message, SourceLoc.NIL);
    }

    public static LexicalError make(String message, SourceLoc loc) {
        return new LexicalError(message, loc);
    }

    private LexicalError(String message, SourceLoc loc) {
        super(message, loc);
    }
}
