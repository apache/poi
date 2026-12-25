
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
package org.apache.poi.ss.formula.atp;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Testcase for function PERCENTRANK.EXC()
 */
public class TestPercentRankExcFunction {

    // PERCENTRANK.INC test case (for comparison)
    @Test
    void testPercentRankIncExample1() throws IOException {
        try (HSSFWorkbook wb = initWorkbook1()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,1)", 0.09);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,13)", 0.909);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,2)", 0.363);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,4)", 0.545);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,8)", 0.636);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,8,2)", 0.63);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,8,4)", 0.6363);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11,5)", 0.568);
        }
    }

    //https://support.microsoft.com/en-us/office/percentrank-exc-function-d8afee96-b7e2-4a2f-8c01-8fcdedaa6314
    @Test
    void testMicrosoftExample1() throws IOException {
        try (HSSFWorkbook wb = initWorkbook2()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A10, 7)", 0.7);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A10,5.43)", 0.381);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A10,5.43,1)", 0.3);
        }
    }

    @Test
    void testErrorCases() throws IOException {
        try (HSSFWorkbook wb = initWorkbook1()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(100);
            confirmErrorResult(fe, cell, "PERCENTRANK.EXC(A2:A11,0)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK.EXC(A2:A11,100)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK.EXC(B2:B11,100)", FormulaError.NUM);
            confirmErrorResult(fe, cell, "PERCENTRANK.EXC(A2:A11,8,0)", FormulaError.NUM);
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
                assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11," + (1 - shift) + ")", 0.09);
                assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11," + (2 - shift) + ")", 0.363);
                assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11," + (4 - shift) + ")", 0.545);
                assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11," + (5 - shift) + ")", 0.568);
                assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11," + (8 - shift) + ")", 0.636);
                assertDouble(fe, cell, "PERCENTRANK.EXC(A2:A11," + (13 - shift) + ")", 0.909);
                confirmErrorResult(fe, cell, "PERCENTRANK.EXC(A2:A11," + (0 - shift) + ")", FormulaError.NA);
                confirmErrorResult(fe, cell, "PERCENTRANK.EXC(A2:A11," + (14 - shift) + ")", FormulaError.NA);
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
            assertDouble(fe, cell, "PERCENTRANK.EXC(A1:A7,-4)", 0.125);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A1:A7,3)", 0.375);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A1:A7,10.5)", 0.583);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A1:A7,40)", 0.829);
            assertDouble(fe, cell, "PERCENTRANK.EXC(A1:A7,56)", 0.875);
            confirmErrorResult(fe, cell, "PERCENTRANK.EXC(A1:A7,-4.1)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK.EXC(A1:A7,56.1)", FormulaError.NA);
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

    private HSSFWorkbook initWorkbook2() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet();
        addRow(sheet, 0, "Data");
        addRow(sheet, 1, 1);
        addRow(sheet, 2, 2);
        addRow(sheet, 3, 3);
        addRow(sheet, 4, 6);
        addRow(sheet, 5, 6);
        addRow(sheet, 6, 6);
        addRow(sheet, 7, 7);
        addRow(sheet, 8, 8);
        addRow(sheet, 9, 9);
        return wb;
    }

    private static void confirmErrorResult(HSSFFormulaEvaluator fe, HSSFCell cell, String formulaText, FormulaError expectedResult) {
        cell.setCellFormula(formulaText);
        fe.notifyUpdateCell(cell);
        CellValue result = fe.evaluate(cell);
        assertEquals(expectedResult.getCode(), result.getErrorValue());
    }
}
