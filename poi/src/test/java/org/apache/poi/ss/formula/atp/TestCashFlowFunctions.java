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

import static org.apache.poi.ss.util.Utils.addRow;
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
 * Tests for the interest rate, loan and irregular cash flow functions, and AMORLINC. Most of the expected
 * values are the ones of the examples in Microsoft's documentation.
 */
final class TestCashFlowFunctions {
    private final HSSFWorkbook wb = new HSSFWorkbook();
    private final Sheet sheet = wb.createSheet();
    private final Cell cell = sheet.createRow(100).createCell(25);
    private final FormulaEvaluator fe = wb.getCreationHelper().createFormulaEvaluator();

    @AfterEach
    void close() throws IOException {
        wb.close();
    }

    @Test
    void testAmordegrc() {
        // Microsoft's example
        confirm("AMORDEGRC(2400,39679,39813,300,1,0.15,1)", 776, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,0,0.15,1)", 330, 0);
        // checked in Excel: the life of 6.67 years is taken as 7, and the last two periods depreciate half of the
        // rest and the rest, unless it is less than the salvage value
        confirm("AMORDEGRC(2400,39679,39813,300,3,0.15,1)", 303, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,4,0.15,1)", 190, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,5,0.15,1)", 158, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,6,0.15,1)", 0, 0);
        confirm("AMORDEGRC(2400,39679,39813,0,6,0.15,1)", 158, 0);
        confirm("AMORDEGRC(2400,39679,39813,0,7,0.15,1)", 0, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,1,1/2.5,1)", 937, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,1,1/3,1)", 981, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,1,1/4,1)", 776, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,1,1/4.2,1)", 944, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,1,1/4.5,1)", 893, 0);
        confirm("AMORDEGRC(2400,39679,39813,300,1,1/6,1)", 702, 0);
        confirmError("AMORDEGRC(2400,39679,39813,300,1,1,1)", FormulaError.NUM);
        confirmError("AMORDEGRC(2400,39679,39813,300,1,0.5,1)", FormulaError.NUM);
        confirmError("AMORDEGRC(2400,39679,39813,300,1,0.15,2)", FormulaError.NUM);
        confirmError("AMORDEGRC(2400,39813,39679,300,1,0.15,1)", FormulaError.NUM);
    }

    private void confirm(String formula, double expected, double tolerance) {
        assertDouble(fe, cell, formula, expected, tolerance);
    }

    private void confirmError(String formula, FormulaError expected) {
        assertError(fe, cell, formula, expected);
    }

    @Test
    void testXnpv() {
        addRow(sheet, 0, -10000, 39448);
        addRow(sheet, 1, 2750, 39508);
        addRow(sheet, 2, 4250, 39751);
        addRow(sheet, 3, 3250, 39859);
        addRow(sheet, 4, 2750, 39904);
        confirm("XNPV(0.09,A1:A5,B1:B5)", 2086.6476020315367, 1e-09);
        // checked in Excel
        confirmError("XNPV(0,{-100,110},{43831,44197})", FormulaError.NUM);
        confirmError("XNPV(-1,A1:A5,B1:B5)", FormulaError.NUM);
        confirmError("XNPV(0.09,A1:A5,B1:B4)", FormulaError.NUM);
        confirmError("XNPV(0.09,{1,2},{100,99})", FormulaError.NUM);
        confirmError("XNPV(0.09,{1,\"a\"},{100,101})", FormulaError.VALUE);
    }

    @Test
    void testXirr() {
        addRow(sheet, 0, -10000, 39448);
        addRow(sheet, 1, 2750, 39508);
        addRow(sheet, 2, 4250, 39751);
        addRow(sheet, 3, 3250, 39859);
        addRow(sheet, 4, 2750, 39904);
        confirm("XIRR(A1:A5,B1:B5,0.1)", 0.37336253351883153, 1e-12);
        confirm("XIRR(A1:A5,B1:B5)", 0.37336253351883153, 1e-12);
        confirm("XIRR(A1:A5,B1:B5,20)", 0.37336253351883153, 1e-12);
        confirm("XIRR({-1000,1},{43831,47484})", -0.49852836498042696, 1e-12);
        confirmError("XIRR({100,100},{43831,44197})", FormulaError.NUM);
        confirmError("XIRR(A1:A5,B1:B5,-1)", FormulaError.NUM);
        confirmError("XIRR({-100,110},{44197,43831})", FormulaError.NUM);
    }

    @Test
    void testXirrEdgeCases() {
        // the errors are the ones Excel gives
        confirmError("XIRR({-100},{45000})", FormulaError.NA);
        confirmError("XIRR({100},{45000})", FormulaError.NA);
        confirmError("XIRR({-100,-50},{45000,45365})", FormulaError.NUM);
        confirmError("XIRR({0,0},{45000,45365})", FormulaError.NUM);
        confirmError("XIRR({-100,110},{45000,45000})", FormulaError.NUM);
        // a zero cash flow does not change the rate
        confirm("XIRR({-100,0,121},{45000,45365,45730})", 0.1, 1e-12);
        confirm("XIRR({-100,50},{45000,45365})", -0.5, 1e-12);
        confirm("XIRR({100,-110},{45000,45365})", 0.1, 1e-12);
        confirm("XIRR({-100,1},{45000,45365})", -0.99, 1e-12);
        // Excel gives 2.98E-09 here, which is not a rate that makes the present value zero
        confirm("XIRR({0,-100,110},{45000,45365,45730})", 0.1, 1e-12);
    }

    @Test
    void testXnpvEdgeCases() {
        confirm("XNPV(0.1,{-100,0,121},{45000,45365,45730})", 0, 1e-12);
        confirm("XNPV(0.1,{-100},{45000})", -100, 0);
        confirm("XNPV(0.1,{100,50},{45000,45365})", 145.454545454545, 1e-12);
        confirm("XNPV(0.1,{-100,110},{45000,45000})", 10, 0);
        confirm("XNPV(0.1,{0,0},{45000,45365})", 0, 0);
        confirmError("XNPV(0,{-100,110},{45000,45365})", FormulaError.NUM);
        confirmError("XNPV(-0.1,{-100,110},{45000,45365})", FormulaError.NUM);
        confirmError("XNPV(0.1,{-100,110},{45365,45000})", FormulaError.NUM);
    }

    @Test
    void testCumulative() {
        confirm("CUMIPMT(0.09/12,30*12,125000,13,24,0)", -11135.23213, 1e-05);
        confirm("CUMIPMT(0.09/12,30*12,125000,1,1,0)", -937.5, 1e-08);
        confirm("CUMPRINC(0.09/12,30*12,125000,13,24,0)", -934.1071234, 1e-06);
        confirm("CUMPRINC(0.09/12,30*12,125000,1,1,0)", -68.27827118, 1e-08);
        confirm("CUMIPMT(0.06/12,60,100000,5,12,1)", -3544.464699, 1e-06);
        confirm("CUMPRINC(0.06/12,60,100000,5,12,1)", -11844.830051, 1e-06);
        confirm("CUMIPMT(0.01,12,1000,1,1,1)", 0, 0);
        confirm("CUMIPMT(0.01,12,1000,1,3,1)-IPMT(0.01,2,12,1000,0,1)-IPMT(0.01,3,12,1000,0,1)", 0, 1e-10);
        confirm("CUMPRINC(0.01,12,1000,1,12,1)", -1000, 1e-09);
        confirmError("CUMIPMT(0.005,60,100000,0,1,0)", FormulaError.NUM);
        confirmError("CUMIPMT(0.005,60,100000,5,61,0)", FormulaError.NUM);
        confirmError("CUMPRINC(0.005,60,100000,15,12,0)", FormulaError.NUM);
        confirmError("CUMPRINC(0.005,60,100000,1,12,2)", FormulaError.NUM);
        confirmError("CUMPRINC(0,60,100000,1,12,0)", FormulaError.NUM);
    }

    @Test
    void testRates() {
        confirm("EFFECT(0.0525,4)", 0.0535426673707584, 1e-14);
        confirm("NOMINAL(0.053543,4)", 0.05250031986752, 1e-12);
        confirm("FVSCHEDULE(1,{0.09,0.11,0.1})", 1.33089, 1e-12);
        confirm("FVSCHEDULE(100,0.1)", 110, 1e-12);
        confirm("PDURATION(0.025,2000,2200)", 3.859866163, 1e-09);
        confirm("RRI(96,10000,11000)", 0.0009933, 5e-8);
        confirmError("EFFECT(0,4)", FormulaError.NUM);
        confirmError("EFFECT(0.1,0.9)", FormulaError.NUM);
        confirmError("NOMINAL(-0.1,4)", FormulaError.NUM);
        confirmError("PDURATION(0,1,2)", FormulaError.NUM);
        confirmError("RRI(0,1,2)", FormulaError.NUM);
        confirmError("FVSCHEDULE(1,\"a\")", FormulaError.VALUE);
    }

    @Test
    void testAmorlinc() {
        confirm("AMORLINC(2400,39679,39813,300,1,0.15,1)", 360, 0);
        confirm("AMORLINC(1000,DATE(2004,2,1),DATE(2004,12,31),10,0,0.1,1)", 91.256831, 1e-06);
        confirm("AMORLINC(1000,DATE(2004,2,1),DATE(2004,12,31),10,9,0.1,1)", 98.743169, 1e-06);
        confirm("AMORLINC(1000,DATE(2004,2,1),DATE(2004,12,31),10,10,0.1,1)", 0, 0);
        confirmError("AMORLINC(2400,39679,39813,300,1,0.15,2)", FormulaError.NUM);
        confirmError("AMORLINC(2400,39813,39679,300,1,0.15,1)", FormulaError.NUM);
    }
}
