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
import static org.apache.poi.ss.util.Utils.assertBoolean;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for engineering functions and others that were missing. Many are the examples of Microsoft's documentation.
 */
final class TestEngineeringFunctions {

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

    private CellValue evaluate(String formula, CellType type) {
        cell.setCellFormula(formula);
        fe.notifyUpdateCell(cell);
        CellValue value = fe.evaluate(cell);
        assertEquals(type, value.getCellType(), () -> formula + " is " + value.formatAsString());
        return value;
    }

    private void text(String formula, String expected) {
        assertEquals(expected, evaluate(formula, CellType.STRING).getStringValue(), formula);
    }

    private void number(String formula, double expected) {
        assertEquals(expected, evaluate(formula, CellType.NUMERIC).getNumberValue(),
                Math.abs(expected) * 1e-13, formula);
    }

    private void error(String formula, FormulaError expected) {
        assertEquals(expected, FormulaError.forInt(evaluate(formula, CellType.ERROR).getErrorValue()), formula);
    }

    @Test
    void testText() {
        assertAll(
            () -> text("BIN2HEX(11111011,4)", "00FB"),
            () -> text("BIN2HEX(1111111111)", "FFFFFFFFFF"),
            () -> text("BIN2HEX(1111111111,2)", "FFFFFFFFFF"),
            () -> text("BIN2OCT(1001,3)", "011"),
            () -> text("BIN2OCT(1111111111)", "7777777777"),
            () -> text("DEC2OCT(58,3)", "072"),
            () -> text("DEC2OCT(-100)", "7777777634"),
            () -> text("DEC2OCT(536870911)", "3777777777"),
            () -> text("HEX2BIN(\"F\",8)", "00001111"),
            () -> text("HEX2BIN(\"b7\")", "10110111"),
            () -> text("HEX2BIN(\"FFFFFFFFFF\")", "1111111111"),
            () -> text("HEX2OCT(\"F\",3)", "017"),
            () -> text("HEX2OCT(\"3B4E\")", "35516"),
            () -> text("HEX2OCT(\"FFFFFFFF00\")", "7777777400"),
            () -> text("OCT2BIN(3,3)", "011"),
            () -> text("OCT2BIN(7777777000)", "1000000000"),
            () -> text("OCT2HEX(100,4)", "0040"),
            () -> text("OCT2HEX(7777777533)", "FFFFFFFF5B"),
            () -> text("BASE(7,2)", "111"),
            () -> text("BASE(100,16)", "64"),
            () -> text("BASE(15,2,10)", "0000001111"),
            () -> text("BASE(9007199254740991,36)", "2GOSA7PA2GV"),
            () -> text("IMSUM(\"3+4i\",\"5-3i\")", "8+i"),
            () -> text("IMSUM(\"3+4j\",1,\"j\")", "4+5j"),
            () -> text("IMSUB(\"13+4i\",\"5+3i\")", "8+i"),
            () -> text("IMPRODUCT(\"3+4i\",\"5-3i\")", "27+11i"),
            () -> text("IMPRODUCT(\"1+2i\",30)", "30+60i"),
            () -> text("IMDIV(\"-238+240i\",\"10+24i\")", "5+12i"),
            () -> text("IMCONJUGATE(\"3+4i\")", "3-4i"),
            () -> text("IMCONJUGATE(\"-j\")", "j"),
            () -> text("IMSUM(\"1E+5-1.5e-3i\",\"i\")", "100000+0.9985i"),
            () -> text("IMSUM(\"2-i\",\"-2+i\")", "0"),
            () -> text("IMEXP(\"1+i\")", "1.46869393991589+2.28735528717884i"),
            () -> text("IMLN(\"3+4i\")", "1.6094379124341+0.927295218001612i"),
            () -> text("IMLOG10(\"3+4i\")", "0.698970004336019+0.402719196273373i"),
            () -> text("IMLOG2(\"3+4i\")", "2.32192809488736+1.33780421245098i"),
            () -> text("IMSQRT(\"1+i\")", "1.09868411346781+0.455089860562227i"),
            () -> text("IMCOS(\"1+i\")", "0.833730025131149-0.988897705762865i"),
            () -> text("IMSIN(\"4+3i\")", "-7.61923172032141-6.548120040911i"),
            () -> text("IMTAN(\"4+3i\")", "0.00490825806749606+1.00070953606723i"),
            () -> text("IMCOT(\"4+3i\")", "0.00490118239430447-0.999266927805902i"),
            () -> text("IMSEC(\"4+3i\")", "-0.065294027857947-0.0752249603027732i"),
            () -> text("IMCOT(1E-9)", "1000000000"),
            () -> text("IMTAN(\"300i\")", "i"),
            () -> text("IMCSC(\"4+3i\")", "-0.0754898329158637+0.0648774713706355i"),
            () -> text("IMSINH(\"4+3i\")", "-27.0168132580039+3.85373803791938i"),
            () -> text("IMCOSH(\"4+3i\")", "-27.0349456030742+3.85115333481178i"),
            () -> text("IMSECH(\"4+3i\")", "-0.0362534969158689-0.00516434460775318i"),
            () -> text("IMCOT(1E-9)", "1000000000"),
            () -> text("IMTAN(\"300i\")", "i"),
            () -> text("IMCSCH(\"4+3i\")", "-0.036275889628626-0.0051744731840194i"));
    }

