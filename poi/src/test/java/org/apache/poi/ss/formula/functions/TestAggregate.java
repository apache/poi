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

import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.Utils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for AGGREGATE. The tests with hidden rows are in BaseTestFormulaEvaluatorHiddenRows.
 */
final class TestAggregate {

    private HSSFWorkbook wb;
    private HSSFSheet sheet;
    private HSSFFormulaEvaluator fe;
    private HSSFCell cell;

    @BeforeEach
    void setUp() {
        wb = new HSSFWorkbook();
        sheet = wb.createSheet("Sheet1");
        cell = sheet.createRow(50).createCell(10);
        fe = new HSSFFormulaEvaluator(wb);
        // the example of Microsoft's documentation
        Object[][] rows = {{FormulaError.DIV0, 82}, {72, 65}, {30, 95}, {FormulaError.NUM, 63}, {31, 53},
                {96, 71}, {32, 55}, {81, 83}, {33, 100}, {53, 91}, {34, 89}};
        for (int i = 0; i < rows.length; i++) {
            Utils.addRow(sheet, i, rows[i]);
        }
    }

    @AfterEach
    void tearDown() throws IOException {
        wb.close();
    }

    private void confirm(String formula, double expected) {
        assertDouble(fe, cell, formula, expected, Math.abs(expected) * 1e-12);
    }

    private void confirmError(String formula, FormulaError expected) {
        assertError(fe, cell, formula, expected);
    }

    @Test
    void testMicrosoftExample() {
        confirm("AGGREGATE(4,6,A1:A11)", 96);
        confirm("AGGREGATE(14,6,A1:A11,3)", 72);
        confirmError("AGGREGATE(15,6,A1:A11)", FormulaError.VALUE);
        confirm("AGGREGATE(12,6,A1:A11,B1:B11)", 68);
        confirm("MAX(AGGREGATE(4,6,A1:A11),1)", 96);
    }

    @Test
    void testFunctions() {
        String[] functions = {"AVERAGE", "COUNT", "COUNTA", "MAX", "MIN", "PRODUCT", "STDEV", "STDEVP", "SUM", "VAR",
                "VARP", "MEDIAN"};
        for (int i = 0; i < functions.length; i++) {
            cell.setCellFormula(functions[i] + "(B1:B11)");
            fe.notifyUpdateCell(cell);
            confirm("AGGREGATE(" + (i + 1) + ",4,B1:B11)", fe.evaluate(cell).getNumberValue());
        }
        confirmError("AGGREGATE(13,4,B1:B11)", FormulaError.NA);
        confirm("AGGREGATE(13,6,B1:B11,B5)", 53);
        confirm("AGGREGATE(14,4,B1:B11,2)", 95);
        confirm("AGGREGATE(15,4,B1:B11,2)", 55);
        confirm("AGGREGATE(16,4,B1:B11,0.25)", 64);
        confirm("AGGREGATE(17,4,B1:B11,1)", 64);
        confirm("AGGREGATE(18,4,B1:B11,0.25)", 63);
        confirm("AGGREGATE(19,4,B1:B11,1)", 63);
    }

    @Test
    void testErrors() {
        // the first error is the result
        confirmError("AGGREGATE(9,4,A1:A11)", FormulaError.DIV0);
        confirmError("AGGREGATE(9,0,A1:A11)", FormulaError.DIV0);
        confirmError("AGGREGATE(9,5,A1:A11)", FormulaError.DIV0);
        confirmError("AGGREGATE(14,4,A1:A11,1)", FormulaError.DIV0);
        confirm("AGGREGATE(9,2,A1:A11)", 462);
        confirm("AGGREGATE(9,3,A1:A11)", 462);
        confirm("AGGREGATE(9,7,A1:A11)", 462);
        confirm("AGGREGATE(9,6,A2,A4,A5)", 103);
        confirm("AGGREGATE(9,6,(A2,A4:A5))", 103);
        // these do not have the error as the result
        confirm("AGGREGATE(2,4,A1:A11)", 9);
        confirm("AGGREGATE(3,4,A1:A11)", 11);
        confirm("AGGREGATE(3,6,A1:A11)", 9);
        // nothing is left
        confirm("AGGREGATE(9,6,A1)", 0);
        confirm("AGGREGATE(2,6,A1)", 0);
        confirm("AGGREGATE(3,6,A1)", 0);
        confirmError("AGGREGATE(1,6,A1)", FormulaError.DIV0);
        confirmError("AGGREGATE(14,6,A1,1)", FormulaError.NUM);
    }

