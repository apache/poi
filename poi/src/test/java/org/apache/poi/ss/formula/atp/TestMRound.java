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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.usermodel.*;
import org.junit.jupiter.api.Test;

import java.io.IOException;

/**
 * Testcase for 'Analysis Toolpak' function MROUND()
 */
class TestMRound {

    //examples from https://support.microsoft.com/en-us/office/mround-function-c299c3b0-15a5-426d-aa4b-d2d5b3baf427
    /**
        =MROUND(10, 3)  Rounds 10 to a nearest multiple of 3 (9)
        =MROUND(-10, -3)    Rounds -10 to a nearest multiple of -3 (-9)
        =MROUND(1.3, 0.2)   Rounds 1.3 to a nearest multiple of 0.2 (1.4)
        =MROUND(5, -2)  Returns an error, because -2 and 5 have different signs (#NUM!)     *
     */
    @Test
    void testEvaluate() throws IOException {
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sh = wb.createSheet();
            Cell cell1 = sh.createRow(0).createCell(0);
            cell1.setCellFormula("MROUND(10, 3)");
            Cell cell2 = sh.createRow(0).createCell(0);
            cell2.setCellFormula("MROUND(-10, -3)");
            Cell cell3 = sh.createRow(0).createCell(0);
            cell3.setCellFormula("MROUND(1.3, 0.2)");
            Cell cell4 = sh.createRow(0).createCell(0);
            cell4.setCellFormula("MROUND(5, -2)");
            Cell cell5 = sh.createRow(0).createCell(0);
            cell5.setCellFormula("MROUND(5, 0)");
            Cell cell6 = sh.createRow(0).createCell(0);
            cell6.setCellFormula("MROUND(0.79*7.5, 0.05)");

            double accuracy = 1E-9;

            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();

            assertEquals(9.0, evaluator.evaluate(cell1).getNumberValue(), accuracy,
                    "Rounds 10 to a nearest multiple of 3 (9)");

            assertEquals(-9.0, evaluator.evaluate(cell2).getNumberValue(), accuracy,
                    "Rounds -10 to a nearest multiple of -3 (-9)");

            assertEquals(1.4, evaluator.evaluate(cell3).getNumberValue(), accuracy,
                    "Rounds 1.3 to a nearest multiple of 0.2 (1.4)");

            assertEquals(ErrorEval.NUM_ERROR.getErrorCode(), evaluator.evaluate(cell4).getErrorValue(),
                    "Returns an error, because -2 and 5 have different signs (#NUM!)");

            assertEquals(0.0, evaluator.evaluate(cell5).getNumberValue(), 0,
                    "Returns 0 because the multiple is 0");

            assertEquals(5.95, evaluator.evaluate(cell6).getNumberValue(), 0,
                    "Rounds 5.925 to a nearest multiple of 0.05 (5.95)");
        }
    }

    @Test
    void testRoundsOnExcelsFifteenDigitView() throws IOException {
        try (Workbook wb = new HSSFWorkbook()) {
            Cell cell = wb.createSheet().createRow(0).createCell(0);
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            // 0.7+0.1 is 0.7999999999999999, whose quotient by 1.6 is just under 0.5; it is 0.8 to Excel
            confirm(evaluator, cell, "MROUND(0.7+0.1, 1.6)", 1.6);
            confirm(evaluator, cell, "MROUND(-0.7-0.1, -1.6)", -1.6);
            confirm(evaluator, cell, "MROUND(880000000*0.00849/3, 1)", 2490400);
            confirm(evaluator, cell, "MROUND(2.5, 1)", 3);
            confirm(evaluator, cell, "MROUND(-2.5, -1)", -3);
            confirm(evaluator, cell, "MROUND(2.4999999999999996, 1)", 3);
            confirm(evaluator, cell, "MROUND(2.49999999999999, 1)", 2);
            // and on the 15-digit view of the multiple: 0.1*3 is 0.3, so 0.45/0.3 is exactly 1.5
            confirm(evaluator, cell, "MROUND(0.45, 0.1*3)", 0.6);
            confirm(evaluator, cell, "MROUND(1.2, 0.7+0.1)", 1.6);
        }
    }

    private static void confirm(FormulaEvaluator evaluator, Cell cell, String formula, double expected) {
        cell.setCellFormula(formula);
        evaluator.notifyUpdateCell(cell);
        CellValue value = evaluator.evaluate(cell);
        assertEquals(CellType.NUMERIC, value.getCellType(), formula);
        assertEquals(expected, value.getNumberValue(), 0, formula);
    }

    @Test
    void testBug66189() throws IOException {
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sh = wb.createSheet();
            Row row0 = sh.createRow(0);
            Cell a1 = row0.createCell(0);
            a1.setCellValue(5);
            Cell c1 = row0.createCell(2);
            c1.setCellFormula("(A2+(B2-A2)*A1/10)-1");
            Cell d1 = row0.createCell(3);
            d1.setCellFormula("ROUND(C1 * 100, 2)");
            Row row1 = sh.createRow(1);
            Cell a2 = row1.createCell(0);
            a2.setCellFormula("(A3-1)*0.63+1");
            Cell b2 = row1.createCell(1);
            b2.setCellFormula("(B3-1)*0.5+1");
            Row row2 = sh.createRow(2);
            Cell a3 = row2.createCell(0);
            a3.setCellValue(1.35);
            Cell b3 = row2.createCell(1);
            b3.setCellValue(1.35);

            double accuracy = 1E-12;

            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();

            assertEquals(1.2205, evaluator.evaluate(a2).getNumberValue(), accuracy);
            assertEquals(1.175, evaluator.evaluate(b2).getNumberValue(), accuracy);
            assertEquals(0.19775, evaluator.evaluate(c1).getNumberValue(), accuracy);
            assertEquals(19.78, evaluator.evaluate(d1).getNumberValue(), accuracy);
            d1.setCellFormula("MROUND(C1 * 100, 2)");
            assertEquals(19.78, evaluator.evaluate(d1).getNumberValue(), accuracy);
        }
    }

    @Test
    void testSubnormalMultiple() {
        OperationEvaluationContext ec = new OperationEvaluationContext(null, null, 0, 0, 0, null);

        // Case 1: Both number and multiple are the smallest positive subnormal double (~4.9E-324)
        // NumberEval turns subnormal values into 0, so the multiple is 0 and the result is 0.0 just like Excel
        ValueEval[] args1 = { new NumberEval(Double.MIN_VALUE), new NumberEval(Double.MIN_VALUE) };
        ValueEval result1 = MRound.instance.evaluate(args1, ec);
        assertInstanceOf(NumberEval.class, result1);
        assertEquals(0.0, ((NumberEval) result1).getNumberValue());

        // Case 2: Normal number with a subnormal multiple (1E-310 < 2.225E-308)
        ValueEval[] args2 = { new NumberEval(1e-300), new NumberEval(1e-310) };
        ValueEval result2 = MRound.instance.evaluate(args2, ec);
        assertInstanceOf(NumberEval.class, result2);
        assertEquals(0.0, ((NumberEval) result2).getNumberValue());

        // Case 3: Negative subnormal number and multiple
        ValueEval[] args3 = { new NumberEval(-Double.MIN_VALUE), new NumberEval(-Double.MIN_VALUE) };
        ValueEval result3 = MRound.instance.evaluate(args3, ec);
        assertInstanceOf(NumberEval.class, result3);
        assertEquals(0.0, ((NumberEval) result3).getNumberValue());

        // Case 4: Mismatched signs with very small numbers (product underflows to -0.0) should return #NUM!
        ValueEval[] args4 = { new NumberEval(1e-307), new NumberEval(-1e-307) };
        ValueEval result4 = MRound.instance.evaluate(args4, ec);
        assertEquals(ErrorEval.NUM_ERROR, result4);
    }

    @Test
    void testExtremeMagnitudeEdgeCases() {
        OperationEvaluationContext ec = new OperationEvaluationContext(null, null, 0, 0, 0, null);

        // Edge Case 1: Smallest normal floating-point range (1E-307 > 2.225E-308)
        // Should NOT underflow to 0; should return 1E-307 just like Excel
        ValueEval[] args1 = { new NumberEval(1e-307), new NumberEval(1e-307) };
        ValueEval result1 = MRound.instance.evaluate(args1, ec);
        assertInstanceOf(NumberEval.class, result1);
        assertEquals(1e-307, ((NumberEval) result1).getNumberValue(), 1e-322);

        // Edge Case 2: Large magnitude difference (> 28 orders of magnitude)
        // Excel evaluates =MROUND(1E-270, 1E-307) to 1E-270
        ValueEval[] args2 = { new NumberEval(1e-270), new NumberEval(1e-307) };
        ValueEval result2 = MRound.instance.evaluate(args2, ec);
        assertInstanceOf(NumberEval.class, result2);
        assertEquals(1e-270, ((NumberEval) result2).getNumberValue(), 1e-285);
    }
}
