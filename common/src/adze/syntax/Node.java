package adze.syntax;

import adze.util.ILocated;


public sealed interface Node
    extends ILocated
    permits Program, Command, Expr, Constructor, ParamGroup, Argument, Pattern, PatArg, MatchCase
{}
