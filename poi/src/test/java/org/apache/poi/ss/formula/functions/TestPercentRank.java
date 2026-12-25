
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
import org.apache.poi.ss.usermodel.*;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Testcase for function PERCENTRANK()
 */
public class TestPercentRank {

    //https://support.microsoft.com/en-us/office/percentrank-function-f1b5836c-9619-4847-9fc9-080ec9024442
    @Test
    void testMicrosoftExample1() throws IOException {
        try (HSSFWorkbook wb = initWorkbook1()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,2)", 0.333);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,4)", 0.555);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,8)", 0.666);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,8,2)", 0.66);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,8,4)", 0.6666);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,5)", 0.583);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,1)", 0);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,13)", 1);
            // a huge significance changes nothing (and must not build a number with 1E9 digits)
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,8,1000000000)", 0.6666666666666666, 1E-15);
            assertDouble(fe, cell, "PERCENTRANK(A2:A11,5,1000000000)", 0.5833333333333334, 1E-15);
        }
    }

    @Test
    void testErrorCases() throws IOException {
        try (HSSFWorkbook wb = initWorkbook1()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(100);
            confirmErrorResult(fe, cell, "PERCENTRANK(A2:A11,0)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK(A2:A11,100)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK(B2:B11,100)", FormulaError.NUM);
            confirmErrorResult(fe, cell, "PERCENTRANK(A2:A11,8,0)", FormulaError.NUM);
        }
    }

    @Test
    void testZeroAndNegativeNumbers() throws IOException {
        // subtracting the same number from the data and from x does not change the rank
        for (int shift : new int[] {1, 4, 10, 20}) {
            try (HSSFWorkbook wb = initWorkbook1()) {
                for (int i = 1; i <= 10; i++) {
                    Cell data = wb.getSheetAt(0).getRow(i).getCell(0);
                    data.setCellValue(data.getNumericCellValue() - shift);
                }
                HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
                HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(100);
                assertDouble(fe, cell, "PERCENTRANK(A2:A11," + (1 - shift) + ")", 0);
                assertDouble(fe, cell, "PERCENTRANK(A2:A11," + (2 - shift) + ")", 0.333);
                assertDouble(fe, cell, "PERCENTRANK(A2:A11," + (4 - shift) + ")", 0.555);
                assertDouble(fe, cell, "PERCENTRANK(A2:A11," + (5 - shift) + ")", 0.583);
                assertDouble(fe, cell, "PERCENTRANK(A2:A11," + (8 - shift) + ")", 0.666);
                assertDouble(fe, cell, "PERCENTRANK(A2:A11," + (13 - shift) + ")", 1);
                confirmErrorResult(fe, cell, "PERCENTRANK(A2:A11," + (0 - shift) + ")", FormulaError.NA);
                confirmErrorResult(fe, cell, "PERCENTRANK(A2:A11," + (14 - shift) + ")", FormulaError.NA);
            }
        }
    }

    @Test
    void testDuplicates() throws IOException {
        // the expected values are results that Excel saved in a workbook
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            double[] data = {12, -1, 7.5, 56, 12, -4, 3};
            for (int i = 0; i < data.length; i++) {
                addRow(sheet, i, data[i]);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A1:A7,-4)", 0);
            assertDouble(fe, cell, "PERCENTRANK(A1:A7,3)", 0.333);
            assertDouble(fe, cell, "PERCENTRANK(A1:A7,10.5)", 0.611);
            assertDouble(fe, cell, "PERCENTRANK(A1:A7,40)", 0.939);
            assertDouble(fe, cell, "PERCENTRANK(A1:A7,56)", 1);
            confirmErrorResult(fe, cell, "PERCENTRANK(A1:A7,-4.1)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK(A1:A7,56.1)", FormulaError.NA);
        }
    }

    private HSSFWorkbook initWorkbook1() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet();
        addRow(sheet, 0, "Data");
        addRow(sheet, 1, 13);
        addRow(sheet, 2, 12);
        addRow(sheet, 3, 11);
        addRow(sheet, 4, 8);
        addRow(sheet, 5, 4);
        addRow(sheet, 6, 3);
        addRow(sheet, 7, 2);
        addRow(sheet, 8, 1);
        addRow(sheet, 9, 1);
        addRow(sheet, 10, 1);
        return wb;
    }

    private static void confirmErrorResult(HSSFFormulaEvaluator fe, HSSFCell cell, String formulaText, FormulaError expectedResult) {
        cell.setCellFormula(formulaText);
        fe.notifyUpdateCell(cell);
        CellValue result = fe.evaluate(cell);
        assertEquals(expectedResult.getCode(), result.getErrorValue());
    }
}
