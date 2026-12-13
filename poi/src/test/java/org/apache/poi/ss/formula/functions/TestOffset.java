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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.Offset.LinearOffsetRange;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for OFFSET function implementation
 */
final class TestOffset {

    /**
     * Excel's double to int conversion (for function 'OFFSET()') behaves more like Math.floor().
     * Note - negative values are not symmetrical
     * Fractional values are silently truncated.
     * Truncation is toward negative infinity.
     */
    @ParameterizedTest
    @CsvSource({
        "100.09, 100", "100.01, 100", "100.00, 100", "99.99, 99", "+2.01, +2",
        "+2.00, +2", "+1.99, +1", "+1.01, +1", "+1.00, +1", "+0.99,  0",
        "+0.01,  0", "0.00,  0","-0.01, -1", "-0.99, -1", "-1.00, -1",
        "-1.01, -2", "-1.99, -2", "-2.00, -2", "-2.01, -3"
    })
    void testDoubleConversion(double doubleVal, int expected) throws EvaluationException {
        assertEquals(expected, Offset.evaluateIntArg(new NumberEval(doubleVal), -1, -1));
    }

    @Test
    void testLinearOffsetRange() {
        LinearOffsetRange lor;

        lor = new LinearOffsetRange(3, 2);
        assertEquals(3, lor.getFirstIndex());
        assertEquals(4, lor.getLastIndex());
        lor = lor.normaliseAndTranslate(0); // expected no change
        assertEquals(3, lor.getFirstIndex());
        assertEquals(4, lor.getLastIndex());

        lor = lor.normaliseAndTranslate(5);
        assertEquals(8, lor.getFirstIndex());
        assertEquals(9, lor.getLastIndex());

        // negative length

        lor = new LinearOffsetRange(6, -4).normaliseAndTranslate(0);
        assertEquals(3, lor.getFirstIndex());
        assertEquals(6, lor.getLastIndex());


        // bounds checking
        lor = new LinearOffsetRange(0, 100);
        assertFalse(lor.isOutOfBounds(0, 16383));
        lor = lor.normaliseAndTranslate(16300);
        assertTrue(lor.isOutOfBounds(0, 16383));
        assertFalse(lor.isOutOfBounds(0, 65535));

        // an offset and a length that do not fit an int when they are added
        lor = new LinearOffsetRange(Integer.MAX_VALUE, 2);
        assertEquals(Integer.MAX_VALUE + 1L, lor.getLastIndex());
        assertTrue(lor.isOutOfBounds(0, 1048575));
        assertTrue(lor.normaliseAndTranslate(5).isOutOfBounds(0, 1048575));
        lor = new LinearOffsetRange(Integer.MIN_VALUE, Integer.MIN_VALUE).normaliseAndTranslate(0);
        assertTrue(lor.isOutOfBounds(0, 1048575));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "OFFSET(A1,2147483647,0,2,1)", "OFFSET(A1,0,2147483647,1,2)",
        "OFFSET(A3,2147483647,0)", "OFFSET(C1,0,2147483647)",
        "OFFSET(A1,-2147483648,0,-2147483648,1)", "OFFSET(A1,0,-2147483648,1,-2147483648)",
        "OFFSET(A1,0,0,2147483647,1)", "OFFSET(A1,0,0,1,2147483647)"
    })
    void testOffsetNearIntLimits(String formula) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Cell cell = workbook.createSheet().createRow(0).createCell(5);
            cell.setCellFormula("SUM(" + formula + ")");

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.ERROR, evaluator.evaluateFormulaCell(cell));
            assertEquals(FormulaError.REF.getCode(), cell.getErrorCellValue());
        }
    }

    /**
     * A negative height or width counts back from the offset cell, which is the last cell of the area
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        // A1:A7 holds 1..7 and A1:G1 holds 1..7
        "SUM(OFFSET(A7,0,0,-4,1)); 22", "ROWS(OFFSET(A7,0,0,-4,1)); 4",
        "SUM(OFFSET(A3,0,0,-3,1)); 6", "SUM(OFFSET(A1,6,0,-1,1)); 7",
        "SUM(OFFSET(A2:A3,4,0,-2,1)); 11",
        "SUM(OFFSET(G1,0,0,1,-4)); 22", "COLUMNS(OFFSET(G1,0,0,1,-4)); 4",
        "SUM(OFFSET(C1,0,0,1,-3)); 6",
        "SUM(OFFSET(A4,0,0,4,1)); 22"
    })
    void testOffsetWithNegativeHeightOrWidth(String formula, double expected) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            for (int i = 0; i < 7; i++) {
                sheet.createRow(i).createCell(0).setCellValue(i + 1);
                sheet.getRow(0).createCell(i).setCellValue(i + 1);
            }
            Cell cell = sheet.createRow(10).createCell(10);
            cell.setCellFormula(formula);

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.NUMERIC, evaluator.evaluateFormulaCell(cell));
            assertEquals(expected, cell.getNumericCellValue(), 0);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {"OFFSET(A4,0,0,-5,1)", "OFFSET(D1,0,0,1,-5)"})
    void testOffsetWithNegativeHeightOrWidthOutOfBounds(String formula) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Cell cell = workbook.createSheet().createRow(10).createCell(10);
            cell.setCellFormula("SUM(" + formula + ")");

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.ERROR, evaluator.evaluateFormulaCell(cell));
            assertEquals(FormulaError.REF.getCode(), cell.getErrorCellValue());
        }
    }

    /**
     * A .xls sheet ends at column IV and row 65536, so an OFFSET past them is a #REF! error
     * although it would be within a .xlsx sheet
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "OFFSET(A1,0,256)", "OFFSET(IV1,0,1)", "OFFSET(A1,0,0,1,257)",
        "OFFSET(A1,65536,0)", "OFFSET(A65536,1,0)", "OFFSET(A1,0,0,65537,1)"
    })
    void testOffsetBeyondExcel97Limits(String formula) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Row row = workbook.createSheet().createRow(0);
            row.createCell(0).setCellValue(5);
            Cell cell = row.createCell(5);
            cell.setCellFormula("SUM(" + formula + ")");

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.ERROR, evaluator.evaluateFormulaCell(cell));
            assertEquals(FormulaError.REF.getCode(), cell.getErrorCellValue());
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "SUM(OFFSET(A1,0,255)); 7", "SUM(OFFSET(A1,65535,0)); 9",
        "SUM(OFFSET(A2,0,0,65535,256)); 9", "COLUMNS(OFFSET(A1,0,0,1,256)); 256",
        "ROWS(OFFSET(A1,0,0,65536,1)); 65536"
    })
    void testOffsetAtExcel97Limits(String formula, double expected) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue(5);
            row.createCell(255).setCellValue(7);
            sheet.createRow(65535).createCell(0).setCellValue(9);
            Cell cell = row.createCell(5);
            cell.setCellFormula(formula);

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.NUMERIC, evaluator.evaluateFormulaCell(cell));
            assertEquals(expected, cell.getNumericCellValue(), 0);
        }
    }

    /**
     * An area that reaches the last row of the sheet is cut short at the last row in use. OFFSET
     * still has to work with the rows that the area refers to.
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        // A1 = 5, IV1 = 7, A65536 is empty and row 3 is the last row in use
        "ROWS(OFFSET(A1:A65536,0,0)); 65536", "ROWS(OFFSET(A5:A65536,0,0)); 65532",
        "ROWS(OFFSET(A5:A65536,-4,0)); 65532", "SUM(OFFSET(A5:A65536,-4,0)); 5",
        "SUM(OFFSET(A1:A65536,0,255)); 7", "ROWS(OFFSET(A:A,0,1)); 65536",
        "ROWS(OFFSET(A1:A65536,0,0,2,1)); 2"
    })
    void testOffsetOfAreaReachingLastRow(String formula, double expected) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue(5);
            row.createCell(255).setCellValue(7);
            Cell cell = sheet.createRow(2).createCell(5);
            cell.setCellFormula(formula);

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.NUMERIC, evaluator.evaluateFormulaCell(cell));
            assertEquals(expected, cell.getNumericCellValue(), 0);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "OFFSET(IU65535:IV65536,1,0)", "OFFSET(A5:A65536,1,0)", "OFFSET(A1:A65536,1,0)",
        "OFFSET(A:A,1,0)", "OFFSET(A5:A65536,-5,0)"
    })
    void testOffsetOfAreaReachingLastRowOutOfBounds(String formula) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            sheet.createRow(0).createCell(0).setCellValue(5);
            Cell cell = sheet.createRow(2).createCell(5);
            cell.setCellFormula("SUM(" + formula + ")");

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.ERROR, evaluator.evaluateFormulaCell(cell));
            assertEquals(FormulaError.REF.getCode(), cell.getErrorCellValue());
        }
    }

    @Test
    void testTooFewOrTooManyArguments() {
        ValueEval ref = EvalFactory.createRefEval("A1");
        ValueEval zero = new NumberEval(0);
        Offset offset = new Offset();
        assertEquals(ErrorEval.VALUE_INVALID, offset.evaluate(new ValueEval[] {}, 0, 0));
        assertEquals(ErrorEval.VALUE_INVALID, offset.evaluate(new ValueEval[] {ref}, 0, 0));
        assertEquals(ErrorEval.VALUE_INVALID, offset.evaluate(new ValueEval[] {ref, zero}, 0, 0));
        assertEquals(ErrorEval.VALUE_INVALID,
                offset.evaluate(new ValueEval[] {ref, zero, zero, zero, zero, zero}, 0, 0));
    }

    @Test
    void testOffsetWithEmpty23Arguments() throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Cell cell = workbook.createSheet().createRow(0).createCell(0);
            cell.setCellFormula("OFFSET(B1,,)");

            String value = "EXPECTED_VALUE";
            Cell valueCell = cell.getRow().createCell(1);
            valueCell.setCellValue(value);

            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();

            assertEquals(CellType.STRING, cell.getCachedFormulaResultType());
            assertEquals(value, cell.getStringCellValue());
        }
    }
}
