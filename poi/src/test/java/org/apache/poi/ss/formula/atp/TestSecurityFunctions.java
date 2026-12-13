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
 * Tests for the bond, discounted security and Treasury bill functions. Most of the expected values are the
 * ones of the examples in Microsoft's documentation.
 */
final class TestSecurityFunctions {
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
    void testOddFirstPeriod() {
        // Microsoft's examples
        confirm("ODDFPRICE(DATE(2008,11,11),DATE(2021,3,1),DATE(2008,10,15),DATE(2009,3,1),0.0785,0.0625,100,2,1)",
                113.597717, 1e-06);
        confirm("ODDFYIELD(DATE(2008,11,11),DATE(2021,3,1),DATE(2008,10,15),DATE(2009,3,1),0.0575,84.5,100,2,0)",
                0.077245542, 1e-09);
        // a long first period
        String dates = "(DATE(1990,6,1),DATE(1995,12,31),DATE(1990,1,1),DATE(1990,12,31),";
        confirm("ODDFPRICE" + dates + "10%,5%,100,2)", 123.959071625, 1e-09);
        confirm("ODDFPRICE" + dates + "6%,5%,1000,1,1)", 790.113232219, 1e-09);
        confirm("ODDFPRICE" + dates + "6%,3.5%,1000,1,3)", 855.173129165, 1e-09);
        confirm("ODDFPRICE" + dates + "10%,5%,100,4,0)", 124.051999184, 1e-09);
        confirm("ODDFPRICE" + dates + "6%,5%,1000,2,1)", 787.959637188, 1e-09);
        confirm("ODDFPRICE" + dates + "6%,5%,1000,4,1)", 786.8146179, 1e-09);
        confirm("ODDFPRICE" + dates + "6%,3.5%,1000,4,2)", 853.464549056, 1e-09);
        confirm("ODDFPRICE" + dates + "6%,3.5%,1000,2,3)", 854.11249843, 1e-09);
        // checked in Excel: settlement in the last part of a long first period
        confirm("ODDFPRICE" + dates + "6%,3.5%,1000,1,2)", 825.983477953, 1e-09);
        String october = "(DATE(1990,10,1),DATE(1995,12,31),DATE(1990,1,1),DATE(1990,12,31),";
        confirm("ODDFPRICE" + october + "6%,3.5%,1000,2,0)", 847.1465978, 1e-07);
        confirm("ODDFPRICE" + october + "6%,3.5%,1000,2,2)", 846.948685, 1e-06);
        // checked in Excel: 30/360 without the 31st
        confirm("ODDFPRICE" + dates + "15%,3.5%,1000,1,4)", 900.1232778, 1e-07);
        confirm("ODDFYIELD" + dates + "10%,124,100,2)", 0.04992596833, 1e-10);
        confirm("ODDFYIELD" + dates + "10%,ODDFPRICE" + dates + "10%,5%,100,4,1),100,4,1)", 0.05, 1e-12);
        confirmError("ODDFPRICE(DATE(1990,6,1),DATE(1995,12,31),DATE(1990,6,1),DATE(1990,12,31),0.1,0.05,100,2)",
                FormulaError.NUM);
        confirmError("ODDFPRICE(DATE(1990,6,1),DATE(1990,12,31),DATE(1990,1,1),DATE(1990,12,31),0.1,0.05,100,2)",
                FormulaError.NUM);
        confirmError("ODDFPRICE(DATE(1991,6,1),DATE(1995,12,31),DATE(1990,1,1),DATE(1990,12,31),0.1,0.05,100,2)",
                FormulaError.NUM);
        confirmError("ODDFPRICE" + dates + "-1%,5%,100,2)", FormulaError.NUM);
        confirmError("ODDFPRICE" + dates + "1%,-5%,100,2)", FormulaError.NUM);
        confirmError("ODDFPRICE" + dates + "1%,5%,100,3)", FormulaError.NUM);
        confirmError("ODDFYIELD" + dates + "1%,0,100,2)", FormulaError.NUM);
    }

