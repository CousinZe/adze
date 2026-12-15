package club.doki7.adze.exc;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.ILocated;
import club.doki7.adze.util.SourceLoc;

import java.io.NotSerializableException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


@SuppressWarnings({"serial", "RedundantSuppression"})
public abstract sealed class AdzeException
    extends Exception
    implements ILocated
    permits TypeError, SyntaxError
{
    @PreferFactory({"LexicalError.addTrace", "ParseError.addTrace", "TypeError.addTrace"})
    public record Trace(String message, SourceLoc loc) implements ILocated {
        @Override
        public SourceLoc loc() {
            return loc;
        }
    }

    public abstract AdzeException addTrace(String message, SourceLoc traceLoc);

    public abstract AdzeException addTrace(String message);

    public final List<Trace> traces() {
        return tracesView;
    }

    @Override
    public final SourceLoc loc() {
        return loc;
    }

    protected AdzeException(String message, SourceLoc loc) {
        super(message);
        this.loc = loc;
    }

    protected final void addTraceImpl(String message, SourceLoc traceLoc) {
        traces.add(new Trace(message, traceLoc));
    }

    @Serial
    private void writeObject(ObjectOutputStream out) throws NotSerializableException {
        throw new NotSerializableException(getClass().getName());
    }

    @Serial
    private void readObject(ObjectInputStream in) throws NotSerializableException {
        throw new NotSerializableException(getClass().getName());
    }

    private final SourceLoc loc;
    private final List<Trace> traces = new ArrayList<>();
    private final List<Trace> tracesView = Collections.unmodifiableList(traces);
}
