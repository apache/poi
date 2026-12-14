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

import static org.apache.poi.ss.formula.atp.FinancialArgs.check;
import static org.apache.poi.ss.formula.atp.FinancialArgs.function;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.functions.FinanceLib;
import org.apache.poi.ss.formula.functions.FreeRefFunction;
import org.apache.poi.ss.util.ExcelArithmetic;

/**
 * Excel's functions for interest rates, loans and irregular cash flows, and AMORLINC.
 */
final class CashFlowFunctions {

    /** AMORDEGRC(cost, date_purchased, first_period, salvage, period, rate, [basis]) */
    static final FreeRefFunction AMORDEGRC = function(6, 7, CashFlowFunctions::amordegrc);
    /** AMORLINC(cost, date_purchased, first_period, salvage, period, rate, [basis]) */
    static final FreeRefFunction AMORLINC = function(6, 7, CashFlowFunctions::amorlinc);
    /** CUMIPMT(rate, nper, pv, start_period, end_period, type) */
    static final FreeRefFunction CUMIPMT = function(6, 6, a -> new Loan(a).interest());
    /** CUMPRINC(rate, nper, pv, start_period, end_period, type) */
    static final FreeRefFunction CUMPRINC = function(6, 6, a -> new Loan(a).principal());

    /** EFFECT(nominal_rate, npery) */
    static final FreeRefFunction EFFECT = function(2, 2, a -> {
        double rate = a.number(0);
        int periods = a.integer(1, 0);
        check(rate > 0 && periods >= 1);
        return Math.expm1(periods * Math.log1p(rate / periods));
    });
    /** NOMINAL(effect_rate, npery) */
    static final FreeRefFunction NOMINAL = function(2, 2, a -> {
        double rate = a.number(0);
        int periods = a.integer(1, 0);
        check(rate > 0 && periods >= 1);
        return periods * Math.expm1(Math.log1p(rate) / periods);
    });
    /** FVSCHEDULE(principal, schedule) */
    static final FreeRefFunction FVSCHEDULE = function(2, 2, a -> {
        double value = a.number(0);
        for (double rate : a.numbers(1)) {
            value *= 1 + rate;
        }
        return value;
    });
    /** PDURATION(rate, pv, fv) */
    static final FreeRefFunction PDURATION = function(3, 3, a -> {
        double rate = a.number(0);
        double pv = a.number(1);
        double fv = a.number(2);
        check(rate > 0 && pv > 0 && fv > 0);
        return (Math.log(fv) - Math.log(pv)) / Math.log1p(rate);
    });
    /** RRI(nper, pv, fv) */
    static final FreeRefFunction RRI = function(3, 3, a -> {
        double periods = a.number(0);
        double pv = a.number(1);
        double fv = a.number(2);
        check(periods > 0 && pv != 0);
        return Math.pow(fv / pv, 1 / periods) - 1;
    });

    /** XNPV(rate, values, dates) */
    static final FreeRefFunction XNPV = function(3, 3, a -> {
        double rate = a.number(0);
        // Excel does not accept a rate of 0
        check(rate > 0);
        return new DatedCashFlows(a, 1).presentValue(rate);
    });
    /** XIRR(values, dates, [guess]) */
    static final FreeRefFunction XIRR = function(2, 3, a -> {
        double guess = a.number(2, 0.1);
        check(guess > -1);
        return new DatedCashFlows(a, 0).internalRate(guess);
    });

    private CashFlowFunctions() {
        // no instances of this class
    }

    private static double amorlinc(FinancialArgs args) throws EvaluationException {
        double cost = args.number(0);
        int purchased = args.date(1);
        int firstPeriod = args.date(2);
        double salvage = args.number(3);
        int period = args.integer(4, 0);
        double rate = args.number(5);
        int basis = args.basis(6);
        // unlike for other functions, a basis of 2 is not supported by Excel
        check(basis != 2 && purchased <= firstPeriod);
        check(cost > 0 && salvage >= 0 && salvage <= cost && period >= 0 && rate > 0);

        double total = cost - salvage;
        double perPeriod = cost * rate;
        double first = Math.min(total, perPeriod * YearFracCalculator.calculate(purchased, firstPeriod, basis));
        if (period == 0) {
            return first;
        }
        double before = first + (period - 1.0) * perPeriod;
        return Math.max(0, Math.min(perPeriod, total - before));
    }

    private static double amordegrc(FinancialArgs args) throws EvaluationException {
        double cost = args.number(0);
        int purchased = args.date(1);
        int firstPeriod = args.date(2);
        double salvage = args.number(3);
        int period = args.integer(4, 0);
        double rate = args.number(5);
        int basis = args.basis(6);
        // like for AMORLINC, a basis of 2 is not supported by Excel
        check(basis != 2 && purchased <= firstPeriod);
        check(cost > 0 && salvage >= 0 && salvage <= cost && period >= 0 && rate > 0);
        // in years, of which the first may be a part
        double life = Math.ceil(ExcelArithmetic.approxValue(1 / rate));
        check(life >= 3);
        double degressiveRate = rate * (life <= 4 ? 1.5 : life <= 6 ? 2 : 2.5);

        double depreciation = roundHalfUp(
                degressiveRate * YearFracCalculator.calculate(purchased, firstPeriod, basis) * cost);
        double value = cost - depreciation;
        for (int i = 1; i <= period; i++) {
            if (i >= life || value < salvage) {
                return 0;
            }
            // half of the rest in the last but one period, and all of it in the last
            depreciation = i == life - 1 ? value : roundHalfUp(value * (i == life - 2 ? 0.5 : degressiveRate));
            value -= depreciation;
        }
        return depreciation;
    }

