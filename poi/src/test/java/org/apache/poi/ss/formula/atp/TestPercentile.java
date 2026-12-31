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
package org.apache.poi.ss.formula.atp;

import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFCell;
import static org.apache.poi.ss.util.Utils.assertError;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.addRow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.AggregateFunction;
import org.apache.poi.ss.formula.functions.EvalFactory;
import org.junit.jupiter.api.Test;

/**
 * Testcase for Excel function PERCENTILE()
 */
class TestPercentile {

    private static ValueEval invokePercentile(ValueEval[] args, ValueEval percentile) {
        AreaEval aeA = EvalFactory.createAreaEval("A1:A" + args.length, args);
        ValueEval[] args2 = { aeA, percentile };
        return AggregateFunction.PERCENTILE.evaluate(args2, -1, -1);
    }

    private void confirmPercentile(ValueEval percentile, ValueEval[] args, double expected) {
        ValueEval result = invokePercentile(args, percentile);
        assertEquals(NumberEval.class, result.getClass());
        double delta = 0.00000001;
        assertEquals(expected, ((NumberEval) result).getNumberValue(), delta);
    }

    private void confirmPercentile(ValueEval percentile, ValueEval[] args, ErrorEval expectedError) {
        ValueEval result = invokePercentile(args, percentile);
        assertEquals(ErrorEval.class, result.getClass());
        assertEquals(expectedError.getErrorCode(), ((ErrorEval) result).getErrorCode());
    }

    @Test
    void testBasic() {
        ValueEval[] values = { new NumberEval(210.128), new NumberEval(65.2182), new NumberEval(32.231),
                new NumberEval(12.123), new NumberEval(45.32) };
        ValueEval percentile = new NumberEval(0.95);
        confirmPercentile(percentile, values, 181.14604);
    }

    @Test
    void testBlanks() {
        ValueEval[] values = { new NumberEval(210.128), new NumberEval(65.2182), new NumberEval(32.231),
                BlankEval.instance, new NumberEval(45.32) };
        ValueEval percentile = new NumberEval(0.95);
        confirmPercentile(percentile, values, 188.39153);
    }

    @Test
    void testUnusualArgs() {
        ValueEval[] values = { new NumberEval(1), new NumberEval(2), BoolEval.TRUE, BoolEval.FALSE };
        ValueEval percentile = new NumberEval(0.95);
        confirmPercentile(percentile, values, 1.95);
    }

    //percentile has to be between 0 and 1 - here we test less than zero
    @Test
    void testUnusualArgs2() {
        ValueEval[] values = { new NumberEval(1), new NumberEval(2), };
        ValueEval percentile = new NumberEval(-0.1);
        confirmPercentile(percentile, values, ErrorEval.NUM_ERROR);
    }

    //percentile has to be between 0 and 1 - here we test more than 1
    @Test
    void testUnusualArgs3() {
        ValueEval[] values = { new NumberEval(1), new NumberEval(2) };
        ValueEval percentile = new NumberEval(1.1);
        confirmPercentile(percentile, values, ErrorEval.NUM_ERROR);
    }

    //here we test where there are errors as part of inputs
    @Test
    void testErrors() {
        ValueEval[] values = { new NumberEval(1), ErrorEval.NAME_INVALID, new NumberEval(3), ErrorEval.DIV_ZERO, };
        ValueEval percentile = new NumberEval(0.95);
        confirmPercentile(percentile, values, ErrorEval.NAME_INVALID);
    }

    //here we test where there are errors as part of inputs
    @Test
    void testErrors2() {
        ValueEval[] values = { new NumberEval(1), new NumberEval(2), new NumberEval(3), ErrorEval.DIV_ZERO, };
        ValueEval percentile = new NumberEval(0.95);
        confirmPercentile(percentile, values, ErrorEval.DIV_ZERO);
    }

    /** Expected values are from Excel. */
    @Test
    void testArgumentsAsInExcel() throws Exception {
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
            assertDouble(fe, cell, "PERCENTILE(A1:A5,0.3)", 2.2, 1E-9);
            assertError(fe, cell, "PERCENTILE(A1:A5,NA())", FormulaError.NA);
            assertError(fe, cell, "PERCENTILE({1,2,#N/A},2)", FormulaError.NA);
            assertError(fe, cell, "PERCENTILE({1,2,#N/A},\"x\")", FormulaError.VALUE);
            assertError(fe, cell, "PERCENTILE(A1:A5,2)", FormulaError.NUM);
            assertError(fe, cell, "QUARTILE(A1:A5,-0.5)", FormulaError.NUM);
            assertError(fe, cell, "QUARTILE.INC(A1:A5,-0.5)", FormulaError.NUM);
            assertError(fe, cell, "QUARTILE.EXC(A1:A5,-0.5)", FormulaError.NUM);
            assertDouble(fe, cell, "QUARTILE(A1:A5,2.7)", 3.0, 1E-9);
            assertDouble(fe, cell, "QUARTILE(A1:A5,4.5)", 5.0, 1E-9);
            assertDouble(fe, cell, "QUARTILE.EXC(A1:A5,3.5)", 4.5, 1E-9);
            assertError(fe, cell, "QUARTILE({1,2,#N/A},9)", FormulaError.NA);
        }
    }

    /** There used to be a limit of 8191 values, which Excel does not have. */
    @Test
    void testManyValues() throws Exception {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            for (int i = 0; i < 9000; i++) {
                addRow(sheet, i, i + 1);
            }
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(10);
            assertDouble(fe, cell, "PERCENTILE(A1:A9000,0.5)", 4500.5);
        }
    }
}
