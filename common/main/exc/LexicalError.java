package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;


@PreferFactory("make")
@SuppressWarnings({"serial", "RedundantSuppression"})
public final class LexicalError extends SyntaxError {
    @Override
    public LexicalError addTrace(SourceLoc traceLoc, String template, Object ...args) {
        super.addTraceImpl(traceLoc, template, args);
        return this;
    }

    @Override
    public LexicalError addTrace(String template, Object ...args) {
        return addTrace(SourceLoc.NIL, template, args);
    }

    public static LexicalError make(SourceLoc loc, String message, Object ...args) {
        return new LexicalError(loc, String.format(message, args));
    }

    private LexicalError(SourceLoc loc, String message) {
        super(loc, message);
    }
}
