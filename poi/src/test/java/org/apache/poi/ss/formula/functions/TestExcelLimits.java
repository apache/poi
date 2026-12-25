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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

/**
 * The results of functions at the limits of their arguments. Each expected result was read from Excel for the web
 * (December 2026) to the 15 digits that Excel has, and is the only reference: where Excel is not exact, neither is
 * the expected result.
 */
final class TestExcelLimits {

    /** a formula and the result of Excel */
    private static final String[][] CASES = {
        // ACOT
        {"ACOT(1E300)", "1e-300"},
        {"ACOT(1E10)", "1e-10"},
        {"ACOT(1E15)", "1e-15"},
        {"ACOT(2)", "0.463647609000806"},
        {"ACOT(0.5)", "1.10714871779409"},
        {"ACOT(1E-10)", "1.5707963266949"},
        {"ACOT(123456789)", "8.10000007371e-09"},
        // BESSELJ
        {"BESSELJ(1,1E8)", "#NUM!"},
        {"BESSELJ(1,16777215)", "#NUM!"},
        {"BESSELJ(1,16777216)", "#NUM!"},
        {"BESSELJ(1,134217727)", "#NUM!"},
        {"BESSELJ(1,134217728)", "#NUM!"},
        {"BESSELJ(1,2^30)", "#NUM!"},
        {"BESSELJ(1,10000001)", "#NUM!"},
        {"BESSELJ(1,1.2E7)", "#NUM!"},
        {"BESSELJ(1,1.5E7)", "#NUM!"},
        {"BESSELJ(1,1.6E7)", "#NUM!"},
        {"BESSELJ(1,2E6)", "0"},
        {"BESSELJ(1E4,2E6)", "0"},
        {"BESSELJ(1,1E9)", "#NUM!"},
        // BETA.DIST
        {"BETA.DIST(0,1,1,FALSE)", "#NUM!"},
        {"BETA.DIST(1,1,1,FALSE)", "#NUM!"},
        {"BETA.DIST(0,1,2,FALSE)", "#NUM!"},
        {"BETA.DIST(1,2,1,FALSE)", "#NUM!"},
        {"BETA.DIST(0,2,1,FALSE)", "0"},
        {"BETA.DIST(0,0.5,1,FALSE)", "#NUM!"},
        {"BETA.DIST(1,1,0.5,FALSE)", "#NUM!"},
        {"BETA.DIST(1,1,2,FALSE)", "0"},
        {"BETA.DIST(3,1,1,FALSE,2,4)", "0.5"},
        // BETA.INV
        {"BETA.INV(1,2,3)", "#NUM!"},
        {"BETA.INV(1,1,1)", "#NUM!"},
        {"BETA.INV(1,2,3,2,4)", "#NUM!"},
        // BETAINV
        {"BETAINV(1,2,3)", "#NUM!"},
        // BINOM.DIST
        {"BINOM.DIST(1,2147483647,1E-9,FALSE)", "#NUM!"},
        // BINOM.DIST.RANGE
        {"BINOM.DIST.RANGE(2147483647,1E-9,1,2)", "#NUM!"},
        {"BINOM.DIST.RANGE(10,0.5,-0.5,2)", "#NUM!"},
        {"BINOM.DIST.RANGE(-0.5,0.5,0,0)", "#NUM!"},
        // BINOM.INV
        {"BINOM.INV(2147483647,1E-9,0.5)", "#NUM!"},
        {"BINOM.INV(10,0,0.5)", "#NUM!"},
        {"BINOM.INV(10,1,0.5)", "#NUM!"},
        {"BINOM.INV(-0.5,0.5,0.5)", "#NUM!"},
        // BINOMDIST
        {"BINOMDIST(1,2147483647,1E-9,FALSE)", "#NUM!"},
        {"BINOMDIST(-0.5,10,0.5,FALSE)", "#NUM!"},
        {"BINOMDIST(0,-0.5,0.5,FALSE)", "#NUM!"},
        // BITLSHIFT
        {"BITLSHIFT(1,53)", "0"},
        {"BITLSHIFT(1,49)", "0"},
        {"BITLSHIFT(1,52)", "0"},
        {"BITLSHIFT(3,52)", "0"},
        {"BITLSHIFT(3,53)", "0"},
        {"BITLSHIFT(2^47,53)", "0"},
        {"BITLSHIFT(1,50)", "0"},
        {"BITLSHIFT(3,49)", "0"},
        {"BITLSHIFT(2^48-1,49)", "0"},
        {"BITLSHIFT(0,50)", "0"},
        {"BITLSHIFT(5,48)", "#NUM!"},
        // BITRSHIFT
        {"BITRSHIFT(1,-49)", "0"},
        {"BITRSHIFT(1,-52)", "0"},
        {"BITRSHIFT(1,-53)", "0"},
        {"BITRSHIFT(2^47,-53)", "0"},
        {"BITRSHIFT(2^47,-49)", "0"},
        // CHISQ.DIST
        {"CHISQ.DIST(0,3,FALSE)", "0"},
        // CONFIDENCE
        {"CONFIDENCE(0.05,1,1E300)", "1.95996398454005e-150"},
        {"CONFIDENCE(0.05,1,2147483648)", "4.22944282333276e-05"},
        {"CONFIDENCE(0.05,1,1E10)", "1.95996398454005e-05"},
        {"CONFIDENCE(0.05,1,1E15)", "6.19795032304561e-08"},
        // CONFIDENCE.NORM
        {"CONFIDENCE.NORM(0.05,1,1E300)", "1.95996398454005e-150"},
        {"CONFIDENCE.NORM(0.05,1,1E10)", "1.95996398454005e-05"},
        // CONFIDENCE.T
        {"CONFIDENCE.T(0.05,1,1.5)", "#DIV/0!"},
        {"CONFIDENCE.T(0.05,1,0.5)", "#NUM!"},
        {"CONFIDENCE.T(0.05,1,2.9)", "8.98464353209376"},
        // COS
        {"COS(134217728)", "#NUM!"},
        {"COS(1E10)", "#NUM!"},
        {"COS(1E300)", "#NUM!"},
        {"COS(-134217728)", "#NUM!"},
        // CRITBINOM
        {"CRITBINOM(2147483647,1E-9,0.5)", "#NUM!"},
        {"CRITBINOM(10,0,0.5)", "#NUM!"},
        {"CRITBINOM(10,1,0.5)", "#NUM!"},
        {"CRITBINOM(-0.5,0.5,0.5)", "#NUM!"},
        // DECIMAL
        {"DECIMAL(\" 11\",2)", "3"},
        {"DECIMAL(\"  \",2)", "0"},
        {"DECIMAL(\" ff\",16)", "255"},
        {"DECIMAL(\" 0xff\",16)", "255"},
        {"DECIMAL(\"ff \",16)", "#NUM!"},
        {"DECIMAL(\"f f\",16)", "#NUM!"},
        // FACT
        {"FACT(-0.5)", "#NUM!"},
        {"FACT(-0.1)", "#NUM!"},
        {"FACT(-0.9)", "#NUM!"},
        {"FACT(-1E-300)", "#NUM!"},
        // FACTDOUBLE
        {"FACTDOUBLE(-1)", "1"},
        {"FACTDOUBLE(-0.9)", "1"},
        // GAMMA.DIST
        {"GAMMA.DIST(0,1,1,FALSE)", "#NUM!"},
        {"GAMMA.DIST(0,1,2,FALSE)", "#NUM!"},
        // GAMMADIST
        {"GAMMADIST(0,1,1,FALSE)", "#NUM!"},
        // GCD
        {"GCD(2^53-1,3)", "1"},
        {"GCD(1E16,4)", "#NUM!"},
        // HYPGEOM.DIST
        {"HYPGEOM.DIST(1,10,1E9,2147483647,TRUE)", "#NUM!"},
        {"HYPGEOM.DIST(5,5,5,5,TRUE)", "1"},
        {"HYPGEOM.DIST(5,5,5,5,FALSE)", "1"},
        // HYPGEOMDIST
        {"HYPGEOMDIST(1,10,1E9,2147483647)", "#NUM!"},
        {"HYPGEOMDIST(5,5,5,5)", "1"},
        {"HYPGEOMDIST(0,5,0,5)", "1"},
        {"HYPGEOMDIST(-0.5,5,5,10)", "#NUM!"},
        {"HYPGEOMDIST(0,-0.5,5,10)", "#NUM!"},
        {"HYPGEOMDIST(0,5,-0.5,10)", "#NUM!"},
        {"HYPGEOMDIST(0,0,0,-0.5)", "#NUM!"},
        // LCM
        {"LCM(1E20,3)", "#NUM!"},
        {"LCM(1E300)", "#NUM!"},
        {"LCM(2^53)", "9007199254740990.0"},
        {"LCM(2^53+2)", "#NUM!"},
        {"LCM(2^53,1)", "9007199254740990.0"},
        {"LCM(2^53+2,1)", "#NUM!"},
        {"LCM(2^53-1,2)", "#NUM!"},
        {"LCM(2^52,2)", "4503599627370500.0"},
        {"LCM(1E15,11)", "#NUM!"},
        {"LCM(1E16,1)", "#NUM!"},
        {"LCM(3E9,3E9+1)", "#NUM!"},
        {"LCM(94906267,94906266)", "#NUM!"},
        {"LCM(1E300,2)", "#NUM!"},
        // LOG
        {"LOG(8,1)", "#DIV/0!"},
        {"LOG(8,0)", "#NUM!"},
        {"LOG(1,1)", "#DIV/0!"},
        {"LOG(0.5,1)", "#DIV/0!"},
        {"LOG(1,0)", "#NUM!"},
        {"LOG(8,-2)", "#NUM!"},
        {"LOG(1,0.5)", "0"},
        // MOD
        {"MOD(1E15,3)", "#NUM!"},
        {"MOD(1E16,3)", "#NUM!"},
        {"MOD(1E20,3)", "#NUM!"},
        {"MOD(1E300,3)", "#NUM!"},
        {"MOD(2^50,3)", "#NUM!"},
        {"MOD(2^53,3)", "#NUM!"},
        {"MOD(2^54,3)", "#NUM!"},
        {"MOD(1E15,0.3)", "#NUM!"},
        {"MOD(-1E20,3)", "#NUM!"},
        {"MOD(2^49,1)", "#NUM!"},
        {"MOD(2^50-1,1)", "#NUM!"},
        {"MOD(2^50,1)", "#NUM!"},
        {"MOD(1125900000000,1)", "#NUM!"},
        {"MOD(1125900000001,1)", "#NUM!"},
        {"MOD(1.2E12,1)", "#NUM!"},
        {"MOD(1.5E12,1)", "#NUM!"},
        {"MOD(2E12,1)", "#NUM!"},
        {"MOD(1E13,1)", "#NUM!"},
        {"MOD(1E14,1)", "#NUM!"},
        {"MOD(3377700000000,3)", "#NUM!"},
        {"MOD(-2E12,1)", "#NUM!"},
        {"MOD(2E12,-1)", "#NUM!"},
        {"MOD(1E13,7)", "#NUM!"},
        {"MOD(562950000000,0.5)", "#NUM!"},
        {"MOD(-1125899999999.5,1)", "0.5"},
        {"MOD(5.5,-2)", "-0.5"},
        // NEGBINOM.DIST
        {"NEGBINOM.DIST(1E10,1,1E-10,TRUE)", "0.63212055888374"},
        {"NEGBINOM.DIST(10,5,0,TRUE)", "#NUM!"},
        {"NEGBINOM.DIST(10,5,1,TRUE)", "#NUM!"},
        {"NEGBINOM.DIST(10,5,1,FALSE)", "#NUM!"},
        {"NEGBINOM.DIST(0,5,1,TRUE)", "#NUM!"},
        {"NEGBINOM.DIST(3E9,5E9,0.6,TRUE)", "0"},
        {"NEGBINOM.DIST(1E15,1,1E-15,TRUE)", "0.632120558828558"},
        // NEGBINOMDIST
        {"NEGBINOMDIST(2147483647,1,1E-9)", "1.16777642008236e-10"},
        {"NEGBINOMDIST(1,2147483647,0.999999999)", "0.250778084686422"},
        {"NEGBINOMDIST(1E10,1,1E-10)", "3.67879441153048e-11"},
        {"NEGBINOMDIST(1,1E10,0.9999999999)", "0.367879441153047"},
        {"NEGBINOMDIST(10,5,0)", "#NUM!"},
        {"NEGBINOMDIST(10,5,1)", "#NUM!"},
        {"NEGBINOMDIST(0,1,1)", "#NUM!"},
        {"NEGBINOMDIST(0,1,0)", "#NUM!"},
        {"NEGBINOMDIST(1E15,1,1E-15)", "3.67879441171441e-16"},
        {"NEGBINOMDIST(1E300,1,0.5)", "0"},
        {"NEGBINOMDIST(1,1E15,0.999999999999999)", "0.367879323599825"},
        {"NEGBINOMDIST(2147483647,2147483647,0.5)", "6.08737610582117e-06"},
        {"NEGBINOMDIST(2147483648,2147483648,0.5)", "6.08737610440384e-06"},
        {"NEGBINOMDIST(-0.5,5,0.5)", "#NUM!"},
        {"NEGBINOMDIST(1,2^53,0.9)", "0"},
        {"NEGBINOMDIST(1,1E15,0.5)", "0"},
        {"NEGBINOMDIST(1,1E10,0.5)", "0"},
        {"NEGBINOMDIST(1,5000,0.5)", "0"},
        {"NEGBINOMDIST(1E100,1,0.5)", "0"},
        {"NEGBINOMDIST(1E100,1E100,0.5)", "2.8209479177388e-51"},
        {"NEGBINOMDIST(1E20,1E20,0.5)", "2.82094791773879e-11"},
        {"NEGBINOMDIST(1E15,1E15,0.5)", "8.92062058076387e-09"},
        {"NEGBINOMDIST(3E9,5E9,0.6)", "0"},
        {"NEGBINOMDIST(5E9,3E9,0.4)", "0"},
        {"NEGBINOMDIST(1E12,7,1E-11)", "6.30554580016227e-13"},
        // PERMUT
        {"PERMUT(2147483647,1)", "#NUM!"},
        {"PERMUT(2147483648,1)", "#NUM!"},
        {"PERMUT(2147483647,0)", "#NUM!"},
        {"PERMUT(1E10,1)", "#NUM!"},
        {"PERMUT(1E15,2)", "#NUM!"},
        {"PERMUT(1E300,1)", "#NUM!"},
        {"PERMUT(-0.5,0)", "#NUM!"},
        {"PERMUT(5,-0.5)", "#NUM!"},
        {"PERMUT(-0.9,-0.9)", "#NUM!"},
        {"PERMUT(5.9,-0.9)", "#NUM!"},
        // PERMUTATIONA
        {"PERMUTATIONA(2147483647,1)", "#NUM!"},
        {"PERMUTATIONA(2147483648,1)", "#NUM!"},
        {"PERMUTATIONA(1,2147483647)", "#NUM!"},
        {"PERMUTATIONA(1,2147483648)", "#NUM!"},
        {"PERMUTATIONA(1E15,2)", "#NUM!"},
        {"PERMUTATIONA(1E300,1)", "#NUM!"},
        {"PERMUTATIONA(-0.5,1)", "#NUM!"},
        {"PERMUTATIONA(2,2147483646)", "#NUM!"},
        {"PERMUTATIONA(1,2147483646.5)", "1"},
        // POISSON
        {"POISSON(1E15,1E15,FALSE)", "1.26156626101008e-08"},
        {"POISSON(1E300,1,FALSE)", "0"},
        {"POISSON(1E10,1E10,FALSE)", "3.98942280398108e-06"},
        {"POISSON(1E16,1E16,FALSE)", "3.98942280401433e-09"},
        {"POISSON(1E20,1E20,FALSE)", "3.98942280401433e-11"},
        {"POISSON(1E300,1E300,FALSE)", "3.98942280401433e-151"},
        {"POISSON(2147483648,2147483648,FALSE)", "8.60884984628087e-06"},
        {"POISSON(2147483647,2147483647,FALSE)", "8.60884984828527e-06"},
        {"POISSON(-0.5,1,FALSE)", "#NUM!"},
        {"POISSON(-0.5,1,TRUE)", "#NUM!"},
        {"POISSON(3E9,3E9,FALSE)", "7.28365620374487e-06"},
        {"POISSON(3E9,3000100000,FALSE)", "1.37575590803626e-06"},
        {"POISSON(3E9,4E9,FALSE)", "0"},
        {"POISSON(2147483647,2147483600,FALSE)", "8.60884542055781e-06"},
        {"POISSON(2147483646,2147483646,FALSE)", "8.60884985028967e-06"},
        {"POISSON(1E18,1E18,FALSE)", "3.98942280401433e-10"},
        {"POISSON(3E9,0,FALSE)", "0"},
        {"POISSON(3E9,1E-300,FALSE)", "0"},
        // POWER
        {"POWER(-8,1/3)", "-2"},
        {"(-8)^(1/3)", "-2"},
        {"POWER(-8,0.333333333333333)", "-2"},
        {"POWER(-8,-1/3)", "-0.5"},
        {"POWER(-32,0.2)", "-2"},
        {"POWER(-32,1/5)", "-2"},
        {"POWER(-128,1/7)", "-2"},
        {"POWER(-2,1/9)", "-1.08005973889231"},
        {"POWER(-2,1/11)", "-1.06504108943996"},
        {"POWER(-2,1/101)", "-1.00688644664575"},
        {"POWER(-2,1/1001)", "-1.00069269452796"},
        {"POWER(-2,1/99999)", "-1.00000693156514"},
        {"POWER(-8,-0.2)", "-0.659753955386447"},
        {"POWER(-8,1/3-1E-16)", "-2"},
        {"POWER(-8,1/3+1E-16)", "-2"},
        {"POWER(-2,1/999999)", "-1.00000069314811"},
        {"POWER(-2,1/1000001)", "-1.00000069314673"},
        {"POWER(-2,1/9999999)", "-1.00000006931473"},
        {"POWER(-2,1/99999999)", "-1.00000000693147"},
        {"POWER(-2,1/999999999)", "-1.00000000069315"},
        {"POWER(-8,-1/5)", "-0.659753955386447"},
        {"POWER(-8,-1/7)", "-0.742997144568474"},
        {"POWER(-1E300,1/3)", "-9.99999999999983e+99"},
        {"POWER(-1E-300,1/3)", "-1.00000000000002e-100"},
        {"POWER(-2,1/1073741823)", "-1.00000000064554"},
        {"POWER(-2,1/1073741825)", "-1.00000000064554"},
        {"POWER(-2,1/1500000001)", "-1.0000000004621"},
        {"POWER(-2,1/2000000001)", "-1.00000000034657"},
        {"POWER(-2,1/2147483645)", "-1.00000000032277"},
        {"POWER(-2,1/1000000001)", "-1.00000000069315"},
        {"POWER(-2,1/1200000001)", "-1.00000000057762"},
        {"POWER(-2,-1/999999999)", "-0.999999999306853"},
        {"POWER(-2,1/3.0000000000001)", "#NUM!"},
        // SIN
        {"SIN(134217728)", "#NUM!"},
        {"SIN(1E10)", "#NUM!"},
        {"SIN(1E15)", "#NUM!"},
        {"SIN(1E16)", "#NUM!"},
        {"SIN(1E300)", "#NUM!"},
        {"SIN(-134217728)", "#NUM!"},
        // T.DIST
        {"T.DIST(1,10000000001,TRUE)", "#NUM!"},
        {"T.DIST(1,1E300,TRUE)", "#NUM!"},
        {"T.DIST(1E300,2,TRUE)", "#NUM!"},
        {"T.DIST(-1E300,2,TRUE)", "#NUM!"},
        {"T.DIST(1,1E10,FALSE)", "0.241970724507045"},
        {"T.DIST(1,10000000001,FALSE)", "0.241970724507045"},
        {"T.DIST(1E155,2,TRUE)", "#NUM!"},
        {"T.DIST(1.3E154,2,TRUE)", "1"},
        {"T.DIST(1.4E154,2,TRUE)", "#NUM!"},
        {"T.DIST(1.3E154,5,TRUE)", "1"},
        {"T.DIST(1.4E154,5,TRUE)", "#NUM!"},
        {"T.DIST(1E155,2,FALSE)", "#NUM!"},
        {"T.DIST(1E300,2,FALSE)", "#NUM!"},
        {"T.DIST(1,1E11,FALSE)", "0.241970724517933"},
        {"T.DIST(1,1E15,FALSE)", "0.241970724519143"},
        {"T.DIST(1,1E300,FALSE)", "0.241970724519143"},
        // T.DIST.2T
        {"T.DIST.2T(1,10000000001)", "#NUM!"},
        {"T.DIST.2T(1E300,2)", "#NUM!"},
        {"T.DIST.2T(1.3E154,2)", "0"},
        {"T.DIST.2T(1.4E154,2)", "#NUM!"},
        // T.DIST.RT
        {"T.DIST.RT(1,10000000001)", "#NUM!"},
        {"T.DIST.RT(1E300,2)", "#NUM!"},
        {"T.DIST.RT(-1E300,2)", "#NUM!"},
        {"T.DIST.RT(1E155,2)", "#NUM!"},
        // TAN
        {"TAN(134217728)", "#NUM!"},
        {"TAN(1E10)", "#NUM!"},
        {"TAN(1E300)", "#NUM!"},
        {"TAN(-134217728)", "#NUM!"},
        // TANH
        {"TANH(1E300)", "1"},
        {"TANH(710)", "1"},
        {"TANH(1E10)", "1"},
        {"TANH(-1E300)", "-1"},
        {"TANH(19)", "1"},
        {"TANH(25)", "1"},
        // TDIST
        {"TDIST(1,10000000001,1)", "#NUM!"},
        {"TDIST(1,1E300,1)", "#NUM!"},
        {"TDIST(1E300,2,1)", "#NUM!"},
        {"TDIST(1E300,2,2)", "#NUM!"},
        {"TDIST(1E155,2,2)", "#NUM!"},
        // WEIBULL
        {"WEIBULL(0,1,1,FALSE)", "0"},
        // WEIBULL.DIST
        {"WEIBULL.DIST(0,1,1,FALSE)", "0"},
        {"WEIBULL.DIST(0,0.5,1,FALSE)", "0"},
        {"WEIBULL.DIST(0,1,3,FALSE)", "0"},
    };

