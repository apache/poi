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
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for LINEST and LOGEST
 */
final class TestLinEst {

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

    private void confirm(String formula, int row, int column, double expected, double tolerance) {
        assertDouble(fe, cell, "INDEX(" + formula + "," + row + "," + column + ")", expected, tolerance);
    }

    private void confirmError(String formula, int row, int column, FormulaError expected) {
        assertError(fe, cell, "INDEX(" + formula + "," + row + "," + column + ")", expected);
    }

    @Test
    void testMicrosoftExamples() {
        String linest = "LINEST({1;9;5;7},{0;4;2;3},,FALSE)";
        confirm(linest, 1, 1, 2, 1e-12);
        confirm(linest, 1, 2, 1, 1e-12);
        assertDouble(fe, cell, linest, 2, 1e-12);
        String sales = "LINEST({3100;4500;4400;5400;7500;8100},{1;2;3;4;5;6})";
        confirm(sales, 1, 1, 1000, 1e-9);
        confirm(sales, 1, 2, 2000, 1e-9);

        // office buildings: floor space, offices, entrances and age, and the value
        double[][] buildings = {{2310, 2, 2, 20, 142000}, {2333, 2, 2, 12, 144000}, {2356, 3, 1.5, 33, 151000},
                {2379, 3, 2, 43, 150000}, {2402, 2, 3, 53, 139000}, {2425, 4, 2, 23, 169000},
                {2448, 2, 1.5, 99, 126000}, {2471, 2, 2, 34, 142900}, {2494, 3, 3, 23, 163000},
                {2517, 4, 4, 55, 169000}, {2540, 2, 3, 22, 149000}};
        for (int i = 0; i < buildings.length; i++) {
            addRow(sheet, i, buildings[i][0], buildings[i][1], buildings[i][2], buildings[i][3], buildings[i][4]);
        }
        String value = "LINEST(E1:E11,A1:D11,TRUE,TRUE)";
        double[][] expected = {{-234.2371645, 2553.21066, 12529.76817, 27.64138737, 52317.83051},
                {13.26801148, 530.6691519, 400.0668382, 5.429374042, 12237.3616},
                {0.996747993, 970.5784629}, {459.7536742, 6}, {1732393319, 5652135.316}};
        for (int r = 0; r < expected.length; r++) {
            for (int c = 0; c < expected[r].length; c++) {
                confirm(value, r + 1, c + 1, expected[r][c], Math.abs(expected[r][c]) * 5e-9);
            }
        }
        confirmError(value, 3, 3, FormulaError.NA);
        confirmError(value, 5, 5, FormulaError.NA);

        String logest = "LOGEST({33100;47300;69000;102000;150000;220000},{11;12;13;14;15;16},TRUE,TRUE)";
        double[][] curve = {{1.463275628, 495.3047702}, {0.002633403, 0.035834282}, {0.99980862, 0.011016315},
                {20896.8011, 4}, {2.53601883, 0.000485437}};
        for (int r = 0; r < curve.length; r++) {
            for (int c = 0; c < 2; c++) {
                confirm(logest, r + 1, c + 1, curve[r][c], Math.max(1e-9, curve[r][c] * 1e-6));
            }
        }
    }

    @Test
    void testDefaults() {
        // the known_x's are 1, 2, 3...
        confirm("LINEST({3;5;7.5})", 1, 1, 2.25, 1e-12);
        confirm("LINEST({3,5,7.5},,TRUE)", 1, 1, 2.25, 1e-12);
        confirmError("LINEST({3;5;7.5})", 2, 1, FormulaError.REF);
    }

    @Test
    void testWithoutConstant() {
        String linest = "LINEST({2;3;5},{1;2;3},FALSE,TRUE)";
        confirm(linest, 1, 1, 23 / 14., 1e-12);
        confirm(linest, 1, 2, 0, 0);
        confirmError(linest, 2, 2, FormulaError.NA);
        confirm(linest, 3, 1, 529 / 14. / 38, 1e-12);
        confirm(linest, 4, 2, 2, 0);
        confirm(linest, 5, 2, 38 - 529 / 14., 1e-12);
        confirm("LOGEST({2;4;8},{1;2;3},0)", 1, 1, 2, 1e-12);
        confirm("LOGEST({2;4;8},{1;2;3},0)", 1, 2, 1, 0);
    }

    @Test
    void testShapes() {
        // variables in rows
        String rows = "LINEST({1,3,2,9},{1,2,3,4;1,0,0,1})";
        String columns = "LINEST({1;3;2;9},{1,1;2,0;3,0;4,1})";
        for (int i = 1; i <= 3; i++) {
            double expected = new double[]{2.5, 2.3, -3.25}[i - 1];
            confirm(rows, 1, i, expected, 1e-12);
            confirm(columns, 1, i, expected, 1e-12);
        }
        // the same shape, with several rows and columns
        confirm("LINEST({1,3;5,7},{0,1;2,3})", 1, 1, 2, 1e-12);
        confirm("LINEST({1,3;5,7},{0,1;2,3})", 1, 2, 1, 1e-12);
        assertError(fe, cell, "LINEST({1;2;3},{1;2})", FormulaError.REF);
        assertError(fe, cell, "LINEST({1,2;3,4},{1;2})", FormulaError.REF);
    }

    @Test
    void testRedundantVariable() {
        // checked in Excel: of two variables where one is twice the other, the smaller one is redundant
        String linest = "LINEST({1;2;4;7},{2,1;4,2;6,3;8,4},TRUE,TRUE)";
        confirm(linest, 1, 1, 0, 0);
        confirm(linest, 1, 2, 1, 1e-12);
        linest = "LINEST({1;2;4;7},{1,2;2,4;3,6;4,8},TRUE,TRUE)";
        confirm(linest, 1, 1, 1, 1e-12);
        confirm(linest, 1, 2, 0, 0);
        confirm(linest, 1, 3, -1.5, 1e-12);
        confirm(linest, 2, 2, 0, 0);
        confirm(linest, 4, 2, 2, 0);
        // a variable that is always the same
        confirm("LINEST({1;2;6},{5;5;5})", 1, 1, 0, 0);
        confirm("LINEST({1;2;6},{5;5;5})", 1, 2, 3, 1e-12);
        // checked in Excel: values that are always the same
        confirm("LINEST({5;5;5},{1;2;3},TRUE,TRUE)", 3, 1, 1, 0);
        confirmError("LINEST({5;5;5},{1;2;3},TRUE,TRUE)", 4, 1, FormulaError.NUM);
        // as many variables as values
        confirmError("LINEST({1;3},{1;2},TRUE,TRUE)", 4, 1, FormulaError.NUM);
        confirm("LINEST({1;3},{1;2},TRUE,TRUE)", 4, 2, 0, 0);
        confirm("LINEST({1;3},{1;2},TRUE,TRUE)", 5, 2, 0, 0);
        confirm("LINEST({5})", 1, 2, 5, 0);
    }

    @Test
    void testErrors() {
        addRow(sheet, 0, 1, "text", FormulaError.NUM);
        assertError(fe, cell, "LINEST(A1:B1)", FormulaError.VALUE);
        assertError(fe, cell, "LINEST(A2:B2)", FormulaError.VALUE);
        assertError(fe, cell, "LINEST({1,#N/A})", FormulaError.NA);
        assertError(fe, cell, "LINEST(1/0)", FormulaError.DIV0);
        assertError(fe, cell, "LOGEST({1;0;2})", FormulaError.NUM);
        assertError(fe, cell, "LINEST({1;2;3},{1;2;3},\"a\")", FormulaError.VALUE);
    }
}
