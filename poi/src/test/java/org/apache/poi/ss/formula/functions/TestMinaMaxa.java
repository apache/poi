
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

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

/**
 * Testcase for MAXA() and MINA() functions
 */
final class TestMinaMaxa {

    //https://support.microsoft.com/en-us/office/maxa-function-814bda1e-3840-4bff-9365-2f59ac2ee62d
    //https://support.microsoft.com/en-us/office/mina-function-245a6f46-7ca5-4dc7-ab49-805341bc31d3
    @Test
    void testMicrosoftExamples() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, "Data");
            addRow(sheet, 1, false);
            addRow(sheet, 2, 0.2);
            addRow(sheet, 3, 0.5);
            addRow(sheet, 4, 0.4);
            addRow(sheet, 5, 0.8);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(12);
            assertDouble(fe, cell, "MAXA(A2:A6)", 0.8);
            assertDouble(fe, cell, "MINA(A2:A6)", 0.0);
        }
    }

    @Test
    void testTextInReferencesIsZero() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, "Hello", -1, 1);
            addRow(sheet, 1, "7", 2, 3);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(12);
            assertDouble(fe, cell, "MAXA(-1,A1)", 0.0);
            assertDouble(fe, cell, "MINA(1,A1)", 0.0);
            assertDouble(fe, cell, "MAXA(B1,A1)", 0.0);
            // a number stored as text in a reference is text, i.e. 0
            assertDouble(fe, cell, "MINA(A2:C2)", 0.0);
            assertDouble(fe, cell, "MAXA(A2:C2)", 3.0);
            // MAX/MIN still ignore text in references
            assertDouble(fe, cell, "MAX(B1,A1)", -1.0);
            assertDouble(fe, cell, "MIN(A2:C2)", 2.0);
        }
    }

    @Test
    void testEmptyCellsAreIgnored() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, -1, null, 2);
            addRow(sheet, 2, 1);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(12);
            assertDouble(fe, cell, "MAXA(A1:A2)", -1.0);
            assertDouble(fe, cell, "MAXA(A1:B1)", -1.0);
            assertDouble(fe, cell, "MINA(A3:A5)", 1.0);
            // no values at all
            assertDouble(fe, cell, "MAXA(A4:A5)", 0.0);
        }
    }

    @Test
    void testTextInArraysIsIgnored() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, "Hello", -1);
            addRow(sheet, 1, "World", 1);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(12);
            // an array is not a reference: Excel gives -1 for MAXA({"a",-1}), not 0
            assertDouble(fe, cell, "MAXA({\"a\",-1})", -1.0);
            assertDouble(fe, cell, "MINA({\"a\",1})", 1.0);
            assertDouble(fe, cell, "MAXA({\"a\";-1})", -1.0);
            // the same cells read as a reference
            assertDouble(fe, cell, "MAXA(A1:B1)", 0.0);
            assertDouble(fe, cell, "MINA(A2:B2)", 0.0);
        }
    }

    @Test
    void testTextArguments() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, 0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(12);
            // text typed directly into the argument list is still parsed as a number
            assertDouble(fe, cell, "MAXA(\"5\",1)", 5.0);
            assertDouble(fe, cell, "MINA(\"-5\",1)", -5.0);
            assertError(fe, cell, "MAXA(\"abc\",1)", FormulaError.VALUE);
        }
    }
}