    private static double roundHalfUp(double value) {
        return Math.floor(value + 0.5);
    }

    /** The interest and the principal that are paid in some of the periods of a loan. */
    private static final class Loan {
        private final double rate;
        private final double pv;
        private final int start;
        private final int end;
        private final boolean atStart;
        /** the payment in each period, if it is made at the end of the period */
        private final double payment;

        Loan(FinancialArgs args) throws EvaluationException {
            rate = args.number(0);
            double nper = args.number(1);
            pv = args.number(2);
            start = args.integer(3, 0);
            end = args.integer(4, 0);
            double type = args.number(5);
            check(rate > 0 && nper > 0 && pv > 0);
            check(start >= 1 && end >= start && end <= nper);
            check(type == 0 || type == 1);
            atStart = type == 1;
            payment = FinanceLib.pmt(rate, nper, pv, 0, false);
        }

        double interest() {
            if (!atStart) {
                return interestAtEnd(start);
            }
            // a payment at the start of a period is the one at the end of the period before it, less the interest
            // for a period; at the start of the first period there is no interest to pay yet
            return interestAtEnd(Math.max(start, 2)) / (1 + rate);
        }

        double principal() {
            double payments = payment * (end - start + 1.0);
            return (atStart ? payments / (1 + rate) : payments) - interest();
        }

        private double interestAtEnd(int from) {
            if (from > end) {
                return 0;
            }
            double principal = FinanceLib.fv(rate, from - 1.0, payment, pv, false)
                    - FinanceLib.fv(rate, end, payment, pv, false);
            return payment * (end - from + 1.0) - principal;
        }
    }

    /** Cash flows on given dates. */
    private static final class DatedCashFlows {
        private final double[] values;
        /** the time of each of the values, in years of 365 days after the first of them */
        private final double[] years;

        /** @param index the index of the argument with the values, which the one with the dates follows */
        DatedCashFlows(FinancialArgs args, int index) throws EvaluationException {
            values = args.numbers(index);
            int[] dates = args.dates(index + 1);
            check(values.length == dates.length);
            years = new double[dates.length];
            for (int i = 0; i < dates.length; i++) {
                check(dates[i] >= dates[0]);
                years[i] = (dates[i] - dates[0]) / 365.0;
            }
        }

        double presentValue(double rate) {
            double sum = 0;
            for (int i = 0; i < values.length; i++) {
                sum += values[i] / Math.pow(1 + rate, years[i]);
            }
            return sum;
        }

        double internalRate(double guess) throws EvaluationException {
            if (values.length < 2) {
                // Excel gives #N/A for a single cash flow, not #NUM!
                throw new EvaluationException(ErrorEval.NA);
            }
            boolean income = false;
            boolean payment = false;
            for (double value : values) {
                income |= value > 0;
                payment |= value < 0;
            }
            check(income && payment);

            double rate = newton(guess);
            return Double.isNaN(rate) ? bisect(guess) : rate;
        }

        private double newton(double guess) {
            double rate = guess;
            for (int iteration = 0; iteration < 100; iteration++) {
                double value = 0;
                double slope = 0;
                for (int i = 0; i < values.length; i++) {
                    double present = values[i] / Math.pow(1 + rate, years[i]);
                    value += present;
                    slope -= years[i] * present / (1 + rate);
                }
                double next = rate - value / slope;
                if (Double.isNaN(next) || next <= -1 || next > 1e10) {
                    return Double.NaN;
                }
                if (Math.abs(next - rate) <= 1e-13 * Math.max(1, Math.abs(next))) {
                    return next;
                }
                rate = next;
            }
            return Double.NaN;
        }

        /** Finds the rate, of those where the present value changes sign, that is nearest to the guess. */
        private double bisect(double guess) throws EvaluationException {
            // equal steps of log(1 + rate), from rates just above -100% to very high ones
            final double step = 0.1;
            double center = Math.log1p(guess);
            double below = center;
            double above = center;
            while (below > -20 || above < 20) {
                if (above < 20) {
                    if (changesSign(above, above + step)) {
                        return bisect(above, above + step);
                    }
                    above += step;
                }
                if (below > -20) {
                    if (changesSign(below - step, below)) {
                        return bisect(below - step, below);
                    }
                    below -= step;
                }
            }
            check(false);
            return Double.NaN;
        }

        private boolean changesSign(double logLow, double logHigh) {
            double low = presentValue(Math.expm1(logLow));
            double high = presentValue(Math.expm1(logHigh));
            return low <= 0 && high >= 0 || low >= 0 && high <= 0;
        }

        private double bisect(double logLow, double logHigh) {
            double low = Math.expm1(logLow);
            double high = Math.expm1(logHigh);
            boolean rising = presentValue(low) < presentValue(high);
            while (true) {
                double middle = low + (high - low) / 2;
                if (middle <= low || middle >= high) {
                    return middle;
                }
                if (presentValue(middle) < 0 == rising) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
        }
    }
}
