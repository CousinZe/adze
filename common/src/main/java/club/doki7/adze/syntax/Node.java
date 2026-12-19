package club.doki7.adze.syntax;

import club.doki7.adze.util.ILocated;


public sealed interface Node
    extends ILocated
    permits Program, Command, Expr, Constructor, ParamGroup, Argument, Pattern, PatArg, MatchCase
{}
