/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */

package org.apache.poi.ss.formula.functions;

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Duration;

import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.CountUtils.I_MatchPredicate;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.util.CellReference;
import org.junit.jupiter.api.Test;

/**
 * Test cases for COUNT(), COUNTA() COUNTIF(), COUNTBLANK()
 */
final class TestCountFuncs {

    private static final String NULL = null;

    @Test
    void testCountBlank() {
        AreaEval range;
        ValueEval[] values;

        values = new ValueEval[] {
                new NumberEval(0),
                new StringEval(""), // note - does match blank
                BoolEval.TRUE,
                BoolEval.FALSE,
                ErrorEval.DIV_ZERO,
                BlankEval.instance,
        };
        range = EvalFactory.createAreaEval("A1:B3", values);
        confirmCountBlank(2, range);

        values = new ValueEval[] {
                new NumberEval(0),
                new StringEval(""), // does match blank
                BlankEval.instance,
                BoolEval.FALSE,
                BoolEval.TRUE,
                BlankEval.instance,
        };
        range = EvalFactory.createAreaEval("A1:B3", values);
        confirmCountBlank(3, range);
    }

    @Test
    void testCountA() {
        ValueEval[] args;

        args = new ValueEval[] {
            new NumberEval(0),
        };
        confirmCountA(1, args);

        args = new ValueEval[] {
            new NumberEval(0),
            new NumberEval(0),
            new StringEval(""),
        };
        confirmCountA(3, args);

        args = new ValueEval[] {
            EvalFactory.createAreaEval("D2:F5", new ValueEval[12]),
        };
        confirmCountA(12, args);

        args = new ValueEval[] {
            EvalFactory.createAreaEval("D1:F5", new ValueEval[15]),
            EvalFactory.createRefEval("A1"),
            EvalFactory.createAreaEval("A1:G6", new ValueEval[42]),
            new NumberEval(0),
        };
        confirmCountA(59, args);
    }

    @Test
    void testCountIf() {
        AreaEval range;
        ValueEval[] values;

        // when criteria is a boolean value
        values = new ValueEval[] {
                new NumberEval(0),
                new StringEval("TRUE"), // note - does not match boolean TRUE
                BoolEval.TRUE,
                BoolEval.FALSE,
                BoolEval.TRUE,
                BlankEval.instance,
        };
        range = EvalFactory.createAreaEval("A1:B3", values);
        confirmCountIf(2, range, BoolEval.TRUE);

        // when criteria is numeric
        values = new ValueEval[] {
                new NumberEval(0),
                new StringEval("2"),
                new StringEval("2.001"),
                new NumberEval(2),
                new NumberEval(2),
                BoolEval.TRUE,
        };
        range = EvalFactory.createAreaEval("A1:B3", values);
        confirmCountIf(3, range, new NumberEval(2));
        // note - same results when criteria is a string that parses as the number with the same value
        confirmCountIf(3, range, new StringEval("2.00"));

        // when criteria is an expression (starting with a comparison operator)
        confirmCountIf(2, range, new StringEval(">1"));
        // when criteria is an expression (starting with a comparison operator)
        confirmCountIf(2, range, new StringEval(">0.5"));
    }

