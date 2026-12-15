package club.doki7.adze.exc;

import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.Pair;
import club.doki7.adze.util.SourceLoc;

import java.util.ArrayList;
import java.util.List;


public abstract sealed class AdzeException
    extends Exception
    implements ILocated
    permits TypeError, SyntaxError
{
    public AdzeException(String message) {
        super(message);
    }

    private final List<Pair<SourceLoc, String>> traces = new ArrayList<>();

    public abstract SourceLoc loc();

    public abstract AdzeException addTrace(ILocated traceLoc, String message);

    public abstract AdzeException addTrace(String message);

    protected final void addTraceImpl(ILocated traceLoc, String message) {
        traces.add(Pair.of(traceLoc.loc(), message));
    }
}
