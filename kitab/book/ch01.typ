#import "template.typ": chapter

#show: chapter

= Basic dependent type-checking

#linebreak()

== The language

=== Core syntax

== Reduction

Reduction is the process of simplifying a term to another (often simpler) term that is considered equivalent under the rules of the calculus. In dependently typed programming languages, types are no different from terms, so type checking frequently involves deciding whether two terms are equal, which in turn relies on reduction. For example:

```coq
(* An endomorphism is a function from a type to itself. *)
Definition Endo (A : Type) : Type := A -> A.

Axiom Nat : Type.
Axiom succ : Nat -> Nat.

Check succ : Endo Nat.
```

We want to check whether `succ`, which we already know to have type `Nat -> Nat`, has type `Endo Nat`. In other words, we're deciding whether `Nat -> Nat` and `Endo Nat` are equal.

The two are not syntactically identical: `Nat -> Nat` is a function type, whereas `Endo Nat` is the definition `Endo` applied to the argument `Nat`. However, no one would say $(x - 1)^2$ and $x^2 - 2x + 1$ are different polynomials --- one would immediately see that they are equivalent after proper simplification (reduction!). A good student does this well to earn his points, and a responsible type checker should also simplify both sides before comparing them:

$
  #[`Endo`] med #[`Nat`]
  & ~>_delta (lambda A. med A -> A) med #[`Nat`] \
  & ~>_beta #[`Nat`] -> #[`Nat`]
$

Here $delta$ marks unfolding the definition of `Endo`, and $beta$ marks applying the resulting function to `Nat`. The result is exactly the other side, so `succ : Endo Nat` is accepted.

=== NF, HNF and WHNF

Normal form (NF) is the fully reduced form of a term, where no further reduction rules can be applied (cannot be further simplified). Reducing to normal form ensures that the term is completely simplified, and two terms are equal iff their normal forms are identical.

However, reducing to normal form can be expensive. Consider the following example:

```coq
(* Church numerals: n is "apply f to x, n times". *)
Definition CNat : Type := forall (A : Type), (A -> A) -> A -> A.
Definition two : CNat := fun A f x => f (f x).
Definition pow (b e : CNat) : CNat := fun A => e (A -> A) (b A).

(* 2 ^ (2 ^ (2 ^ 2)) = 2 ^ 16 = 65536 *)
Definition big : CNat := pow two (pow two (pow two two)).

Axiom A : Type.
Axiom B : Type.
Axiom P : CNat -> Type.
Axiom h : A -> P big.

Check h : B -> P big.
```

A checker that insists on normal forms would first normalise both sides, and the normal form of `big` is `fun A f x => f (f (... (f x)))` with 65536 occurrences of `f` --- it would build two such terms, one for each side.

=== Implementation

== Bidirectional type checking

== Builtins

=== Trusted computing base (TCB)

== Elaborator
