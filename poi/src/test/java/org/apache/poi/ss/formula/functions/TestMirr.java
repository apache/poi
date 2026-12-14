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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;

import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link org.apache.poi.ss.formula.functions.Mirr}
 *
 * @see org.apache.poi.ss.formula.functions.TestIrr
 */
final class TestMirr {

    @Test
    void testMirr() throws EvaluationException {
        Mirr mirr = new Mirr();
        double mirrValue;

        double financeRate = 0.1;
        double reinvestRate = 0.12;
        double[] values = {-120000d, 39000d, 30000d, 21000d, 37000d, 46000d, financeRate, reinvestRate};
        mirrValue = mirr.evaluate(values);
        assertEquals(0.126094130366, mirrValue, 0.0000000001);

        financeRate = 0.05;
        reinvestRate = 0.08;
        values = new double[]{-7500d, 3000d, 5000d, 1200d, 4000d,  financeRate, reinvestRate};
        mirrValue = mirr.evaluate(values);
        assertEquals(0.18736225093, mirrValue, 0.0000000001);

        financeRate = 0.065;
        reinvestRate = 0.1;
        values = new double[]{-10000, 3400d, 6500d, 1000d,  financeRate, reinvestRate};
        mirrValue = mirr.evaluate(values);
        assertEquals(0.07039493966, mirrValue, 0.0000000001);

        financeRate = 0.07;
        reinvestRate = 0.01;
        values = new double[]{-10000d, -3400d, -6500d, -1000d, financeRate, reinvestRate};
        mirrValue = mirr.evaluate(values);
        assertEquals(-1, mirrValue, 0.0);

        financeRate = 0.1;
        reinvestRate = 0.12;
        values = new double[]{-1000d, -4000d, 5000d, 2000d, financeRate, reinvestRate};
        mirrValue = mirr.evaluate(values);
        assertEquals(0.179085686035, mirrValue, 0.0000000001);
    }

    @Test
    void testMirrErrors_expectDIV0() {
        Mirr mirr = new Mirr();

        double financeRate = 0.08;
        double reinvestRate = 0.05;
        double[] incomes = {120000d, 39000d, 30000d, 21000d, 37000d, 46000d, financeRate, reinvestRate};

        EvaluationException e = assertThrows(EvaluationException.class, () -> mirr.evaluate(incomes));
        assertEquals(ErrorEval.DIV_ZERO, e.getErrorEval());
    }

    @Test
    void testMirrZeroCashFlows() throws EvaluationException {
        // github-1681: a zero cash flow is still a period
        Mirr mirr = new Mirr();

        assertEquals(Math.sqrt(95d / 100d) - 1,
                mirr.evaluate(new double[]{-100d, 0d, 95d, 0.1, 0.1}), 0.0000000001);
        assertEquals(-0.025320565519, mirr.evaluate(new double[]{-100d, 0d, 95d, 0.1, 0.1}), 0.0000000001);
        assertEquals(0.144714242553, mirr.evaluate(new double[]{-100d, 0d, 0d, 150d, 0.1, 0.1}), 0.0000000001);
        assertEquals(0.125571725860, mirr.evaluate(new double[]{-100d, 60d, 0d, 70d, 0.1, 0.1}), 0.0000000001);
        // leading and trailing zeros are periods too
        assertEquals(0.022252415013, mirr.evaluate(new double[]{0d, -100d, 95d, 0.1, 0.1}), 0.0000000001);
        assertEquals(0.022252415013, mirr.evaluate(new double[]{-100d, 95d, 0d, 0.1, 0.1}), 0.0000000001);
        // no zero, unchanged
        assertEquals(-0.05, mirr.evaluate(new double[]{-100d, 95d, 0.1, 0.1}), 0.0000000001);
    }

    @Test
    void testMirrZeroCashFlowsWithOneSign() throws EvaluationException {
        Mirr mirr = new Mirr();

        // no income
        assertEquals(-1, mirr.evaluate(new double[]{-100d, 0d, -50d, 0.1, 0.1}), 0.0);
        // no payments
        EvaluationException e = assertThrows(EvaluationException.class,
                () -> mirr.evaluate(new double[]{100d, 0d, 50d, 0.1, 0.1}));
        assertEquals(ErrorEval.DIV_ZERO, e.getErrorEval());
        e = assertThrows(EvaluationException.class,
                () -> mirr.evaluate(new double[]{0d, 0d, 0d, 0.1, 0.1}));
        assertEquals(ErrorEval.DIV_ZERO, e.getErrorEval());
    }

