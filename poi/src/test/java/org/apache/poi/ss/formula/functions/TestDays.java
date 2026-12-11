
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
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.util.LocaleUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Locale;

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;

/**
 * Testcase for DAYS() functions
 */
@Isolated // modifies the default locale and we don't want to affect other tests running in parallel
public class TestDays {

    @BeforeAll
    static void setUp() {
        LocaleUtil.setUserLocale(Locale.US);
    }

    @AfterAll
    static void tearDown() {
        LocaleUtil.setUserLocale(null);
    }

    //https://support.microsoft.com/en-us/office/days-function-57740535-d549-4395-8728-0f07bff0b9df
    @Test
    void testMicrosoftExample1() throws IOException {
        try (HSSFWorkbook wb = initWorkbook1()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(12);
            assertDouble(fe, cell, "DAYS(\"15-MAR-2021\",\"1-FEB-2021\")", 42, 0.00000000001);
            assertDouble(fe, cell, "DAYS(A2,A3)", 364, 0.00000000001);
            assertDouble(fe, cell, "DAYS(\"1-FEB-2021\", \"15-MAR-2021\")", -42, 0.00000000001);
        }
    }

    @Test
    void testInvalid() throws IOException {
        try (HSSFWorkbook wb = initWorkbook1()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(12);
            assertError(fe, cell, "DAYS(\"15-XYZ\",\"1-FEB-2021\")", FormulaError.VALUE);
            assertError(fe, cell, "DAYS(\"15-MAR-2021\",\"1-XYZ\")", FormulaError.VALUE);
            assertError(fe, cell, "DAYS(\"15-MAR-2021\")", FormulaError.VALUE);
        }
    }

    // https://bz.apache.org/bugzilla/show_bug.cgi?id=66904
    @Test
    void testBug66904() throws IOException {
        assertLocale(Locale.GERMANY, "DAYS(\"01.03.2020\",\"01.02.2020\")", 29);
        assertLocale(Locale.GERMANY, "DAYS(\"1.3.20\",\"1/2/2020\")", 29);
        assertLocale(Locale.GERMANY, "DAYS(\"1. März 2020\",\"1-Februar-2020\")", 29);
        assertLocale(Locale.GERMANY, "DAYS(\"01.03.2020 18:00\",\"2020-02-01\")", 29);
        assertLocale(Locale.GERMANY, "VALUE(\"1.2.2020\")", 43862);
        assertLocale(Locale.GERMANY, "DATEVALUE(\"31.12.2020\")", 44196);
        assertLocale(Locale.FRANCE, "DAYS(\"01/03/2020\",\"01/02/2020\")", 29);
        assertLocale(Locale.FRANCE, "DAYS(\"31-12-2020\",\"30/12/20\")", 1);
        assertLocale(Locale.FRANCE, "DAYS(\"1 févr. 2020\",\"1-janv.-2020\")", 31);
        assertLocale(Locale.FRANCE, "VALUE(TEXT(\"01/02/2020\",\"0\"))", 43862);
        assertLocale(Locale.UK, "DAYS(\"1/3\",\"1-Feb\")", LocalDate.now(LocaleUtil.getUserTimeZone().toZoneId()).isLeapYear() ? 29 : 28);
        assertLocale(Locale.US, "DAYS(\"03/01/2020\",\"02/01/2020\")", 29);
        assertLocale(Locale.US, "VALUE(TEXT(\"02/01/2020\",\"0\"))", 43862);
        assertLocale(Locale.CANADA, "DAYS(\"2020-03-01\",\"2020/02/01\")", 29);

        for (String formula : new String[]{"DAYS(\"12/31/2020\",0)", "DAYS(\"30.02.2020\",0)"}) {
            assertLocale(Locale.GERMANY, formula, null);
        }
        assertLocale(Locale.FRANCE, "DAYS(\"31.12.2020\",0)", null);
        assertLocale(Locale.US, "DAYS(\"31/12/2020\",0)", null);
        assertLocale(Locale.US, "DAYS(\"1.2.2020\",0)", null);
    }

    /** @param expected <code>null</code> for #VALUE! */
    private void assertLocale(Locale locale, String formula, Integer expected) throws IOException {
        LocaleUtil.setUserLocale(locale);
        try (HSSFWorkbook wb = initWorkbook1()) {
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = wb.getSheetAt(0).getRow(0).createCell(12);
            if (expected == null) {
                assertError(fe, cell, formula, FormulaError.VALUE);
            } else {
                assertDouble(fe, cell, formula, expected, 0);
            }
        } finally {
            LocaleUtil.setUserLocale(Locale.US);
        }
    }

    private HSSFWorkbook initWorkbook1() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFSheet sheet = wb.createSheet();
        addRow(sheet, 0, "Data");
        addRow(sheet, 1, DateUtil.getExcelDate(LocalDate.parse("2021-12-31")));
        addRow(sheet, 2, DateUtil.getExcelDate(LocalDate.parse("2021-01-01")));
        return wb;
    }
}