    @Test
    void testOddLastPeriod() {
        // Microsoft's examples
        confirm("ODDLPRICE(DATE(2008,2,7),DATE(2008,6,15),DATE(2007,10,15),0.0375,0.0405,100,2,0)", 99.87828601, 1e-08);
        confirm("ODDLYIELD(DATE(2008,4,20),DATE(2008,6,15),DATE(2007,12,24),0.0375,99.875,100,2,0)",
                0.0451922356, 1e-10);
        // several coupon periods
        String dates = "(DATE(1990,6,1),DATE(1995,12,31),DATE(1990,1,1),";
        confirm("ODDLPRICE" + dates + "3%,5%,100,2)", 90.991042345, 1e-09);
        confirm("ODDLPRICE" + dates + "2%,1.5%,100,2,1)", 102.510143853, 1e-09);
        confirm("ODDLPRICE" + dates + "2%,1.5%,100,4,2)", 102.509884509, 1e-09);
        confirm("ODDLPRICE" + dates + "3%,5%,1000,2,3)", 794.671729071, 1e-09);
        confirm("ODDLPRICE" + dates + "2%,1.5%,1000,1,4)", 932.992137337, 1e-09);
        confirm("ODDLYIELD" + dates + "2%,103,100,2,1)", 0.01408379719, 1e-10);
        confirm("ODDLYIELD" + dates + "2%,ODDLPRICE" + dates + "2%,1.5%,100,2),100,2)", 0.015, 1e-12);
        confirmError("ODDLPRICE(DATE(1990,1,1),DATE(1995,12,31),DATE(1990,1,1),0.1,0.05,100,2)", FormulaError.NUM);
        confirmError("ODDLPRICE(DATE(1996,1,1),DATE(1995,12,31),DATE(1990,1,1),0.1,0.05,100,2)", FormulaError.NUM);
        confirmError("ODDLYIELD" + dates + "1%,0,100,2)", FormulaError.NUM);
    }

    @Test
    void testAccrint() {
        confirm("ACCRINT(DATE(2008,3,1),DATE(2008,8,31),DATE(2008,5,1),0.1,1000,2,0)", 16.666667, 1e-06);
        confirm("ACCRINT(DATE(2008,3,5),DATE(2008,8,31),DATE(2008,5,1),0.1,1000,2,0,FALSE)", 15.555556, 1e-06);
        confirm("ACCRINT(DATE(2008,4,5),DATE(2008,8,31),DATE(2008,5,1),0.1,1000,2,0,TRUE)", 7.2222222, 1e-06);
        confirm("ACCRINT(DATE(2020,1,1),DATE(2020,7,1),DATE(2020,10,1),0.1,1000,2,0)", 75, 1e-09);
        confirm("ACCRINT(DATE(2020,1,1),DATE(2020,7,1),DATE(2020,10,1),0.1,1000,2,0,FALSE)", 25, 1e-09);
        confirm("ACCRINT(DATE(2020,1,1),DATE(2020,7,1),DATE(2020,10,1),0.1,,2)", 75, 1e-09);
        confirm("ACCRINT(DATE(2020,1,1),DATE(2020,7,1),DATE(2020,10,1),0.1,1000,2,1)", 50 * (1 + 92 / 184.0), 1e-09);
        confirm("ACCRINT(\"1992-12-01\",\"1993-06-01\",\"1993-07-01\",0.055,100,2,0)", 3.208333, 1e-06);
        confirmError("ACCRINT(DATE(2008,5,1),DATE(2008,8,31),DATE(2008,5,1),0.1,1000,2,0)", FormulaError.NUM);
        confirmError("ACCRINT(DATE(2008,3,1),DATE(2008,8,31),DATE(2008,5,1),0,1000,2,0)", FormulaError.NUM);
        confirmError("ACCRINT(DATE(2008,3,1),DATE(2008,8,31),DATE(2008,5,1),0.1,0,2,0)", FormulaError.NUM);
        confirmError("ACCRINT(DATE(2008,3,1),DATE(2008,8,31),DATE(2008,5,1),0.1,1000,3,0)", FormulaError.NUM);
        confirmError("ACCRINT(DATE(2008,3,1),DATE(2008,8,31),DATE(2008,5,1),0.1,1000,2,5)", FormulaError.NUM);
    }

    @Test
    void testAccrintm() {
        confirm("ACCRINTM(39539,39614,0.1,1000,3)", 20.54794521, 1e-08);
        confirm("ACCRINTM(39539,39614,0.1,,3)", 20.54794521, 1e-08);
        confirmError("ACCRINTM(39614,39539,0.1,1000,3)", FormulaError.NUM);
        confirmError("ACCRINTM(39539,39614,-0.1,1000,3)", FormulaError.NUM);
    }

