package club.doki7.adze.exc;

import club.doki7.adze.util.SourceLoc;


public abstract sealed class SyntaxError
    extends AdzeException
    permits LexicalError, ParseError
{
    private final SourceLoc loc;

    public SyntaxError(SourceLoc loc, String message) {
        super(loc.valid() ? loc + ": " + message : message);
        this.loc = loc;
    }

    @Override
    public SourceLoc loc() {
        return loc;
    }
}
