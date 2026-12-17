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
            assertEquals("sample.pl12", command.loc().file());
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
            assertEquals(Expr.hole(), args.get(1).expr());
            var named = assertInstanceOf(Argument.NamedImplicit.class, args.get(2));
            assertEquals("T", named.name().lexeme());
            assertEquals(Expr.hole("t_2"), named.expr());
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
    @DisplayName("Expression Parsing behavior tests")
    class ExprParsing {
        @Test
        @DisplayName("Parser.parseExpr annotation applies to the whole binder")
        void test6() throws SyntaxError {
            var parsed = Parser.parseExpr(input("fun _ x => f x -> A -> forall (y : A) z, B : T."));
            var ann = assertInstanceOf(Expr.Ann.class, parsed.first());
            assertEquals(Expr.var("T"), ann.ann());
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

    @Nested
    @DisplayName("Syntax token retention tests")
    class TokenRetention {
        @Test
        @DisplayName("Parser.parseExpr keeps every keyword token of a match")
        void matchKeepsClauseKeywords() throws SyntaxError {
            var parsed = Parser.parseExpr(input(
                "match xs as ys in Vec _ n return P ys with | _ => z end"));
            var match = assertInstanceOf(Expr.Match.class, parsed.first());
            assertEquals(Token.Kind.KW_MATCH, match.match().kind());
            assertEquals(1, match.match().loc().column());
            var asTok = assertInstanceOf(Token.class, match.asTok());
            assertEquals(Token.Kind.KW_AS, asTok.kind());
            assertEquals(10, asTok.loc().column());
            var inTok = assertInstanceOf(Token.class, match.inTok());
            assertEquals(Token.Kind.KW_IN, inTok.kind());
            assertEquals(16, inTok.loc().column());
            var returnTok = assertInstanceOf(Token.class, match.returnTok());
            assertEquals(Token.Kind.KW_RETURN, returnTok.kind());
            assertEquals(27, returnTok.loc().column());
            assertEquals(Token.Kind.KW_WITH, match.with().kind());
            assertEquals(39, match.with().loc().column());
            assertEquals(Token.Kind.KW_END, match.end().kind());
            assertEquals(53, match.end().loc().column());
        }

        @Test
        @DisplayName("Parser.parseExpr leaves absent match clause tokens null")
        void matchLeavesAbsentClauseTokensNull() throws SyntaxError {
            var bare = assertInstanceOf(
                Expr.Match.class, Parser.parseExpr(input("match z with | _ => z end")).first());
            assertNull(bare.asBinder());
            assertNull(bare.asTok());
            assertNull(bare.inMotif());
            assertNull(bare.inTok());
            assertNull(bare.motive());
            assertNull(bare.returnTok());
            assertTrue(bare.inBinders().isEmpty());

            var partial = assertInstanceOf(
                Expr.Match.class, Parser.parseExpr(input("match z as w with end")).first());
            assertNotNull(partial.asTok());
            assertNull(partial.inTok());
            assertNull(partial.returnTok());
        }

        @Test
        @DisplayName("Parser.parseExpr keeps the colon token of an annotation")
        void annotationKeepsColonToken() throws SyntaxError {
            var parsed = Parser.parseExpr(input("(x : T)"));
            var paren = assertInstanceOf(Expr.Paren.class, parsed.first());
            var ann = assertInstanceOf(Expr.Ann.class, paren.expr());
            assertEquals(Expr.var("T"), ann.ann());
            assertEquals(Token.Kind.COLON, ann.colon().kind());
            assertEquals(4, ann.colon().loc().column());
        }
    }

    @Nested
    @DisplayName("Diagnostics tests")
    class Diagnostics {
        @Test
        @DisplayName("Parser spells expected tokens as they appear in source")
        void expectedTokensUseSourceSpelling() {
            record Case(String source, String message) {}

            var cases = new ArrayList<Case>();
            cases.add(new Case("Definition f : Type = x.", "Expected ':=', found '='"));
            cases.add(new Case("Axiom x : Type", "Expected '.', found '<EOI>'"));
            cases.add(new Case("Import .", "Expected an identifier, found '.'"));
            cases.add(new Case("Check (x.", "Expected ')', found '.'"));
            cases.add(new Case("Check f {x.", "Expected '}', found '.'"));
            cases.add(new Case("Check fun x -> x.", "Expected '=>', found '->'"));
            cases.add(new Case("Check forall (x : A) -> B.", "Expected ',', found '->'"));
            cases.add(new Case("Check match x | _ => y end.", "Expected 'with', found '|'"));
            cases.add(new Case("Inductive T : Type := .", "Expected '|', found '.'"));
            for (Case testCase : cases) {
                var error = assertThrows(
                    ParseError.class,
                    () -> Parser.parseProgram(input(testCase.source()), new ArrayList<>()));
                assertEquals(testCase.message(), error.getMessage(), testCase.source());
            }
        }
    }

    @Nested
    @DisplayName("Nesting depth limit tests")
    class NestingDepth {
        private static final int DEPTH = 100_000;
        private static final long STACK_SIZE = 1L << 20;

        @Test
        @DisplayName("Parser reports excessive nesting instead of overflowing the stack")
        void excessiveNestingIsReportedAsParseError() throws InterruptedException {
            String parens = "(".repeat(DEPTH) + "x" + ")".repeat(DEPTH);
            assertTooDeep(() -> Parser.parseExpr(input(parens)));

            String arrows = "Check " + "A -> ".repeat(DEPTH) + "A.";
            assertTooDeep(() -> Parser.parseProgram(input(arrows), new ArrayList<>()));
            assertTooDeep(() -> Parser.parseCommand(input(arrows)));
        }

        /// Parses on a thread of a fixed stack size, so the outcome does not depend on how the
        /// test runner was launched.
        private static void assertTooDeep(ThrowingRunnable parse) throws InterruptedException {
            Throwable[] thrown = new Throwable[1];
            Thread thread = new Thread(null, () -> {
                try {
                    parse.run();
                } catch (Throwable e) {
                    thrown[0] = e;
                }
            }, "nesting-depth", STACK_SIZE);
            thread.start();
            thread.join();
            var error = assertInstanceOf(ParseError.class, thrown[0]);
            assertEquals("Nesting is too deep to parse", error.getMessage());
        }

        @FunctionalInterface
        private interface ThrowingRunnable {
            void run() throws SyntaxError;
        }
    }

    private static ParseContext input(String source) {
        return ParseContext.of(source, "sample.pl12");
    }
}
