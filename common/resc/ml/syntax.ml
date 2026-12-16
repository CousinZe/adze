type name = string

type program = command list

and command =
  | Axiom of name list * expr
  | Check of expr
  | Eval of expr
  | Definition of name * param_group list * expr option * expr
  | Inductive of name * param_group list * expr * constructor list option
  | Import of name

and constructor = Constructor of name * param_group list * expr

and expr =
  | Ann of expr * expr option
  | Fun of param_group list * expr
  | Pi of param_group list * expr
  | Arrow of expr * expr
  | App of expr * argument list
  | Var of name
  | Univ
  | Hole of string
  | Paren of expr
  | Match of expr * name option * (name * name list) option * expr option
              * match_case list

and argument =
  | Explicit of expr
  | Implicit of expr
  | NamedImplicit of name * expr

and param_group = {
  names : name list;
  typ : expr option;
  implicit : bool;
}

and pattern =
  | PCon of name * pat_arg list
  | PWildcard
  | PParen of pattern

and pat_arg =
  | PExplicit of pattern
  | PImplicit of pattern
  | PNamedImplicit of name * pattern

and match_case = MatchCase of pattern * expr
