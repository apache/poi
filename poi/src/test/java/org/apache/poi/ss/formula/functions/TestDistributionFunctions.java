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
 * Tests for {@link DistributionFunctions}. The expected values of the tests named after an example are those of
 * Microsoft's documentation.
 */
final class TestDistributionFunctions {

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

    /** to 12 digits */
    private void exact(String formula, double expected) {
        check(formula, expected, Math.abs(expected) * 1e-12);
    }

    private void error(FormulaError error, String... formulas) {
        for (String formula : formulas) {
            assertError(fe, cell, formula, error);
        }
    }

    @Test
    void testExamples() {
        check("BETA.DIST(2,8,10,TRUE,1,3)", 0.6854706, 1e-6);
        check("BETA.DIST(2,8,10,FALSE,1,3)", 1.4837646, 1e-6);
        check("BETADIST(2,8,10,1,3)", 0.6854706, 1e-6);
        check("BETA.INV(0.685470581,8,10,1,3)", 2, 1e-6);
        check("BETAINV(0.685470581,8,10,1,3)", 2, 1e-6);
        check("BINOM.DIST(6,10,0.5,FALSE)", 0.2050781, 1e-6);
        check("BINOM.INV(6,0.5,0.75)", 4, 1e-6);
        check("CRITBINOM(6,0.5,0.75)", 4, 1e-6);
        check("CHISQ.DIST(0.5,1,TRUE)", 0.52049988, 1e-6);
        check("CHISQ.DIST(2,3,FALSE)", 0.20755375, 1e-6);
        check("CHIDIST(18.307,10)", 0.0500006, 1e-6);
        check("CHISQ.INV(0.93,1)", 3.283020286, 1e-6);
        check("CHIINV(0.050001,10)", 18.306973, 1e-6);
        check("CONFIDENCE.NORM(0.05,2.5,50)", 0.692951912, 1e-6);
        check("CONFIDENCE(0.05,2.5,50)", 0.692951912, 1e-6);
        check("CONFIDENCE.T(0.05,1,50)", 0.284196855, 1e-6);
        check("ERF(0.745)", 0.70792892, 1e-6);
        check("ERF(1)", 0.84270079, 1e-6);
        check("ERFC(1)", 0.15729921, 1e-6);
        check("EXPON.DIST(0.2,10,TRUE)", 0.86466472, 1e-6);
        check("EXPONDIST(0.2,10,FALSE)", 1.35335283, 1e-6);
        check("F.DIST(15.20686486,6,4,TRUE)", 0.99, 1e-6);
        check("F.DIST(15.20686486,6,4,FALSE)", 0.0012238, 1e-6);
        check("F.DIST.RT(15.20686486,6,4)", 0.01, 1e-6);
        check("FDIST(15.20686486,6,4)", 0.01, 1e-6);
        check("F.INV(0.01,6,4)", 0.10930991, 1e-6);
        check("FINV(0.01,6,4)", 15.20686486, 1e-6);
        check("FISHER(0.75)", 0.9729551, 1e-6);
        check("FISHERINV(0.972955)", 0.75, 1e-6);
        check("GAMMA(2.5)", 1.329340388, 1e-6);
        check("GAMMA(-3.75)", 0.267866129, 1e-6);
        check("GAMMA.DIST(10.00001131,9,2,FALSE)", 0.032639, 1e-6);
        check("GAMMADIST(10.00001131,9,2,TRUE)", 0.068094, 1e-6);
        check("GAMMA.INV(0.068094,9,2)", 10.0000112, 1e-6);
        check("GAMMALN(4)", 1.7917595, 1e-6);
        check("GAUSS(2)", 0.47724987, 1e-6);
        check("HYPGEOM.DIST(1,4,8,20,TRUE)", 0.4654283, 1e-6);
        check("HYPGEOMDIST(1,4,8,20)", 0.3632611, 1e-6);
        check("LOGNORM.DIST(4,3.5,1.2,TRUE)", 0.0390836, 1e-6);
        check("LOGNORM.DIST(4,3.5,1.2,FALSE)", 0.0176176, 1e-6);
        check("LOGNORMDIST(4,3.5,1.2)", 0.0390836, 1e-6);
        check("LOGINV(0.039084,3.5,1.2)", 4.0000252, 1e-6);
        check("NEGBINOM.DIST(10,5,0.25,TRUE)", 0.3135141, 1e-6);
        check("NEGBINOMDIST(10,5,0.25)", 0.0550487, 1e-6);
        check("PERMUT(100,3)", 970200, 1e-6);
        check("PERMUTATIONA(3,2)", 9, 1e-6);
        check("PHI(0.75)", 0.301137432, 1e-6);
        check("T.INV(0.75,2)", 0.8164966, 1e-6);
        check("T.INV.2T(0.546449,60)", 0.606533, 1e-6);
        check("TINV(0.054645,60)", 1.9599994, 1e-6);
        check("WEIBULL.DIST(105,20,100,TRUE)", 0.929581, 1e-6);
        check("WEIBULL(105,20,100,FALSE)", 0.035589, 1e-6);
        check("BINOM.DIST.RANGE(60,0.75,48)", 0.084, 1e-3);
        check("BINOM.DIST.RANGE(60,0.75,45,50)", 0.524, 1e-3);
    }

