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

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for {@link Gcd}
 */
final class TestGcd {

    private static final OperationEvaluationContext ec = new OperationEvaluationContext(null, null, 0, 0, 0, null);

    //https://support.microsoft.com/en-us/office/gcd-function-d5107a51-69e3-461f-8e4c-ddfc21b5073a
    @Test
    void testBasic() {
        confirmValue(Arrays.asList(5, 2), 1.0);
        confirmValue(Arrays.asList(24, 36), 12.0);
        confirmValue(Arrays.asList(7, 1), 1.0);
        confirmValue(Arrays.asList(5, 0), 5.0);
        confirmValue(Arrays.asList(10, 5, 0), 5.0);
        confirmValue(Arrays.asList(10.9, 5, 0), 5.0);
        confirmValue(Arrays.asList(Math.pow(2, 53), 2.0), 2.0);
    }

    @Test
    void testTruncatesOnExcelsFifteenDigitView() {
        // 4.999999999999999 is 5 to Excel, so it is truncated to 5 rather than 4
        confirmValue(Arrays.asList(4.999999999999999, 10), 5.0);
        confirmValue(Arrays.asList(4.999999999999999), 5.0);
        confirmValue(Arrays.asList(2490399.9999999995, 2), 2.0);
        confirmValue(Arrays.asList(5.00000000000001, 10), 5.0);
        confirmValue(Arrays.asList(4.99999999999999, 10), 2.0);
    }

    @Test
    void testNumError() {
        confirmNumError(Arrays.asList(-1));
        confirmNumError(Arrays.asList(10, -1));
        confirmNumError(Arrays.asList(Math.pow(2, 54), 2.0));
    }

    @Test
    void testInvalidError() {
        confirmInvalid(Arrays.asList());
        confirmInvalid(Arrays.asList("num"));
        confirmInvalid(Arrays.asList(3, "num"));
    }

