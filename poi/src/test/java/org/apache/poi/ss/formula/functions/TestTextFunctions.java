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
import static org.apache.poi.ss.util.Utils.assertBoolean;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;
import static org.apache.poi.ss.util.Utils.assertString;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.Calendar;
import java.util.Locale;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.util.LocaleUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the text functions, by evaluating formulas.
 */
final class TestTextFunctions {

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
    }

    @AfterEach
    void tearDown() throws IOException {
        wb.close();
    }

    private void text(String formula, String expected) {
        assertString(fe, cell, formula, expected);
    }

    private void number(String formula, double expected) {
        assertDouble(fe, cell, formula, expected, 1e-12);
    }

    private void error(FormulaError error, String... formulas) {
        for (String formula : formulas) {
            assertError(fe, cell, formula, error);
        }
    }

    @Test
    void testReptArgumentErrorIsPassedOn() {
        error(FormulaError.NA, "REPT(\"abc\",NA())", "REPT(NA(),1/0)");
        error(FormulaError.DIV0, "REPT(\"abc\",1/0)", "REPT(1/0,2)");
    }

    @Test
    void testOmittedArguments() {
        text("SUBSTITUTE(\"abc\",\"b\",)", "ac");
        text("CONCATENATE(\"a\",,\"b\")", "ab");
        text("CONCAT(\"a\",,\"b\")", "ab");
        text("TEXTJOIN(\",\",FALSE,\"a\",,\"b\")", "a,,b");
        text("LEFT(\"abc\",)", "");
        text("MID(\"abc\",2,)", "");
        text("REPLACE(\"abc\",2,1,)", "ac");
        text("REPT(\"abc\",)", "");
        text("FIXED(1.5,)", "2");
        number("LEN(CONCATENATE(,))", 0);
        assertBoolean(fe, cell, "EXACT(\"a\",)", false);
        error(FormulaError.VALUE, "MID(\"abc\",,1)", "FIND(\"a\",\"abc\",)", "SUBSTITUTE(\"a\",\"a\",\"b\",)");
    }

    @Test
    void testLargeCounts() {
        text("MID(\"abc\",2,2147483647)", "bc");
        text("REPLACE(\"abc\",2,2147483647,\"x\")", "ax");
    }

    @Test
    void testSearch() {
        // the upper case of this character is two characters
        number("SEARCH(\"x\",\"\u00dfx\")", 2);
        number("SEARCH(\"x?\",\"\u00dfXy\")", 2);
        number("SEARCH(\"\u00e9\",\"caf\u00c9\")", 4);
        error(FormulaError.VALUE, "SEARCH(\"\u00df\",\"STRASSE\")");
    }

    @Test
    void testStartAfterEnd() {
        number("FIND(\"\",\"abc\",4)", 4);
        error(FormulaError.VALUE, "FIND(\"\",\"abc\",5)", "SEARCH(\"\",\"abc\",5)", "SEARCH(\"*\",\"abc\",5)");
    }

    @Test
    void testTrim() {
        text("TRIM(\"  a   b  \")", "a b");
        text("TRIM(\"   \")", "");
        // other white space is not removed
        text("TRIM(\" \"&CHAR(9)&\"a \"&CHAR(10))", "\ta \n");
    }

    @Test
    void testChar() {
        text("CHAR(1)", "\u0001");
        error(FormulaError.VALUE, "CHAR(0)", "CHAR(0.9)", "CHAR(256)");
    }

    @Test
    void testUnicode() {
        number("UNICODE(\"A\")", 65);
        number("UNICODE(\"\u20ac5\")", 8364);
        number("UNICODE(\"\ud83d\ude00\")", 128512);
        text("UNICHAR(66)", "B");
        text("UNICHAR(8364.9)", "\u20ac");
        text("UNICHAR(128512)", "\ud83d\ude00");
        error(FormulaError.VALUE, "UNICODE(\"\")", "UNICHAR(0)", "UNICHAR(-1)", "UNICHAR(1114112)", "UNICHAR(\"a\")");
        error(FormulaError.NA, "UNICHAR(55296)", "UNICHAR(57343)", "UNICHAR(65534)", "UNICHAR(65535)");
        error(FormulaError.DIV0, "UNICODE(1/0)", "UNICHAR(1/0)");
    }

    @Test
    void testWidth() {
        Locale locale = LocaleUtil.getUserLocale();
        try {
            LocaleUtil.setUserLocale(Locale.ENGLISH);
            // checked in Excel
            text("ASC(\"\uff21\uff22\uff23\")", "\uff21\uff22\uff23");
            text("DBCS(\"ABC\")", "ABC");

            LocaleUtil.setUserLocale(Locale.JAPANESE);
            // ABC 1
            text("DBCS(\"ABC 1\")", "\uff21\uff22\uff23\u3000\uff11");
            text("JIS(\"ABC 1\")", "\uff21\uff22\uff23\u3000\uff11");
            text("ASC(\"\uff21\uff22\uff23\u3000\uff11\")", "ABC 1");
            // EXCEL in katakana, as in Microsoft's documentation, and then GA PA VU
            text("ASC(\"\u30a8\u30af\u30bb\u30eb\")", "\uff74\uff78\uff7e\uff99");
            text("DBCS(\"\uff74\uff78\uff7e\uff99\")", "\u30a8\u30af\u30bb\u30eb");
            text("ASC(\"\u30ac\u30d1\u30f4\")", "\uff76\uff9e\uff8a\uff9f\uff73\uff9e");
            text("DBCS(\"\uff76\uff9e\uff8a\uff9f\uff73\uff9e\")", "\u30ac\u30d1\u30f4");
            // a mark after a character that does not have a voiced form
            text("DBCS(\"\uff71\uff9e\")", "\u30a2\u309b");
            // neither has another width
            text("ASC(\"\u4e2d\u00e9\")", "\u4e2d\u00e9");
            text("DBCS(\"\u4e2d\u00e9\")", "\u4e2d\u00e9");
            // every half-width character comes back
            for (char c = '\uff61'; c <= '\uff9f'; c++) {
                text("ASC(DBCS(\"" + c + "\"))", String.valueOf(c));
            }
        } finally {
            LocaleUtil.setUserLocale(locale);
        }
    }

    @Test
    void testUpper() {
        // checked in Excel
        text("UPPER(\"stra\u00dfe\")", "STRA\u00dfE");
        text("UPPER(\"caf\u00e9 \ud801\udc28\")", "CAF\u00c9 \ud801\udc00");
    }

    @Test
    void testAnsi() {
        // checked in Excel
        number("UNICODE(CHAR(128))", 8364);
        number("CODE(\"\u20ac\")", 128);
        number("CODE(\"\u4e2d\")", 63);
        text("CHAR(153)", "\u2122");
        text("CHAR(233)", "\u00e9");
        for (int i = 1; i < 256; i++) {
            number("CODE(CHAR(" + i + "))", i);
        }
    }

    @Test
    void testValueHas15Digits() {
        // checked in Excel: 67 is not rounded up
        number("VALUE(\"12345678901234567\")", 12345678901234500d);
        number("VALUE(\"-0.0012345678901234567\")", -0.00123456789012345);
        number("VALUE(\"1.2345678901234567E3\")", 1234.56789012345);
        number("VALUE(\"123456789012345\")", 123456789012345d);
    }

    @Test
    void testBytes() {
        number("LENB(\"abc\")", 3);
        text("LEFTB(\"abc\",2)", "ab");
        text("LEFTB(\"abc\")", "a");
        text("RIGHTB(\"abc\",2)", "bc");
        text("MIDB(\"abc\",2,1)", "b");
        number("FINDB(\"b\",\"abc\")", 2);
        number("SEARCHB(\"B\",\"abc\",1)", 2);
        text("REPLACEB(\"abc\",2,1,\"x\")", "axc");
    }

    @Test
    void testValue() {
        number("VALUE(\"1 1/2\")", 1.5);
        number("VALUE(\"-1 1/4\")", -1.25);
        number("VALUE(\"(5)\")", -5);
        number("VALUE(\" ($1,000.50) \")", -1000.5);
        number("VALUE(\"2024-03-05\")", 45356);
        number("VALUE(\"3/5/2024\")", 45356);
        number("VALUE(\"5-Mar-2024\")", 45356);
        number("VALUE(\"2024-03-05 12:00\")", 45356.5);
        number("VALUE(\"12:00\")", 0.5);
        number("VALUE(\"1E3 \")", 1000);
        error(FormulaError.VALUE, "VALUE(\"(-5)\")", "VALUE(\"()\")", "VALUE(\"1 1/0\")", "VALUE(\"1 1\")",
                "VALUE(\"2024-13-05\")", "VALUE(\"2024-03-05 text\")", "VALUE(\"1800-03-05\")", "VALUE(\"1E5d\")",
                "VALUE(\"a-1\")", "VALUE(\"text\")");
    }

    @Test
    void testValueOfDateWithoutYear() {
        // the year is the current one
        int year = LocaleUtil.getLocaleCalendar().get(Calendar.YEAR);
        number("VALUE(\"1/2\")", DateUtil.getExcelDate(java.time.LocalDate.of(year, 1, 2)));
    }

    @Test
    void testNumberValue() {
        number("NUMBERVALUE(\"1^5\",\"^\",\"|\")", 1.5);
        number("NUMBERVALUE(\"2.500,27\",\",\",\".\")", 2500.27);
        number("NUMBERVALUE(\"9%%\",\".\",\",\")", 0.0009);
        number("NUMBERVALUE(\"1,000.5\",\".\",)", 1000.5);
        error(FormulaError.VALUE, "NUMBERVALUE(\"1d\",\".\",\",\")", "NUMBERVALUE(\"1\",\"\",\",\")",
                "NUMBERVALUE(\"1\",\".\",\"\")", "NUMBERVALUE(\"NaN\",\".\",\",\")");
    }

    @Test
    void testTextBefore() {
        // examples of Microsoft's documentation
        String riding = "\"Little Red Riding Hood's red hood\"";
        text("TEXTBEFORE(" + riding + ",\"Red\")", "Little ");
        text("TEXTBEFORE(" + riding + ",\"red\",-1)", "Little Red Riding Hood's ");
        text("TEXTBEFORE(" + riding + ",\"red\",2,1)", "Little Red Riding Hood's ");
        error(FormulaError.NA, "TEXTBEFORE(" + riding + ",\"basket\")", "TEXTBEFORE(" + riding + ",\"red\",2)");

        text("TEXTBEFORE(\"a-b_c\",{\"_\",\"-\"},2)", "a-b");
        text("TEXTBEFORE(\"a-b\",\"-\",2,,1)", "a-b");
        text("TEXTBEFORE(\"a-b\",\"-\",-2,,1)", "");
        text("TEXTBEFORE(\"a-b\",\"x\",,,,\"none\")", "none");
        // the longest delimiter counts
        text("TEXTAFTER(\"a--b\",{\"-\",\"--\"})", "b");
        error(FormulaError.VALUE, "TEXTBEFORE(\"a-b\",\"-\",0)", "TEXTBEFORE(\"a-b\",\"-\",4)");
        error(FormulaError.DIV0, "TEXTBEFORE(1/0,\"-\")", "TEXTBEFORE(\"a\",\"x\",,,,1/0)");
    }

    @Test
    void testTextAfter() {
        String riding = "\"Little Red Riding Hood's red hood\"";
        text("TEXTAFTER(" + riding + ",\"hood\")", "");
        text("TEXTAFTER(" + riding + ",\"red\",-1)", " hood");
        text("TEXTAFTER(" + riding + ",\"hood\",1,1)", "'s red hood");
        text("TEXTAFTER(\"a-b-c\",\"-\",2)", "c");
        text("TEXTAFTER(\"abc\",\"\")", "abc");
        text("TEXTAFTER(\"abc\",\"\",-1)", "");
        text("TEXTBEFORE(\"abc\",\"\")", "");
        text("TEXTBEFORE(\"abc\",\"\",-1)", "abc");
        text("TEXTAFTER(\"abc\",\"-\",,,1)", "");
        text("_xlfn.TEXTAFTER(\"a-b\",\"-\")", "b");
    }

    private void split(String formula, Object[]... expected) {
        CellRangeAddress range = new CellRangeAddress(60, 59 + expected.length, 0, expected[0].length - 1);
        sheet.setArrayFormula(formula, range);
        fe.clearAllCachedResultValues();
        for (int r = 0; r < expected.length; r++) {
            for (int c = 0; c < expected[r].length; c++) {
                assertEquals(expected[r][c], fe.evaluate(sheet.getRow(60 + r).getCell(c)).formatAsString());
            }
        }
        sheet.removeArrayFormula(sheet.getRow(60).getCell(0));
    }

    @Test
    void testTextSplit() {
        split("TEXTSPLIT(\"a b c\",\" \")", new Object[]{"\"a\"", "\"b\"", "\"c\""});
        split("TEXTSPLIT(\"a=1;b=2\",\"=\",\";\")",
                new Object[]{"\"a\"", "\"1\""}, new Object[]{"\"b\"", "\"2\""});
        split("TEXTSPLIT(\"a,b;c\",\",\",\";\")",
                new Object[]{"\"a\"", "\"b\""}, new Object[]{"\"c\"", "#N/A"});
        split("TEXTSPLIT(\"a,b;c\",\",\",\";\",,,\"-\")",
                new Object[]{"\"a\"", "\"b\""}, new Object[]{"\"c\"", "\"-\""});
        split("TEXTSPLIT(\"a;b\",,\";\")", new Object[]{"\"a\""}, new Object[]{"\"b\""});
        split("TEXTSPLIT(\"a,,b\",\",\")", new Object[]{"\"a\"", "\"\"", "\"b\""});
        split("TEXTSPLIT(\"a,,b\",\",\",,TRUE)", new Object[]{"\"a\"", "\"b\""});
        split("TEXTSPLIT(\"axbXc\",\"x\",,,1)", new Object[]{"\"a\"", "\"b\"", "\"c\""});
        split("TEXTSPLIT(\"a.b-c\",{\".\",\"-\"})", new Object[]{"\"a\"", "\"b\"", "\"c\""});
        // a cell shows the first part
        text("TEXTSPLIT(\"a b c\",\" \")", "a");
        text("TEXTSPLIT(\"a\",\" \")", "a");
        error(FormulaError.VALUE, "TEXTSPLIT(\"a b\",\"\")", "TEXTSPLIT(\"a b\",)");
    }

    @Test
    void testToText() {
        addRow(sheet, 0, 1.5, "say \"hi\"", true);
        addRow(sheet, 1, 2, null, "b");
        text("VALUETOTEXT(A1)", "1.5");
        text("VALUETOTEXT(B1)", "say \"hi\"");
        text("VALUETOTEXT(B1,1)", "\"say \"\"hi\"\"\"");
        text("VALUETOTEXT(C1,1)", "TRUE");
        text("VALUETOTEXT(1/0)", "#DIV/0!");
        text("ARRAYTOTEXT(A1:C2)", "1.5, say \"hi\", TRUE, 2, , b");
        text("ARRAYTOTEXT(A1:C2,1)", "{1.5,\"say \"\"hi\"\"\",TRUE;2,,\"b\"}");
        text("ARRAYTOTEXT(A1,1)", "{1.5}");
        error(FormulaError.VALUE, "VALUETOTEXT(A1,2)", "ARRAYTOTEXT(A1,-1)");
    }
}
