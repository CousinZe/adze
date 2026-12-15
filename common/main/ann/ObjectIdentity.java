package club.doki7.adze.ann;


import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


/// Documenting that the equality of two objects is determined solely by their Java object identity
/// (i.e., the `==` operator), rather than their fields / properties.
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE})
public @interface ObjectIdentity {}