    @Test
    void testArguments() {
        confirmError("AGGREGATE(0,4,B1:B11)", FormulaError.VALUE);
        confirmError("AGGREGATE(20,4,B1:B11)", FormulaError.VALUE);
        confirmError("AGGREGATE(9,-1,B1:B11)", FormulaError.VALUE);
        confirmError("AGGREGATE(9,8,B1:B11)", FormulaError.VALUE);
        confirmError("AGGREGATE(\"x\",4,B1:B11)", FormulaError.VALUE);
        confirmError("AGGREGATE(9,NA(),B1:B11)", FormulaError.NA);
        confirmError("AGGREGATE(9,4)", FormulaError.VALUE);
        confirmError("AGGREGATE(14,4,B1:B11,1,2)", FormulaError.VALUE);
        confirmError("AGGREGATE(14,4,B1:B11,12)", FormulaError.NUM);
        // these functions only take references
        confirmError("AGGREGATE(9,4,5)", FormulaError.VALUE);
        confirmError("AGGREGATE(9,4,{1,2})", FormulaError.VALUE);
        confirmError("AGGREGATE(9,4,B1:B11*1)", FormulaError.VALUE);
        wb.createSheet("Sheet2");
        confirmError("AGGREGATE(9,4,Sheet1:Sheet2!B1:B2)", FormulaError.VALUE);
    }

    @Test
    void testArrays() {
        confirm("AGGREGATE(14,6,{1,5,3},2)", 3);
        // not in an array formula: the smallest B of the rows where A is more than 50
        confirm("AGGREGATE(15,6,B1:B11/(A1:A11>50),1)", 65);
        confirm("AGGREGATE(15,6,B1:B11/(A1:A11>50),3)", 83);
        confirm("AGGREGATE(15,6,ROW(A1:A11)/(B1:B11=100),1)", 9);
        confirm("AGGREGATE(15,6,ROW(B:B)/(B:B=100),1)", 9);
        confirm("INDEX(A1:A11,AGGREGATE(14,6,ROW(B1:B11)/(B1:B11<60),1))", 32);
        confirm("AGGREGATE(14,6,COLUMN(A1:B1)/(A2:B2<70),1)", 2);
        confirm("SUMPRODUCT(ROW(A1:A3))", 6);
        confirm("SUMPRODUCT(COLUMN(A1:C1))", 6);
        confirm("SUMPRODUCT((B1:B11=100)*ROW(B1:B11))", 9);
        confirm("ROW(A2:A11)", 2);
        confirm("AGGREGATE(14,6,B:B/(A:A>50),1)", 91);
        confirm("AGGREGATE(15,6,A:A*1,1)", 0);
        confirmError("AGGREGATE(14,4,B1:B11/(A1:A11>50),1)", FormulaError.DIV0);
        confirmError("AGGREGATE(14,6,B1:B11/(A1:A11>500),1)", FormulaError.NUM);
    }

