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
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Tests for {@link NormSDist}
 */
final class TestNormSDist {

    private static final OperationEvaluationContext ec = new OperationEvaluationContext(null, null, 0, 0, 0, null);

    @Test
    void testBasic() {
        confirmValue("1.333333", 0.908788726);
    }

    @Test
    void testNegative() {
        // NORMSDIST is defined for all z; NORMSDIST(-z) = 1 - NORMSDIST(z)
        confirmValue("-1", 0.158655253931457);
        confirmValue("-0.5", 0.308537538725987);
        confirmValue("-1.333333", 1 - 0.908788726);
        confirmValue("0", 0.5);
    }

    @Test
    void testInvalid() {
        confirmInvalidError("A1");
    }

    //https://support.microsoft.com/en-us/office/normsdist-function-463369ea-0345-445d-802a-4ff0d6ce7cac
    //https://support.microsoft.com/en-us/office/norm-s-dist-function-1e787282-3832-4520-a9ae-bd2a8d99ba88
    @Test
    void testMicrosoftExample1() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            HSSFRow row = sheet.createRow(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = row.createCell(0);
            assertDouble(fe, cell, "NORMSDIST(1.333333)", 0.908788726, 0.000001);
            assertDouble(fe, cell, "NORM.S.DIST(1.333333)", 0.908788726, 0.000001);
            assertDouble(fe, cell, "NORMSDIST(-1.333333)", 0.091211274, 0.000001);
            assertDouble(fe, cell, "NORM.S.DIST(1.333333,TRUE)", 0.908788726, 0.000001);
            assertDouble(fe, cell, "NORM.S.DIST(1.333333,FALSE)", 0.164010148, 0.000001);
        }
    }

    @Test
    void testCumulativeArgumentFromCell() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            HSSFRow row = sheet.createRow(0);
            row.createCell(1).setCellValue(true);   // B1
            row.createCell(2).setCellValue(false);  // C1
            row.createCell(3).setCellValue(0);      // D1
            // E1 is blank
            row.createCell(5).setCellValue("abc");  // F1
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = row.createCell(0);
            assertDouble(fe, cell, "NORM.S.DIST(1,B1)", 0.841344746068543, 0.000000001);
            assertDouble(fe, cell, "NORM.S.DIST(1,B1:B1)", 0.841344746068543, 0.000000001);
            assertDouble(fe, cell, "NORM.S.DIST(1,C1)", 0.241970724519143, 0.000000001);
            assertDouble(fe, cell, "NORM.S.DIST(1,D1)", 0.241970724519143, 0.000000001);
            // a blank cell or an omitted argument is FALSE
            assertDouble(fe, cell, "NORM.S.DIST(1,E1)", 0.241970724519143, 0.000000001);
            assertDouble(fe, cell, "NORM.S.DIST(1,)", 0.241970724519143, 0.000000001);
            assertError(fe, cell, "NORM.S.DIST(1,F1)", FormulaError.VALUE);
        }
    }

    @Test
    void testCumulativeArgument() {
        confirmValue("1", BoolEval.TRUE, 0.841344746068543);
        confirmValue("-1", BoolEval.TRUE, 0.158655253931457);
        // FALSE returns the probability density function, 1/sqrt(2*pi) at z = 0
        confirmValue("0", BoolEval.FALSE, 0.398942280401433);
        confirmValue("1.333333", BoolEval.FALSE, 0.164010148);
        confirmValue("1", new NumberEval(0), 0.241970724519143);
    }

    @Test
    void testInvalidCumulativeArgument() {
        ValueEval[] args = new ValueEval[] { new StringEval("1"), new StringEval("abc") };
        assertEquals(ErrorEval.VALUE_INVALID, NormSDist.instance.evaluate(args, ec));
    }

    @Test
    void testTooManyArguments() {
        ValueEval[] args = new ValueEval[] { new StringEval("1"), BoolEval.TRUE, BoolEval.TRUE };
        assertEquals(ErrorEval.VALUE_INVALID, NormSDist.instance.evaluate(args, ec));
    }

    private static void confirmValue(String number1, ValueEval cumulative, double expected) {
        ValueEval[] args = new ValueEval[] { new StringEval(number1), cumulative };
        ValueEval result = NormSDist.instance.evaluate(args, ec);
        NumberEval number = assertInstanceOf(NumberEval.class, result);
        assertEquals(expected, number.getNumberValue(), 0.0000001);
    }

    private static ValueEval invokeValue(String number1) {
        ValueEval[] args = new ValueEval[] { new StringEval(number1)};
        return NormSDist.instance.evaluate(args, ec);
    }

    private static void confirmValue(String number1, double expected) {
        ValueEval result = invokeValue(number1);
        NumberEval number = assertInstanceOf(NumberEval.class, result);
        assertEquals(expected, number.getNumberValue(), 0.0000001);
    }

    private static void confirmInvalidError(String number1) {
        ValueEval result = invokeValue(number1);
        assertEquals(ErrorEval.class, result.getClass());
        assertEquals(ErrorEval.VALUE_INVALID, result);
    }

}
