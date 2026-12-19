package club.doki7.adze.syntax;

import club.doki7.adze.ann.PreferFactory;
import club.doki7.adze.util.SourceLoc;
import kala.collection.immutable.ImmutableSeq;

import java.util.List;

/// ```bnf
/// program ::= command*
/// ```
@PreferFactory("of")
public record Program(ImmutableSeq<Command> commands) implements Node {
    @Override
    public SourceLoc loc() {
        if (commands.isEmpty()) {
            return SourceLoc.nil("empty program");
        }
        return SourceLoc.span(commands.getFirst().loc(), commands.getLast().loc());
    }

    public static Program of(List<Command> commands) {
        return new Program(ImmutableSeq.from(commands));
    }
}