    @Test
    void testNumbers() {
        assertAll(
            () -> number("DECIMAL(\"FF\",16)", 255),
            () -> number("DECIMAL(111,2)", 7),
            () -> number("DECIMAL(\"zap\",36)", 45745),
            () -> number("ARABIC(\"LVII\")", 57),
            () -> number("ARABIC(\"mcmxii\")", 1912),
            () -> number("ARABIC(\"-IV\")", -4),
            () -> number("ARABIC(\"\")", 0),
            () -> number("BITAND(13,25)", 9),
            () -> number("BITOR(23,10)", 31),
            () -> number("BITXOR(5,3)", 6),
            () -> number("BITLSHIFT(4,2)", 16),
            () -> number("BITLSHIFT(13,-2)", 3),
            () -> number("BITRSHIFT(13,2)", 3),
            () -> number("BITRSHIFT(13,-2)", 52),
            () -> number("BITLSHIFT(1,47)", 140737488355328.0),
            () -> number("IMABS(\"5+12i\")", 13),
            () -> number("IMARGUMENT(\"3+4i\")", 0.927295218001612),
            () -> number("IMARGUMENT(\"-1\")", 3.14159265358979),
            () -> number("BESSELI(1.5,1)", 0.981666428577908),
            () -> number("BESSELI(-1.5,1)", -0.981666428577908),
            () -> number("BESSELI(0,0)", 1),
            () -> number("BESSELI(0,3)", 0),
            () -> number("BESSELI(10,2)", 2281.51896772600),
            () -> number("BESSELK(1.5,1)", 0.277387800456844),
            () -> number("BESSELK(0.1,0)", 2.427069024702017),
            () -> number("BESSELK(2,3)", 0.647385390948634),
            () -> number("BESSELY(2.5,1)", 0.145918137966786),
            () -> number("BESSELY(0.1,0)", -1.53423865135037),
            () -> number("BESSELY(2,3)", -1.12778377684043),
            () -> number("BESSELY(30,0)", -0.117295731686664),
            () -> number("BESSELY(30,1)", 0.0844255706617472),
            () -> number("CONVERT(1,\"lbm\",\"kg\")", 0.45359237),
            () -> number("CONVERT(68,\"F\",\"C\")", 20),
            () -> number("CONVERT(0,\"C\",\"K\")", 273.15),
            () -> number("CONVERT(212,\"F\",\"Rank\")", 671.67),
            () -> number("CONVERT(1,\"kK\",\"K\")", 1000),
            () -> number("CONVERT(CONVERT(100,\"ft\",\"m\"),\"ft\",\"m\")", 9.290304),
            () -> number("CONVERT(1,\"km2\",\"m^2\")", 1000000),
            () -> number("CONVERT(1,\"m3\",\"l\")", 1000),
            () -> number("CONVERT(1,\"kibyte\",\"bit\")", 8192),
            () -> number("CONVERT(1,\"kbyte\",\"bit\")", 8000),
            () -> number("CONVERT(1,\"gal\",\"l\")", 3.785411784),
            () -> number("CONVERT(1,\"mi\",\"km\")", 1.609344),
            () -> number("CONVERT(1,\"hr\",\"mn\")", 60),
            () -> number("CONVERT(1,\"HP\",\"W\")", 745.69987158227),
            () -> number("CONVERT(1,\"dam\",\"m\")", 10),
            () -> number("CONVERT(1,\"sg\",\"g\")", 14593.9029372064),
            () -> number("CONVERT(1,\"pc\",\"ly\")", 3.26156377716743),
            () -> number("CONVERT(1,\"us_acre\",\"m2\")", 4046.87260987425),
            () -> number("CONVERT(36,\"km/hr\",\"m/s\")", 10),
            () -> number("GESTEP(5,4)", 1),
            () -> number("GESTEP(-4,-5)", 1),
            () -> number("GESTEP(-1)", 0),
            () -> number("MULTINOMIAL(2,3,4)", 1260),
            () -> number("MULTINOMIAL({2,3},4)", 1260),
            // Excel has results up to a sum of 170 (rounded, as these are the 6 digits that Excel shows by default)
            () -> number("MULTINOMIAL(170)", 1),
            () -> number("MULTINOMIAL(170.9)", 1),
            () -> number("ROUND(MULTINOMIAL(85,85)/1E44,0)", 914484),
            () -> number("ROUND(MULTINOMIAL(100,70)/1E43,0)", 649192),
            () -> number("ROUND(MULTINOMIAL(100.9,70.9)/1E43,0)", 649192),
            () -> number("ROUND(MULTINOMIAL(60,60,50)/1E73,0)", 344633),
            () -> number("MULTINOMIAL(0,0)", 1),
            () -> number("SERIESSUM(2,1,2,{1,2,3})", 114),
            () -> number("SERIESSUM(PI()/4,0,2,{1,-0.5,0.0416666666666667,-0.00138888888888889})", 0.707103214822846),
            () -> number("COMBINA(4,3)", 20),
            () -> number("COMBINA(10,3)", 220),
            () -> number("COMBINA(2,3)", 4),
            // the values of Excel, which shows 15 digits
            () -> number("COMBINA(516,514)/1.42982068649890E308", 1),
            () -> number("COMBINA(515,515)/1.42982068649890E308", 1),
            () -> number("ROUND(COMBINA(1E9,3)/1E21,0)", 166667),
            () -> number("ROUND(COMBINA(2147483645,2)/1E13,0)", 230584),
            () -> number("COMBINA(2147483646,1)", 2147483646.0),
            () -> number("COMBINA(2147483647,0)", 1),
            () -> number("COMBINA(1,2147483646)", 1),
            () -> number("ACOT(2)", 0.463647609000806),
            () -> number("ACOT(-2)", 2.67794504458899),
            () -> number("ACOTH(6)", 0.168236118310606),
            () -> number("ACOTH(-6)", -0.168236118310606),
            () -> number("COT(30)", -0.156119952161659),
            () -> number("COTH(2)", 1.03731472072755),
            () -> number("COTH(1000)", 1),
            () -> number("CSC(15)", 1.53778056154085),
            () -> number("CSCH(1.5)", 0.469642440595225),
            () -> number("SEC(45)", 1.90359440740442),
            () -> number("SECH(45)", 5.72503716109879E-20),
            () -> number("SUM(MUNIT(3))", 3),
            () -> number("INDEX(MUNIT(3),2,2)", 1),
            () -> number("INDEX(MUNIT(3),3,1)", 0),
            () -> number("SUM(MODE.MULT({3,1,3,2,1,5}))", 4),
            () -> number("INDEX(MODE.MULT({3,1,3,2,1,5}),2)", 1),
            () -> number("N(7)", 7),
            () -> number("N(TRUE)", 1),
            () -> number("N(\"7\")", 0),
            () -> number("TYPE(5)", 1),
            () -> number("TYPE(\"a\")", 2),
            () -> number("TYPE(TRUE)", 4),
            () -> number("TYPE(NA())", 16),
            () -> number("TYPE({1,2})", 64));
    }

