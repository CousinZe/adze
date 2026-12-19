package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;


@PreferFactory("make")
@SuppressWarnings({"serial", "RedundantSuppression"})
public final class ParseError extends SyntaxError {
    @Override
    public ParseError addTrace(SourceLoc traceLoc, String template, Object ...args) {
        super.addTraceImpl(traceLoc, template, args);
        return this;
    }

    @Override
    public ParseError addTrace(String template, Object ...args) {
        return addTrace(SourceLoc.NIL, template, args);
    }

    public static ParseError make(SourceLoc loc, String message, Object ...args) {
        return new ParseError(loc, String.format(message, args));
    }

    private ParseError(SourceLoc loc, String message) {
        super(loc, message);
    }
}