    /** the expected values were calculated with mpmath, for https://github.com/Frostbyrne/formula-conformance */
    @Test
    void testPrecision() {
        exact("TDIST(1E-8,4,2)", 0.9999999925);
        exact("T.DIST(1E-8,4,TRUE)", 0.50000000375);
        exact("T.DIST.RT(5,30)", 1.1648342733503898e-05);
        exact("T.INV(1E-10,3)", -2225.7692846830932);
        exact("T.INV(0.999,1)", 318.30883898555015);
        exact("TINV(1E-12,4)", 1565.08351516786);
        exact("T.INV.2T(0.05,10)", 2.228138851986275);
        exact("CHISQ.INV(1E-10,3)", 5.20939762143448e-07);
        exact("CHISQ.INV.RT(1E-10,3)", 49.542155927523666);
        exact("CHIINV(0.93,1)", 0.007716715544951971);
        exact("NORM.S.INV(1E-300)", -37.0470962993612);
        exact("NORMINV(1E-20,0,1)", -9.262340089798407);
        exact("ERF(1E-300)", 1.1283791670955126e-300);
        exact("ERF.PRECISE(1E-10)", 1.1283791670955126e-10);
        exact("ERFC.PRECISE(5)", 1.537459794428035e-12);
        exact("GAMMALN(1E-300)", 690.7755278982137);
        exact("GAMMALN.PRECISE(0.1)", 2.252712651734206);
    }

    /** the expected values are the ones of Excel, which shows 15 digits */
    @Test
    void testGammaLargeArguments() {
        exact("GAMMA(139.5)", 8.14861879182775E237);
        exact("GAMMA(141.5)", 1.59710891165126E242);
        exact("GAMMA(142.5)", 2.25990910998653E244);
        exact("GAMMA(150.5)", 4.66107262709738E261);
        exact("GAMMA(171)", 7.25741561530800E306);
        exact("GAMMA(171.6)", 1.58589690966725E308);
        exact("GAMMA(171.62)", 1.75768267899780E308);
        exact("GAMMA(171.6243)", 1.79698185749571E308);
        error(FormulaError.NUM, "GAMMA(171.6244)", "GAMMA(171.7)", "GAMMA(172)", "GAMMA(1E300)");

        exact("GAMMA(-141.5)", 1.39014115200788E-244);
        exact("GAMMA(-142.5)", -9.75537650531849E-247);
        exact("GAMMA(-145.3)", 1.08271678865157E-252);
        exact("GAMMA(-150.5)", -4.47844765815064E-264);
        exact("GAMMA(-160.5)", -5.25554644700783E-286);
        exact("GAMMA(-165.2)", 3.54655309739070E-296);
        exact("GAMMA(-170.5)", -3.31273952153861E-308);
        exact("GAMMA(-170.99)", -8.48468759891065E-308);
        // too close to zero for Excel, which has no subnormal numbers
        check("GAMMA(-170.6)", 0, 0);
        check("GAMMA(-171.2)", 0, 0);
        check("GAMMA(-171.5)", 0, 0);
        check("GAMMA(-180.5)", 0, 0);
        error(FormulaError.NUM, "GAMMA(-141)", "GAMMA(-171)", "GAMMA(-200)");
    }

    @Test
    void testInverses() {
        for (String p : new String[]{"1E-50", "0.001", "0.3", "0.5", "0.8", "0.9999"}) {
            check("BETA.DIST(BETA.INV(" + p + ",0.3,40),0.3,40,TRUE)/" + p, 1, 1e-10);
            check("CHISQ.DIST(CHISQ.INV(" + p + ",7),7,TRUE)/" + p, 1, 1e-10);
            check("CHISQ.DIST.RT(CHISQ.INV.RT(" + p + ",7),7)/" + p, 1, 1e-10);
            check("F.DIST(F.INV(" + p + ",5,9),5,9,TRUE)/" + p, 1, 1e-10);
            check("F.DIST.RT(F.INV.RT(" + p + ",5,9),5,9)/" + p, 1, 1e-10);
            check("GAMMA.DIST(GAMMA.INV(" + p + ",0.4,3),0.4,3,TRUE)/" + p, 1, 1e-10);
            check("T.DIST(T.INV(" + p + ",12),12,TRUE)/" + p, 1, 1e-10);
            check("T.DIST.2T(T.INV.2T(" + p + ",12),12)/" + p, 1, 1e-10);
            check("NORM.S.DIST(NORM.S.INV(" + p + "),TRUE)/" + p, 1, 1e-9);
        }
    }

