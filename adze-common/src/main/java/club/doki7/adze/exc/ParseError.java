package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.SourceLoc;


@PreferFactory("make")
public final class ParseError extends SyntaxError {
    ParseError(SourceLoc loc, String message) {
        super(loc, message);
    }

    @Override
    public ParseError addTrace(ILocated traceLoc, String message) {
        super.addTraceImpl(traceLoc, message);
        return this;
    }

    @Override
    public ParseError addTrace(String message) {
        return addTrace(SourceLoc.NIL, message);
    }

    public static ParseError make(ILocated loc, String message) {
        return new ParseError(loc.loc(), message);
    }
}