    @Test
    void testCoupons() {
        confirm("COUPDAYBS(DATE(2011,1,25),DATE(2011,11,15),2,1)", 71, 0);
        confirm("COUPDAYS(DATE(2011,1,25),DATE(2011,11,15),2,1)", 181, 0);
        confirm("COUPDAYSNC(DATE(2011,1,25),DATE(2011,11,15),2,1)", 110, 0);
        confirm("COUPNCD(DATE(2011,1,25),DATE(2011,11,15),2,1)", 40678, 0);
        confirm("COUPPCD(DATE(2011,1,25),DATE(2011,11,15),2,1)", 40497, 0);
        confirm("COUPNUM(DATE(2007,1,25),DATE(2008,11,15),2,1)", 4, 0);
        confirmError("COUPNUM(DATE(2011,11,15),DATE(2011,11,15),2)", FormulaError.NUM);
        confirmError("COUPNUM(DATE(2007,1,25),DATE(2008,11,15),3)", FormulaError.NUM);
        confirmError("COUPNUM(DATE(2007,1,25),DATE(2008,11,15),2,-1)", FormulaError.NUM);
        confirmError("COUPNUM(\"abc\",DATE(2008,11,15),2)", FormulaError.VALUE);
        confirmError("COUPPCD(DATE(1900,1,5),DATE(1900,2,15),1)", FormulaError.NUM);
    }

    @Test
    void testCouponDates() {
        // a settlement on a coupon date is in the period that starts then; month ends stay month ends
        confirm("COUPPCD(DATE(2010,11,15),DATE(2011,11,15),2)", 40497, 0);
        confirm("COUPNCD(DATE(2010,11,15),DATE(2011,11,15),2)", 40678, 0);
        confirm("COUPNCD(DATE(2023,1,31),DATE(2024,8,31),2)-DATE(2023,2,28)", 0, 0);
        confirm("COUPNCD(DATE(2024,1,31),DATE(2024,8,31),2)-DATE(2024,2,29)", 0, 0);
        confirm("COUPNCD(DATE(2023,1,31),DATE(2024,8,30),2)-DATE(2023,2,28)", 0, 0);
        confirm("COUPPCD(DATE(2023,7,1),DATE(2025,2,28),2)-DATE(2023,2,28)", 0, 0);
        confirm("COUPNCD(DATE(2023,7,1),DATE(2025,2,28),2)-DATE(2023,8,31)", 0, 0);
        confirm("COUPDAYS(DATE(2011,1,25),DATE(2011,11,15),2)", 180, 0);
        confirm("COUPDAYS(DATE(2011,1,25),DATE(2011,11,15),2,3)", 182.5, 0);
    }

    @Test
    void testPriceAndYield() {
        confirm("PRICE(DATE(2008,2,15),DATE(2017,11,15),0.0575,0.065,100,2,0)", 94.63436162, 1e-08);
        confirm("YIELD(DATE(2008,2,15),DATE(2016,11,15),0.0575,95.04287,100,2,0)", 0.065, 1e-07);
        confirm("PRICE(DATE(1990,6,1),DATE(1995,12,31),2%,1.5%,100,4,1)", 102.671274947, 1e-09);
        confirm("PRICE(DATE(1990,6,1),DATE(1995,12,31),3%,5%,1000,1,3)", 775.822460005, 1e-09);
        confirm("YIELD(DATE(1990,6,1),DATE(1995,12,31),2%,PRICE(DATE(1990,6,1),DATE(1995,12,31),2%,1.5%,100,4,1),100,4,1)", 0.015, 1e-13);
        confirm("YIELD(DATE(2020,1,15),DATE(2022,1,15),0.05,120,100,2)-RATE(4,2.5,-120,100)*2", 0, 1e-12);
        confirm("PRICE(DATE(2020,3,1),DATE(2020,5,15),0.06,0.04,100,2,0)", 103 / (1 + 0.02 * 74 / 180) - 3 * 106 / 180.0, 1e-10);
        confirm("YIELD(DATE(2020,3,1),DATE(2020,5,15),0.06,PRICE(DATE(2020,3,1),DATE(2020,5,15),0.06,0.04,100,2,0),100,2,0)", 0.04, 1e-13);
        confirmError("PRICE(DATE(2017,11,15),DATE(2008,2,15),0.0575,0.065,100,2,0)", FormulaError.NUM);
        confirmError("PRICE(DATE(2008,2,15),DATE(2017,11,15),-0.1,0.065,100,2,0)", FormulaError.NUM);
        confirmError("PRICE(DATE(2008,2,15),DATE(2017,11,15),0.1,-0.065,100,2,0)", FormulaError.NUM);
        confirmError("PRICE(DATE(2008,2,15),DATE(2017,11,15),0.1,0.065,0,2,0)", FormulaError.NUM);
        confirmError("YIELD(DATE(2008,2,15),DATE(2016,11,15),0.0575,0,100,2,0)", FormulaError.NUM);
    }

