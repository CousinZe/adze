module club.doki7.adze.common {
    requires static transitive org.jetbrains.annotations;
    requires kala.base;
    requires transitive kala.collection;

    exports club.doki7.adze.ann;
    exports club.doki7.adze.exc;
    exports club.doki7.adze.parse;
    exports club.doki7.adze.syntax;
    exports club.doki7.adze.util;
}
