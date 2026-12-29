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

package org.apache.poi.ss.formula;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.functions.Value;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Tests for {@link FormulaEvaluationLimits}: the text that operators and functions result in, and the
 * text that is read as a number, are limited in length, and the limits can be changed.
 */
@Isolated // changes limits that apply to all workbooks
class TestFormulaEvaluationLimits {
    private static final int MAX = FormulaEvaluationLimits.DEFAULT_MAX_TEXT_LENGTH;
    private static final int MAX_NUMBER = FormulaEvaluationLimits.DEFAULT_MAX_NUMBER_TEXT_LENGTH;

    @AfterEach
    void restoreDefaults() {
        FormulaEvaluationLimits.setMaxTextLength(FormulaEvaluationLimits.DEFAULT_MAX_TEXT_LENGTH);
        FormulaEvaluationLimits.setMaxNumberTextLength(FormulaEvaluationLimits.DEFAULT_MAX_NUMBER_TEXT_LENGTH);
    }

    @Test
    void testDefaults() {
        assertEquals(SpreadsheetVersion.EXCEL2007.getMaxTextLength(), FormulaEvaluationLimits.DEFAULT_MAX_TEXT_LENGTH);
        assertEquals(32767, FormulaEvaluationLimits.getMaxTextLength());
        assertEquals(1000, FormulaEvaluationLimits.getMaxNumberTextLength());
    }

    @Test
    void testNegativeLimits() {
        assertThrows(IllegalArgumentException.class, () -> FormulaEvaluationLimits.setMaxTextLength(-1));
        assertThrows(IllegalArgumentException.class, () -> FormulaEvaluationLimits.setMaxNumberTextLength(-1));
        assertEquals(MAX, FormulaEvaluationLimits.getMaxTextLength());
        assertEquals(MAX_NUMBER, FormulaEvaluationLimits.getMaxNumberTextLength());
    }

