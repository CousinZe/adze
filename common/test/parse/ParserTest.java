package club.doki7.adze.parse;

import club.doki7.adze.exc.LexicalError;
import club.doki7.adze.exc.ParseError;
import club.doki7.adze.exc.SyntaxError;
import club.doki7.adze.syntax.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;


@DisplayName("Parser Tests")
class ParserTest {
    @Nested
    @DisplayName("Error Recovery Tests")
    class ErrorRecovery {
        @Test
        @DisplayName("Parser.parseProgram keeps the complete prefix at every cut")
        void test1() throws SyntaxError {
            String prefix = "Import Prelude. Axiom A B : Type.\n";
            String definition = "Definition id {T : Type} (x : T) : T := x.";
            var expected = new ArrayList<Command>();
            Parser.parseProgram(input(prefix), expected);
            assertEquals(2, expected.size());
            for (int cut = 1; cut < definition.length(); cut++) {
                String source = prefix + definition.substring(0, cut);
                var commands = new ArrayList<Command>();
                assertThrows(ParseError.class, () -> Parser.parseProgram(input(source), commands),
                             source);
                assertEquals(expected, commands, source);
            }
            var complete = new ArrayList<Command>();
            Parser.parseProgram(input(prefix + definition), complete);
            assertEquals(3, complete.size());
            assertInstanceOf(Command.Definition.class, complete.getLast());
        }

        @Test
        @DisplayName("Parser.parseProgram appends succeeding items even if the next input fails")
        void test2() throws SyntaxError {
            var commands = new ArrayList<Command>();
            Parser.parseProgram(input("Import Prelude."), commands);
            var original = commands.getFirst();
            var next = input("Check Type. Eval");
            assertThrows(ParseError.class, () -> Parser.parseProgram(next, commands));
            assertEquals(2, commands.size());
            assertSame(original, commands.getFirst());
            assertInstanceOf(Command.Check.class, commands.getLast());
        }

        @Test
        @DisplayName("Parser.parseProgram does not resume after a broken command")
        void test3() {
            var ctx = input("Check Type. Eval f x.\nCheck (x. Import M.");
            var commands = new ArrayList<Command>();
            var error = assertThrows(ParseError.class, () -> Parser.parseProgram(ctx, commands));
            assertEquals(2, commands.size());
            assertInstanceOf(Command.Check.class, commands.getFirst());
            assertInstanceOf(Command.Eval.class, commands.getLast());
            assertEquals(2, error.loc().line());
            assertEquals(9, error.loc().column());
        }

        @Test
        @DisplayName("Parser.parseProgram distinguishes empty input from failure")
        void test4() throws SyntaxError {
            String comments = "(* line\n two *)".repeat(10_000) + "\n ";
            var commands = new ArrayList<Command>();
            Parser.parseProgram(input(comments), commands);
            assertTrue(commands.isEmpty());
            var end = Parser.parseCommand(input(comments));
            assertNull(end.first());
            assertEquals(comments.length(), end.second().pos());
            assertEquals(10_002, end.second().line());

            var broken = input("Axiom x : Type");
            assertThrows(ParseError.class, () -> Parser.parseProgram(broken, commands));
            assertTrue(commands.isEmpty());
        }
    }

    @Nested
    @DisplayName("Command Parsing behavior tests")
    class CommandParsing {
        @Test
        @DisplayName("Parser.parseCommand does not read past the full stop")
        void test5() throws SyntaxError {
            var ctx = input("(* ignore *)\r\n  Import M.@");
            var parsed = Parser.parseCommand(ctx);
            var command = assertInstanceOf(Command.Import.class, parsed.first());
            assertEquals("M", command.name().lexeme());
            assertEquals("sample.adze", command.loc().file());
            assertEquals(2, command.loc().line());
            assertEquals(3, command.loc().column());
            assertEquals(0, ctx.pos());
            assertThrows(LexicalError.class, () -> Parser.parseCommand(parsed.second()));
        }

        @Test
        @DisplayName("Parser.parseCommand recognises named implicit arguments "
                     + "without consuming ordinary ones")
        void test7() throws SyntaxError {
            var parsed =
                Parser.parseCommand(input("Definition k x := f {g x} {?} {T=?t_2} (h x)."));
            var def = assertInstanceOf(Command.Definition.class, parsed.first());
            assertNull(def.type());
            var args = assertInstanceOf(Expr.App.class, def.body()).args();
            assertEquals(4, args.size());
            assertInstanceOf(Expr.App.class, assertInstanceOf(Argument.Implicit.class,
                                                              args.getFirst()).expr());
            assertEquals(new Expr.Hole(), args.get(1).expr());
            var named = assertInstanceOf(Argument.NamedImplicit.class, args.get(2));
            assertEquals("T", named.name().lexeme());
            assertEquals(new Expr.Hole("t_2"), named.expr());
            assertInstanceOf(Expr.Paren.class, args.getLast().expr());
        }

