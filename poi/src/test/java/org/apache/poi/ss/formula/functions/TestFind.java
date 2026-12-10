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
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link Financed}
 */
final class TestFind {

    @Test
    void testFind() throws IOException {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFCell cell = wb.createSheet().createRow(0).createCell(0);

        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

        confirmResult(fe, cell, "find(\"h\", \"haystack\")", 1);
        confirmResult(fe, cell, "find(\"a\", \"haystack\",2)", 2);
        confirmResult(fe, cell, "find(\"a\", \"haystack\",3)", 6);

        // number args converted to text
        confirmResult(fe, cell, "find(7, 32768)", 3);
        confirmResult(fe, cell, "find(\"34\", 1341235233412, 3)", 10);
        confirmResult(fe, cell, "find(5, 87654)", 4);

        // Errors
        assertError(fe, cell, "find(\"n\", \"haystack\")", FormulaError.VALUE);
        assertError(fe, cell, "find(\"k\", \"haystack\",9)", FormulaError.VALUE);
        assertError(fe, cell, "find(\"k\", \"haystack\",#REF!)", FormulaError.REF);
        assertError(fe, cell, "find(\"k\", \"haystack\",0)", FormulaError.VALUE);
        assertError(fe, cell, "find(#DIV/0!, #N/A, #REF!)", FormulaError.DIV0);
        assertError(fe, cell, "find(2, #N/A, #REF!)", FormulaError.NA);

        wb.close();
    }

    @Test
    void testSearchWildcards() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

            // plain text, as before
            confirmResult(fe, cell, "search(\"e\", \"Statements\", 6)", 7);
            confirmResult(fe, cell, "search(\"margin\", \"Profit Margin\")", 8);

            // '?' matches any one character, '*' any run of characters (case-insensitive like the rest of SEARCH)
            confirmResult(fe, cell, "search(\"?b\", \"abc\")", 1);
            confirmResult(fe, cell, "search(\"a?c\", \"xabc\")", 2);
            confirmResult(fe, cell, "search(\"B?D\", \"abcd\")", 2);
            confirmResult(fe, cell, "search(\"b*\", \"abc\")", 2);
            confirmResult(fe, cell, "search(\"c*e\", \"abcde\")", 3);
            confirmResult(fe, cell, "search(\"*\", \"abc\")", 1);
            confirmResult(fe, cell, "search(\"*c\", \"abc\", 2)", 2);
            confirmResult(fe, cell, "search(\"a?c\", \"abc abc\", 2)", 5);
            confirmResult(fe, cell, "search(\"a*c*e\", \"xxaxxcxxe\")", 3);

            // '~' is dropped and makes the next character literal, whatever it is
            confirmResult(fe, cell, "search(\"~?\", \"a?b\")", 2);
            confirmResult(fe, cell, "search(\"~*\", \"a*b\")", 2);
            confirmResult(fe, cell, "search(\"~~\", \"a~b\")", 2);
            confirmResult(fe, cell, "search(\"~b\", \"a~b\")", 3);
            confirmResult(fe, cell, "search(\"a~b\", \"xab\")", 2);

            assertError(fe, cell, "search(\"x?\", \"abx\")", FormulaError.VALUE);
            assertError(fe, cell, "search(\"a*c\", \"abab\")", FormulaError.VALUE);
            assertError(fe, cell, "search(\"~?\", \"abc\")", FormulaError.VALUE);
            assertError(fe, cell, "search(\"~b\", \"a~c\")", FormulaError.VALUE);
            assertError(fe, cell, "search(\"b?\", \"abc\", 3)", FormulaError.VALUE);

            // FIND has no wildcards
            assertError(fe, cell, "find(\"?b\", \"abc\")", FormulaError.VALUE);
            confirmResult(fe, cell, "find(\"?b\", \"a?b\")", 2);
        }
    }

    private static void confirmResult(HSSFFormulaEvaluator fe, HSSFCell cell, String formulaText,
            int expectedResult) {
        cell.setCellFormula(formulaText);
        fe.notifyUpdateCell(cell);
        CellValue result = fe.evaluate(cell);
        assertEquals(CellType.NUMERIC, result.getCellType());
        assertEquals(expectedResult, result.getNumberValue(), 0.0);
    }
}
