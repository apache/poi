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

import java.io.IOException;
import java.time.LocalDate;
import java.util.Locale;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.util.LocaleUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Tests for the date and the rounding functions, by evaluating formulas.
 */
@Isolated // modifies the default locale
final class TestDateFunctions {

    private Locale locale;
    private HSSFWorkbook wb;
    private HSSFSheet sheet;
    private HSSFFormulaEvaluator fe;
    private HSSFCell cell;

    @BeforeEach
    void setUp() {
        locale = LocaleUtil.getUserLocale();
        LocaleUtil.setUserLocale(Locale.US);
        wb = new HSSFWorkbook();
        sheet = wb.createSheet("Sheet1");
        cell = sheet.createRow(50).createCell(10);
        fe = new HSSFFormulaEvaluator(wb);
    }

    @AfterEach
    void tearDown() throws IOException {
        LocaleUtil.setUserLocale(locale);
        wb.close();
    }

    private void number(String formula, double expected) {
        assertDouble(fe, cell, formula, expected, 1e-14);
    }

    private void error(FormulaError error, String... formulas) {
        for (String formula : formulas) {
            assertError(fe, cell, formula, error);
        }
    }

    @Test
    void testDateDif() {
        String dates = "DATEDIF(DATE(1990,2,15),DATE(1993,9,14),";
        number(dates + "\"y\")", 3);
        number(dates + "\"M\")", 42);
        number(dates + "\"d\")", 1307);
        number(dates + "\"ym\")", 6);
        number(dates + "\"MD\")", 30);
        number(dates + "\"yd\")", 211);
        // Microsoft's examples
        number("DATEDIF(\"1/1/2001\",\"1/1/2003\",\"Y\")", 2);
        number("DATEDIF(\"6/1/2001\",\"8/15/2002\",\"D\")", 440);
        number("DATEDIF(\"6/1/2001\",\"8/15/2002\",\"YD\")", 75);
        number("DATEDIF(\"11/1/2001\",\"2/1/2002\",\"YD\")", 92);
        // the length of February does not reach the 31st
        number("DATEDIF(\"1/31/2023\",\"3/1/2023\",\"MD\")", -2);
        number("DATEDIF(45000.9,45001.1,\"D\")", 1);
        number("DATEDIF(59,61,\"D\")", 2);
        error(FormulaError.NUM, "DATEDIF(2,1,\"D\")", "DATEDIF(1,2,\"X\")", "DATEDIF(1,2,\"\")", "DATEDIF(-1,2,\"D\")");
        error(FormulaError.VALUE, "DATEDIF(\"a\",2,\"D\")");
        error(FormulaError.DIV0, "DATEDIF(1/0,2,\"D\")");
    }

    @Test
    void testIsoWeekNum() {
        number("ISOWEEKNUM(DATE(2012,3,9))", 10);
        number("ISOWEEKNUM(DATE(2021,1,1))", 53);
        number("ISOWEEKNUM(DATE(2024,12,30))", 1);
        number("_xlfn.ISOWEEKNUM(\"2024-12-30\")", 1);
        error(FormulaError.NUM, "ISOWEEKNUM(-1)");
        error(FormulaError.VALUE, "ISOWEEKNUM(\"a\")");
    }

    @Test
    void testWorkdaysWithWeekend() {
        // 45000 is a Wednesday
        number("NETWORKDAYS.INTL(45000,45010)", 8);
        number("NETWORKDAYS.INTL(45000,45010,11)", 10);
        number("NETWORKDAYS.INTL(45010,45000,11)", -10);
        number("NETWORKDAYS.INTL(45000,45010,\"0000011\")", 8);
        number("NETWORKDAYS.INTL(45000,45010,\"0000000\")", 11);
        number("NETWORKDAYS.INTL(45000,45010,\"1111111\")", 0);
        number("NETWORKDAYS.INTL(45000,45010,,{45001,45001.5,45003})", 7);
        // Microsoft's examples
        number("NETWORKDAYS.INTL(DATE(2006,1,1),DATE(2006,1,31))", 22);
        number("NETWORKDAYS.INTL(DATE(2006,2,28),DATE(2006,1,31))", -21);
        number("NETWORKDAYS.INTL(DATE(2006,1,1),DATE(2006,2,1),7,{\"2006/1/2\",\"2006/1/16\"})", 22);
        number("NETWORKDAYS.INTL(DATE(2006,1,1),DATE(2006,2,1),\"0010001\",{\"2006/1/2\",\"2006/1/16\"})", 20);
        number("WORKDAY.INTL(45000,5,\"0000011\")", 45007);
        number("WORKDAY.INTL(45000,5,\"1110111\")", 45029);
        number("WORKDAY.INTL(45000,5,,45001)", 45008);
        error(FormulaError.NUM, "NETWORKDAYS.INTL(1,2,0)", "NETWORKDAYS.INTL(1,2,18)", "WORKDAY.INTL(1,2,8)");
        error(FormulaError.VALUE, "NETWORKDAYS.INTL(1,2,\"1\")", "NETWORKDAYS.INTL(1,2,\"0000012\")",
                "WORKDAY.INTL(1,2,\"1111111\")", "WORKDAY.INTL(1,2,\"x\")");
    }

