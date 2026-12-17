package club.doki7.adze.ch01.elab;


/// Trivial bidirectional elaborator that does not accept any implicit parameters or arguments, and
//  does not perform any kind of type inference. All type checking is done by the type checker.
public final class MinElaborator {
    private MinElaborator() {
        throw new AssertionError("No " + MinElaborator.class.getCanonicalName() + "instances");
    }
}
