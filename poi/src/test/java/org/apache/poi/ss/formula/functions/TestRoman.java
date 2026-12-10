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

import static org.apache.poi.ss.util.Utils.assertError;
import static org.apache.poi.ss.util.Utils.assertString;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

final class TestRoman {

    @Test
    void testOptionalAndBooleanForm() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            assertString(fe, cell, "ROMAN(499)", "CDXCIX");
            assertString(fe, cell, "ROMAN(2013)", "MMXIII");
            assertString(fe, cell, "ROMAN(0)", "");
            assertString(fe, cell, "ROMAN(499,)", "CDXCIX");
            assertString(fe, cell, "ROMAN(499,0)", "CDXCIX");
            assertString(fe, cell, "ROMAN(499,TRUE)", "CDXCIX");
            assertString(fe, cell, "ROMAN(499,FALSE)", "ID");
            assertString(fe, cell, "ROMAN(999,FALSE)", "IM");
            assertError(fe, cell, "ROMAN(-1)", FormulaError.VALUE);
            assertError(fe, cell, "ROMAN(4000)", FormulaError.VALUE);
            assertError(fe, cell, "ROMAN(499,5)", FormulaError.VALUE);
        }
    }

    @Test
    void testOmittedNumber() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            assertString(fe, cell, "ROMAN(,1)", "");
            assertString(fe, cell, "ROMAN(,)", "");
        }
    }

    @Test
    void testArgumentErrorsArePassedOn() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            assertError(fe, cell, "ROMAN(NA())", FormulaError.NA);
            assertError(fe, cell, "ROMAN(499,NA())", FormulaError.NA);
            assertError(fe, cell, "ROMAN(1/0,1)", FormulaError.DIV0);
            assertError(fe, cell, "ROMAN(499,1/0)", FormulaError.DIV0);
            assertError(fe, cell, "ROMAN(\"abc\")", FormulaError.VALUE);
            assertError(fe, cell, "ROMAN(499,\"abc\")", FormulaError.VALUE);
            // out of range stays #VALUE!, however large the value
            assertError(fe, cell, "ROMAN(1E+10)", FormulaError.VALUE);
            assertError(fe, cell, "ROMAN(499,1E+10)", FormulaError.VALUE);
        }
    }

    @Test
    void testFormIsCheckedWhenNumberIsZero() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            assertString(fe, cell, "ROMAN(0,4)", "");
            assertError(fe, cell, "ROMAN(0,5)", FormulaError.VALUE);
            assertError(fe, cell, "ROMAN(0,-1)", FormulaError.VALUE);
            assertError(fe, cell, "ROMAN(0,NA())", FormulaError.NA);
            assertError(fe, cell, "ROMAN(0,1/0)", FormulaError.DIV0);
        }
    }

    /** The expected values are what Excel shows. */
    @Test
    void testFractionsAreTruncated() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            assertString(fe, cell, "ROMAN(1.9)", "I");
            assertString(fe, cell, "ROMAN(3999.9)", "MMMCMXCIX");
            assertString(fe, cell, "ROMAN(499,1.9)", "LDVLIV");
            assertString(fe, cell, "ROMAN(499,4.9)", "ID");
            assertString(fe, cell, "ROMAN(-0.5)", "");
            assertString(fe, cell, "ROMAN(499,-0.5)", "CDXCIX");
            assertError(fe, cell, "ROMAN(-1.5)", FormulaError.VALUE);
            assertError(fe, cell, "ROMAN(499,-1.5)", FormulaError.VALUE);
        }
    }
}
