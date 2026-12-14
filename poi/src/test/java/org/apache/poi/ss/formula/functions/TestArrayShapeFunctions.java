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

import static org.apache.poi.ss.util.Utils.assertBoolean;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;
import static org.apache.poi.ss.util.Utils.assertString;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.api.Test;

/**
 * Tests for VSTACK, HSTACK, TAKE, DROP, CHOOSEROWS, CHOOSECOLS, TOROW, TOCOL, WRAPROWS, WRAPCOLS and EXPAND. The
 * results were checked with Excel.
 */
class TestArrayShapeFunctions {

    @Test
    void testStack() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertDouble(fe, cell, "ROWS(VSTACK(A1:B2,C3:C4))", 4);
            assertDouble(fe, cell, "COLUMNS(VSTACK(A1:B2,C3:C4))", 2);
            assertError(fe, cell, "INDEX(VSTACK(A1:B2,C3:C4),3,2)", FormulaError.NA);
            assertDouble(fe, cell, "INDEX(VSTACK(A1:B2,C3:C4),4,1)", 12);
            assertError(fe, cell, "INDEX(HSTACK(A1:A2,B1:C3),3,1)", FormulaError.NA);
            assertDouble(fe, cell, "COLUMNS(HSTACK(A1:A2,B1:C3))", 3);
            assertDouble(fe, cell, "INDEX(HSTACK(1,{2,3}),1,3)", 3);
            assertDouble(fe, cell, "INDEX(VSTACK(E1:E3),2)", 0);
            assertBoolean(fe, cell, "ISBLANK(INDEX(VSTACK(E1:E3),2))", true);
            assertDouble(fe, cell, "SUM(VSTACK(A1:A4*2))", 44);
        }
    }

    @Test
    void testTake() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertDouble(fe, cell, "SUM(TAKE(A1:C4,2))", 21);
            assertDouble(fe, cell, "SUM(TAKE(A1:C4,-1,-2))", 23);
            assertDouble(fe, cell, "SUM(TAKE(A1:C4,,1))", 22);
            assertError(fe, cell, "TAKE(A1:C4,0)", FormulaError.CALC);
            assertDouble(fe, cell, "SUM(TAKE(A1:C4,10))", 78);
            assertDouble(fe, cell, "SUM(DROP(A1:C4,1,1))", 51);
            assertDouble(fe, cell, "SUM(DROP(A1:C4,-3))", 6);
            assertError(fe, cell, "DROP(A1:C4,4)", FormulaError.CALC);
            assertError(fe, cell, "DROP(A1:C4,-9.22337203685478E+18)", FormulaError.CALC);
            assertDouble(fe, cell, "SUM(TAKE(A1:C4,1.9))", 6);
            assertDouble(fe, cell, "SUM(TAKE(A1:C4,-1.9))", 33);
            assertError(fe, cell, "TAKE(A1:C4,G1)", FormulaError.DIV0);
            assertError(fe, cell, "TAKE(A1:C4,\"x\")", FormulaError.VALUE);
            assertDouble(fe, cell, "ROWS(TAKE(A1:C4,1,1))", 1);
        }
    }

    @Test
    void testChoose() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertDouble(fe, cell, "SUM(CHOOSEROWS(A1:C4,1,-1))", 39);
            assertDouble(fe, cell, "INDEX(CHOOSEROWS(A1:C4,{2,2}),2,3)", 6);
            assertError(fe, cell, "CHOOSEROWS(A1:C4,0)", FormulaError.VALUE);
            assertError(fe, cell, "CHOOSEROWS(A1:C4,5)", FormulaError.VALUE);
            assertError(fe, cell, "CHOOSEROWS(A1:C4,-9.22337203685478E+18)", FormulaError.VALUE);
            assertError(fe, cell, "CHOOSECOLS(A1:C4,-9.22337203685478E+18)", FormulaError.VALUE);
            assertDouble(fe, cell, "SUM(CHOOSECOLS(A1:C4,-1))", 30);
            assertDouble(fe, cell, "INDEX(CHOOSECOLS(A1:C4,3,1),1,2)", 1);
        }
    }

    @Test
    void testFlatten() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertDouble(fe, cell, "INDEX(TOROW(A1:C4),5)", 5);
            assertDouble(fe, cell, "INDEX(TOROW(A1:C4,,TRUE),5)", 2);
            assertDouble(fe, cell, "COLUMNS(TOROW(E1:E3,1))", 2);
            assertDouble(fe, cell, "COUNTA(TOCOL(E1:E3))", 3);
            assertDouble(fe, cell, "ROWS(TOCOL(G1:G2,2))", 1);
            assertError(fe, cell, "TOCOL(E2,1)", FormulaError.CALC);
            assertError(fe, cell, "TOCOL(A1:C4,4)", FormulaError.VALUE);
            assertBoolean(fe, cell, "ISBLANK(INDEX(TOCOL(E1:E3),2))", true);
            assertDouble(fe, cell, "ROWS(TOCOL(G2))", 1);
        }
    }

    @Test
    void testWrap() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertError(fe, cell, "INDEX(WRAPROWS(A1:A4,3),2,2)", FormulaError.NA);
            assertDouble(fe, cell, "INDEX(WRAPROWS(A1:A4,3,0),2,1)", 10);
            assertDouble(fe, cell, "ROWS(WRAPCOLS(A1:C1,2))", 2);
            assertString(fe, cell, "INDEX(WRAPCOLS(A1:C1,2,\"x\"),2,2)", "x");
            assertError(fe, cell, "WRAPROWS(A1:B2,2)", FormulaError.VALUE);
            assertError(fe, cell, "WRAPROWS(A1:A4,0)", FormulaError.NUM);
            assertDouble(fe, cell, "SUM(WRAPCOLS(A1:A4,3,0))", 22);
        }
    }

    @Test
    void testExpand() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertDouble(fe, cell, "ROWS(EXPAND(A1:B2,3))", 3);
            assertString(fe, cell, "INDEX(EXPAND(A1:B2,3,3,\"-\"),3,3)", "-");
            assertError(fe, cell, "INDEX(EXPAND(A1:B2,,3),1,3)", FormulaError.NA);
            assertError(fe, cell, "EXPAND(A1:B2,1)", FormulaError.VALUE);
            // Excel gives #VALUE! for these counts, which do not fit in an int
            assertError(fe, cell, "EXPAND(A1:B2,4294967296,4294967296)", FormulaError.VALUE);
            assertError(fe, cell, "EXPAND(A1:B2,2,9.22337203685478E+18)", FormulaError.VALUE);
            assertError(fe, cell, "EXPAND(A1:B2,2147483648)", FormulaError.VALUE);
            assertError(fe, cell, "EXPAND(A1,46340,199037374477572)", FormulaError.VALUE);
            // more cells than POI allows in a result
            assertError(fe, cell, "EXPAND(A1:B2,16777216,2)", FormulaError.NUM);
            assertError(fe, cell, "EXPAND(A1:B2,2147483647,2147483647)", FormulaError.NUM);
            assertBoolean(fe, cell, "ISBLANK(INDEX(EXPAND(E1:E3,4),2))", true);
        }
    }

    @Test
    void testRowsOfSingleValue() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertDouble(fe, cell, "ROWS(5)", 1);
            assertDouble(fe, cell, "COLUMNS(5)", 1);
            assertError(fe, cell, "ROWS(1/0)", FormulaError.DIV0);
        }
    }

    @Test
    void testArrayFormula() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFSheet sheet = wb.getSheetAt(0);
            sheet.setArrayFormula("WRAPROWS(TOCOL(A1:C2),2)", CellRangeAddress.valueOf("K1:L3"));
            fe.evaluateAll();
            assertEquals(1, sheet.getRow(0).getCell(10).getNumericCellValue());
            assertEquals(2, sheet.getRow(0).getCell(11).getNumericCellValue());
            assertEquals(5, sheet.getRow(2).getCell(10).getNumericCellValue());
            assertEquals(6, sheet.getRow(2).getCell(11).getNumericCellValue());
        }
    }

    /**
     * A1:C4 has 1 to 12 by rows, E1:E3 "a", nothing and "c", G1:G2 #DIV/0! and 5
     */
    private static HSSFWorkbook initWorkbook() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet();
        for (int r = 0; r < 4; r++) {
            HSSFRow row = sheet.createRow(r);
            for (int c = 0; c < 3; c++) {
                row.createCell(c).setCellValue(r * 3 + c + 1);
            }
        }
        sheet.getRow(0).createCell(4).setCellValue("a");
        sheet.getRow(2).createCell(4).setCellValue("c");
        sheet.getRow(0).createCell(6).setCellFormula("1/0");
        sheet.getRow(1).createCell(6).setCellValue(5);
        return wb;
    }
}
