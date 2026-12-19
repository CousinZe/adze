type Term =
  | Bound of int
  | Local of string * int
  | Const of string
  | App of term * term list
  | Lam of string * term * term
  | Pi of string * term * term
  | Univ
