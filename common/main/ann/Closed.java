package club.doki7.adze.ann;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


/// Documenting the local closure invariant of term.
///
/// Default argument-less `@Closed` indicates that the term has no dangling bound variables,
/// and allows free variables and meta-variables from both local and global contexts.
@Target({ElementType.TYPE_USE, ElementType.PARAMETER})
@Retention(RetentionPolicy.CLASS)
public @interface Closed {
    /// The scope of free variables allowed in the term.
    enum Scope {
        /// Allow free variables from both local and global contexts.
        LOCAL,
        /// Allow free variables only from the global context. For example, the type of
        /// meta-variable lifted by a telescope `Π Γ. A` and the solution `λ Γ. t`.
        GLOBAL
    }

    Scope value() default Scope.LOCAL;

    /// Whether meta-variables are allowed in the term.
    boolean meta() default true;
}
