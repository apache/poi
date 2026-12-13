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

import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Sheet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the depreciation functions, ISPMT and the accuracy of RATE. Most of the expected values are the
 * ones of the examples in Microsoft's documentation.
 */
final class TestDepreciationFunctions {
    private final HSSFWorkbook wb = new HSSFWorkbook();
    private final Sheet sheet = wb.createSheet();
    private final Cell cell = sheet.createRow(100).createCell(25);
    private final FormulaEvaluator fe = wb.getCreationHelper().createFormulaEvaluator();

    @AfterEach
    void close() throws IOException {
        wb.close();
    }

    private void confirm(String formula, double expected, double tolerance) {
        assertDouble(fe, cell, formula, expected, tolerance);
    }

    private void confirmError(String formula, FormulaError expected) {
        assertError(fe, cell, formula, expected);
    }

    @Test
    void testSlnAndSyd() {
        confirm("SLN(30000,7500,10)", 2250, 0);
        confirm("SYD(30000,7500,10,1)", 4090.909091, 1e-06);
        confirm("SYD(30000,7500,10,10)", 409.0909091, 1e-06);
        confirmError("SLN(30000,7500,0)", FormulaError.DIV0);
        confirmError("SYD(30000,7500,10,11)", FormulaError.NUM);
        confirmError("SYD(30000,7500,10,0)", FormulaError.NUM);
    }

    @Test
    void testDb() {
        confirm("DB(1000000,100000,6,1,7)", 186083.33, 0.005);
        confirm("DB(1000000,100000,6,2,7)", 259639.42, 0.005);
        confirm("DB(1000000,100000,6,3,7)", 176814.44, 0.005);
        confirm("DB(1000000,100000,6,4,7)", 120410.64, 0.005);
        confirm("DB(1000000,100000,6,5,7)", 81999.64, 0.005);
        confirm("DB(1000000,100000,6,6,7)", 55841.76, 0.005);
        confirm("DB(1000000,100000,6,7,7)", 15845.1, 0.005);
        confirm("DB(0,500,4,2)", 0, 0);
        confirmError("DB(1000000,100000,6,8,7)", FormulaError.NUM);
        confirmError("DB(1000000,100000,6,7)", FormulaError.NUM);
        confirmError("DB(4000,-500,4,2)", FormulaError.NUM);
        confirmError("DB(4000,500,0,1)", FormulaError.NUM);
        confirmError("DB(4000,500,4,0)", FormulaError.NUM);
        confirmError("DB(4000,500,4,1,13)", FormulaError.NUM);
    }

    @Test
    void testDdb() {
        confirm("DDB(2400,300,10*365,1)", 1.32, 0.005);
        confirm("DDB(2400,300,10*12,1,2)", 40, 1e-09);
        confirm("DDB(2400,300,10,1,2)", 480, 1e-09);
        confirm("DDB(2400,300,10,2,1.5)", 306, 1e-09);
        confirm("DDB(2400,300,10,10)", 22.12, 0.005);
        confirm("DDB(1100,100,5,5,2.3)", 0, 0);
        confirm("DDB(1000,0,1,1)", 1000, 0);
        confirmError("DDB(2400,300,10,11)", FormulaError.NUM);
        confirmError("DDB(2400,300,10,0)", FormulaError.NUM);
        confirmError("DDB(2400,300,10,1,0)", FormulaError.NUM);
    }

    @Test
    void testVdb() {
        confirm("VDB(2400,300,10*365,0,1)", 1.32, 0.005);
        confirm("VDB(2400,300,10*12,0,1)", 40, 1e-09);
        confirm("VDB(2400,300,10,0,1)", 480, 1e-09);
        confirm("VDB(2400,300,10*12,6,18)", 396.31, 0.005);
        confirm("VDB(2400,300,10*12,6,18,1.5)", 311.81, 0.005);
        confirm("VDB(2400,300,10,0,0.875,1.5)", 315, 1e-09);
        confirm("VDB(2400,300,10,0,10)", 2100, 1e-09);
        confirm("VDB(2400,300,9.5,0,9.5)", 2100, 1e-09);
        confirm("VDB(2400,0,10,9,10,2,TRUE)-DDB(2400,0,10,10)", 0, 1e-09);
        confirm("VDB(2400,300,10,3,3)", 0, 0);
        confirmError("VDB(2400,300,10,2,1)", FormulaError.NUM);
        confirmError("VDB(2400,300,10,0,11)", FormulaError.NUM);
        confirmError("VDB(2400,300,10,-1,1)", FormulaError.NUM);
    }

    @Test
    void testVdbFractionalStart() {
        confirm("VDB(10000,600,10,0.875,1.875,1.5)", 1303.125, 1e-9);
        confirm("VDB(10000,600,10,3.875,4.875,1.5)", 800.28, 0.005);
        // Excel gives 767.79: straight line depreciation, of what is left at 4.875, over the remaining 5.125
        confirm("VDB(10000,600,10,4.875,5.875,1.5)", 767.79, 0.005);
        confirm("VDB(10000,600,10,8.875,9.875,1.5)", 767.79, 0.005);
        confirm("VDB(10000,600,10,9.875,10,1.5)", 95.97, 0.005);
        // within the first period, and to the end of a life that is not a whole number
        confirm("VDB(10000,600,10,0.25,0.75,1.5)", (10000 - 1500 * 0.25) * 0.15 * 0.5, 1e-9);
        confirm("VDB(2400,300,9.5,0.5,9.5)", 2100 - 2400 * 2 / 9.5 * 0.5, 1e-9);
    }

    @Test
    void testIspmt() {
        confirm("ISPMT(0.1/12,1,3*12,8000000)", -64814.8148148148, 1e-09);
        confirm("ISPMT(0.1,1,3,8000000)", -533333.333333333, 1e-08);
        confirmError("ISPMT(0.1,1,0,8000000)", FormulaError.DIV0);
    }

    @Test
    void testRate() {
        confirm("RATE(48,-200,8000)", 0.007701472488202044, 1e-15);
        confirm("RATE(360,-1000,150000)", 0.005850253376759662, 1e-15);
        confirm("RATE(12,-100,1000,0,1)", 0.03503153036227694, 1e-14);
        confirm("RATE(5,-100,1000)", -0.19401852018873172, 1e-14);
        confirm("RATE(120,-1,120.0001)", -1.3774096968135854e-08, 1e-14);
        confirm("RATE(10,-100,1000)", 0, 1e-14);
        confirm("RATE(10,-100,1000,0,0,0)", 0, 0);
        confirm("RATE(12,-100,1000,0,0,0)", 0.0292285407691, 1e-12);
        confirmError("RATE(10,100,1000)", FormulaError.NUM);
        confirmError("RATE(0,-100,1000)", FormulaError.NUM);
    }
}
