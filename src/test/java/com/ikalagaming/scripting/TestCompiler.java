package com.ikalagaming.scripting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Tests the compiler as a whole, rather than just the validator. Things like literals, and making
 * sure optimizations don't change the meaning of programs.
 *
 * @author Ches Burks
 */
class TestCompiler {

    /** Integer operands used to check constant folding, including negatives. */
    private static final int[][] INT_PAIRS = {{7, 3}, {-7, 3}, {7, -3}, {3, 7}, {5, 5}, {0, 4}};

    /** Double operands used to check constant folding. */
    private static final double[][] DOUBLE_PAIRS = {
        {7.5, 2.5}, {-1.25, 0.5}, {2.5, 7.5}, {3.0, 3.0}
    };

    /** Clear out recorded output. */
    @AfterEach
    void afterEach() {
        DebugMethods.reset();
    }

    /**
     * Folding constants should give the same results as calculating them at runtime, and as Java.
     * Each case is run with constants that get folded, and variables that don't.
     *
     * @param program The program to run.
     * @param expected The expected output.
     */
    @ParameterizedTest(name = ScriptTestHelper.NAME)
    @MethodSource
    void constantFolding(String program, List<String> expected) {
        ScriptTestHelper.assertOutput(program, expected);
    }

    /**
     * Two programs that print what an operator gives: with constants, which are folded, and with
     * variables, which aren't.
     *
     * @param cases Where to add them.
     * @param type The type of the operands.
     * @param printer The debug method that prints the result.
     * @param a The first operand.
     * @param operator The operator.
     * @param b The second operand.
     * @param expected What Java gives.
     */
    private static void addOperation(
            List<Arguments> cases,
            String type,
            String printer,
            Object a,
            String operator,
            Object b,
            Object expected) {
        // Parentheses so negative values are parsed as unary minus
        cases.add(
                ScriptTestHelper.output(
                        "%s((%s) %s (%s));".formatted(printer, a, operator, b),
                        String.valueOf(expected)));
        cases.add(
                ScriptTestHelper.output(
                        "%s a = %s; %s b = %s; %s(a %s b);"
                                .formatted(type, a, type, b, printer, operator),
                        String.valueOf(expected)));
    }

    /**
     * Programs that compare numbers: printing the result, and branching on it.
     *
     * @param cases Where to add them.
     * @param a The first operand.
     * @param operator The operator.
     * @param b The second operand.
     * @param expected What Java gives.
     */
    private static void addComparison(
            List<Arguments> cases, int a, String operator, int b, boolean expected) {
        addOperation(cases, "int", "TEST_printBool", a, operator, b, expected);
        cases.add(
                ScriptTestHelper.output(
                        "if ((%s) %s (%s)) TEST_printBool(true); else TEST_printBool(false);"
                                .formatted(a, operator, b),
                        String.valueOf(expected)));
    }

