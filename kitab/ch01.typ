#import "../template.typ": chapter

#show: chapter

= Dependent type checking basics

#linebreak()

== The language

// TODO: here we'll briefly introduce the language

=== Core syntax

// TODO: here we'll briefly introduce what's the core syntax and why, and the core syntax of this language

== Definitional equality

// TODO: here we'll briefly introduce definitional equality and why it matters in type checking

=== Reduction

// TODO: here we introduce reduction and its role in definitional equality

=== Capture avoiding substitution

=== NF, HNF and WHNF

// TODO: here we discuss about three different forms of normal forms: NF (Normal Form), HNF (Head Normal Form), and WHNF (Weak Head Normal Form)

=== Eta expansion

// TODO: here we'll briefly introduce eta expansion and its role in definitional equality

== Implementing the kernel

=== Locally nameless representation

// TODO: here we'll introduce the locally nameless implementation, and how it helps in managing variable binding and substitution in type checking

=== Type checking

=== Adding builtins

// TODO: here we'll add several built-in types and functions

=== Trusted computing base

// TODO: and here we'll discuss about TCB

== Inference rules

=== Judgments and inference rules

// Finally we add sequent calculus formulas here to save students from NSAIDs pills :)

=== Typing rules

=== Operational semantics
