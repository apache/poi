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

import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A cell holds at most {@link TextFunction#MAX_RESULT_LENGTH} characters, so the functions that
 * join text give #VALUE! for a longer result instead of building it.
 */
class TestTextResultLength {
    private static final int MAX = TextFunction.MAX_RESULT_LENGTH;

    /**
     * Each formula of the chain is twice as long as the one before it, so without the limit a
     * workbook of a few kilobytes evaluates to as much text as there is memory for.
     */
    @Test
    void testChainedConcatenation() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Row row = wb.createSheet().createRow(0);
            row.createCell(0).setCellValue("ab");
            for (int i = 1; i <= 24; i++) {
                String previous = new CellReference(0, i - 1).formatAsString();
                row.createCell(i).setCellFormula(previous + "&" + previous);
            }
            FormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            // 2 characters doubled 13 times
            assertEquals(16384, fe.evaluate(row.getCell(13)).getStringValue().length());
            confirmValueInvalid(fe.evaluate(row.getCell(14)));
            confirmValueInvalid(fe.evaluate(row.getCell(24)));
        }
    }

    @Test
    void testConcatenation() throws IOException {
        confirmLength("A1&B1", MAX - 1, 1, MAX);
        confirmValueInvalid("A1&B1", MAX, 1);
        confirmLength("CONCAT(A1,B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("CONCAT(A1,B1)", MAX, 1);
        confirmValueInvalid("CONCAT(A1:B1)", MAX, 1);
        confirmLength("CONCATENATE(A1,B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("CONCATENATE(A1,B1)", MAX, 1);
        confirmLength("TEXTJOIN(\"\",TRUE,A1,B1)", MAX - 1, 1, MAX);
        confirmValueInvalid("TEXTJOIN(\"\",TRUE,A1,B1)", MAX, 1);
        confirmValueInvalid("TEXTJOIN(B1,TRUE,A1,A1)", MAX / 2 + 1, 1);
        confirmValueInvalid("TEXTJOIN(A1:B1,TRUE,A1,A1,A1)", MAX / 2, 1);
        confirmValueInvalid("ARRAYTOTEXT(A1:B1)", MAX, 1);
    }

    @Test
    void testTextReplacedByLongerText() throws IOException {
        // every character of the first cell is replaced by the whole of the second one
        confirmLength("SUBSTITUTE(A1,\"a\",B1)", 3, MAX / 3, MAX / 3 * 3);
        confirmValueInvalid("SUBSTITUTE(A1,\"a\",B1)", 3, MAX / 3 + 1);
        confirmLength("SUBSTITUTE(A1,\"a\",B1,2)", 3, MAX - 2, MAX);
        confirmValueInvalid("SUBSTITUTE(A1,\"a\",B1,2)", 3, MAX - 1);
        confirmLength("REPLACE(A1,1,0,B1)", 3, MAX - 3, MAX);
        confirmValueInvalid("REPLACE(A1,1,0,B1)", 3, MAX - 2);
    }

    private static void confirmLength(String formula, int lengthA, int lengthB, int expected) throws IOException {
        CellValue value = evaluate(formula, lengthA, lengthB);
        assertEquals(CellType.STRING, value.getCellType(), formula);
        assertEquals(expected, value.getStringValue().length(), formula);
    }

    private static void confirmValueInvalid(String formula, int lengthA, int lengthB) throws IOException {
        confirmValueInvalid(evaluate(formula, lengthA, lengthB));
    }

    private static void confirmValueInvalid(CellValue value) {
        assertEquals(CellType.ERROR, value.getCellType());
        assertEquals(FormulaError.VALUE, FormulaError.forInt(value.getErrorValue()));
    }

    /**
     * Evaluates a formula over A1 and B1, which hold that many 'a' and 'b' characters.
     */
    private static CellValue evaluate(String formula, int lengthA, int lengthB) throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue("a".repeat(lengthA));
            row.createCell(1).setCellValue("b".repeat(lengthB));
            Cell cell = row.createCell(2);
            cell.setCellFormula(formula);
            return new HSSFFormulaEvaluator(wb).evaluate(cell);
        }
    }
}
