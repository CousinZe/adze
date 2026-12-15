package club.doki7.adze.ann;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


/// An annotation indicating that specified factory methods should be preferred over Java `new`
/// when creating instances of the annotated class.
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE})
public @interface PreferFactory {
    String[] value();
}