    @Test
    void testWorkdays() {
        sheet.createRow(0).createCell(0).setCellValue(45001);
        sheet.getRow(0).createCell(1).setCellValue("2023-03-16");
        // a holiday in one cell
        number("NETWORKDAYS(45000,45010,A1)", 7);
        number("NETWORKDAYS(45000,45010,B1)", 7);
        number("WORKDAY(45000,1,A1)", 45002);
        // the times of day do not count
        number("NETWORKDAYS(45000.9,45001.1)", 2);
        // two times on the same workday count that day once, in either order (2024-01-02 is a Tuesday)
        number("NETWORKDAYS(DATE(2024,1,2)+0.75,DATE(2024,1,2)+0.25)", 1);
        number("NETWORKDAYS(DATE(2024,1,2)+0.25,DATE(2024,1,2)+0.75)", 1);
        number("NETWORKDAYS.INTL(DATE(2024,1,2)+0.75,DATE(2024,1,2)+0.25)", 1);
        number("NETWORKDAYS.INTL(DATE(2024,1,2)+0.75,DATE(2024,1,2)+0.25,\"0000000\")", 1);
        // the sign still follows the days when start_date is on a later day
        number("NETWORKDAYS(DATE(2024,1,31),DATE(2024,1,1)+0.5)", -23);
        number("NETWORKDAYS(DATE(2024,1,31)+0.5,DATE(2024,1,1))", -23);
        number("NETWORKDAYS.INTL(DATE(2024,1,31)+0.5,DATE(2024,1,1))", -23);
        number("WORKDAY(45000.9,1)", 45001);
        number("WORKDAY(45000,1,{45001.9})", 45002);
        // this used to take minutes, or to return -1
        error(FormulaError.NUM, "WORKDAY(45000,2147483647)", "WORKDAY(45000,-2147483647)", "WORKDAY(1,-10)");
        error(FormulaError.VALUE, "NETWORKDAYS(\"2024-13-05\",45000)");
    }

    @Test
    void testDate() {
        number("DATE(2024,1,)", 45291);
        number("DATE(2024,14,1)", 45689);
        number("DATE(9999,12,31)", 2958465);
        // Excel takes 1900 for a leap year
        number("DATE(1900,1,0)", 0);
        number("DATE(1900,1,60)", 60);
        number("DATE(1900,2,29)", 60);
        number("DATE(1900,3,0)", 60);
        number("DATE(1900,3,1)", 61);
        number("DATE(1901,-9,1)", 61);
        error(FormulaError.NUM, "DATE(-1,1,1)", "DATE(1900,1,-1)", "DATE(1900,0,1)", "DATE(10000,1,1)",
                "DATE(9999,12,32)", "DATE(2024,2147483647,1)", "DATE(2024,-2147483647,1)",
                "DATE(2024,1,2147483647)", "DATE(2024,1,-2147483647)", "DATE(1E300,1,1)");
    }

    @Test
    void testFebruary29In1900() {
        number("DAY(60)", 29);
        number("MONTH(60)", 2);
        number("YEAR(60)", 1900);
        number("DAY(60.5)", 29);
        number("HOUR(60.5)", 12);
        number("DAYS(61,59)", 2);
        number("EDATE(60,1)", 89);
        // checked in Excel: EDATE and EOMONTH do not take 1900 for a leap year
        number("EDATE(31,1)", 59);
        number("EDATE(60,0)", 59);
        number("EOMONTH(32,0)", 59);
        number("EOMONTH(60,0)", 59);
        number("WORKDAY(1,5)", 6);
        number("WEEKNUM(0)", 0);
        number("WEEKNUM(1)", 1);
        number("WEEKNUM(7)", 1);
        number("WEEKNUM(8)", 2);
        number("WEEKNUM(2,2)", 2);
    }

    @Test
    void testLastDay() {
        number("YEAR(2958465.9999999)", 9999);
        number("DAY(2958465.9999999)", 31);
    }

    @Test
    void testMissingArguments() {
        number("DAYS(5,)", 5);
        number("DAYS360(45000,45100,)", 98);
        error(FormulaError.NA, "EDATE(45000,)", "EOMONTH(45000,)");
        number("CEILING.MATH(5.5,)", 6);
        number("CEILING.MATH(-5.5,,1)", -6);
        number("FLOOR.MATH(5.5,)", 5);
        number("FLOOR.MATH(-5.5,,1)", -5);
        number("CEILING.PRECISE(4.3,)", 5);
        number("FLOOR.PRECISE(4.3,)", 4);
    }

