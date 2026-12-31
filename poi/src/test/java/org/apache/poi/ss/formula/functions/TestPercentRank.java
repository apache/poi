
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

import org.apache.poi.ss.usermodel.FormulaError;
import static org.apache.poi.ss.util.Utils.assertError;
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
            confirmErrorResult(fe, cell, "PERCENTRANK(B2:B11,100)", FormulaError.NA);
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

    @Test
    void testEqualNumbers() throws IOException {
        // all the expected values are results of Excel
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            double[] data = {1, 2, 2, 3};
            for (int i = 0; i < data.length; i++) {
                addRow(sheet, i, data[i]);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,1)", 0);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,2)", 0.333);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,3)", 1);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,1.5)", 0.166);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,2.5)", 0.833);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,2.25)", 0.75);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,1.5,5)", 0.16666);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,2.5,5)", 0.83333);
        }
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            double[] data = {1, 1, 2, 4, 4, 4, 7, 9, 9};
            for (int i = 0; i < data.length; i++) {
                addRow(sheet, i, data[i]);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,1)", 0);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,2)", 0.25);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,4)", 0.375);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,7)", 0.75);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,9)", 0.875);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,1.5)", 0.187);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,3)", 0.312);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,5)", 0.666);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,8)", 0.812);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,1.2)", 0.15);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,6.9)", 0.745);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,4,5)", 0.375);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,1.5,5)", 0.1875);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,5,5)", 0.66666);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,6.9,5)", 0.74583);
            assertDouble(fe, cell, "PERCENTRANK(A1:A9,9,5)", 0.875);
        }
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            double[] data = {-4, -4, -1, 0, 0, 3};
            for (int i = 0; i < data.length; i++) {
                addRow(sheet, i, data[i]);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,-4)", 0);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,-1)", 0.4);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,0)", 0.6);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,3)", 1);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,-2.5)", 0.3);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,-0.5)", 0.5);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,1.5)", 0.9);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,2)", 0.933);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,-1,5)", 0.4);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,2,5)", 0.93333);
            assertDouble(fe, cell, "PERCENTRANK(A1:A6,1.5,5)", 0.9);
        }
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            double[] data = {5, 5, 5, 5};
            for (int i = 0; i < data.length; i++) {
                addRow(sheet, i, data[i]);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A1:A4,5)", 0);
            confirmErrorResult(fe, cell, "PERCENTRANK(A1:A4,4)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK(A1:A4,6)", FormulaError.NA);
        }
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            double[] data = {5, 5};
            for (int i = 0; i < data.length; i++) {
                addRow(sheet, i, data[i]);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A1:A2,5)", 0);
        }
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            double[] data = {5};
            for (int i = 0; i < data.length; i++) {
                addRow(sheet, i, data[i]);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(100);
            assertDouble(fe, cell, "PERCENTRANK(A1:A1,5)", 1);
            confirmErrorResult(fe, cell, "PERCENTRANK(A1:A1,4)", FormulaError.NA);
            confirmErrorResult(fe, cell, "PERCENTRANK(A1:A1,6)", FormulaError.NA);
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

    /** Expected values are from Excel. */
    @Test
    void testArgumentsAsInExcel() throws Exception {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, 1, true, 30);
            addRow(sheet, 1, 2, false, "x");
            addRow(sheet, 2, 3, 4, true);
            addRow(sheet, 3, 4, "7", 20);
            addRow(sheet, 4, 5, null, 10);
            // E4 is #VALUE!
            sheet.getRow(3).createCell(4).setCellErrorValue(FormulaError.VALUE.getCode());
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(10);
            assertDouble(fe, cell, "PERCENTRANK({1,\"2\",3},2)", 0.5, 1E-9);
            assertDouble(fe, cell, "PERCENTRANK(C1:C5,20)", 0.5, 1E-9);
            assertDouble(fe, cell, "PERCENTRANK(3,3)", 1.0, 1E-9);
            assertDouble(fe, cell, "PERCENTRANK(TRUE,1)", 1.0, 1E-9);
            assertDouble(fe, cell, "PERCENTRANK(\"3\",3)", 1.0, 1E-9);
            assertDouble(fe, cell, "PERCENTRANK(A1:A5,3,)", 0.5, 1E-9);
            assertError(fe, cell, "PERCENTRANK(B1,1)", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(B1:B2,4)", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(B5,1)", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(A1:A5,B5)", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(A1:A5,\"x\")", FormulaError.VALUE);
            assertError(fe, cell, "PERCENTRANK(A1:A5,1,\"x\")", FormulaError.VALUE);
            assertError(fe, cell, "PERCENTRANK({1,#DIV/0!},1)", FormulaError.DIV0);
            assertError(fe, cell, "PERCENTRANK({1,#DIV/0!},9)", FormulaError.DIV0);
            assertError(fe, cell, "PERCENTRANK({1,#DIV/0!},1,0)", FormulaError.DIV0);
            assertError(fe, cell, "PERCENTRANK({1,#DIV/0!},NA())", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK({1,#DIV/0!},1,NA())", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(NA(),1/0)", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(E4,NA())", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(A1:A5,9,0)", FormulaError.NA);
            assertError(fe, cell, "PERCENTRANK(A1:A5,3,B5)", FormulaError.NUM);
            assertDouble(fe, cell, "PERCENTRANK(B1:B5,4)", 1.0, 1E-9);
        }
    }
}
