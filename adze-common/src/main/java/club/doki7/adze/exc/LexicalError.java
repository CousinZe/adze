package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.SourceLoc;


@PreferFactory("make")
public final class LexicalError extends SyntaxError {
    LexicalError(SourceLoc loc, String message) {
        super(loc, message);
    }

    @Override
    public LexicalError addTrace(ILocated traceLoc, String message) {
        super.addTraceImpl(traceLoc, message);
        return this;
    }

    @Override
    public LexicalError addTrace(String message) {
        return addTrace(SourceLoc.NIL, message);
    }

    public static LexicalError make(ILocated loc, String message) {
        return new LexicalError(loc.loc(), message);
    }
}
