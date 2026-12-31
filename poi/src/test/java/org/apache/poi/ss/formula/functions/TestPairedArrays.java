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

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

/**
 * Tests the functions that take two arrays of the same size and use the pairs where both have a
 * number. All expected values are from Excel.
 */
class TestPairedArrays {

    /** a text or a boolean is not a number, also if it could be converted to one */
    @Test
    void testOnlyNumbersCount() throws Exception {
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
            assertDouble(fe, cell, "CORREL(A1:A5,C1:C5)", -0.9607689228305228, 1E-9);
            assertDouble(fe, cell, "PEARSON(A1:A5,C1:C5)", -0.9607689228305228, 1E-9);
            assertDouble(fe, cell, "COVAR(A1:A5,C1:C5)", -13.333333333333334, 1E-9);
            assertDouble(fe, cell, "COVARIANCE.S(A1:A5,C1:C5)", -20.0, 1E-9);
            assertDouble(fe, cell, "FORECAST(2,A1:A5,C1:C5)", 6.933333333333334, 1E-9);
            assertDouble(fe, cell, "RSQ(A1:A5,C1:C5)", 0.9230769230769231, 1E-9);
            assertDouble(fe, cell, "STEYX(A1:A5,C1:C5)", 0.816496580927726, 1E-9);
            assertDouble(fe, cell, "SLOPE(A1:A5,C1:C5)", -0.2, 1E-9);
            assertDouble(fe, cell, "INTERCEPT(A1:A5,C1:C5)", 7.333333333333333, 1E-9);
            assertDouble(fe, cell, "T.TEST(A1:A5,C1:C5,2,1)", 0.138187183, 1E-9);
            assertDouble(fe, cell, "CHISQ.TEST(A1:A5,C1:C5)", 8.82417e-09, 1E-9);
            assertDouble(fe, cell, "PROB(A1:A3,{TRUE;0.5;0.5},2)", 0.5, 1E-9);
            assertDouble(fe, cell, "CORREL({1,2,3},{1,\"5\",7})", 1.0, 1E-9);
            assertDouble(fe, cell, "SUMXMY2(A1:A5,B1:B5)", 1.0, 1E-9);
        }
    }

    /** too few pairs are not an error of the arguments */
    @Test
    void testTooFewPairs() throws Exception {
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
            assertError(fe, cell, "CORREL(A1:A5,B1:B5)", FormulaError.DIV0);
            assertError(fe, cell, "CORREL(B1:B2,A1:A2)", FormulaError.DIV0);
            assertError(fe, cell, "COVAR(B1:B2,A1:A2)", FormulaError.DIV0);
            assertDouble(fe, cell, "COVAR(A3,B3)", 0.0, 1E-9);
            assertError(fe, cell, "COVAR(3,TRUE)", FormulaError.DIV0);
            assertError(fe, cell, "COVAR(\"3\",1)", FormulaError.DIV0);
            assertError(fe, cell, "COVARIANCE.S(A3:A4,B3:B4)", FormulaError.DIV0);
            assertError(fe, cell, "COVARIANCE.S(B1:B2,A1:A2)", FormulaError.DIV0);
            assertError(fe, cell, "FORECAST(2,B1:B2,A1:A2)", FormulaError.DIV0);
            assertError(fe, cell, "PROB(B1:B2,A1:A2,1)", FormulaError.DIV0);
            assertError(fe, cell, "SLOPE(B1:B2,A1:A2)", FormulaError.DIV0);
            assertError(fe, cell, "SUMXMY2(A1,B1)", FormulaError.DIV0);
        }
    }

    /** a single value that can not be used comes before different sizes, and those before an error in an array */
    @Test
    void testOrderOfErrors() throws Exception {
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
            assertError(fe, cell, "CORREL(A1:A5,B5)", FormulaError.VALUE);
            assertError(fe, cell, "CORREL(B5,A1)", FormulaError.VALUE);
            assertError(fe, cell, "CORREL(B5,NA())", FormulaError.VALUE);
            assertError(fe, cell, "CORREL(A1:A2,)", FormulaError.VALUE);
            assertError(fe, cell, "CORREL(A1:A2,(A1,A2))", FormulaError.VALUE);
            assertError(fe, cell, "CORREL(A1:A5,E4)", FormulaError.VALUE);
            assertError(fe, cell, "RSQ(B5,A1)", FormulaError.VALUE);
            assertError(fe, cell, "SLOPE(A1:A5,B5)", FormulaError.VALUE);
            assertError(fe, cell, "FORECAST(2,B5,A1)", FormulaError.VALUE);
            assertError(fe, cell, "SUMX2MY2(B5,A1)", FormulaError.VALUE);
            assertError(fe, cell, "SUMXMY2(A1,B5)", FormulaError.VALUE);
            assertError(fe, cell, "SUMXMY2(B5,NA())", FormulaError.VALUE);
            assertError(fe, cell, "SUMXMY2(NA(),B5)", FormulaError.NA);
            assertError(fe, cell, "SUMXMY2(A1:A5,E4)", FormulaError.VALUE);
            assertError(fe, cell, "SUMXMY2(,A1)", FormulaError.VALUE);
            assertError(fe, cell, "SUMXMY2(A1:A2,(A1,A2))", FormulaError.VALUE);
            assertError(fe, cell, "CORREL({1,#DIV/0!},{1,2,3})", FormulaError.NA);
            assertError(fe, cell, "SLOPE({1,#DIV/0!},{1,2,3})", FormulaError.NA);
            assertError(fe, cell, "CORREL(A1:A5,3)", FormulaError.NA);
        }
    }

    /** x is converted to a number */
    @Test
    void testForecastX() throws Exception {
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
            assertDouble(fe, cell, "FORECAST(TRUE,A1:A5,C1:C5)", 7.133333333333334, 1E-9);
            assertDouble(fe, cell, "FORECAST(B5,A1:A5,C1:C5)", 7.333333333333334, 1E-9);
            assertError(fe, cell, "FORECAST(\"x\",A1:A2,A1:A3)", FormulaError.VALUE);
            assertError(fe, cell, "FORECAST(NA(),A1:A5,C1:C5)", FormulaError.NA);
        }
    }
}
