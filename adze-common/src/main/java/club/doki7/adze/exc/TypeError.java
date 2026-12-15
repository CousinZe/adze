package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.SourceLoc;


@PreferFactory({"make", "expectedGot"})
public final class TypeError extends AdzeException {
    TypeError(String message, SourceLoc loc) {
        super(loc.valid() ? loc + ": " + message : message);
        this.loc = loc;
    }

    @Override
    public TypeError addTrace(ILocated traceLoc, String message) {
        super.addTraceImpl(traceLoc, message);
        return this;
    }

    @Override
    public TypeError addTrace(String message) {
        return addTrace(SourceLoc.NIL, message);
    }

    @Override
    public SourceLoc loc() {
        return this.loc;
    }

    public static TypeError make(ILocated loc, String message) {
        return new TypeError(message, loc.loc());
    }

    private final SourceLoc loc;
}