    @Test
    void testZeroCashFlowInSheet() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet("Sheet1");
        sheet.createRow(0).createCell(0).setCellValue(-100d);
        sheet.createRow(1).createCell(0).setCellValue(0d);
        sheet.createRow(2).createCell(0).setCellValue(95d);

        HSSFCell cell = sheet.getRow(0).createCell(1);
        cell.setCellFormula("MIRR(A1:A3,0.1,0.1)");

        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
        fe.evaluateFormulaCell(cell);
        assertEquals(-0.025320565519, cell.getNumericCellValue(), 0.0000000001);
    }

    @Test
    void testMirrZeroCashFlowIsContinuous() throws EvaluationException {
        // a zero cash flow must give (almost) the same result as a tiny one of either sign
        Mirr mirr = new Mirr();
        double zero = mirr.evaluate(new double[]{-100d, 0d, 95d, 0.1, 0.1});
        assertEquals(zero, mirr.evaluate(new double[]{-100d, 1e-9, 95d, 0.1, 0.1}), 0.00000001);
        assertEquals(zero, mirr.evaluate(new double[]{-100d, -1e-9, 95d, 0.1, 0.1}), 0.00000001);
    }

    @Test
    void testMirrRates() throws EvaluationException {
        Mirr mirr = new Mirr();

        // the finance rate discounts the payments, the reinvest rate compounds the income
        assertEquals(0.083060305017,
                mirr.evaluate(new double[]{-100d, 0d, -50d, 0d, 200d, 0.05, 0.2}), 0.0000000001);
        assertEquals(0.103818553097,
                mirr.evaluate(new double[]{-100d, 0d, -50d, 0d, 200d, 0.2, 0.05}), 0.0000000001);
        assertEquals(0.117829985453,
                mirr.evaluate(new double[]{-100d, 0d, 95d, -20d, 0d, 80d, 0.07, 0.09}), 0.0000000001);
        // zero rates
        assertEquals(0.1, mirr.evaluate(new double[]{-100d, 0d, 121d, 0d, 0d}), 0.0000000001);
        // negative rates: one payment in the first period and one income in the last, so the rates have no effect
        assertEquals(-0.025320565519,
                mirr.evaluate(new double[]{-100d, 0d, 95d, -0.05, -0.02}), 0.0000000001);
    }

    @Test
    void testMirrLongSeriesOfZeros() throws EvaluationException {
        Mirr mirr = new Mirr();
        double[] values = new double[13];
        values[0] = -1000d;
        values[10] = 2000d;
        values[11] = 0.1;
        values[12] = 0.1;
        assertEquals(Math.pow(2, 0.1) - 1, mirr.evaluate(values), 0.0000000001);
        assertEquals(0.071773462536, mirr.evaluate(values), 0.0000000001);
    }

    @Test
    void testMirrSingleCashFlow() {
        // Excel gives #DIV/0! for a single cash flow, whatever its sign
        Mirr mirr = new Mirr();
        EvaluationException e = assertThrows(EvaluationException.class,
                () -> mirr.evaluate(new double[]{-100d, 0.1, 0.1}));
        assertEquals(ErrorEval.DIV_ZERO, e.getErrorEval());
        e = assertThrows(EvaluationException.class,
                () -> mirr.evaluate(new double[]{100d, 0.1, 0.1}));
        assertEquals(ErrorEval.DIV_ZERO, e.getErrorEval());

        // a blank cell is not a cash flow, so this is a single cash flow too
        CellValue cv = evaluateMirr("MIRR(A1:A2,0.1,0.1)", -100d, null);
        assertEquals(CellType.ERROR, cv.getCellType());
        assertEquals(FormulaError.DIV0.getCode(), cv.getErrorValue());
    }

    @Test
    void testBlankTextAndBooleanCellsAreIgnored() {
        // unlike a zero, these are not periods
        CellValue cv = evaluateMirr("MIRR(A1:A6,0.1,0.1)", -100d, null, "abc", "50", true, 95d);
        assertEquals(CellType.NUMERIC, cv.getCellType());
        assertEquals(-0.05, cv.getNumberValue(), 0.0000000001);

        cv = evaluateMirr("MIRR(A1:A6,0.1,0.1)", -100d, null, 0d, "abc", false, 95d);
        assertEquals(CellType.NUMERIC, cv.getCellType());
        assertEquals(-0.025320565519, cv.getNumberValue(), 0.0000000001);
    }

    @Test
    void testErrorInRange() {
        CellValue cv = evaluateMirr("MIRR(A1:A3,0.1,0.1)", -100d, FormulaError.NA, 95d);
        assertEquals(CellType.ERROR, cv.getCellType());
        assertEquals(FormulaError.NA.getCode(), cv.getErrorValue());
    }

    @Test
    void testErrorsInSheet() {
        // no payments
        CellValue cv = evaluateMirr("MIRR(A1:A3,0.1,0.1)", 100d, 0d, 95d);
        assertEquals(CellType.ERROR, cv.getCellType());
        assertEquals(FormulaError.DIV0.getCode(), cv.getErrorValue());

        cv = evaluateMirr("MIRR(A1:A3,0.1,0.1)", 0d, 0d, 0d);
        assertEquals(CellType.ERROR, cv.getCellType());
        assertEquals(FormulaError.DIV0.getCode(), cv.getErrorValue());

        // no income
        cv = evaluateMirr("MIRR(A1:A3,0.1,0.1)", -100d, 0d, -95d);
        assertEquals(CellType.NUMERIC, cv.getCellType());
        assertEquals(-1, cv.getNumberValue(), 0.0);

        // text rate
        cv = evaluateMirr("MIRR(A1:A3,\"abc\",0.1)", -100d, 0d, 95d);
        assertEquals(CellType.ERROR, cv.getCellType());
        assertEquals(FormulaError.VALUE.getCode(), cv.getErrorValue());
    }

    @Test
    void testArrayConstant() {
        CellValue cv = evaluateMirr("MIRR({-100,0,95},0.1,0.1)");
        assertEquals(CellType.NUMERIC, cv.getCellType());
        assertEquals(-0.025320565519, cv.getNumberValue(), 0.0000000001);

        cv = evaluateMirr("MIRR({-100;60;0;70},0.1,0.1)");
        assertEquals(CellType.NUMERIC, cv.getCellType());
        assertEquals(0.125571725860, cv.getNumberValue(), 0.0000000001);
    }

    @Test
    void testRatesFromCells() {
        CellValue cv = evaluateMirr("MIRR(A1:A5,A6,A7)", -100d, 0d, -50d, 0d, 200d, 0.05, 0.2);
        assertEquals(CellType.NUMERIC, cv.getCellType());
        assertEquals(0.083060305017, cv.getNumberValue(), 0.0000000001);
    }

    @Test
    void testRowAndTwoDimensionalRanges() {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet("Sheet1");
            HSSFRow row1 = sheet.createRow(0);
            row1.createCell(0).setCellValue(-100d);
            row1.createCell(1).setCellValue(60d);
            HSSFRow row2 = sheet.createRow(1);
            row2.createCell(0).setCellValue(0d);
            row2.createCell(1).setCellValue(70d);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            // a 2D range is read row by row: -100, 60, 0, 70
            HSSFCell cell = sheet.createRow(3).createCell(0);
            cell.setCellFormula("MIRR(A1:B2,0.1,0.1)");
            assertEquals(0.125571725860, fe.evaluate(cell).getNumberValue(), 0.0000000001);

            // a single row: -100, 60
            cell.setCellFormula("MIRR(A1:B1,0.1,0.1)");
            fe.clearAllCachedResultValues();
            assertEquals(-0.4, fe.evaluate(cell).getNumberValue(), 0.0000000001);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void testEvaluateInSheet() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet("Sheet1");
        HSSFRow row = sheet.createRow(0);

        row.createCell(0).setCellValue(-7500d);
        row.createCell(1).setCellValue(3000d);
        row.createCell(2).setCellValue(5000d);
        row.createCell(3).setCellValue(1200d);
        row.createCell(4).setCellValue(4000d);

        row.createCell(5).setCellValue(0.05d);
        row.createCell(6).setCellValue(0.08d);

        HSSFCell cell = row.createCell(7);
        cell.setCellFormula("MIRR(A1:E1, F1, G1)");

        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
        fe.clearAllCachedResultValues();
        fe.evaluateFormulaCell(cell);
        double res = cell.getNumericCellValue();
        assertEquals(0.18736225093, res, 0.00000001);
    }

    @Test
    void testMicrosoftSample() {
        // https://support.microsoft.com/en-us/office/mirr-function-b020f038-7492-4fb4-93c1-35c345b53524
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet("Sheet1");

        int row = 0;
        sheet.createRow(row++).createCell(0).setCellValue("Data");
        sheet.createRow(row++).createCell(0).setCellValue(-120000);
        sheet.createRow(row++).createCell(0).setCellValue(39000);
        sheet.createRow(row++).createCell(0).setCellValue(30000);
        sheet.createRow(row++).createCell(0).setCellValue(21000);
        sheet.createRow(row++).createCell(0).setCellValue(37000);
        sheet.createRow(row++).createCell(0).setCellValue(46000);
        sheet.createRow(row++).createCell(0).setCellValue(0.1);
        sheet.createRow(row++).createCell(0).setCellValue(0.12);

        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
        HSSFCell cell = sheet.createRow(row).createCell(0);
        cell.setCellFormula("MIRR(A2:A7, A8, A9)");
        fe.clearAllCachedResultValues();
        fe.evaluateFormulaCell(cell);
        assertEquals(0.126094, cell.getNumericCellValue(), 0.00000015);

        cell.setCellFormula("MIRR(A2:A5, A8, A9)");
        fe.clearAllCachedResultValues();
        fe.evaluateFormulaCell(cell);
        assertEquals(-0.048044655, cell.getNumericCellValue(), 0.00000015);

        cell.setCellFormula("MIRR(A2:A7, A8, .14)");
        fe.clearAllCachedResultValues();
        fe.evaluateFormulaCell(cell);
        assertEquals(0.134759111, cell.getNumericCellValue(), 0.00000015);
    }

    @Test
    void testMirrFromSpreadsheet() {
        HSSFWorkbook wb = HSSFTestDataSamples.openSampleWorkbook("mirrTest.xls");
        HSSFSheet sheet = wb.getSheet("Mirr");
        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
        int failureCount = 0;
        int[] resultRows = {9, 19, 29, 45, 53};

        for (int rowNum : resultRows) {
            HSSFRow row = sheet.getRow(rowNum);
            HSSFCell cellA = row.getCell(0);
            try {
                CellValue cv = fe.evaluate(cellA);
                assertFormulaResult(cv, cellA);
            } catch (Throwable e) {
                failureCount++;
            }
        }

        HSSFRow row = sheet.getRow(37);
        HSSFCell cellA = row.getCell(0);
        CellValue cv = fe.evaluate(cellA);
        assertEquals(ErrorEval.DIV_ZERO.getErrorCode(), cv.getErrorValue());

        assertEquals(0, failureCount, "IRR assertions failed");
    }

    /**
     * Puts the values in A1, A2, ... (null leaves the cell blank) and evaluates the formula in B1.
     */
    private static CellValue evaluateMirr(String formula, Object... columnA) {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet("Sheet1");
            for (int i = 0; i < columnA.length; i++) {
                HSSFCell cell = sheet.createRow(i).createCell(0);
                Object value = columnA[i];
                if (value instanceof Double) {
                    cell.setCellValue((Double) value);
                } else if (value instanceof String) {
                    cell.setCellValue((String) value);
                } else if (value instanceof Boolean) {
                    cell.setCellValue((Boolean) value);
                } else if (value instanceof FormulaError) {
                    cell.setCellErrorValue((FormulaError) value);
                }
            }
            HSSFRow row = sheet.getRow(0) == null ? sheet.createRow(0) : sheet.getRow(0);
            HSSFCell formulaCell = row.createCell(1);
            formulaCell.setCellFormula(formula);
            return new HSSFFormulaEvaluator(wb).evaluate(formulaCell);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void assertFormulaResult(CellValue cv, HSSFCell cell) {
        double actualValue = cv.getNumberValue();
        double expectedValue = cell.getNumericCellValue(); // cached formula result calculated by Excel
        assertEquals(CellType.NUMERIC, cv.getCellType(), "Invalid formula result: " + cv);
        assertEquals(expectedValue, actualValue, 1E-8);
    }
}