    @Test
    void testErrors() {
        assertAll(
            () -> error("BIN2HEX(2)", FormulaError.NUM),
            () -> error("BIN2HEX(11111111111)", FormulaError.NUM),
            () -> error("BIN2HEX(1111,0)", FormulaError.NUM),
            () -> error("BIN2HEX(11111,1)", FormulaError.NUM),
            () -> error("BIN2HEX(1,11)", FormulaError.NUM),
            () -> error("BIN2HEX(TRUE)", FormulaError.VALUE),
            () -> error("HEX2BIN(\"200\")", FormulaError.NUM),
            () -> error("HEX2BIN(\"FFFFFFFDFF\")", FormulaError.NUM),
            () -> error("HEX2OCT(\"20000000\")", FormulaError.NUM),
            () -> error("DEC2OCT(536870912)", FormulaError.NUM),
            () -> error("DEC2OCT(\"x\")", FormulaError.VALUE),
            () -> error("OCT2HEX(\"8\")", FormulaError.NUM),
            () -> error("BASE(-1,2)", FormulaError.NUM),
            () -> error("BASE(1,1)", FormulaError.NUM),
            () -> error("BASE(1,37)", FormulaError.NUM),
            () -> error("BASE(1,2,256)", FormulaError.NUM),
            () -> error("DECIMAL(\"2\",2)", FormulaError.NUM),
            () -> error("DECIMAL(\"1\",1)", FormulaError.NUM),
            () -> error("ARABIC(\"ABC\")", FormulaError.VALUE),
            () -> error("BITAND(-1,1)", FormulaError.NUM),
            () -> error("BITAND(1.5,1)", FormulaError.NUM),
            () -> error("BITAND(281474976710656,1)", FormulaError.NUM),
            () -> error("BITLSHIFT(1,48)", FormulaError.NUM),
            () -> error("BITLSHIFT(1,54)", FormulaError.NUM),
            () -> error("IMSUM(\"3+4I\")", FormulaError.NUM),
            () -> error("IMSUM(\"3 + 4i\")", FormulaError.NUM),
            () -> error("IMSUM(\"\")", FormulaError.NUM),
            () -> error("IMSUM(TRUE)", FormulaError.VALUE),
            () -> error("IMSUM(\"i\",\"j\")", FormulaError.VALUE),
            () -> error("IMDIV(\"i\",0)", FormulaError.NUM),
            () -> error("IMLN(0)", FormulaError.NUM),
            () -> error("IMCSC(0)", FormulaError.NUM),
            () -> error("IMPOWER(0,0)", FormulaError.NUM),
            () -> error("IMARGUMENT(0)", FormulaError.DIV0),
            () -> error("IMABS(NA())", FormulaError.NA),
            () -> error("BESSELK(0,1)", FormulaError.NUM),
            () -> error("BESSELY(-1,1)", FormulaError.NUM),
            () -> error("BESSELI(1,-1)", FormulaError.NUM),
            () -> error("BESSELY(0.001,2147483647)", FormulaError.NUM),
            () -> error("BESSELI(\"x\",1)", FormulaError.VALUE),
            () -> error("CONVERT(2.5,\"ft\",\"sec\")", FormulaError.NA),
            () -> error("CONVERT(1,\"M\",\"m\")", FormulaError.NA),
            () -> error("CONVERT(1,\"kft\",\"m\")", FormulaError.NA),
            () -> error("CONVERT(1,\"ki\",\"m\")", FormulaError.NA),
            () -> error("CONVERT(1,\"kim\",\"m\")", FormulaError.NA),
            () -> error("CONVERT(\"x\",\"ft\",\"m\")", FormulaError.VALUE),
            () -> error("GESTEP(\"x\")", FormulaError.VALUE),
            () -> error("GESTEP(TRUE)", FormulaError.VALUE),
            () -> error("MULTINOMIAL(1,-1)", FormulaError.NUM),
            () -> error("MULTINOMIAL(1000,1000,1000)", FormulaError.NUM),
            // Excel: the sum is more than 170
            () -> error("MULTINOMIAL(171)", FormulaError.NUM),
            () -> error("MULTINOMIAL(171,0)", FormulaError.NUM),
            () -> error("MULTINOMIAL(170,1)", FormulaError.NUM),
            () -> error("MULTINOMIAL(86,85)", FormulaError.NUM),
            () -> error("MULTINOMIAL(100,71)", FormulaError.NUM),
            () -> error("MULTINOMIAL(100,100,100)", FormulaError.NUM),
            () -> error("MULTINOMIAL(514,515)", FormulaError.NUM),
            () -> error("MULTINOMIAL(1000000000000,1)", FormulaError.NUM),
            () -> error("COMBINA(516,515)", FormulaError.NUM),
            // Excel: n + k - 1 is 2147483647
            () -> error("COMBINA(2147483646,2)", FormulaError.NUM),
            () -> error("COMBINA(2147483647,1)", FormulaError.NUM),
            () -> error("COMBINA(1,2147483647)", FormulaError.NUM),
            () -> error("COMBINA(2,2147483646)", FormulaError.NUM),
            () -> error("COMBINA(-1,2)", FormulaError.NUM),
            () -> error("COMBINA(0,2)", FormulaError.NUM),
            () -> error("COMBINA(2147483647,2147483647)", FormulaError.NUM),
            () -> error("COT(0)", FormulaError.DIV0),
            () -> error("CSC(0)", FormulaError.DIV0),
            () -> error("COTH(0)", FormulaError.DIV0),
            () -> error("CSCH(0)", FormulaError.DIV0),
            () -> error("ACOTH(1)", FormulaError.NUM),
            () -> error("ACOTH(0.5)", FormulaError.NUM),
            () -> error("SEC(134217728)", FormulaError.NUM),
            () -> error("MUNIT(0)", FormulaError.VALUE),
            () -> error("MUNIT(1000000)", FormulaError.VALUE),
            () -> error("MODE.MULT(1,2,3)", FormulaError.NA),
            () -> error("N(NA())", FormulaError.NA),
            () -> error("XOR(\"x\")", FormulaError.VALUE));
    }

