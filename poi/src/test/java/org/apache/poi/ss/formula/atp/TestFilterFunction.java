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

import static org.apache.poi.ss.util.Utils.addRow;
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
import org.apache.poi.ss.formula.function.FunctionMetadataRegistry;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.api.Test;

/**
 * Testcase for function FILTER()
 */
class TestFilterFunction {

    // https://bz.apache.org/bugzilla/show_bug.cgi?id=65643
    @Test
    void testBug65643() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertString(fe, cell, "FILTER(A2:D7,C2:C7=\"East\",\"\")", "Tom");
            assertEquals("FILTER(A2:D7,C2:C7=\"East\",\"\")", cell.getCellFormula());
            assertString(fe, cell, "FILTER(A2:D7,C2:C7=\"North\",\"\")", "");
            assertString(fe, cell, "FILTER(A2:D7,C2:C7=\"North\",\"none\")", "none");
            assertError(fe, cell, "FILTER(A2:D7,C2:C7=\"North\")", FormulaError.CALC);
            assertError(fe, cell, "FILTER(A2:D7,C2:C7=\"North\",)", FormulaError.CALC);
            // empty cells exclude
            assertError(fe, cell, "FILTER(D2:D7,E2:E7)", FormulaError.CALC);
            assertDouble(fe, cell, "ERROR.TYPE(FILTER(D2:D7,E2:E7))", 14);
            assertString(fe, cell, "IFERROR(FILTER(D2:D7,E2:E7),\"x\")", "x");
            // the command of macro sheets with this name
            assertEquals(0, FunctionMetadataRegistry.getFunctionByName("FILTER").getMaxParams());
        }
    }

    @Test
    void testRowsAndColumns() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            assertDouble(fe, cell, "SUM(FILTER(D2:D7,C2:C7=\"East\"))", 2000);
            assertDouble(fe, cell, "ROWS(FILTER(A2:D7,D2:D7>1000))", 3);
            assertDouble(fe, cell, "COLUMNS(FILTER(A2:D7,D2:D7>1000))", 4);
            assertString(fe, cell, "INDEX(FILTER(A2:D7,D2:D7>1000),3,1)", "Ann");
            assertDouble(fe, cell, "SUM(FILTER(A2:D7,(C2:C7=\"West\")*(D2:D7>1000)))", 1200);
            // a row chooses the columns
            assertString(fe, cell, "INDEX(FILTER(A1:D1,{1,0,1,0}),2)", "Region");
            assertDouble(fe, cell, "COLUMNS(FILTER(A1:D7,{FALSE,TRUE,TRUE,1}))", 3);
            assertDouble(fe, cell, "SUM(FILTER(D2:D7,F2:F7))", 2400);
            assertDouble(fe, cell, "_xlfn._xlws.FILTER(D2,TRUE)", 500);
            // an empty cell stays empty, though a formula shows 0 for it
            assertDouble(fe, cell, "FILTER(E2:E7,D2:D7=900)", 0);
            assertBoolean(fe, cell, "ISBLANK(INDEX(FILTER(E1:E3,{1;1;1}),2))", true);
        }
    }

    @Test
    void testErrors() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(10);
            // include is not as high or as wide as the array
            assertError(fe, cell, "FILTER(A2:D7,D2:D6>0)", FormulaError.VALUE);
            assertError(fe, cell, "FILTER(A2:D7,A2:B7>0)", FormulaError.VALUE);
            // text and errors in include
            assertError(fe, cell, "FILTER(D2:D7,C2:C7)", FormulaError.VALUE);
            assertError(fe, cell, "FILTER(D2:D7,1/(D2:D7-500))", FormulaError.DIV0);
            assertError(fe, cell, "FILTER(D2:D7)", FormulaError.VALUE);
        }
    }

    @Test
    void testArrayFormula() throws IOException {
        try (HSSFWorkbook wb = initWorkbook()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFSheet sheet = wb.getSheetAt(0);
            sheet.setArrayFormula("FILTER(A2:B7,D2:D7>1000)", CellRangeAddress.valueOf("H1:I3"));
            fe.evaluateAll();
            assertEquals("Sue", sheet.getRow(0).getCell(7).getStringCellValue());
            assertEquals("Apples", sheet.getRow(0).getCell(8).getStringCellValue());
            assertEquals("Ann", sheet.getRow(2).getCell(7).getStringCellValue());
            assertEquals("Pears", sheet.getRow(2).getCell(8).getStringCellValue());
        }
    }

    private HSSFWorkbook initWorkbook() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet();
        addRow(sheet, 0, "Name", "Product", "Region", "Sales");
        addRow(sheet, 1, "Tom", "Apples", "East", 500);
        addRow(sheet, 2, "Sue", "Apples", "West", 1200);
        addRow(sheet, 3, "Bob", "Pears", "East", 1500);
        addRow(sheet, 4, "Joe", "Pears", "West", 300);
        addRow(sheet, 5, "Ann", "Pears", "South", 2000);
        addRow(sheet, 6, "Max", "Plums", "West", 900);
        for (int r = 1; r <= 6; r++) {
            HSSFRow row = sheet.getRow(r);
            row.createCell(5).setCellValue(r % 2 == 0);
        }
        return wb;
    }
}