    @Test
    void testLimits() {
        check("BETADIST(0,3,4)", 0, 0);
        check("BETADIST(1,3,4)", 1, 0);
        check("BINOMDIST(10,10,1,FALSE)", 1, 0);
        check("BINOMDIST(0,10,0,TRUE)", 1, 0);
        // the cumulative probability of 6 is exactly this
        check("BINOM.INV(10,0.5,0.828125)", 6, 0);
        check("CHIDIST(0,2)", 1, 0);
        check("CHIINV(1,2)", 0, 0);
        check("CHISQ.DIST(0,2,FALSE)", 0.5, 0);
        check("F.INV(0,3,4)", 0, 0);
        check("FDIST(0,4,5)", 1, 0);
        check("GAMMAINV(0,3,4)", 0, 0);
        check("T.INV(0.5,3)", 0, 0);
        check("TINV(1,3)", 0, 0);
        check("PERMUT(2,2)", 2, 0);
        check("PERMUT(170,169)/PERMUT(170,168)", 2, 1e-12);
        // 2.8 is truncated
        check("HYPGEOMDIST(2.8,3,3,6)", 0.45, 1e-12);
    }

    @Test
    void testCheckedInExcel() {
        check("HYPGEOMDIST(0,4,4,6)", 0, 0);
        check("HYPGEOMDIST(0,0,0,0)", 1, 0);
        check("PERMUT(0,0)", 1, 0);
        error(FormulaError.NUM, "BETAINV(0,3,4)", "CRITBINOM(10,0.5,1)", "GAMMADIST(0,0.5,1,FALSE)", "CHIINV(0,2)");
        // not checked, but these follow from the others
        check("HYPGEOM.DIST(0,4,4,6,TRUE)", 0, 0);
        check("HYPGEOMDIST(0,0,3,6)", 1, 1e-15);
    }

    @Test
    void testLargeParameters() {
        check("CHISQ.DIST(10000000000,10000000000,TRUE)", 0.5, 1e-5);
        check("T.INV(0.975,10000000000)", 1.959964, 1e-5);
        check("BINOM.DIST(1000000000,2000000000,0.5,TRUE)", 0.5, 1e-4);
        check("CHISQ.INV(0.5,1000000)", 999999.33, 0.01);
    }

    @Test
    void testErrors() {
        error(FormulaError.NUM,
                "BETADIST(2,3,4)", "BETADIST(0.5,0,4)", "BETADIST(0.5,3,4,1,1)", "BETAINV(0,3,4)",
                "BINOMDIST(11,10,0.5,TRUE)", "BINOMDIST(1,10,1.1,TRUE)", "BINOM.DIST.RANGE(10,0.5,3,2)",
                "CHIDIST(-1,2)", "CHIDIST(1,0.5)", "CHIINV(0,2)", "CHISQ.INV(1,2)", "CONFIDENCE(1,1,1)",
                "CRITBINOM(10,0.5,1)", "EXPONDIST(-1,1,TRUE)", "EXPONDIST(1,0,TRUE)", "FDIST(-1,4,5)",
                "FINV(0,4,5)", "FISHER(1)", "FISHER(-1)", "GAMMA(0)", "GAMMA(-2)", "GAMMA(172)", "GAMMADIST(1,0,1,TRUE)",
                "GAMMADIST(0,0.5,1,FALSE)", "GAMMALN(0)", "HYPGEOMDIST(4,3,3,6)",
                "LOGNORMDIST(0,0,1)", "LOGINV(1,0,1)", "NEGBINOMDIST(1,0,0.5)", "PERMUT(2,3)", "PERMUT(1000,500)",
                "PERMUTATIONA(-1,2)", "TINV(0,3)", "TINV(2,3)", "T.INV(1,3)", "WEIBULL(-1,3,4,TRUE)");
        error(FormulaError.VALUE, "CHIDIST(\"a\",2)", "ERF(1,2,3)", "BINOM.DIST(1,2,0.5)");
        error(FormulaError.DIV0, "CHIDIST(1/0,2)", "CONFIDENCE.T(0.05,1,1)");
    }

    @Test
    void testCells() {
        addRow(wb.getSheetAt(0), 0, 18.307, 10);
        check("CHIDIST(A1,B1)", 0.0500006, 1e-6);
        check("CHISQ.DIST.RT(A1,B1)", 0.0500006, 1e-6);
        // an empty cell is 0
        check("GAUSS(C1)", 0, 0);
    }
}
