module adze.common {
    requires static transitive org.jetbrains.annotations;
    requires kala.base;
    requires transitive kala.collection;

    exports adze.ann;
    exports adze.exc;
    exports adze.parse;
    exports adze.syntax;
    exports adze.util;
}
