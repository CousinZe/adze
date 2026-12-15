package club.doki7.adze.util;

import org.jetbrains.annotations.NotNullByDefault;


@NotNullByDefault
public interface ToString<CX> {
    void toString(CX cx, StringBuilder sb);

    static <CX, T extends ToString<CX>> String toString(CX cx, T obj) {
        StringBuilder sb = new StringBuilder();
        obj.toString(cx, sb);
        return sb.toString();
    }
}