    @Test
    void testCriteriaPredicateNe_Bug46647() {
        I_MatchPredicate mp = Countif.createCriteriaPredicate(new StringEval("<>aa"));
        assertNotNull(mp);
        StringEval seA = new StringEval("aa"); // this should not match the criteria '<>aa'
        StringEval seB = new StringEval("bb"); // this should match
        assertFalse(mp.matches(seA) && !mp.matches(seB), "Identified bug 46647");
        assertFalse(mp.matches(seA));
        assertTrue(mp.matches(seB));

        // general tests for not-equal (<>) operator
        AreaEval range;
        ValueEval[] values;

        values = new ValueEval[] {
                new StringEval("aa"),
                new StringEval("def"),
                new StringEval("aa"),
                new StringEval("ghi"),
                new StringEval("aa"),
                new StringEval("aa"),
        };

        range = EvalFactory.createAreaEval("A1:A6", values);
        confirmCountIf(2, range, new StringEval("<>aa"));

        values = new ValueEval[] {
                new StringEval("ab"),
                new StringEval("aabb"),
                new StringEval("aa"), // match
                new StringEval("abb"),
                new StringEval("aab"),
                new StringEval("ba"), // match
        };

        range = EvalFactory.createAreaEval("A1:A6", values);
        confirmCountIf(2, range, new StringEval("<>a*b"));


        values = new ValueEval[] {
                new NumberEval(222),
                new NumberEval(222),
                new NumberEval(111),
                new StringEval("aa"),
                new StringEval("111"),
        };

        range = EvalFactory.createAreaEval("A1:A5", values);
        confirmCountIf(4, range, new StringEval("<>111"));
    }

    /**
     * String criteria in COUNTIF are case insensitive;
     * for example, the string "apples" and the string "APPLES" will match the same cells.
     */
    @Test
    void testCaseInsensitiveStringComparison() {
        AreaEval range;
        ValueEval[] values;

        values = new ValueEval[] {
                new StringEval("no"),
                new StringEval("NO"),
                new StringEval("No"),
                new StringEval("Yes")
        };

        range = EvalFactory.createAreaEval("A1:A4", values);
        confirmCountIf(3, range, new StringEval("no"));
        confirmCountIf(3, range, new StringEval("NO"));
        confirmCountIf(3, range, new StringEval("No"));
    }

    /**
     * special case where the criteria argument is a cell reference
     */
    @Test
    void testCountIfWithCriteriaReference() {

        ValueEval[] values = {
                new NumberEval(22),
                new NumberEval(25),
                new NumberEval(21),
                new NumberEval(25),
                new NumberEval(25),
                new NumberEval(25),
        };
        AreaEval arg0 = EvalFactory.createAreaEval("C1:C6", values);

        ValueEval criteriaArg = EvalFactory.createRefEval("A1", new NumberEval(25));
        ValueEval[] args=  { arg0, criteriaArg, };

        double actual = NumericFunctionInvoker.invoke(new Countif(), args);
        assertEquals(4, actual, 0D);
    }

    private static void confirmCountA(int expected, ValueEval[] args) {
        double result = NumericFunctionInvoker.invoke(new Counta(), args);
        assertEquals(expected, result, 0);
    }
    private static void confirmCountIf(int expected, AreaEval range, ValueEval criteria) {

        ValueEval[] args = { range, criteria, };
        double result = NumericFunctionInvoker.invoke(new Countif(), args);
        assertEquals(expected, result, 0);
    }
    private static void confirmCountBlank(int expected, AreaEval range) {

        ValueEval[] args = { range };
        double result = NumericFunctionInvoker.invoke(new Countblank(), args);
        assertEquals(expected, result, 0);
    }

    private static I_MatchPredicate createCriteriaPredicate(ValueEval ev) {
        return Countif.createCriteriaPredicate(ev);
    }