    /**
     * Each formula of the chain is twice as long as the one before it, so without the limit a
     * small workbook evaluates to as much text as there is memory for.
     */
    @Test
    void testChainedConcatenation() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Row row = wb.createSheet().createRow(0);
            row.createCell(0).setCellValue("ab");
            for (int i = 1; i <= 40; i++) {
                String previous = new CellReference(0, i - 1).formatAsString();
                row.createCell(i).setCellFormula(previous + "&" + previous);
            }
            FormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            // 2 characters doubled 13 times
            assertEquals(16384, fe.evaluate(row.getCell(13)).getStringValue().length());
            confirmValueInvalid(fe.evaluate(row.getCell(14)), "doubled 14 times");
            confirmValueInvalid(fe.evaluate(row.getCell(40)), "doubled 40 times");
        }
    }

    @Test
    void testJoinedText() throws IOException {
        confirmLength("A1&B1", MAX - 1, 1, MAX);
        confirmValueInvalid("A1&B1", MAX, 1);
        confirmLength("CONCAT(A1,B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("CONCAT(A1,B1)", MAX, 1);
        confirmLength("CONCAT(A1:B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("CONCAT(A1:B1)", MAX, 1);
        confirmLength("CONCATENATE(A1,B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("CONCATENATE(A1,B1)", MAX, 1);
        confirmLength("TEXTJOIN(\"\",TRUE,A1,B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("TEXTJOIN(\"\",TRUE,A1,B1)", MAX, 1);
        // the omitted delimiter is no delimiter
        confirmLength("TEXTJOIN(,TRUE,A1,B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("TEXTJOIN(,TRUE,A1,B1)", MAX, 1);
        // the delimiters count
        confirmLength("TEXTJOIN(B1,TRUE,A1,A1)", MAX / 2, 1, MAX);
        confirmValueInvalid("TEXTJOIN(B1,TRUE,A1,A1)", MAX / 2 + 1, 1);
        confirmLength("TEXTJOIN(B1:C1,TRUE,A1,A1,A1)", MAX / 3 - 1, 2, MAX / 3 * 3);
        confirmValueInvalid("TEXTJOIN(B1:C1,TRUE,A1,A1,A1)", MAX / 3, 2);
        confirmLength("ARRAYTOTEXT(A1:B1)", MAX - 3, 1, MAX);
        confirmValueInvalid("ARRAYTOTEXT(A1:B1)", MAX - 2, 1);
        // the quotes and brackets of the strict format count
        confirmLength("ARRAYTOTEXT(A1,1)", MAX - 4, 1, MAX);
        confirmValueInvalid("ARRAYTOTEXT(A1,1)", MAX - 3, 1);
        confirmValueInvalid("VALUETOTEXT(A1,1)", MAX - 1, 1);
    }

    @Test
    void testRepeatedAndReplacedText() throws IOException {
        confirmLength("REPT(A1,0)", 3, 0, 0);
        confirmLength("REPT(A1," + MAX / 3 + ")", 3, 0, MAX / 3 * 3);
        confirmValueInvalid("REPT(A1," + (MAX / 3 + 1) + ")", 3, 0);
        confirmValueInvalid("REPT(A1,1E9)", 3, 0);
        // every character of the first cell is replaced by the whole of the second one
        confirmLength("SUBSTITUTE(A1,\"a\",B1)", 3, MAX / 3, MAX / 3 * 3);
        confirmValueInvalid("SUBSTITUTE(A1,\"a\",B1)", 3, MAX / 3 + 1);
        confirmValueInvalid("SUBSTITUTE(A1,\"a\",B1)", MAX, MAX);
        confirmLength("SUBSTITUTE(A1,\"a\",B1,2)", 3, MAX - 2, MAX);
        confirmValueInvalid("SUBSTITUTE(A1,\"a\",B1,2)", 3, MAX - 1);
        confirmLength("REPLACE(A1,1,0,B1)", 3, MAX - 3, MAX);
        confirmValueInvalid("REPLACE(A1,1,0,B1)", 3, MAX - 2);
        confirmLength("REPLACE(A1,2,1,B1)", 3, MAX - 2, MAX);
        confirmValueInvalid("REPLACE(A1,2,1,B1)", 3, MAX - 1);
        confirmLength("REPLACE(A1,9,1,B1)", 3, MAX - 3, MAX);
        confirmValueInvalid("REPLACE(A1,9,1,B1)", 3, MAX - 2);
    }

    @Test
    void testLowerTextLimit() throws IOException {
        FormulaEvaluationLimits.setMaxTextLength(10);
        confirmLength("A1&B1", 5, 5, 10);
        confirmValueInvalid("A1&B1", 5, 6);
        confirmValueInvalid("CONCAT(A1:B1)", 5, 6);
        confirmValueInvalid("TEXTJOIN(\"-\",TRUE,A1,B1)", 5, 5);
        confirmValueInvalid("REPT(A1,3)", 5, 0);
        confirmValueInvalid("SUBSTITUTE(A1,\"a\",B1)", 2, 6);
        // whichever the function: these have no check of their own
        confirmLength("UPPER(A1)", 10, 0, 10);
        confirmValueInvalid("UPPER(A1)", 11, 0);
        confirmValueInvalid("TEXT(1,A1)", 11, 0);
        confirmValueInvalid("LEN(UPPER(A1))", 11, 0);
        // the text of a cell is not the result of an operator or a function
        confirmLength("A1", 11, 0, 11);
        assertEquals(11.0, evaluate("LEN(A1)", 11, 0).getNumberValue());

        FormulaEvaluationLimits.setMaxTextLength(0);
        confirmLength("A1&B1", 0, 0, 0);
        confirmValueInvalid("A1&B1", 1, 0);
    }

    @Test
    void testHigherTextLimit() throws IOException {
        FormulaEvaluationLimits.setMaxTextLength(100_000);
        confirmLength("A1&B1", MAX, MAX, 2 * MAX);
        confirmLength("CONCAT(A1:B1,A1)", MAX, MAX, 3 * MAX);
        confirmLength("TEXTJOIN(\"\",TRUE,A1:B1)", MAX, MAX, 2 * MAX);
        confirmLength("REPT(A1,1000)", 100, 0, 100_000);
        confirmValueInvalid("REPT(A1,1001)", 100, 0);
        confirmLength("SUBSTITUTE(A1,\"a\",B1)", 10, 10_000, 100_000);
        confirmValueInvalid("SUBSTITUTE(A1,\"a\",B1)", 10, 10_001);
        confirmLength("REPLACE(A1,1,0,B1)", MAX, MAX, 2 * MAX);
        confirmLength("UPPER(A1&B1)", MAX, MAX, 2 * MAX);
    }

    @Test
    void testNumberText() throws IOException {
        // 0.000...0, which is as long as the text of a number may be
        String allowed = "0." + "0".repeat(MAX_NUMBER - 2);
        String tooLong = allowed + "0";
        assertEquals(MAX_NUMBER, allowed.length());

        assertEquals(0.0, OperandResolver.parseDouble(allowed));
        assertNull(OperandResolver.parseDouble(tooLong));
        // the spaces count
        assertNull(OperandResolver.parseDouble(" ".repeat(MAX_NUMBER) + "1"));
        assertEquals(0.0, Value.convertTextToNumber(allowed));
        assertNull(Value.convertTextToNumber(tooLong));

        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue(allowed);
            row.createCell(1).setCellValue(tooLong);
            row.createCell(2).setCellValue("(" + tooLong + ")");
            row.createCell(3).setCellValue("1" + "0".repeat(MAX_NUMBER) + " 1/2");
            row.createCell(4).setCellValue(tooLong + "i");
            Cell cell = row.createCell(5);
            FormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            for (String formula : new String[]{"A1+1", "VALUE(A1)+1", "NUMBERVALUE(A1,\".\",\",\")+1", "IMABS(A1)+1"}) {
                cell.setCellFormula(formula);
                fe.notifyUpdateCell(cell);
                assertEquals(1.0, fe.evaluate(cell).getNumberValue(), formula);
            }
            for (String formula : new String[]{"B1+1", "VALUE(B1)", "VALUE(C1)", "VALUE(D1)", "NUMBERVALUE(B1,\".\",\",\")"}) {
                cell.setCellFormula(formula);
                fe.notifyUpdateCell(cell);
                confirmValueInvalid(fe.evaluate(cell), formula);
            }
            for (String formula : new String[]{"IMABS(B1)", "IMABS(E1)"}) {
                cell.setCellFormula(formula);
                fe.notifyUpdateCell(cell);
                CellValue value = fe.evaluate(cell);
                assertEquals(CellType.ERROR, value.getCellType(), formula);
                assertEquals(FormulaError.NUM, FormulaError.forInt(value.getErrorValue()), formula);
            }
            // such text is no number to the functions that skip text
            cell.setCellFormula("COUNT(A1:B1,B1)");
            fe.notifyUpdateCell(cell);
            assertEquals(0.0, fe.evaluate(cell).getNumberValue());

            // a number in a formula
            cell.setCellFormula(allowed + "+1");
            fe.notifyUpdateCell(cell);
            assertEquals(1.0, fe.evaluate(cell).getNumberValue());
            assertThrows(FormulaParseException.class, () -> cell.setCellFormula(tooLong + "+1"));
            assertThrows(FormulaParseException.class, () -> cell.setCellFormula("1" + "0".repeat(MAX_NUMBER) + "+1"));
            assertThrows(FormulaParseException.class, () -> cell.setCellFormula("1E-" + "0".repeat(MAX_NUMBER) + "1+1"));
        }
    }

    @Test
    void testNumberTextLimitChanged() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue("12345");
            row.createCell(1).setCellValue("123456");
            row.createCell(2).setCellValue("0." + "0".repeat(2 * MAX_NUMBER) + "1E" + (2 * MAX_NUMBER + 1));
            Cell cell = row.createCell(3);
            cell.setCellFormula("A1+B1");
            FormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            assertEquals(135801.0, fe.evaluate(cell).getNumberValue());

            FormulaEvaluationLimits.setMaxNumberTextLength(5);
            fe.clearAllCachedResultValues();
            assertEquals(12345.0, OperandResolver.parseDouble("12345"));
            assertNull(OperandResolver.parseDouble("123456"));
            confirmValueInvalid(fe.evaluate(cell), "A1+B1");
            cell.setCellFormula("A1+1");
            fe.notifyUpdateCell(cell);
            assertEquals(12346.0, fe.evaluate(cell).getNumberValue());
            assertThrows(FormulaParseException.class, () -> cell.setCellFormula("A1+123456"));
            // numbers are not text: no limit for them
            cell.setCellFormula("A1+12345*10000");
            fe.notifyUpdateCell(cell);
            assertEquals(123462345.0, fe.evaluate(cell).getNumberValue());

            FormulaEvaluationLimits.setMaxNumberTextLength(3 * MAX_NUMBER);
            fe.clearAllCachedResultValues();
            assertNotNull(OperandResolver.parseDouble("0." + "0".repeat(2 * MAX_NUMBER)));
            cell.setCellFormula("C1+1");
            fe.notifyUpdateCell(cell);
            assertEquals(2.0, fe.evaluate(cell).getNumberValue());
        }
    }

    private static void confirmLength(String formula, int lengthA, int lengthB, int expected) throws IOException {
        CellValue value = evaluate(formula, lengthA, lengthB);
        assertEquals(CellType.STRING, value.getCellType(), formula);
        assertEquals(expected, value.getStringValue().length(), formula);
    }

    private static void confirmValueInvalid(String formula, int lengthA, int lengthB) throws IOException {
        confirmValueInvalid(evaluate(formula, lengthA, lengthB), formula);
    }

    private static void confirmValueInvalid(CellValue value, String formula) {
        assertEquals(CellType.ERROR, value.getCellType(), formula);
        assertEquals(FormulaError.VALUE, FormulaError.forInt(value.getErrorValue()), formula);
    }

    /**
     * Evaluates a formula over A1 and B1, which hold that many 'a' and 'b' characters.
     * C1 holds a "c".
     */
    private static CellValue evaluate(String formula, int lengthA, int lengthB) throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue("a".repeat(lengthA));
            row.createCell(1).setCellValue("b".repeat(lengthB));
            row.createCell(2).setCellValue("c");
            Cell cell = row.createCell(3);
            cell.setCellFormula(formula);
            return new HSSFFormulaEvaluator(wb).evaluate(cell);
        }
    }
}