        @Test
        @DisplayName("Parser.parseCommand parses dependent match and nested patterns")
        void test9() throws SyntaxError {
            var parsed = Parser.parseCommand(input("""
            Eval match xs as ys in Vec _ n return P ys with
              | cons {A} {n=S k} x (cons y _) => x
              | _ => match z with end
            end.
            """));
            var eval = assertInstanceOf(Command.Eval.class, parsed.first());
            var match = assertInstanceOf(Expr.Match.class, eval.expr());
            assertEquals(Token.ident("ys"), match.asBinder());
            assertEquals(Token.ident("Vec"), match.inMotif());
            assertEquals(2, match.inBinders().size());
            assertInstanceOf(Expr.App.class, match.motive());
            var pattern = assertInstanceOf(Pattern.Con.class, match.cases().getFirst().pattern());
            assertEquals(4, pattern.args().size());
            assertInstanceOf(PatArg.Implicit.class, pattern.args().getFirst());
            var named = assertInstanceOf(PatArg.NamedImplicit.class, pattern.args().get(1));
            assertEquals("n", named.name().lexeme());
            assertEquals(1, assertInstanceOf(Pattern.Con.class, named.pattern()).args().size());
            assertInstanceOf(Pattern.Paren.class, pattern.args().getLast().pattern());
            assertInstanceOf(Pattern.Wildcard.class, match.cases().getLast().pattern());
            assertInstanceOf(Expr.Match.class, match.cases().getLast().body());
        }

        @Test
        @DisplayName("Inductive parsing requires a constructor only after assignment")
        void test8() {
            var ctx = input("""
            Inductive Empty : Type.
            Inductive List {A : Type} : Type :=
              | nil : List A | cons (x : A) : List A -> List A.
            Inductive Broken : Type := .
            """);
            var commands = new ArrayList<Command>();
            assertThrows(ParseError.class, () -> Parser.parseProgram(ctx, commands));
            assertEquals(2, commands.size());
            assertNull(assertInstanceOf(Command.Inductive.class, commands.getFirst())
                           .constructors());
            var list = assertInstanceOf(Command.Inductive.class, commands.getLast());
            assertTrue(list.params().getFirst().isImplicit());
            var constructors = list.constructors();
            assertNotNull(constructors);
            assertEquals(2, constructors.size());
            assertInstanceOf(Expr.Arrow.class, constructors.getLast().type());
        }
    }

    @Nested
    class ExprParsing {
        @Test
        @DisplayName("Parser.parseExpr annotation applies to the whole binder")
        void test6() throws SyntaxError {
            var parsed = Parser.parseExpr(input("fun _ x => f x -> A -> forall (y : A) z, B : T."));
            var ann = assertInstanceOf(Expr.Ann.class, parsed.first());
            assertEquals(new Expr.Var("T"), ann.ann());
            var fun = assertInstanceOf(Expr.Fun.class, ann.expr());
            assertEquals(2, fun.params().size());
            var arrow = assertInstanceOf(Expr.Arrow.class, fun.body());
            assertInstanceOf(Expr.App.class, arrow.from());
            var right = assertInstanceOf(Expr.Arrow.class, arrow.to());
            var pi = assertInstanceOf(Expr.Pi.class, right.to());
            assertEquals(2, pi.params().size());
            assertEquals(Token.Kind.DOT, parsed.second().nextToken().first().kind());
        }

        @Test
        @DisplayName("Parser.parseExpr reports duplicate parameter names")
        void duplicateParameterPointsToTheFirstDeclaration() throws SyntaxError {
            var error = assertThrows(ParseError.class,
                                     () -> Parser.parseExpr(input("fun x {x : A} => x")));
            assertEquals(8, error.loc().column());
            assertEquals(5, error.traces().getFirst().loc().column());
            assertInstanceOf(Expr.Fun.class, Parser.parseExpr(input("fun _ _ => ?")).first());
        }
    }

    private static ParseContext input(String source) {
        return ParseContext.of(source, "sample.adze");
    }
}
