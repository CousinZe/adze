type Name =
  | Free of string * int
  | Bound of int
  | Const of string

type Term =
  | Var of Name
  | App of Term * Term
  | Lam of string * Term
  | Pi of string * Term * Term