    @Test
    void testCheckedInExcel() {
        assertAll(
            () -> number("CONVERT(1,\"u\",\"g\")", 1.660538782e-24),
            () -> number("CONVERT(1,\"eV\",\"J\")", 1.602176487e-19),
            () -> number("CONVERT(1,\"ell\",\"in\")", 45),
            () -> error("CONVERT(1,\"kha\",\"ha\")", FormulaError.NA),
            () -> error("CONVERT(1,\"kyr\",\"yr\")", FormulaError.NA),
            () -> number("IMREAL(\"3+4i\")", 3),
            () -> number("IMAGINARY(\"3+4i\")", 4),
            () -> number("ARABIC(\"IIX\")", 8),
            () -> number("BITLSHIFT(4,1.5)", 8),
            () -> text("BIN2HEX(1,)", "1"),
            () -> error("SERIESSUM(0,0,1,{1,2})", FormulaError.NUM),
            () -> number("COMBINA(0,0)", 1),
            () -> number("DECIMAL(\"0xFF\",16)", 255),
            () -> error("BESSELY(1,1000000)", FormulaError.NUM),
            () -> number("TYPE({1})", 64),
            () -> number("TYPE(A1:A1)", 1));
    }

    @Test
    void testImPower() {
        // Excel also shows the rounding error
        text("IMPOWER(\"2+3i\",3)", "-46+9.00000000000001i");
    }

