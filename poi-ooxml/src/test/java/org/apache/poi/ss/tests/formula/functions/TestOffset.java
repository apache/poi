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

package org.apache.poi.ss.tests.formula.functions;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * XSSF-specific tests for the {@code OFFSET} function, including row indices above
 * {@link Short#MAX_VALUE} (32,767) (follow-up to Bug #66614).
 */
class TestOffset {
    @Test
    void testOffsetRowGreaterThan32767() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Sheet1");
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            Cell formula = sheet.createRow(2).createCell(0);

            // the first row and column that a short cannot index
            sheet.createRow(32768).createCell(0).setCellValue(111);
            formula.setCellFormula("OFFSET(A1, 32768, 0)");
            assertEquals(111, evaluator.evaluate(formula).getNumberValue(), 0);

            sheet.createRow(40000).createCell(1).setCellValue(222);
            formula.setCellFormula("SUM(OFFSET(B1, 40000, 0, 2, 1))");
            evaluator.clearAllCachedResultValues();
            assertEquals(222, evaluator.evaluate(formula).getNumberValue(), 0);

            // the last row and column of EXCEL2007 (row 1,048,575, col 16,383)
            sheet.createRow(1048575).createCell(16383).setCellValue(999);
            formula.setCellFormula("OFFSET(A1, 1048575, 16383)");
            evaluator.clearAllCachedResultValues();
            assertEquals(999, evaluator.evaluate(formula).getNumberValue(), 0);
        }
    }

    /**
     * OFFSET into the columns after {@code IV} and the rows after {@code 65536}, which a
     * {@code .xlsx} sheet has and a {@code .xls} sheet does not: the formulas of the first two
     * lines are {@code #REF!} errors in HSSF
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        // A1 = 1, IW1 = 3, XFD1 = 5, A65537 = 4, A1048576 = 6, XFD1048576 = 7
        "OFFSET(A1,0,256); 3", "OFFSET(IV1,0,1); 3", "SUM(OFFSET(A1,0,0,1,257)); 4",
        "OFFSET(A1,65536,0); 4", "OFFSET(A65536,1,0); 4", "SUM(OFFSET(A1,0,0,65537,1)); 5",
        // the whole of the first row and of the first column
        "COLUMNS(OFFSET(A1,0,0,1,16384)); 16384", "SUM(OFFSET(A1,0,0,1,16384)); 9",
        "ROWS(OFFSET(A1,0,0,1048576,1)); 1048576", "SUM(OFFSET(A1,0,0,1048576,1)); 11",
        // from the last cell of the sheet
        "OFFSET(XFD1048576,0,0); 7", "OFFSET(XFD1048576,-1048575,-16383); 1",
        "OFFSET(XFD1048576,-1048575,0); 5", "OFFSET(XFD1048576,0,-16383); 6",
        // a negative width or height counts back from the offset cell: IW1:XFD1 and A65537:A1048576
        "SUM(OFFSET(XFD1,0,0,1,-16128)); 8", "COLUMNS(OFFSET(XFD1,0,0,1,-16128)); 16128",
        "SUM(OFFSET(A1048576,0,0,-983040,1)); 10", "ROWS(OFFSET(A1048576,0,0,-983040,1)); 983040",
        // an area as the base reference
        "SUM(OFFSET(A1:B2,65535,0)); 4", "SUM(OFFSET(A1:B2,0,255)); 3",
        "SUM(OFFSET(A1:B2,1048574,16382)); 7", "SUM(OFFSET(XFC1048575:XFD1048576,0,0)); 7",
        // a whole column
        "ROWS(OFFSET(A:A,0,1)); 1048576", "SUM(OFFSET(B:B,0,-1)); 11", "SUM(OFFSET(A:A,0,16383)); 12"
    })
    void testOffsetBeyondExcel97Limits(String formula, double expected) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Sheet1");
            Row firstRow = sheet.createRow(0);
            firstRow.createCell(0).setCellValue(1);
            firstRow.createCell(256).setCellValue(3);
            firstRow.createCell(16383).setCellValue(5);
            sheet.createRow(65536).createCell(0).setCellValue(4);
            Row lastRow = sheet.createRow(1048575);
            lastRow.createCell(0).setCellValue(6);
            lastRow.createCell(16383).setCellValue(7);
            // not in the first row or column, nor in the last ones, which the formulas refer to
            Cell cell = sheet.createRow(2).createCell(10);
            cell.setCellFormula(formula);

            CellValue result = wb.getCreationHelper().createFormulaEvaluator().evaluate(cell);
            assertEquals(CellType.NUMERIC, result.getCellType());
            assertEquals(expected, result.getNumberValue(), 0);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // beyond the last row only, beyond the last column only, beyond both
        "OFFSET(A1, 1048576, 0)", "OFFSET(A1, 0, 16384)", "OFFSET(A1, 1048576, 16384)",
        // an area that starts within the sheet and ends beyond it
        "OFFSET(A1, 1048575, 0, 2, 1)", "OFFSET(A1, 0, 16383, 1, 2)",
        "OFFSET(A1, -1, 0)", "OFFSET(A1, 0, -1)",
        // from the last row and the last column
        "OFFSET(XFD1, 0, 1)", "OFFSET(A1048576, 1, 0)", "OFFSET(XFD1048576, 0, 0, 2, 1)",
        "OFFSET(XFD1048576, 0, 0, 1, 2)",
        // an area as the base reference, moved so that only its last row or column is beyond the sheet
        "OFFSET(XFC1048574:XFD1048575, 2, 0)", "OFFSET(XFB1:XFC2, 0, 2)",
        // an area that reaches the last row, which is cut short at the last row in use
        "OFFSET(XFC1048575:XFD1048576, 1, 0)", "OFFSET(A5:A1048576, 1, 0)", "OFFSET(B:B, 1, 0)",
        // one column wider and one row taller than the sheet
        "OFFSET(A1, 0, 0, 1, 16385)", "OFFSET(A1, 0, 0, 1048577, 1)",
        "OFFSET(XFD1, 0, 0, 1, -16385)", "OFFSET(A1048576, 0, 0, -1048577, 1)"
    })
    void testOffsetOutOfBounds(String formula) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Cell cell = wb.createSheet("Sheet1").createRow(2).createCell(0);
            cell.setCellFormula(formula);
            CellValue result = wb.getCreationHelper().createFormulaEvaluator().evaluate(cell);
            assertEquals(CellType.ERROR, result.getCellType());
            assertEquals(FormulaError.REF.getCode(), result.getErrorValue());
        }
    }
}