    /**
     * the criteria arg is mostly handled by {@link OperandResolver#getSingleValue(org.apache.poi.ss.formula.eval.ValueEval, int, int)}}
     */
    @Test
    void testCountifAreaCriteria() throws EvaluationException {
        int srcColIx = 2; // anything but column A

        ValueEval v0 = new NumberEval(2.0);
        ValueEval v1 = new StringEval("abc");
        ValueEval v2 = ErrorEval.DIV_ZERO;

        AreaEval ev = EvalFactory.createAreaEval("A10:A12", new ValueEval[] { v0, v1, v2, });

        I_MatchPredicate mp;
        mp = Countif.createCriteriaPredicate(ev, 9, srcColIx);
        assertNotNull(mp);
        confirmPredicate(true, mp, srcColIx);
        confirmPredicate(false, mp, "abc");
        confirmPredicate(false, mp, ErrorEval.DIV_ZERO);

        mp = Countif.createCriteriaPredicate(ev, 10, srcColIx);
        assertNotNull(mp);
        confirmPredicate(false, mp, srcColIx);
        confirmPredicate(true, mp, "abc");
        confirmPredicate(false, mp, ErrorEval.DIV_ZERO);

        mp = Countif.createCriteriaPredicate(ev, 11, srcColIx);
        assertNotNull(mp);
        confirmPredicate(false, mp, srcColIx);
        confirmPredicate(false, mp, "abc");
        confirmPredicate(true, mp, ErrorEval.DIV_ZERO);
        confirmPredicate(false, mp, ErrorEval.VALUE_INVALID);

        // tricky: indexing outside of A10:A12
        // even this #VALUE! error gets used by COUNTIF as valid criteria
        mp = Countif.createCriteriaPredicate(ev, 12, srcColIx);
        assertNotNull(mp);
        confirmPredicate(false, mp, srcColIx);
        confirmPredicate(false, mp, "abc");
        confirmPredicate(false, mp, ErrorEval.DIV_ZERO);
        confirmPredicate(true, mp, ErrorEval.VALUE_INVALID);
    }

    @Test
    void testNotEqualCountsValuesOfOtherTypes_Bug69853() {
        // "<>" means "not equal to the empty text", which every non-blank cell is: Excel's own
        // COUNTIF documentation gives COUNTIF(range,"<>") as the way to count non-empty cells
        I_MatchPredicate mp = createCriteriaPredicate(new StringEval("<>"));
        assertTrue(mp.matches(new NumberEval(42)));
        assertTrue(mp.matches(new NumberEval(0)));
        assertTrue(mp.matches(BoolEval.FALSE));
        assertTrue(mp.matches(ErrorEval.NA));
        assertTrue(mp.matches(new StringEval("abc")));
        assertFalse(mp.matches(BlankEval.instance));

        // and "<>abc" counts everything that is not the text "abc", blanks included
        mp = createCriteriaPredicate(new StringEval("<>abc"));
        assertTrue(mp.matches(new NumberEval(42)));
        assertTrue(mp.matches(BoolEval.TRUE));
        assertTrue(mp.matches(ErrorEval.DIV_ZERO));
        assertTrue(mp.matches(BlankEval.instance));
        assertTrue(mp.matches(new StringEval("abd")));
        assertFalse(mp.matches(new StringEval("abc")));
        assertFalse(mp.matches(new StringEval("ABC")));

        // whereas "=" and "abc" only ever match text (a number never equals a text)
        mp = createCriteriaPredicate(new StringEval("abc"));
        assertFalse(mp.matches(new NumberEval(42)));
        assertFalse(mp.matches(BoolEval.TRUE));
        assertFalse(mp.matches(ErrorEval.NA));

        // the same for the other criteria types
        mp = createCriteriaPredicate(new StringEval("<>5"));
        assertTrue(mp.matches(BoolEval.TRUE));
        assertTrue(mp.matches(ErrorEval.NA));
        assertTrue(mp.matches(new StringEval("abc")));
        assertTrue(mp.matches(new NumberEval(6)));
        assertFalse(mp.matches(new NumberEval(5)));

        mp = createCriteriaPredicate(new StringEval("<>TRUE"));
        assertTrue(mp.matches(new NumberEval(1)));
        assertTrue(mp.matches(ErrorEval.NA));
        assertTrue(mp.matches(new StringEval("abc")));
        assertTrue(mp.matches(BoolEval.FALSE));
        assertFalse(mp.matches(BoolEval.TRUE));

        mp = createCriteriaPredicate(new StringEval("<>#N/A"));
        assertTrue(mp.matches(new NumberEval(1)));
        assertTrue(mp.matches(new StringEval("abc")));
        assertTrue(mp.matches(BoolEval.TRUE));
        assertTrue(mp.matches(BlankEval.instance));
        assertTrue(mp.matches(ErrorEval.DIV_ZERO));
        assertFalse(mp.matches(ErrorEval.NA));
        mp = createCriteriaPredicate(new StringEval("#N/A"));
        assertFalse(mp.matches(new NumberEval(1)));
        assertFalse(mp.matches(BlankEval.instance));
    }

