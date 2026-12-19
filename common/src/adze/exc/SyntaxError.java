package adze.exc;

import adze.util.SourceLoc;


@SuppressWarnings({"serial", "RedundantSuppression"})
public abstract sealed class SyntaxError
    extends AdzeException
    permits LexicalError, ParseError
{
    protected SyntaxError(SourceLoc loc, String message) {
        super(loc, message);
    }
}
