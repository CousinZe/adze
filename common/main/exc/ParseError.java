package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;


@PreferFactory("make")
@SuppressWarnings({"serial", "RedundantSuppression"})
public final class ParseError extends SyntaxError {
    @Override
    public ParseError addTrace(String message, SourceLoc traceLoc) {
        super.addTraceImpl(message, traceLoc);
        return this;
    }

    @Override
    public ParseError addTrace(String message) {
        return addTrace(message, SourceLoc.NIL);
    }

    public static ParseError make(String message, SourceLoc loc) {
        return new ParseError(message, loc);
    }

    private ParseError(String message, SourceLoc loc) {
        super(message, loc);
    }
}