    @Test
    void testDuration() {
        confirm("DURATION(DATE(2018,7,1),DATE(2048,1,1),0.08,0.09,2,1)", 10.9191452816, 1e-09);
        confirm("MDURATION(DATE(2008,1,1),DATE(2016,1,1),0.08,0.09,2,1)", 5.73566981391884, 1e-09);
        confirm("MDURATION(DATE(2004,5,31),DATE(2004,6,1),0.08,0.09,2,4)", 0.002658161, 1e-09);
        confirmError("DURATION(DATE(2018,7,1),DATE(2048,1,1),-0.08,0.09,2,1)", FormulaError.NUM);
    }

    @Test
    void testDiscounted() {
        confirm("DISC(DATE(2018,7,1),DATE(2048,1,1),97.975,100,1)", 0.000686384, 1e-09);
        confirm("INTRATE(DATE(2008,2,15),DATE(2008,5,15),1000000,1014420,2)", 0.05768, 1e-10);
        confirm("PRICEDISC(DATE(2008,2,16),DATE(2008,3,1),0.0525,100,2)", 99.79583333, 1e-08);
        confirm("RECEIVED(DATE(2008,2,15),DATE(2008,5,15),1000000,0.0575,2)", 1014584.654, 0.001);
        confirm("YIELDDISC(DATE(2008,2,16),DATE(2008,3,1),99.795,100,2)", 0.052822572, 1e-09);
        // checked in Excel
        confirm("INTRATE(DATE(1995,10,5),DATE(2002,6,8),100000,200000,1)", 0.149815422, 5e-10);
        confirmError("DISC(DATE(2048,1,1),DATE(2018,7,1),97.975,100,1)", FormulaError.NUM);
        confirmError("DISC(DATE(2018,7,1),DATE(2048,1,1),0,100,1)", FormulaError.NUM);
        confirmError("DISC(DATE(2020,1,30),DATE(2020,1,31),99,100,0)", FormulaError.NUM);
        confirmError("RECEIVED(DATE(2008,2,15),DATE(2028,5,15),1000000,0.0575,2)", FormulaError.NUM);
    }

    @Test
    void testInterestAtMaturity() {
        confirm("PRICEMAT(DATE(2008,2,15),DATE(2008,4,13),DATE(2007,11,11),0.061,0.061,0)", 99.98449888, 1e-08);
        confirm("YIELDMAT(DATE(2008,3,15),DATE(2008,11,3),DATE(2007,11,8),0.0625,100.0123,0)", 0.060954333691538, 1e-12);
        confirm("PRICEMAT(DATE(1990,6,1),DATE(1995,12,31),DATE(1990,1,1),6%,5%,1)", 103.824693325, 1e-09);
        confirmError("PRICEMAT(DATE(2008,4,13),DATE(2008,2,15),DATE(2007,11,11),0.061,0.061,0)", FormulaError.NUM);
    }

    @Test
    void testTreasuryBills() {
        confirm("TBILLEQ(DATE(2008,3,31),DATE(2008,6,1),0.0914)", 0.094151494, 1e-09);
        confirm("TBILLPRICE(DATE(2008,3,31),DATE(2008,6,1),0.09)", 98.45, 1e-10);
        confirm("TBILLYIELD(DATE(2008,3,31),DATE(2008,6,1),98.45)", 0.091416963, 1e-09);
        // more than half a year: 2 * (sqrt(1 / price) - 1) for exactly a year
        confirm("TBILLEQ(DATE(2023,1,1),DATE(2024,1,1),0.05)", 2 * (Math.sqrt(1 / (1 - 0.05 * 365 / 360)) - 1), 1e-12);
        // checked in Excel
        confirm("TBILLEQ(DATE(1996,1,1),DATE(1996,12,31),5%)", 0.0527071, 5e-8);
        confirmError("TBILLPRICE(DATE(2023,1,1),DATE(2024,1,2),0.05)", FormulaError.NUM);
        confirmError("TBILLEQ(DATE(2008,3,31),DATE(2008,6,1),0)", FormulaError.NUM);
        confirmError("TBILLYIELD(DATE(2008,6,1),DATE(2008,3,31),98)", FormulaError.NUM);
    }
}
