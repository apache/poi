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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.junit.jupiter.api.Test;

/**
 * Which values the criteria of the database functions match. The values are weighted with the powers of 2, so that
 * the sum tells them. The expected sums were read from Excel for the web (December 2026).
 */
final class TestDStarCriteria {

    @Test
    void testNumbersAndText() throws IOException {
        Object[] values = {0, 5, 1E-300, "1E-310", "5", -5, 1, "abc", 0.05};
        Object[][] criteria = {
            {">1E-310", 144},
            {"<1E-310", 0},
            {"=1E-310", 8},
            {"<>1E-310", 503},
            {">=1E-308", 327},
            {"<1E-308", 32},
            {"=1E-308", 1},
            {"<>1E-308", 510},
            {">1E400", 144},
            {"<1E400", 8},
            {"<>1E400", 511},
            {"=100%", 64},
            {">5%", 66},
            {"=5", 18},
            {"1E-310", 8},
            {"=0", 1},
            {5, 18},
            {0, 1},
            {"5", 18},
            {">abc", 0},
            {"<abc", 24},
            {"<>5", 509},
        };
        confirm(values, criteria, false);
    }

    @Test
    void testBlankAndLetterCase() throws IOException {
        Object[] values = {5, null, "abc", "ABC", "abd", "5%", 0.05, "b"};
        Object[][] criteria = {
            {"<>5", 254},
            {"<>abc", 243},
            {">=abc", 156},
            {"<=ABC", 44},
            {">abc", 144},
            {">", 0},
            {"<", 0},
            {"<>", 253},
            {"=5%", 96},
            {"=ABC", 12},
            {"<>5%", 191},
        };
        confirm(values, criteria, false);
    }

    @Test
    void testBooleansErrorsAndWildcards() throws IOException {
        Object[] values = {1, true, FormulaError.NA, "TRUE", "abc", 5, "axc", "a*c"};
        Object[][] criteria = {
            {"=1", 1},
            {"<>1", 254},
            {">0", 33},
            {"=TRUE", 2},
            {"<>TRUE", 253},
            {"=abc", 16},
            {"<>abc", 239},
            {">abc", 72},
            {1, 1},
            {"=a*c", 208},
            {"<>a*c", 47},
        };
        confirm(values, criteria, false);
    }

    /** SUMIF has the same sums as DSUM in Excel */
    @Test
    void testPercentagesAndFifteenDigits() throws IOException {
        Object[] values = {1, "100%", 0.05, 0.1 + 0.2, 0.3, "5%", "1E2%", 5, FormulaError.NA};
        Object[][] criteria = {
            {"=100%", 67},
            {"100%", 67},
            {">5%", 153},
            {"<>100%", 510},
            {"=0.3", 24},
            {">0.3", 129},
            {0.3, 24},
            {"=1E2%", 67},
            {"<=0.3", 28},
            {"abc", 0},
        };
        confirm(values, criteria, true);
    }

    private static void confirm(Object[] values, Object[][] criteria, boolean sumif) throws IOException {
        List<String> failures = new ArrayList<>();
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("x");
            header.createCell(1).setCellValue("y");
            header.createCell(3).setCellValue("x");
            for (int i = 0; i < values.length; i++) {
                Row row = sheet.createRow(i + 1);
                setValue(row.createCell(0), values[i]);
                row.createCell(1).setCellValue(1 << i);
            }
            Cell criterion = sheet.getRow(1).createCell(3);
            Cell formula = header.createCell(5);
            int last = values.length + 1;
            List<String> formulas = new ArrayList<>();
            formulas.add("DSUM(A1:B" + last + ",\"y\",D1:D2)");
            if (sumif) {
                formulas.add("SUMIF(A2:A" + last + ",D2,B2:B" + last + ")");
            }
            FormulaEvaluator fe = wb.getCreationHelper().createFormulaEvaluator();
            for (Object[] c : criteria) {
                setValue(criterion, c[0]);
                for (String f : formulas) {
                    formula.setCellFormula(f);
                    fe.clearAllCachedResultValues();
                    String expected = Double.toString(((Number) c[1]).doubleValue());
                    String actual;
                    try {
                        actual = fe.evaluate(formula).formatAsString();
                    } catch (RuntimeException e) {
                        actual = e.toString();
                    }
                    if (!expected.equals(actual)) {
                        failures.add(f + " with " + c[0] + " is " + expected + " in Excel but was " + actual);
                    }
                }
            }
        }
        assertEquals("", String.join("\n", failures));
    }

    private static void setValue(Cell cell, Object value) {
        if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
        } else if (value instanceof Boolean bool) {
            cell.setCellValue(bool);
        } else if (value instanceof FormulaError error) {
            cell.setCellErrorValue(error.getCode());
        } else if (value != null) {
            cell.setCellValue((String) value);
        }
    }
}
