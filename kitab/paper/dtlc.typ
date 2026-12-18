#import "template.typ": *

#show: project.with(
  title: [Dependently Typed #sym.lambda Calculus Elaborated],
  subtitle: [Modern Java Implementation],
  author-cols: 3,
  authors: (
    (name: "Chuigda Whitegive", contrib: "Author", affiliation: [Doki Doki #sym.lambda Club!]),
    (name: "Cousin Ze", contrib: "Author", affiliation: [Doki Doki #sym.lambda Club!]),
    (name: "Gemini", contrib: "Author", affiliation: [Google Deepmind]),
  )
)

Note: this is an early draft. It's known to be incomplet and incorrekt, and it has lots of b#text(tracking: -0.1em)[ad] fo#text(tracking: -0.1em)[rm]atting.

= Abstract

Dependently typed programming languages, interactive theorem provers and formal verification are becoming increasingly important in both academia and industry, especially in the current AI era. However, most existing implementations are either too simple to handle real-world programming tasks or too complex to be easily adopted for educational purpose. This paper proposes a dependently typed #sym.lambda calculus language `Adze` with a modern Java implementation, including full bidirectional typechecker and elaborator, aimed at balancing conceptual completeness and pedagogical usability.

#set heading(numbering: "1.")

= Introduction

There is no shortage of material on implementing dependent types, but it tends to cluster at two extremes. At one end are minimal, pedagogical checkers, such as Löh, McBride and Swierstra's #emph[LambdaPi] and Coquand's simple type-checking algorithm. They explain the core typing rules beautifully, but stop exactly where real use begins: every argument must be written explicitly, there are no metavariables, and there is no distinction between what the user writes and what the kernel checks.

At the other end are production systems such as Agda, Rocq, Lean and Idris. Their elaborators handle everything a user may expect, but they are the product of decades of engineering. The essential ideas are buried under performance optimisations, backward compatibility and features that a newcomer does not yet need, and a reader is rarely able to tell which parts are essential and which are incidental.

Between these extremes, Kovács's #emph[elaboration-zoo] and Weirich's #emph[pi-forall] come closest to our goal. Both, however, assume fluency in Haskell, and the former is organised as a series of compact, mostly uncommented reference implementations rather than as a continuous narrative. A reader who has written an interpreter, but not in a lazy functional language, still faces a steep climb.

This paper describes `Adze`, a small dependently typed #sym.lambda calculus, together with a complete, explained Java implementation of its type checker and elaborator. The design follows a few deliberate choices:

- *A minimal but honest core.* The core language consists of variables, #sym.lambda abstractions with spine-based application, $Pi$-types, type annotations, metavariables and a single universe `Type`. We adopt `Type : Type` to keep the presentation free of universe bookkeeping, and say explicitly where this choice makes the system logically inconsistent.
- *Locally nameless representation.* Bound variables are de Bruijn indices and free variables are unique names, which makes $alpha$-equivalence syntactic while keeping substitution under binders straightforward.
- *Conversion by weak head normalisation.* Definitional equality is decided by reducing both sides to weak head normal form and comparing head and spine, which is the simplest strategy that remains understandable at every step.
- *A separated kernel and elaborator.* A bidirectional kernel checks fully explicit core terms; the elaborator, which is the only component allowed to create and solve metavariables, inserts implicit arguments, solves holes (`??`) and hands the kernel a closed term.
- _TODO: add more content when they're ready_
- *Modern Java.* Sealed interfaces, records and pattern matching (Java 25) let core terms be written as algebraic data types and the checker as exhaustive `switch` expressions, so the code reads close to the typing rules. We use Java not as a novelty but because it is the language a large share of programmers and students already read fluently, and because it forces every data-flow and every piece of mutable state to be spelled out.

We assume that the reader has basic understanding of #sym.lambda calculus ($alpha$-, $beta$- and $eta$- rules) or functional programming, conceptual understanding of dependent types (types can depend on terms, i.e., values), and under-graduate level familiarity with any programming language. No type theory researching, proof assistant using, or type system / calculus system development experience is required.

// The rest of the paper is organised as follows. _TODO._

// = The language

// `Adze` is a Rocq-styled dependently typed programming language, but with Agda style implicit arguments syntax:

= Reduction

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

== NF, HNF and WHNF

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