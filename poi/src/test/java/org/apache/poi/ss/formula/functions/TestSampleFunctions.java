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
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link SampleFunctions}. The expected values of the tests named after an example are those of
 * Microsoft's documentation.
 */
final class TestSampleFunctions {

    private HSSFWorkbook wb;
    private HSSFFormulaEvaluator fe;
    private HSSFCell cell;

    @BeforeEach
    void setUp() {
        wb = new HSSFWorkbook();
        cell = wb.createSheet("Sheet1").createRow(50).createCell(10);
        fe = new HSSFFormulaEvaluator(wb);
    }

    @AfterEach
    void tearDown() throws IOException {
        wb.close();
    }

    private void check(String formula, double expected, double delta) {
        assertDouble(fe, cell, formula, expected, delta);
    }

    private void error(FormulaError error, String... formulas) {
        for (String formula : formulas) {
            assertError(fe, cell, formula, error);
        }
    }

    @Test
    void testExamples() {
        check("HARMEAN(4,5,8,7,11,4,3)", 5.028375962, 1e-6);
        check("KURT(3,4,5,2,3,4,5,6,4,7)", -0.151799637, 1e-6);
        check("SKEW(3,4,5,2,3,4,5,6,4,7)", 0.359543071, 1e-6);
        check("SKEW.P(3,4,5,2,3,4,5,6,4,7)", 0.303193339, 1e-6);
        check("CHISQ.TEST({58,35;11,25;10,23},{45.35,47.65;17.56,18.44;16.09,16.91})", 0.0003082, 1e-6);
        check("CHITEST({58,35;11,25;10,23},{45.35,47.65;17.56,18.44;16.09,16.91})", 0.0003082, 1e-6);
        check("F.TEST({6,7,9,15,21},{20,28,31,38,40})", 0.648317847, 1e-6);
        check("FTEST({6,7,9,15,21},{20,28,31,38,40})", 0.648317847, 1e-6);
        check("T.TEST({3,4,5,8,9,1,2,4,5},{6,19,3,2,14,4,5,17,1},2,1)", 0.196015785, 1e-6);
        check("Z.TEST({3,6,7,8,6,5,4,2,1,9},4)", 0.090574197, 1e-6);
        check("ZTEST({3,6,7,8,6,5,4,2,1,9},6)", 0.863043389, 1e-6);
        check("PROB({0,1,2,3},{0.2,0.3,0.1,0.4},2)", 0.1, 1e-6);
        check("PROB({0,1,2,3},{0.2,0.3,0.1,0.4},1,3)", 0.8, 1e-6);
        check("PERCENTILE.EXC({1,2,3,6,6,6,7,8,9},0.25)", 2.5, 1e-6);
        check("PERCENTILE.INC({1,3,2,4},0.3)", 1.9, 1e-6);
        check("QUARTILE({1,2,4,7,8,9,10,12},1)", 3.5, 1e-6);
        check("QUARTILE.EXC({6,7,15,36,39,40,41,42,43,47,49},1)", 15, 1e-6);
        check("QUARTILE.EXC({6,7,15,36,39,40,41,42,43,47,49},3)", 43, 1e-6);
        check("TRIMMEAN({4,5,6,7,2,3,4,5,1,2,3},0.2)", 3.777777778, 1e-6);
        check("RSQ({2,3,9,1,8,7,5},{6,5,11,7,5,4,4})", 0.057950192, 1e-6);
        check("STEYX({2,3,9,1,8,7,5},{6,5,11,7,5,4,4})", 3.30571895, 1e-6);
        check("GROWTH({33100;47300;69000;102000;150000;220000},{11;12;13;14;15;16},17)", 320196.72, 0.01);
    }

    @Test
    void testTTest() {
        // means 2 and 16/3, variances 1 and 7/3, so the pooled variance is 5/3
        check("T.TEST({1,2,3},{4,5,7},1,2)-TDIST(10/3/SQRT(5/3*2/3),4,1)", 0, 1e-12);
        // the degrees of freedom of type 3 are not a whole number
        check("TTEST({1,2,4,8,16},{32,64,128,256,512},1,3)", 0.046213, 1e-6);
    }

    @Test
    void testCheckedInExcel() {
        check("PROB({0,1,2},{0,0.5,0.5},1)", 0.5, 0);
        error(FormulaError.NA, "HARMEAN(Z1:Z3)");
    }

    @Test
    void testQuartiles() {
        check("QUARTILE({1,2,4,7,8,9,10,12},0)", 1, 0);
        check("QUARTILE({1,2,4,7,8,9,10,12},4)", 12, 0);
        // 1.9 is truncated
        check("QUARTILE.INC({1,2,4,7,8,9,10,12},1.9)", 3.5, 0);
        check("PERCENTILE.EXC({1,2,3},0.75)", 3, 0);
        error(FormulaError.NUM, "QUARTILE({1,2},5)", "QUARTILE({1,2},-1)", "QUARTILE.EXC({1,2},0)",
                "PERCENTILE.EXC({1,2,3},0.2)", "QUARTILE(A1:A3,1)");
    }

    @Test
    void testOldFunctionsWithNewNames() {
        addRow(wb.getSheetAt(0), 0, 7, 3.5, 3.5, 1, 2);
        check("RANK.EQ(3.5,A1:E1)", 2, 0);
        check("MODE.SNGL(A1:E1)", 3.5, 0);
    }

    @Test
    void testCellsThatAreNotNumbers() {
        addRow(wb.getSheetAt(0), 0, 4, "text", null, null, 5);
        addRow(wb.getSheetAt(0), 1, 1, 2, 3, 4, 5);
        check("HARMEAN(A1:E1)", 40.0 / 9, 1e-12);
        check("TRIMMEAN(A1:E1,0)", 4.5, 0);
        // only the first and the last are pairs of numbers
        error(FormulaError.DIV0, "STEYX(A1:E1,A2:E2)");
    }

    @Test
    void testErrors() {
        error(FormulaError.NUM, "HARMEAN(1,0)", "GROWTH({1;0;2},{1;2;3},4)", "TTEST({1,2},{3,5},3,1)",
                "TTEST({1,2},{3,5},1,4)", "TRIMMEAN({1,2},1)", "PROB({1,2},{0.5,0.4},1)", "PROB({1,2},{-0.5,1.5},1)",
                "ZTEST({1,2},1,0)");
        error(FormulaError.NA, "HARMEAN(A1:A3)", "CHITEST({1,2},{1;2})", "CHITEST({1},{1})",
                "TTEST({1,2,3},{3,5},1,1)", "RSQ({1,2,3},{3,5})", "PROB({1,2},{1},1)", "ZTEST(A1:A3,1)");
        error(FormulaError.DIV0, "KURT(1,2,3)", "KURT(1,1,1,1)", "SKEW(1,2)", "SKEW.P(1,1,1)", "CHITEST({1,2},{0,2})",
                "FTEST({1},{1,2})", "FTEST({1,1},{1,2})", "TTEST({1,2},{2,3},1,1)", "TTEST({1},{2},1,3)",
                "STEYX({1,2},{3,4})", "RSQ({1,1},{3,4})", "ZTEST({1},1)", "ZTEST({1,1},1)");
        error(FormulaError.VALUE, "TTEST({1,2},{3,5},1,\"a\")", "GROWTH({1;\"a\";3},{1;2;3},4)");
    }
}