    @Test
    void testArgumentErrorIsPassedOn() {
        final NumberEval two = new NumberEval(2);
        for (ErrorEval error : new ErrorEval[]{ErrorEval.DIV_ZERO, ErrorEval.NA, ErrorEval.NUM_ERROR, ErrorEval.REF_INVALID}) {
            assertEquals(error, Gcd.instance.evaluate(new ValueEval[]{error}, ec));
            assertEquals(error, Gcd.instance.evaluate(new ValueEval[]{error, two}, ec));
            assertEquals(error, Gcd.instance.evaluate(new ValueEval[]{two, error}, ec));
        }
        // the first error is the result
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{ErrorEval.NA, ErrorEval.DIV_ZERO}, ec));
    }

    @Test
    void testArgumentErrorComesBeforeNumError() {
        // as Excel has it: a number out of range is #NUM! only if no argument is an error or a text
        final NumberEval negative = new NumberEval(-1);
        final NumberEval tooLarge = new NumberEval(Math.pow(2, 60));
        final ValueEval text = new StringEval("abc");
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{negative, ErrorEval.NA}, ec));
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{ErrorEval.NA, negative}, ec));
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{tooLarge, ErrorEval.NA}, ec));
        assertEquals(ErrorEval.VALUE_INVALID, Gcd.instance.evaluate(new ValueEval[]{negative, text}, ec));
        assertEquals(ErrorEval.VALUE_INVALID, Gcd.instance.evaluate(new ValueEval[]{text, ErrorEval.NA}, ec));
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{ErrorEval.NA, text}, ec));
        assertEquals(ErrorEval.NUM_ERROR, Gcd.instance.evaluate(new ValueEval[]{negative, new NumberEval(2)}, ec));
    }

    /**
     * every cell of a range or an array counts, also when the formula stands in one of the rows of the range;
     * the expected values are from Excel for the web
     */
    @Test
    void testRange() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, 8);
            addRow(sheet, 1, 6);
            addRow(sheet, 2, 4);
            addRow(sheet, 3);
            addRow(sheet, 4, "abc", "6");
            addRow(sheet, 5, true, 2.9);
            addRow(sheet, 6, "6", -1);
            addRow(sheet, 7);
            sheet.getRow(7).createCell(1).setCellErrorValue(FormulaError.NA.getCode());
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            for (int row : new int[]{0, 2, 7}) {
                HSSFCell cell = sheet.getRow(row).createCell(5);
                assertDouble(fe, cell, "GCD(A1:A3)", 2);
                assertDouble(fe, cell, "GCD(A1:A3,4)", 2);
                assertDouble(fe, cell, "GCD({8,12})", 4);
                assertError(fe, cell, "GCD({TRUE,2})", FormulaError.VALUE);
                assertError(fe, cell, "GCD(B7:B8)", FormulaError.NA);
                assertDouble(fe, cell, "GCD(B5:B6)", 2);
                assertError(fe, cell, "GCD(B6:B7)", FormulaError.NUM);
                assertError(fe, cell, "GCD(A1:A5)", FormulaError.VALUE);
                assertError(fe, cell, "GCD(A6:A7)", FormulaError.VALUE);
                assertError(fe, cell, "GCD(TRUE,2)", FormulaError.VALUE);
            }
        }
    }

    /**
     * a blank cell is 0 in a range of more than one cell, and is left out as a reference of its own;
     * the expected values are from Excel for the web
     */
    @Test
    void testBlankCells() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, 8);
            addRow(sheet, 1, 6);
            addRow(sheet, 2, 4);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(5);
            assertDouble(fe, cell, "GCD(A1:B4)", 2);
            assertDouble(fe, cell, "GCD(A4:B4)", 0);
            assertDouble(fe, cell, "GCD(A1,A2,A4)", 2);
            assertError(fe, cell, "GCD(A4)", FormulaError.VALUE);
            // the last row in use is row 3
            assertDouble(fe, cell, "GCD(A:A)", 2);
            assertDouble(fe, cell, "GCD(A1:A65536)", 2);
            assertDouble(fe, cell, "GCD(A3:A65536)", 4);
            assertDouble(fe, cell, "GCD(C:C)", 0);
            assertDouble(fe, cell, "GCD(C5:C65536)", 0);
        }
    }

    /**
     * A reference to several sheets gives #VALUE!, for a single cell and for a range. These are the results of Excel.
     */
    @Test
    void testReferenceToSeveralSheets() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet("Sheet1");
            addRow(sheet, 0, 8);
            addRow(sheet, 1, 16);
            addRow(sheet, 2, 24);
            HSSFSheet sheet2 = wb.createSheet("Sheet2");
            addRow(sheet2, 0, 12);
            addRow(sheet2, 1, 18);
            addRow(sheet2, 2, 30);
            addRow(sheet2, 3, 7);
            addRow(wb.createSheet("Sheet3"), 0, "x");
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(5);
            assertDouble(fe, cell, "SUM(Sheet1:Sheet2!A1:A3)", 108);
            assertError(fe, cell, "GCD(Sheet1:Sheet2!A1)", FormulaError.VALUE);
            assertError(fe, cell, "GCD(Sheet1:Sheet2!A1:A3)", FormulaError.VALUE);
            assertError(fe, cell, "GCD(Sheet1:Sheet2!A3:A4)", FormulaError.VALUE);
            assertError(fe, cell, "GCD(Sheet1:Sheet3!A1)", FormulaError.VALUE);
            assertError(fe, cell, "GCD(Sheet1:Sheet3!A1:A3)", FormulaError.VALUE);
            assertError(fe, cell, "IMSUM(Sheet1:Sheet2!A1:A3)", FormulaError.VALUE);
            // each sheet on its own is taken
            assertDouble(fe, cell, "GCD(Sheet1!A1:A3)", 8);
            assertDouble(fe, cell, "GCD(Sheet1!A1,Sheet2!A1)", 4);
            cell.setCellFormula("IMSUM(Sheet2!A1:A3)");
            fe.clearAllCachedResultValues();
            assertEquals("60", fe.evaluate(cell).getStringValue());
        }
    }

    private static ValueEval invokeValue(List<Object> numberList) {
        ValueEval[] args = new ValueEval[numberList.size()];
        int i = 0;
        for (Object obj : numberList) {
            if (obj instanceof Number) {
                args[i++] = new NumberEval(((Number)obj).doubleValue());
            } else {
                args[i++] = new StringEval(obj.toString());
            }
        }
        return Gcd.instance.evaluate(args, ec);
    }

    private static void confirmValue(List<Object> numberList, double expected) {
        ValueEval result = invokeValue(numberList);
        assertEquals(NumberEval.class, result.getClass());
        assertEquals(expected, ((NumberEval) result).getNumberValue(), 0.00000000000001);
    }

    private static void confirmNumError(List<Object> numberList) {
        ValueEval result = invokeValue(numberList);
        assertEquals(ErrorEval.class, result.getClass());
        assertEquals(ErrorEval.NUM_ERROR, result);
    }

    private static void confirmInvalid(List<Object> numberList) {
        ValueEval result = invokeValue(numberList);
        assertEquals(ErrorEval.class, result.getClass());
        assertEquals(ErrorEval.VALUE_INVALID, result);
    }
}
