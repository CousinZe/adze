type name =
  | Free of string * int
  | Bound of int
  | Const of string

and term =
  | Var of name
  | App of term * term list
  | Lam of string * term * term
  | Pi of string * term * term
  | Univ