    @Test
    void testResultsOfExcel() throws IOException {
        List<String> failures = new ArrayList<>();
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet("Sheet1").createRow(0).createCell(0);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            for (String[] testCase : CASES) {
                String actual;
                try {
                    cell.setCellFormula(testCase[0]);
                    fe.clearAllCachedResultValues();
                    actual = describe(fe.evaluate(cell));
                } catch (RuntimeException | Error e) {
                    actual = e.toString();
                }
                if (!matches(testCase[1], actual)) {
                    failures.add(testCase[0] + " is " + testCase[1] + " in Excel but was " + actual);
                }
            }
        }
        assertEquals("", String.join("\n", failures));
    }

    private static String describe(CellValue value) {
        if (value.getCellType() == CellType.ERROR) {
            return FormulaError.forInt(value.getErrorValue()).getString();
        }
        return value.getCellType() == CellType.NUMERIC ? Double.toString(value.getNumberValue())
                : value.formatAsString();
    }

    private static boolean matches(String expected, String actual) {
        if (expected.startsWith("#")) {
            return expected.equals(actual);
        }
        try {
            double e = Double.parseDouble(expected);
            double a = Double.parseDouble(actual);
            // to the digits that were read from Excel, less those that a platform's Math may change
            return Math.abs(a - e) <= Math.abs(e) * 1e-11;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