    @Test
    void testCountifNotEmptyInWorkbook_Bug69853() throws IOException {
        // the reporter's spreadsheet: a number and a text, COUNTIF(A1:A2,"<>") is 2 in Excel
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet("Sheet1");
            sheet.createRow(0).createCell(0).setCellValue(1);
            sheet.createRow(1).createCell(0).setCellValue("a");
            sheet.createRow(2).createCell(0).setCellValue(true);
            sheet.createRow(3).createCell(0).setCellFormula("1/0");
            sheet.createRow(4).createCell(0);
            HSSFCell cell = sheet.createRow(5).createCell(1);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            assertDouble(fe, cell, "COUNTIF(A1:A2,\"<>\")", 2);
            assertDouble(fe, cell, "COUNTIF(A1:A6,\"<>\")", 4);
            assertDouble(fe, cell, "COUNTIF(A1:A6,\"<>a\")", 5);
            assertDouble(fe, cell, "COUNTIF(A1:A6,\"<>1\")", 5);
            assertDouble(fe, cell, "COUNTIFS(A1:A6,\"<>\")", 4);
            // (the error in A4 would propagate into the sum, as it does in Excel)
            assertDouble(fe, cell, "SUMIF(A1:A3,\"<>\",A1:A3)", 1);
            assertDouble(fe, cell, "SUMIFS(A1:A3,A1:A3,\"<>a\")", 1);
        }
    }

    /**
     * A criteria that is left out is treated as 0, as a criteria that is a blank cell is
     */
    @Test
    void testOmittedCriteriaIsZero() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet("Sheet1");
            addRow(sheet, 0, 0, 5);
            addRow(sheet, 1, "a", 7);
            addRow(sheet, 2, 3, 11);
            addRow(sheet, 3, 0, 13);
            addRow(sheet, 4);
            HSSFCell cell = sheet.createRow(5).createCell(3);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            assertDouble(fe, cell, "COUNTIF(A1:A5,)", 2);
            assertDouble(fe, cell, "COUNTIFS(A1:A5,)", 2);
            assertDouble(fe, cell, "SUMIF(A1:A5,,B1:B5)", 18);
            assertDouble(fe, cell, "SUMIFS(B1:B5,A1:A5,)", 18);
            assertDouble(fe, cell, "AVERAGEIF(A1:A5,,B1:B5)", 9);
            assertDouble(fe, cell, "AVERAGEIFS(B1:B5,A1:A5,)", 9);
            assertDouble(fe, cell, "MINIFS(B1:B5,A1:A5,)", 5);
            assertDouble(fe, cell, "MAXIFS(B1:B5,A1:A5,)", 13);
        }
    }

    @Test
    void testCountifEmptyStringCriteria() {
        I_MatchPredicate mp;

        // pred '=' matches blank cell but not empty string
        mp = createCriteriaPredicate(new StringEval("="));
        confirmPredicate(false, mp, "");
        confirmPredicate(true, mp, NULL);

        // pred '' matches both blank cell but not empty string
        mp = createCriteriaPredicate(new StringEval(""));
        confirmPredicate(true, mp, "");
        confirmPredicate(true, mp, NULL);

        // pred '<>' matches empty string but not blank cell
        mp = createCriteriaPredicate(new StringEval("<>"));
        confirmPredicate(false, mp, NULL);
        confirmPredicate(true, mp, "");
    }

    @Test
    void testCountifComparisons() {
        I_MatchPredicate mp;

        mp = createCriteriaPredicate(new StringEval(">5"));
        confirmPredicate(false, mp, 4);
        confirmPredicate(false, mp, 5);
        confirmPredicate(true, mp, 6);

        mp = createCriteriaPredicate(new StringEval("<=5"));
        confirmPredicate(true, mp, 4);
        confirmPredicate(true, mp, 5);
        confirmPredicate(false, mp, 6);
        confirmPredicate(false, mp, "4.9");
        confirmPredicate(false, mp, "4.9t");
        confirmPredicate(false, mp, "5.1");
        confirmPredicate(false, mp, NULL);

        mp = createCriteriaPredicate(new StringEval("=abc"));
        confirmPredicate(true, mp, "abc");

        mp = createCriteriaPredicate(new StringEval("=42"));
        confirmPredicate(false, mp, 41);
        confirmPredicate(true, mp, 42);
        confirmPredicate(true, mp, "42");

        mp = createCriteriaPredicate(new StringEval(">abc"));
        confirmPredicate(false, mp, 4);
        confirmPredicate(false, mp, "abc");
        confirmPredicate(true, mp, "abd");

        mp = createCriteriaPredicate(new StringEval(">4t3"));
        confirmPredicate(false, mp, 4);
        confirmPredicate(false, mp, 500);
        confirmPredicate(true, mp, "500");
        confirmPredicate(true, mp, "4t4");
    }

    /**
     * the criteria arg value can be an error code (the error does not
     * propagate to the COUNTIF result).
     */
    @Test
    void testCountifErrorCriteria() {
        I_MatchPredicate mp;

        mp = createCriteriaPredicate(new StringEval("#REF!"));
        confirmPredicate(false, mp, 4);
        confirmPredicate(false, mp, "#REF!");
        confirmPredicate(true, mp, ErrorEval.REF_INVALID);

        mp = createCriteriaPredicate(new StringEval("<#VALUE!"));
        confirmPredicate(false, mp, 4);
        confirmPredicate(false, mp, "#DIV/0!");
        confirmPredicate(false, mp, "#REF!");
        confirmPredicate(true, mp, ErrorEval.DIV_ZERO);
        confirmPredicate(false, mp, ErrorEval.REF_INVALID);

        // not quite an error literal, should be treated as plain text
        mp = createCriteriaPredicate(new StringEval("<=#REF!a"));
        confirmPredicate(false, mp, 4);
        confirmPredicate(true, mp, "#DIV/0!");
        confirmPredicate(true, mp, "#REF!");
        confirmPredicate(false, mp, ErrorEval.DIV_ZERO);
        confirmPredicate(false, mp, ErrorEval.REF_INVALID);
    }

   /**
    * Bug #51498 - Check that CountIf behaves correctly for GTE, LTE
    *  and NEQ cases
    */
   @Test
    void testCountifBug51498() {
        final int REF_COL = 4;
        final int EVAL_COL = 3;

        HSSFWorkbook workbook = HSSFTestDataSamples.openSampleWorkbook("51498.xls");
        FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
        HSSFSheet sheet = workbook.getSheetAt(0);

        // numeric criteria
        for (int i = 0; i < 8; i++) {
            CellValue expected = evaluator.evaluate(sheet.getRow(i).getCell(REF_COL));
            CellValue actual = evaluator.evaluate(sheet.getRow(i).getCell(EVAL_COL));
            assertEquals(expected.formatAsString(), actual.formatAsString());
        }

        // boolean criteria
        for (int i = 0; i < 8; i++) {
            HSSFCell cellFmla = sheet.getRow(i).getCell(8);
            HSSFCell cellRef = sheet.getRow(i).getCell(9);

            double expectedValue = cellRef.getNumericCellValue();
            double actualValue = evaluator.evaluate(cellFmla).getNumberValue();

            assertEquals(expectedValue, actualValue, 0.0001,
                "Problem with a formula at " + new CellReference(cellFmla).formatAsString() + "[" + cellFmla.getCellFormula()+"] ");
        }

        // string criteria
        for (int i = 1; i < 9; i++) {
            HSSFCell cellFmla = sheet.getRow(i).getCell(13);
            HSSFCell cellRef = sheet.getRow(i).getCell(14);

            double expectedValue = cellRef.getNumericCellValue();
            double actualValue = evaluator.evaluate(cellFmla).getNumberValue();

            assertEquals(expectedValue, actualValue, 0.0001,
                "Problem with a formula at " + new CellReference(cellFmla).formatAsString() + "[" + cellFmla.getCellFormula()+"] ");
        }
    }

    @Test
    void testWildCards() {
        I_MatchPredicate mp;

        mp = createCriteriaPredicate(new StringEval("a*b"));
        confirmPredicate(false, mp, "abc");
        confirmPredicate(true, mp, "ab");
        confirmPredicate(true, mp, "axxb");
        confirmPredicate(false, mp, "xab");

        mp = createCriteriaPredicate(new StringEval("a?b"));
        confirmPredicate(false, mp, "abc");
        confirmPredicate(false, mp, "ab");
        confirmPredicate(false, mp, "axxb");
        confirmPredicate(false, mp, "xab");
        confirmPredicate(true, mp, "axb");

        mp = createCriteriaPredicate(new StringEval("a~?"));
        confirmPredicate(false, mp, "a~a");
        confirmPredicate(false, mp, "a~?");
        confirmPredicate(true, mp, "a?");

        mp = createCriteriaPredicate(new StringEval("~*a"));
        confirmPredicate(false, mp, "~aa");
        confirmPredicate(false, mp, "~*a");
        confirmPredicate(true, mp, "*a");

        mp = createCriteriaPredicate(new StringEval("12?12"));
        confirmPredicate(false, mp, 12812);
        confirmPredicate(true, mp, "12812");
        confirmPredicate(false, mp, "128812");
    }

    @Test
    void testWildCardsWithRegexMetaCharacters() {
        I_MatchPredicate mp;

        // bug 69878: '+' and '\\' were passed through to the regex unescaped
        mp = createCriteriaPredicate(new StringEval("A+B*"));
        confirmPredicate(true, mp, "A+B*");
        confirmPredicate(true, mp, "a+bcd");
        confirmPredicate(false, mp, "AAB");
        confirmPredicate(false, mp, "AB");

        mp = createCriteriaPredicate(new StringEval("\\*Foo+Bar*"));
        confirmPredicate(true, mp, "\\Foo+Bar");
        confirmPredicate(true, mp, "\\xFoo+Barx");
        confirmPredicate(false, mp, "Foo+Bar");
        confirmPredicate(false, mp, "\\FooBar");

        // every other character with a special meaning in a regex is a literal in Excel
        for (char c : "\\^$.|+()[]{}".toCharArray()) {
            mp = createCriteriaPredicate(new StringEval("a" + c + "b*"));
            confirmPredicate(true, mp, "a" + c + "b");
            confirmPredicate(true, mp, "a" + c + "bc");
            confirmPredicate(false, mp, "ab");
            confirmPredicate(false, mp, "a" + c + c + "b");
        }
        mp = createCriteriaPredicate(new StringEval("[a-z]*"));
        confirmPredicate(true, mp, "[a-z]");
        confirmPredicate(false, mp, "a");
        mp = createCriteriaPredicate(new StringEval("a{2}*"));
        confirmPredicate(true, mp, "a{2}");
        confirmPredicate(false, mp, "aa");
        mp = createCriteriaPredicate(new StringEval("a|b*"));
        confirmPredicate(true, mp, "a|b");
        confirmPredicate(false, mp, "a");
        confirmPredicate(false, mp, "b");
    }

    @Test
    void testEscapedTilde() {
        I_MatchPredicate mp;

        // '~~' is a literal tilde, so the '*' after it is still a wildcard
        mp = createCriteriaPredicate(new StringEval("a~~*"));
        confirmPredicate(true, mp, "a~");
        confirmPredicate(true, mp, "a~xyz");
        confirmPredicate(false, mp, "a");
        confirmPredicate(false, mp, "a*");

        // '~~~*' is a literal tilde followed by a literal asterisk
        mp = createCriteriaPredicate(new StringEval("a~~~*"));
        confirmPredicate(true, mp, "a~*");
        confirmPredicate(false, mp, "a~x");
        confirmPredicate(false, mp, "a~~*");
    }

    @Test
    void testWildCardsWithSeveralAsterisks() {
        I_MatchPredicate mp = createCriteriaPredicate(new StringEval("*a*b*c"));
        confirmPredicate(true, mp, "abc");
        confirmPredicate(true, mp, "xAxBxC");
        confirmPredicate(false, mp, "xAxBxCx");
        confirmPredicate(true, mp, "cbaabc");
        confirmPredicate(false, mp, "cba");

        mp = createCriteriaPredicate(new StringEval("a*?b"));
        confirmPredicate(false, mp, "ab");
        confirmPredicate(true, mp, "axb");
        confirmPredicate(true, mp, "abbb");
    }

    @Test
    void testWildCardsDoNotTakeExponentialTime() {
        // the criteria used to be matched with a backtracking regular expression,
        // which took minutes for this text: each '*' multiplied the work by the text length
        String text = "a".repeat(2000) + "b";
        I_MatchPredicate noMatch = createCriteriaPredicate(new StringEval("*a*a*c"));
        I_MatchPredicate match = createCriteriaPredicate(new StringEval("*A*a*B"));
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            confirmPredicate(false, noMatch, text);
            confirmPredicate(true, match, text);
        });
    }

    @Test
    void testWildCardsWithRegexMetaCharactersInWorkbook() throws IOException {
        // the reporter's steps for bug 69878
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet("Sheet1");
            HSSFRow row = sheet.createRow(0);
            row.createCell(0).setCellFormula("\"A+B*\"");
            HSSFCell cell = row.createCell(1);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            assertDouble(fe, cell, "COUNTIF(A1:A1, \"A+B*\")", 1);
            assertDouble(fe, cell, "COUNTIF(A1:A1, \"A+*\")", 1);
            assertDouble(fe, cell, "COUNTIF(A1:A1, \"A?B*\")", 1);
            assertDouble(fe, cell, "COUNTIF(A1:A1, \"AB*\")", 0);
            assertDouble(fe, cell, "SUMIF(A1:A1, \"A+B*\", B2:B2)", 0);
            assertDouble(fe, cell, "COUNTIFS(A1:A1, \"A+B*\")", 1);
        }
    }

    @Test
    void testNotQuiteWildCards() {
        I_MatchPredicate mp;

        // make sure special reg-ex chars are treated like normal chars
        mp = createCriteriaPredicate(new StringEval("a.b"));
        confirmPredicate(false, mp, "aab");
        confirmPredicate(true, mp, "a.b");


        mp = createCriteriaPredicate(new StringEval("a~b"));
        confirmPredicate(false, mp, "ab");
        confirmPredicate(false, mp, "axb");
        confirmPredicate(false, mp, "a~~b");
        confirmPredicate(true, mp, "a~b");

        mp = createCriteriaPredicate(new StringEval(">a*b"));
        confirmPredicate(false, mp, "a(b");
        confirmPredicate(true, mp, "aab");
        confirmPredicate(false, mp, "a*a");
        confirmPredicate(true, mp, "a*c");
    }

    private static void confirmPredicate(boolean expectedResult, I_MatchPredicate matchPredicate, int value) {
        assertEquals(expectedResult, matchPredicate.matches(new NumberEval(value)));
    }
    private static void confirmPredicate(boolean expectedResult, I_MatchPredicate matchPredicate, String value) {
        ValueEval ev = value == null ? BlankEval.instance : new StringEval(value);
        assertEquals(expectedResult, matchPredicate.matches(ev));
    }
    private static void confirmPredicate(boolean expectedResult, I_MatchPredicate matchPredicate, ErrorEval value) {
        assertEquals(expectedResult, matchPredicate.matches(value));
    }

    @Test
    void testCountifFromSpreadsheet() {
        testCountFunctionFromSpreadsheet("countifExamples.xls", 1, 2, 3, "countif");
    }

    /**
     * Two COUNTIF examples taken from
     * http://office.microsoft.com/en-us/excel-help/countif-function-HP010069840.aspx?CTT=5&origin=HA010277524
     */
    @Test
    void testCountifExamples() {
        HSSFWorkbook wb = HSSFTestDataSamples.openSampleWorkbook("countifExamples.xls");
        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

        HSSFSheet sheet1 = wb.getSheet("MSDN Example 1");
        for (int rowIx=7; rowIx<=12; rowIx++) {
            HSSFRow row = sheet1.getRow(rowIx-1);
            HSSFCell cellA = row.getCell(0);  // cell containing a formula with COUNTIF
            assertEquals(CellType.FORMULA, cellA.getCellType());
            HSSFCell cellC = row.getCell(2);  // cell with a reference value
            assertEquals(CellType.NUMERIC, cellC.getCellType());

            CellValue cv = fe.evaluate(cellA);
            double actualValue = cv.getNumberValue();
            double expectedValue = cellC.getNumericCellValue();
            assertEquals(expectedValue, actualValue, 0.0001,
                "Problem with a formula at  " + new CellReference(cellA).formatAsString() + ": " + cellA.getCellFormula() + " :Expected = (" + expectedValue + ") Actual=(" + actualValue + ") ");
        }

        HSSFSheet sheet2 = wb.getSheet("MSDN Example 2");
        for (int rowIx=9; rowIx<=14; rowIx++) {
            HSSFRow row = sheet2.getRow(rowIx-1);
            HSSFCell cellA = row.getCell(0);  // cell containing a formula with COUNTIF
            assertEquals(CellType.FORMULA, cellA.getCellType());
            HSSFCell cellC = row.getCell(2);  // cell with a reference value
            assertEquals(CellType.NUMERIC, cellC.getCellType());

            CellValue cv = fe.evaluate(cellA);
            double actualValue = cv.getNumberValue();
            double expectedValue = cellC.getNumericCellValue();

            assertEquals(expectedValue, actualValue, 0.0001,
                 "Problem with a formula at " + new CellReference(cellA).formatAsString() + "[" +
                 cellA.getCellFormula()+"]: Expected = (" + expectedValue + ") Actual=(" + actualValue + ") ");
        }
    }

    @Test
    void testCountBlankFromSpreadsheet() {
        testCountFunctionFromSpreadsheet("countblankExamples.xls", 1, 3, 4, "countblank");
    }

    private static void testCountFunctionFromSpreadsheet(String FILE_NAME, int START_ROW_IX, int COL_IX_ACTUAL, int COL_IX_EXPECTED, String functionName) {

        int failureCount = 0;
        HSSFWorkbook wb = HSSFTestDataSamples.openSampleWorkbook(FILE_NAME);
        HSSFSheet sheet = wb.getSheetAt(0);
        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
        int maxRow = sheet.getLastRowNum();
        for (int rowIx=START_ROW_IX; rowIx<maxRow; rowIx++) {
            HSSFRow row = sheet.getRow(rowIx);
            if(row == null) {
                continue;
            }
            HSSFCell cell = row.getCell(COL_IX_ACTUAL);
            CellValue cv = fe.evaluate(cell);
            double actualValue = cv.getNumberValue();
            double expectedValue = row.getCell(COL_IX_EXPECTED).getNumericCellValue();
            if (actualValue != expectedValue) {
                System.err.println("Problem with test case on row " + (rowIx+1) + " "
                        + "Expected = (" + expectedValue + ") Actual=(" + actualValue + ") ");
                failureCount++;
            }
        }

        assertEquals(0, failureCount, failureCount + " " + functionName + " evaluations failed.");
    }
}
