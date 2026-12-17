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
 * Test cases for IPMT()
 *
 */
final class TestIPMT {


    /**
     *  from http://office.microsoft.com/en-001/excel-help/ipmt-HP005209145.aspx
     */
    @Test
    void testFromFile() {

        HSSFWorkbook wb = HSSFTestDataSamples.openSampleWorkbook("finance.xls");
        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

        HSSFSheet example1 = wb.getSheet("IPMT");
        HSSFCell ex1cell1 = example1.getRow(6).getCell(0);
        fe.evaluate(ex1cell1);
        assertEquals(-22.41, ex1cell1.getNumericCellValue(), 0.1);

        HSSFCell ex1cell2 = example1.getRow(7).getCell(0);
        fe.evaluate(ex1cell2);
        assertEquals(-292.45, ex1cell2.getNumericCellValue(), 0.1);

    }

    @Test
    void testFutureValueAndType() {
        // Microsoft IPMT examples and the OpenFormula IPMT test cases
        confirmValue(-412.0850242655112, 0.05 / 12, 10, 360, 100000);
        confirmValue(-412.0850242655112, 0.05 / 12, 10, 360, 100000, 0);
        confirmValue(-410.37512789926427, 0.05 / 12, 10, 360, 100000, 0, 1);
        confirmValue(-620.4433646415396, 0.08, 10, 24, 10000, 2000);
        confirmValue(-574.4845968903148, 0.08, 10, 24, 10000, 2000, 1);
        // any non-zero type means payment at the beginning of the period
        confirmValue(-574.4845968903148, 0.08, 10, 24, 10000, 2000, 2);
        // with payments in advance no interest has accrued yet at the first payment
        confirmValue(0, 0.08, 1, 24, 10000, 2000, 1);
        confirmValue(-800, 0.08, 1, 24, 10000, 2000, 0);
    }

    @Test
    void testPeriodOutOfRange() {
        // Excel returns #NUM! for any period outside 1..nper, also for the first period with type 1
        confirmNumError(0.08, 1, 0, 10000, 0, 1);
        confirmNumError(0.1, 0, 3, 1000);
        confirmNumError(0.1, 4, 3, 1000);
        confirmNumError(0.1, 4, 3, 1000, 0, 1);
        confirmNumError(0.1, -1, 3, 1000);
        // the first and last periods are still valid
        confirmValue(0, 0.1, 1, 3, 1000, 0, 1);
        confirmValue(-100, 0.1, 1, 3, 1000);
        confirmValue(-36.55589123867069, 0.1, 3, 3, 1000);
    }

    @Test
    void testMissingOptionalArguments() {
        ValueEval[] args = { new NumberEval(0.05 / 12), new NumberEval(10), new NumberEval(360),
                new NumberEval(100000), MissingArgEval.instance, new NumberEval(1) };
        NumberEval result = assertInstanceOf(NumberEval.class, new IPMT().evaluate(args, 0, 0));
        assertEquals(-410.37512789926427, result.getNumberValue(), 1e-9);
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
            assertDouble(fe, cell, "IPMT(0.05/12,10,360,100000,,1)", -410.37512789926427, 1e-9);
            assertDouble(fe, cell, "IPMT(0.05/12,10,360,100000,B1,C1)", -410.37512789926427, 1e-9);
            assertDouble(fe, cell, "IPMT(0.08,10,24,10000,D1)", -620.4433646415396, 1e-9);
        }
    }

    @Test
    void testWrongNumberOfArguments() {
        ValueEval[] three = { new NumberEval(0.08), new NumberEval(10), new NumberEval(24) };
        assertEquals(ErrorEval.VALUE_INVALID, new IPMT().evaluate(three, 0, 0));
        ValueEval[] seven = { new NumberEval(0.08), new NumberEval(10), new NumberEval(24),
                new NumberEval(10000), new NumberEval(0), new NumberEval(0), new NumberEval(0) };
        assertEquals(ErrorEval.VALUE_INVALID, new IPMT().evaluate(seven, 0, 0));
    }

    private static void confirmNumError(double... args) {
        ValueEval[] evals = new ValueEval[args.length];
        for (int i = 0; i < args.length; i++) {
            evals[i] = new NumberEval(args[i]);
        }
        ErrorEval result = assertInstanceOf(ErrorEval.class, new IPMT().evaluate(evals, 0, 0));
        assertEquals(ErrorEval.NUM_ERROR, result);
    }

    private static void confirmValue(double expected, double... args) {
        ValueEval[] evals = new ValueEval[args.length];
        for (int i = 0; i < args.length; i++) {
            evals[i] = new NumberEval(args[i]);
        }
        NumberEval result = assertInstanceOf(NumberEval.class, new IPMT().evaluate(evals, 0, 0));
        assertEquals(expected, result.getNumberValue(), 1e-9);
    }
}