    @Test
    void testCheckedInExcel() {
        for (int i = 0; i < 5; i++) {
            sheet.createRow(i).createCell(0);
        }
        sheet.getRow(0).getCell(0).setCellValue(10);
        sheet.getRow(1).getCell(0).setCellValue(20);
        sheet.getRow(2).getCell(0).setCellFormula("NA()");
        sheet.getRow(3).getCell(0).setCellFormula("SUBTOTAL(9,A1:A2)");
        sheet.getRow(4).getCell(0).setCellFormula("AGGREGATE(9,6,A1:A2)");
        confirm("AGGREGATE(9,2,A1:A5)", 30);
        confirm("SUBTOTAL(9,A1:A2,A5)", 30);
        confirm("AGGREGATE(9,6,A1:A5)", 90);
        confirm("AGGREGATE(14,6,A1:A5/(A1:A5>15),1)", 30);
        confirm("SUM(AGGREGATE(14,6,A1:A5,{1,2}))", 60);
        confirmError("AGGREGATE(1,6,A3)", FormulaError.DIV0);
        confirmError("AGGREGATE(14,6,A3,1)", FormulaError.NUM);
        confirmError("AGGREGATE(9,8,A1)", FormulaError.VALUE);
        confirm("AGGREGATE(9,,A1:A2)", 30);
        confirm("AGGREGATE(9,2.9,A1:A5)", 30);
        confirm("AGGREGATE(2,6,A3)", 0);
        confirm("AGGREGATE(14,6,A1:A2,1.5)", 10);
        // LARGE rounds k up, SMALL rounds it down, and k must not be more than the count
        confirm("AGGREGATE(15,6,A1:A2,1.5)", 10);
        confirm("LARGE(A1:A2,1.5)", 10);
        confirm("SMALL(A1:A2,1.5)", 10);
        confirm("SMALL(A1:A2,2)", 20);
        confirmError("SMALL(A1:A2,2.5)", FormulaError.NUM);
        confirmError("SMALL(A1:A2,0.5)", FormulaError.NUM);
        confirm("SMALL(A1:A2,(1-0.9)*20)", 10);
        // an error in k, then one among the values, comes before the limits of k
        confirmError("SMALL(A1:A2,NA())", FormulaError.NA);
        confirmError("LARGE({1,2,#N/A},1/0)", FormulaError.DIV0);
        confirmError("SMALL({1,2,#N/A},0)", FormulaError.NA);
        confirm("SUMPRODUCT(ROW(A1:A3))", 6);
        // the same with an array of k
        confirm("SUM(AGGREGATE(15,6,A1:A5,{1;2;3}))", 60);
        confirmError("SUM(AGGREGATE(14,6,A1:A5,{1,9}))", FormulaError.NUM);
    }

    @Test
    void testRowInArrayFormula() {
        sheet.setArrayFormula("ROW(A5:A7)", CellRangeAddress.valueOf("D21:D23"));
        sheet.setArrayFormula("SMALL(B1:B11,ROW(A1:A3))", CellRangeAddress.valueOf("E21:E23"));
        double[] smallest = {53, 55, 63};
        for (int i = 0; i < 3; i++) {
            assertEquals(5 + i, fe.evaluate(sheet.getRow(20 + i).getCell(3)).getNumberValue());
            assertEquals(smallest[i], fe.evaluate(sheet.getRow(20 + i).getCell(4)).getNumberValue());
        }
    }

    @Test
    void testNested() {
        sheet.createRow(11).createCell(1).setCellFormula("SUBTOTAL(9,B1:B11)");
        sheet.createRow(12).createCell(1).setCellFormula("AGGREGATE(9,6,B1:B11)");
        sheet.createRow(13).createCell(1).setCellFormula("SUM(B1:B11)");
        double sum = 847;
        for (int option = 0; option <= 3; option++) {
            confirm("AGGREGATE(9," + option + ",B1:B14)", 2 * sum);
            confirm("AGGREGATE(9," + option + ",B1,B12,B13)", 82);
        }
        for (int option = 4; option <= 7; option++) {
            confirm("AGGREGATE(9," + option + ",B1:B14)", 4 * sum);
        }
        confirm("SUBTOTAL(9,B1:B14)", 2 * sum);
        // the cell is no longer a subtotal
        HSSFCell nested = sheet.getRow(11).getCell(1);
        confirm("AGGREGATE(9,0,B1:B14)", 2 * sum);
        nested.setCellFormula("3");
        fe.notifyUpdateCell(nested);
        assertDouble(fe, cell, "AGGREGATE(9,0,B1:B14)", 2 * sum + 3);
    }
}
