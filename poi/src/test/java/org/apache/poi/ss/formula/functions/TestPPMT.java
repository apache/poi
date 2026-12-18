/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.ss.formula.functions;

import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.junit.jupiter.api.Test;

import java.io.IOException;

/**
 * Test cases for PPMT()
 *
 */
final class TestPPMT {


    /**
     *  http://office.microsoft.com/en-001/excel-help/ppmt-function-HP010342774.aspx
     */
    @Test
    void testFromFile() {

        HSSFWorkbook wb = HSSFTestDataSamples.openSampleWorkbook("finance.xls");
        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

        HSSFSheet example1 = wb.getSheet("PPMT");
        HSSFCell ex1cell1 = example1.getRow(5).getCell(0);
        fe.evaluate(ex1cell1);
        assertEquals(-75.62, ex1cell1.getNumericCellValue(), 0.1);

        HSSFCell ex1cell2 = example1.getRow(16).getCell(0);
        fe.evaluate(ex1cell2);
        assertEquals(-27598.05, ex1cell2.getNumericCellValue(), 0.1);

    }

    @Test
    void testFutureValueAndType() {
        // Microsoft PPMT examples and the OpenFormula PPMT test cases
        confirmValue(-299.41014550087743, 0.08, 10, 24, 10000);
        confirmValue(-203.77351404932824, 0.08, 5, 24, 10000, 0);
        confirmValue(-359.2921746010529, 0.08, 10, 24, 10000, 2000);
        confirmValue(-277.2316162045156, 0.08, 10, 24, 10000, 0, 1);
        confirmValue(-332.6779394454188, 0.08, 10, 24, 10000, 2000, 1);
        // any non-zero type means payment at the beginning of the period
        confirmValue(-332.6779394454188, 0.08, 10, 24, 10000, 2000, -1);
        // with payments in advance the whole first payment is principal: PPMT = PMT
        confirmValue(-907.1625363357336, 0.08, 1, 24, 10000, 2000, 1);
    }

    @Test
    void testPeriodOutOfRange() {
        // Excel returns #NUM! for a period less than 1 or not less than nper + 1
        confirmNumError(0.1, 4, 3, 1000);
        confirmNumError(0.1, 0, 3, 1000);
        confirmNumError(0.1, 4, 3, 1000, 0, 1);
        confirmNumError(0.08, 1, 0, 10000, 0, 1);
        confirmNumError(0.1, 4.9, 3.9, 1000);
        confirmNumError(0.1, 0.999, 3, 1000);
    }

    @Test
    void testFractionalPeriods() {
        // Excel uses fractional periods as they are; a period up to, but not including, nper + 1 is valid.
        // The expected values are from Excel, which shows them to 2 decimal places.
        confirmApproximately(-336.14, 0.1, 4, 3.5, 1000);
        confirmApproximately(-2048.81, 0.1, 1, 0.5, 1000);
        confirmApproximately(-365.56, 0.1, 1, 3, 1000, 0, 1);

        // the Finance API for whole periods is unchanged
        assertEquals(Double.NaN, Finance.ppmt(0.1, 4, 3, 1000));
        assertEquals(-336.14, Finance.ppmt(0.1, 4.0, 3.5, 1000, 0, 0), 0.005);
    }

    @Test
    void testMissingOptionalArguments() {
        ValueEval[] args = { new NumberEval(0.08), new NumberEval(10), new NumberEval(24),
                new NumberEval(10000), MissingArgEval.instance, new NumberEval(1) };
        NumberEval result = assertInstanceOf(NumberEval.class, new PPMT().evaluate(args, 0, 0));
        assertEquals(-277.2316162045156, result.getNumberValue(), 1e-9);
    }

    @Test
    void testOptionalArgumentsInFormula() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFRow row = wb.createSheet().createRow(0);
            // B1 (fv) is blank
            row.createCell(2).setCellValue(1);      // C1, type
            row.createCell(3).setCellValue(2000);   // D1, fv
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = row.createCell(0);
            assertDouble(fe, cell, "PPMT(0.08,10,24,10000,,1)", -277.2316162045156, 1e-9);
            assertDouble(fe, cell, "PPMT(0.08,10,24,10000,B1,C1)", -277.2316162045156, 1e-9);
            assertDouble(fe, cell, "PPMT(0.08,10,24,10000,D1)", -359.2921746010529, 1e-9);
        }
    }

    @Test
    void testWrongNumberOfArguments() {
        ValueEval[] three = { new NumberEval(0.08), new NumberEval(10), new NumberEval(24) };
        assertEquals(ErrorEval.VALUE_INVALID, new PPMT().evaluate(three, 0, 0));
        ValueEval[] seven = { new NumberEval(0.08), new NumberEval(10), new NumberEval(24),
                new NumberEval(10000), new NumberEval(0), new NumberEval(0), new NumberEval(0) };
        assertEquals(ErrorEval.VALUE_INVALID, new PPMT().evaluate(seven, 0, 0));
    }

    private static void confirmNumError(double... args) {
        ValueEval[] evals = new ValueEval[args.length];
        for (int i = 0; i < args.length; i++) {
            evals[i] = new NumberEval(args[i]);
        }
        ErrorEval result = assertInstanceOf(ErrorEval.class, new PPMT().evaluate(evals, 0, 0));
        assertEquals(ErrorEval.NUM_ERROR, result);
    }

    private static void confirmApproximately(double expected, double... args) {
        ValueEval[] evals = new ValueEval[args.length];
        for (int i = 0; i < args.length; i++) {
            evals[i] = new NumberEval(args[i]);
        }
        NumberEval result = assertInstanceOf(NumberEval.class, new PPMT().evaluate(evals, 0, 0));
        assertEquals(expected, result.getNumberValue(), 0.005);
    }

    private static void confirmValue(double expected, double... args) {
        ValueEval[] evals = new ValueEval[args.length];
        for (int i = 0; i < args.length; i++) {
            evals[i] = new NumberEval(args[i]);
        }
        NumberEval result = assertInstanceOf(NumberEval.class, new PPMT().evaluate(evals, 0, 0));
        assertEquals(expected, result.getNumberValue(), 1e-9);
    }
}
