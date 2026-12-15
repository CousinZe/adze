package club.doki7.adze.exc;

import club.doki7.adze.util.SourceLoc;


@SuppressWarnings({"serial", "RedundantSuppression"})
public abstract sealed class SyntaxError
    extends AdzeException
    permits LexicalError, ParseError
{
    protected SyntaxError(String message, SourceLoc loc) {
        super(message, loc);
    }
}