    @Test
    void testTime() {
        number("TIME(1,-1,0)", 59 / 1440.);
        error(FormulaError.NUM, "TIME(0,0,-1)", "TIME(-2147483647,0,0)");
    }

    @Test
    void testTimeValue() {
        number("TIMEVALUE(\"06:05:07\")-TIME(6,5,7)", 0);
        number("TIMEVALUE(\"1999-11-22 06:05:07\")-TIME(6,5,7)", 0);
        number("TIMEVALUE(\"22-Aug-2011 6:35 AM\")-TIME(6,35,0)", 0);
        number("TIMEVALUE(\"6:35 PM\")-TIME(18,35,0)", 0);
        number("TIMEVALUE(\"6:35pm\")-TIME(18,35,0)", 0);
        number("TIMEVALUE(\"6 PM\")", 0.75);
        number("TIMEVALUE(\"12 AM\")", 0);
        number("TIMEVALUE(\"0:00:00.5\")", 0.5 / 86400);
        number("TIMEVALUE(\"30:00\")", 0.25);
        number("TIMEVALUE(\"2024-01-05\")", 0);
        error(FormulaError.VALUE, "TIMEVALUE(\"12:60\")", "TIMEVALUE(\"1:00:60\")", "TIMEVALUE(\"13 PM\")",
                "TIMEVALUE(\"12\")", "TIMEVALUE(\"text 12:00\")", "TIMEVALUE(\"2024-13-05 12:00\")");
    }

    @Test
    void testDateValue() {
        for (String text : new String[]{"2024-01-05", " 2024-01-05 ", "1/5/2024", "1/5/24", "5-Jan-24", "5-JAN-2024",
                "Jan 5, 2024", "January 5, 2024", "5 Jan 2024", "5 January 2024", "2024-01-05 6:35 PM"}) {
            number("DATEVALUE(\"" + text + "\")", 45296);
        }
        number("DATEVALUE(\"Jan-2024\")", 45292);
        number("DATEVALUE(\"1/1/29\")", 47119);
        number("DATEVALUE(\"1/1/30\")", 10959);
        LocalDate date = LocalDate.of(LocalDate.now(LocaleUtil.getUserTimeZone().toZoneId()).getYear(), 7, 5);
        number("DATEVALUE(\"5-JUL\")", DateUtil.getExcelDate(date));
        number("DATEVALUE(\"Jul-5\")", DateUtil.getExcelDate(date));
        error(FormulaError.VALUE, "DATEVALUE(\"2024-01-05 text\")", "DATEVALUE(\"2024-02-30\")",
                "DATEVALUE(\"ju-5\")", "DATEVALUE(\"1899-12-31\")", "DATEVALUE(\"2024-01-05T12:00\")");
    }

    @Test
    void testTextAsDate() {
        number("\"2024-01-05\"+1", 45297);
        number("DAY(\"2024-01-05\")", 5);
        number("HOUR(\"6:45 PM\")", 18);
        number("WEEKDAY(\"2024-01-05\")", 6);
        number("WEEKNUM(\"2024-01-05\")", 1);
        number("EDATE(\"2024-01-31\",1)", 45351);
        number("EDATE(45000.7,1)", 45031);
        error(FormulaError.VALUE, "WEEKNUM(45000,\"x\")");
        error(FormulaError.DIV0, "WEEKNUM(1/0)");
        number("EOMONTH(\"2024-01-31\",1)", 45351);
        number("DAYS(\"2024-01-05\",\"2024-01-01\")", 4);
        number("YEARFRAC(\"2024-01-01\",\"2024-07-01\")", 0.5);
        error(FormulaError.VALUE, "DAYS(\"2024-13-05\",1)", "YEARFRAC(\"2024-13-05\",1)", "EDATE(\"a\",1)",
                "EDATE(TRUE,1)");
        error(FormulaError.NUM, "YEARFRAC(\"-1\",1)");
    }

    @Test
    void testRounding() {
        // any mode other than 0 is away from 0 for CEILING.MATH, and towards 0 for FLOOR.MATH
        number("CEILING.MATH(-5.5,2)", -4);
        number("CEILING.MATH(-5.5,2,1)", -6);
        number("CEILING.MATH(-5.5,2,-1)", -6);
        number("CEILING.MATH(5.5,2,1)", 6);
        number("FLOOR.MATH(-5.5,2)", -6);
        number("FLOOR.MATH(-5.5,2,1)", -4);
        number("FLOOR.MATH(-5.5,2,-1)", -4);
        number("ISO.CEILING(-4.3,2)", -4);
        number("ISO.CEILING(4.3,-2)", 6);
        number("ISO.CEILING(4.3)", 5);
        error(FormulaError.VALUE, "CEILING.MATH(1,2,3,4)", "FLOOR.MATH(1,2,3,4)", "FLOOR.PRECISE(1,2,3)");
    }
}