    @Test
    void testRanges() {
        addRow(sheet, 0, 89, "1+i", true);
        addRow(sheet, 1, 94, null, false);
        addRow(sheet, 2, 94, "2", "x");
        addRow(sheet, 3, 101, "3-2i", true);
        assertAll(
            () -> number("RANK.AVG(94,A1:A4)", 2.5),
            () -> number("RANK.AVG(94,A1:A4,1)", 2.5),
            () -> number("RANK.AVG(101,A1:A4,5)", 4),
            () -> number("RANK.EQ(94,A1:A4)", 2),
            () -> error("RANK.AVG(95,A1:A4)", FormulaError.NA),
            () -> error("RANK(95,A1:A4)", FormulaError.NA),
            () -> text("IMSUM(B1:B4)", "6-i"),
            () -> text("IMPRODUCT(B1:B4)", "10+2i"),
            () -> number("IMABS(B2)", 0),
            () -> number("N(A1:A4)", 89),
            () -> number("N(C3)", 0),
            () -> number("N(B2)", 0),
            () -> number("TYPE(A1:A4)", 64),
            () -> number("TYPE(B1)", 2),
            () -> number("TYPE(B2)", 1),
            () -> number("TYPE(C1)", 4),
            () -> number("MODE.MULT(A1:A4)", 94),
            () -> error("SERIESSUM(2,0,1,A1:C1)", FormulaError.VALUE),
            () -> error("MULTINOMIAL(C1:C2)", FormulaError.VALUE));
    }

    @Test
    void testXor() {
        addRow(sheet, 0, true, true, true, "x");
        assertBoolean(fe, cell, "XOR(3>0,2<9)", false);
        assertBoolean(fe, cell, "XOR(3>12,4<6)", true);
        assertBoolean(fe, cell, "XOR(A1:C1)", true);
        assertBoolean(fe, cell, "XOR(A1:D1,TRUE)", false);
    }

    @Test
    void testBesselAccuracy() {
        // the series and the asymptotic series agree where one takes over from the other
        assertEquals(BesselFunctions.besselY(Math.nextDown(25.0), 0), BesselFunctions.besselY(25, 0), 1e-13);
        assertEquals(BesselFunctions.besselY(Math.nextDown(25.0), 1), BesselFunctions.besselY(25, 1), 1e-13);
        for (double x : new double[]{0.001, 0.5, 2, 10, 24, 40, 300}) {
            // these products are known
            double wronskian = x * (BesselFunctions.besselI(x, 2) * BesselFunctions.besselK(x, 3)
                    + BesselFunctions.besselI(x, 3) * BesselFunctions.besselK(x, 2));
            assertEquals(1, wronskian, 1e-12, "I and K of " + x);
            if (x <= 40) {
                wronskian = x * Math.PI / 2 * (
                        org.apache.commons.math3.special.BesselJ.value(1, x) * BesselFunctions.besselY(x, 0)
                        - org.apache.commons.math3.special.BesselJ.value(0, x) * BesselFunctions.besselY(x, 1));
                assertEquals(1, wronskian, 1e-11, "J and Y of " + x);
            }
        }
    }
}
