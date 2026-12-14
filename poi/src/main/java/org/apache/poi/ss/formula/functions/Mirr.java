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

import java.util.Arrays;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;

/**
 * Calculates Modified internal rate of return. Syntax is MIRR(cash_flow_values, finance_rate, reinvest_rate)
 *
 * <p>Returns the modified internal rate of return for a series of periodic cash flows. MIRR considers both the cost
 * of the investment and the interest received on reinvestment of cash.</p>
 *
 * Values is an array or a reference to cells that contain numbers. These numbers represent a series of payments (negative values) and income (positive values) occurring at regular periods.
 * <ul>
 *     <li>Values must contain at least one positive value and one negative value to calculate the modified internal rate of return. Otherwise, MIRR returns the #DIV/0! error value.</li>
 *     <li>If an array or reference argument contains text, logical values, or empty cells, those values are ignored; however, cells with the value zero are included.</li>
 * </ul>
 *
 * Finance_rate     is the interest rate you pay on the money used in the cash flows.
 * Reinvest_rate     is the interest rate you receive on the cash flows as you reinvest them.
 *
 * @see <a href="http://en.wikipedia.org/wiki/MIRR">Wikipedia on MIRR</a>
 * @see <a href="http://office.microsoft.com/en-001/excel-help/mirr-HP005209180.aspx">Excel MIRR</a>
 * @see Irr
 */
public class Mirr extends MultiOperandNumericFunction {

    public Mirr() {
        super(false, false);
    }

    @Override
    protected int getMaxNumOperands() {
        return 3;
    }

    @Override
    protected double evaluate(double[] values) throws EvaluationException {

        final double financeRate = values[values.length-2];
        final double reinvestRate = values[values.length-1];

        final double[] mirrValues = Arrays.copyOf(values, values.length - 2);

        // with fewer than two cash flows there is no period to calculate a rate for
        if (mirrValues.length < 2) {
            throw new EvaluationException(ErrorEval.DIV_ZERO);
        }

        // zero cash flows are neither payments nor income, so they do not count here
        boolean hasNegative = false;
        boolean hasPositive = false;
        for (double mirrValue : mirrValues) {
            hasNegative |= mirrValue < 0;
            hasPositive |= mirrValue > 0;
        }
        if (!hasNegative) {
            throw new EvaluationException(ErrorEval.DIV_ZERO);
        }
        if (!hasPositive) {
            return -1.0d;
        }

        return mirr(mirrValues, financeRate, reinvestRate);
    }

    private static double mirr(double[] in, double financeRate, double reinvestRate) {
        double value = 0;
        double numOfYears = in.length - 1.;
        double pv = 0;
        double fv = 0;

        // every value is a period, including the zero cash flows
        for (int i = 0; i < in.length; i++) {
            final double anIn = in[i];
            if (anIn > 0) {
                fv += anIn * Math.pow(1 + reinvestRate, numOfYears - i);
            } else if (anIn < 0) {
                pv += anIn / Math.pow(1 + financeRate, i);
            }
        }

        if (fv != 0 && pv != 0) {
            value = Math.pow(-fv / pv, 1d / numOfYears) - 1;
        }
        return value;
    }
}