    static Stream<Arguments> constantFolding() {
        final List<Arguments> cases = new ArrayList<>();
        for (int[] pair : TestCompiler.INT_PAIRS) {
            final int a = pair[0];
            final int b = pair[1];
            addOperation(cases, "int", "TEST_printInt", a, "+", b, a + b);
            addOperation(cases, "int", "TEST_printInt", a, "-", b, a - b);
            addOperation(cases, "int", "TEST_printInt", a, "*", b, a * b);
            addOperation(cases, "int", "TEST_printInt", a, "/", b, a / b);
            addOperation(cases, "int", "TEST_printInt", a, "%", b, a % b);
            addComparison(cases, a, "<", b, a < b);
            addComparison(cases, a, "<=", b, a <= b);
            addComparison(cases, a, ">", b, a > b);
            addComparison(cases, a, ">=", b, a >= b);
            addComparison(cases, a, "==", b, a == b);
            addComparison(cases, a, "!=", b, a != b);
        }
        for (double[] pair : TestCompiler.DOUBLE_PAIRS) {
            final double a = pair[0];
            final double b = pair[1];
            addOperation(cases, "double", "TEST_printDouble", a, "+", b, a + b);
            addOperation(cases, "double", "TEST_printDouble", a, "-", b, a - b);
            addOperation(cases, "double", "TEST_printDouble", a, "*", b, a * b);
            addOperation(cases, "double", "TEST_printDouble", a, "/", b, a / b);
            addOperation(cases, "double", "TEST_printDouble", a, "%", b, a % b);
        }
        for (String operator : List.of("<", "<=", ">", ">=", "==", "!=")) {
            cases.add(
                    ScriptTestHelper.output(
                            "int x = 4; TEST_printBool(x %s x);".formatted(operator),
                            String.valueOf(List.of("<=", ">=", "==").contains(operator))));
            // NaN is not equal to anything, including itself
            cases.add(
                    ScriptTestHelper.output(
                            "double x = 0.0 / 0.0; TEST_printBool(x %s x);".formatted(operator),
                            String.valueOf("!=".equals(operator))));
        }
        for (boolean a : new boolean[] {true, false}) {
            for (boolean b : new boolean[] {true, false}) {
                final String and = String.valueOf(a && b);
                final String or = String.valueOf(a || b);
                cases.add(
                        ScriptTestHelper.output("TEST_printBool(%s && %s);".formatted(a, b), and));
                cases.add(ScriptTestHelper.output("TEST_printBool(%s || %s);".formatted(a, b), or));
                cases.add(
                        ScriptTestHelper.output(
                                "boolean v = %s; TEST_printBool(v && %s);".formatted(a, b), and));
                cases.add(
                        ScriptTestHelper.output(
                                "boolean v = %s; TEST_printBool(%s || v);".formatted(a, b), or));
            }
            cases.add(ScriptTestHelper.output("TEST_printBool(!%s);".formatted(a), "" + !a));
        }
        return cases.stream();
    }

    /**
     * The compiler should never throw, even when evaluating constants would.
     *
     * @param program The program to compile.
     */
    @ParameterizedTest(name = ScriptTestHelper.NAME)
    @ValueSource(
            strings = {
                "int x = 1 / 0;",
                "int x = 1 % 0;",
                "char c = 'a' / 0;",
                "int x = 10 / (5 - 5);",
                "double d = 1.0 / 0;",
                "int x = 99999999999;",
                "double d = 1.0e999999;",
            })
    void compilerDoesNotThrow(String program) {
        Assertions.assertDoesNotThrow(() -> ScriptTestHelper.compiles(program));
    }

    /**
     * Integer literals that don't fit should be errors, not silently become zero.
     *
     * @param program The program to compile.
     */
    @ParameterizedTest(name = ScriptTestHelper.NAME)
    @ValueSource(
            strings = {
                "int x = 2147483648;",
                "int x = 99999999999;",
                "int x = -2147483649;",
                // Only valid as the direct operand of a minus sign, like Java
                "int x = -(2147483648);",
                "int x = 2147483648 * -1;"
            })
    void literalsTooLarge(String program) {
        Assertions.assertFalse(ScriptTestHelper.compiles(program));
    }

    /**
     * Literals at the limits of what fits.
     *
     * @param program The program to run.
     * @param expected The expected output.
     */
    @ParameterizedTest(name = ScriptTestHelper.NAME)
    @MethodSource
    void literalLimits(String program, List<String> expected) {
        ScriptTestHelper.assertOutput(program, expected);
    }

    static Stream<Arguments> literalLimits() {
        return Stream.of(
                ScriptTestHelper.output("TEST_printInt(2147483647);", "2147483647"),
                ScriptTestHelper.output("TEST_printInt(-2147483648);", "-2147483648"),
                ScriptTestHelper.output("TEST_printInt(- 2147483648);", "-2147483648"),
                ScriptTestHelper.output("int x = -2147483648; TEST_printInt(x - 1);", "2147483647"),
                ScriptTestHelper.output("TEST_printInt(2147483647 + 1);", "-2147483648"));
    }
}
