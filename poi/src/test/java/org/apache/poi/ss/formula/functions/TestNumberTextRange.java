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

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

/**
 * Text that is read as a number, closer to zero than the numbers that Excel has. The expected results were
 * read from Excel for the web (December 2026).
 */
final class TestNumberTextRange {

    /** a formula and the result of Excel, where B1 is the text 1E-310 and B2 is the number 0 */
    private static final String[][] CASES = {
        {"VALUE(\"1E-307\")", "1e-307"},
        {"VALUE(\"2.3E-308\")", "2.3e-308"},
        {"VALUE(\"2.2E-308\")", "0"},
        {"VALUE(\"2.2250738585072014E-308\")", "0"},
        {"VALUE(\"1E-308\")", "0"},
        {"VALUE(\"-1E-308\")", "0"},
        {"VALUE(\"1E-309\")", "0"},
        {"VALUE(\"9.99E-309\")", "0"},
        {"VALUE(\"12.5E-309\")", "0"},
        {"VALUE(\"1E-310\")", "#VALUE!"},
        {"VALUE(\"-1E-310\")", "#VALUE!"},
        {"VALUE(\"(1E-310)\")", "#VALUE!"},
        {"VALUE(\"1E-400\")", "#VALUE!"},
        {"VALUE(\"10E-309\")", "0"},
        {"VALUE(\"100E-309\")", "1e-307"},
        {"VALUE(\"1000E-310\")", "1e-307"},
        {"VALUE(\"100000E-312\")", "1e-307"},
        {"VALUE(\"0.1E-308\")", "0"},
        {"VALUE(\"0.01E-307\")", "0"},
        {"VALUE(\"0.001E-307\")", "#VALUE!"},
        {"VALUE(\"0.00001E-305\")", "#VALUE!"},
        {"VALUE(\"9.99999999999999E307\")", "9.99999999999999e307"},
        {"MROUND(5,\"1E-310\")", "#VALUE!"},
        {"MROUND(5,\"-1E-310\")", "#VALUE!"},
        {"MROUND(\"1E-310\",-1)", "#VALUE!"},
        {"FLOOR(5,\"1E-310\")", "#VALUE!"},
        {"CEILING(5,\"1E-310\")", "#VALUE!"},
        {"FLOOR.MATH(5,\"1E-310\")", "#VALUE!"},
        {"CEILING.MATH(5,\"1E-310\")", "#VALUE!"},
        {"MOD(5,\"1E-310\")", "#VALUE!"},
        {"QUOTIENT(5,\"1E-310\")", "#VALUE!"},
        {"5/\"1E-310\"", "#VALUE!"},
        {"\"1E-310\"+0", "#VALUE!"},
        {"ROUND(\"1E-310\",2)", "#VALUE!"},
        {"SIGN(\"1E-310\")", "#VALUE!"},
        {"LN(\"1E-310\")", "#VALUE!"},
        {"SUM(\"1E-310\",1)", "#VALUE!"},
        {"DELTA(\"1E-310\",0)", "#VALUE!"},
        {"COMPLEX(\"1E-310\",1)", "#VALUE!"},
        {"NUMBERVALUE(\"1E-310\")", "#VALUE!"},
        {"COUNT(\"1E-310\")", "0"},
        {"NUMBERVALUE(\"1E-400\")", "#VALUE!"},
        {"NUMBERVALUE(\"1E-308\")", "0"},
        {"MROUND(5,\"1E-308\")", "0"},
        {"FLOOR(5,\"1E-308\")", "#DIV/0!"},
        {"CEILING(5,\"1E-308\")", "0"},
        {"FLOOR.MATH(5,\"1E-308\")", "0"},
        {"CEILING.MATH(5,\"1E-308\")", "0"},
        {"MOD(5,\"1E-308\")", "#DIV/0!"},
        {"QUOTIENT(5,\"1E-308\")", "#DIV/0!"},
        {"5/\"1E-308\"", "#DIV/0!"},
        {"\"1E-308\"+0", "0"},
        {"ROUND(\"1E-308\",2)", "0"},
        {"SIGN(\"1E-308\")", "0"},
        {"LN(\"1E-308\")", "#NUM!"},
        {"\"9.99E307\"+0", "9.99e307"},
        {"IMREAL(\"1E-309\")", "0"},
        {"IMREAL(\"1E-310\")", "#NUM!"},
        {"IMREAL(\"9.99E307\")", "9.99e307"},
        {"IMAGINARY(\"1E-310i\")", "#NUM!"},
        {"COUNTIF(B1,\"1E-310\")", "1"},
        {"COUNTIF(B2,\"1E-310\")", "0"},
        {"COUNTIF(B2,\"=1E-310\")", "0"},
        {"COUNTIF(B2,\"<1E-310\")", "0"},
        {"COUNTIF(B2,\"1E-308\")", "1"},
        {"MATCH(\"1E-310\",B1:B2,0)", "1"},
    };

    @Test
    void testResultsOfExcel() throws IOException {
        List<String> failures = new ArrayList<>();
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            HSSFCell cell = sheet.createRow(0).createCell(0);
            sheet.getRow(0).createCell(1).setCellValue("1E-310");
            sheet.createRow(1).createCell(1).setCellValue(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            for (String[] testCase : CASES) {
                String actual;
                try {
                    cell.setCellFormula(testCase[0]);
                    fe.clearAllCachedResultValues();
                    actual = describe(fe.evaluate(cell), testCase[1]);
                } catch (RuntimeException e) {
                    actual = e.toString();
                }
                if (!testCase[1].equals(actual)) {
                    failures.add(testCase[0] + " is " + testCase[1] + " in Excel but was " + actual);
                }
            }
        }
        assertEquals("", String.join("\n", failures));
    }

    /** @return the expected text if it is that of the value */
    private static String describe(CellValue value, String expected) {
        if (value.getCellType() == CellType.ERROR) {
            return FormulaError.forInt(value.getErrorValue()).getString();
        }
        if (value.getCellType() != CellType.NUMERIC) {
            return value.formatAsString();
        }
        double number = value.getNumberValue();
        return !expected.startsWith("#") && Double.parseDouble(expected) == number ? expected : Double.toString(number);
    }
}
