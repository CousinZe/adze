package club.doki7.adze.util;

import club.doki7.adze.ann.PreferFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


@PreferFactory("of")
public sealed interface SourceLoc extends ILocated {
    boolean valid();

    String file();

    int pos();

    int line();

    int column();

    default SourceLoc loc() {
        return this;
    }

    record Point(String file, int pos, int line, int column) implements SourceLoc {
        public Point {
            assert pos > 0 && line > 0 && column > 0;
        }

        @Override
        public boolean valid() {
            return true;
        }

        @Override
        public @NotNull String toString() {
            return file + ":" + line + ":" + column;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof SourceLoc;
        }

        @Override
        public int hashCode() {
            return SourceLoc.class.hashCode();
        }
    }

    record Range(String file, int pos, int line, int column,
                 int endPos, int endLine, int endColumn)
        implements SourceLoc
    {
        public Range {
            assert pos > 0 && line > 0 && column > 0
                   && endPos > 0 && endLine > 0 && endColumn > 0;
        }

        @Override
        public boolean valid() {
            return true;
        }

        @Override
        public @NotNull String toString() {
            return file + ":" + line + ":" + column + "-" + endLine + ":" + endColumn;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof SourceLoc;
        }

        @Override
        public int hashCode() {
            return SourceLoc.class.hashCode();
        }
    }

    record Nil(@Nullable String reason) implements SourceLoc {
        @Override
        public boolean valid() {
            return false;
        }

        @Override
        public String file() {
            return reason != null ? "<gen:" + reason + ">" : "<nil>";
        }

        @Override
        public int pos() {
            return 0;
        }

        @Override
        public int line() {
            return 0;
        }

        @Override
        public int column() {
            return 0;
        }
    }

    static SourceLoc of(String file, int pos, int line, int column) {
        return new Point(file, pos, line, column);
    }

    static SourceLoc range(String file, int pos, int line, int column,
                           int endPos, int endLine, int endColumn) {
        return new Range(file, pos, line, column, endPos, endLine, endColumn);
    }

    static SourceLoc span(SourceLoc start, SourceLoc end) {
        if (!start.valid()) {
            return end;
        }
        if (!end.valid() || !start.file().equals(end.file())) {
            return start;
        }
        int endPos = end instanceof Range r ? r.endPos() : end.pos();
        int endLine = end instanceof Range r ? r.endLine() : end.line();
        int endColumn = end instanceof Range r ? r.endColumn() : end.column();
        return SourceLoc.range(start.file(), start.pos(), start.line(), start.column(),
                               endPos, endLine, endColumn);
    }

    static SourceLoc nil(String reason) {
        return new Nil(reason);
    }

    SourceLoc NIL = new Nil(null);
}
