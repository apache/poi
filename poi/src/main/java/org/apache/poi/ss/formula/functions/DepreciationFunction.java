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

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Excel's SLN, SYD, DB, DDB and VDB functions, which calculate the depreciation of an asset, and ISPMT.
 */
public abstract class DepreciationFunction extends NumericFunction {
    /** VDB adds up this many periods at most */
    private static final int MAX_PERIODS = 10_000_000;

    /** SLN(cost, salvage, life) */
    public static final Function SLN = new DepreciationFunction(3, 3) {
        @Override
        protected double calculate(double[] args) throws EvaluationException {
            if (args[2] == 0) {
                throw new EvaluationException(ErrorEval.DIV_ZERO);
            }
            return (args[0] - args[1]) / args[2];
        }
    };

    /** SYD(cost, salvage, life, per) */
    public static final Function SYD = new DepreciationFunction(4, 4) {
        @Override
        protected double calculate(double[] args) throws EvaluationException {
            double life = args[2];
            double period = args[3];
            check(args[1] >= 0 && life > 0 && period > 0 && period <= life);
            return (args[0] - args[1]) * (life - period + 1) * 2 / (life * (life + 1));
        }
    };

    /** DB(cost, salvage, life, period, [month]) */
    public static final Function DB = new DepreciationFunction(4, 5, 12) {
        @Override
        protected double calculate(double[] args) throws EvaluationException {
            double cost = args[0];
            double salvage = args[1];
            double life = args[2];
            double period = Math.floor(args[3]);
            double month = Math.floor(args[4]);
            check(cost >= 0 && salvage >= 0 && life > 0 && period >= 1 && month >= 1 && month <= 12);
            // a first year of less than 12 months is made up for after the last one
            check(period <= (month < 12 ? life + 1 : life));
            if (cost == 0) {
                return 0;
            }
            double rate = Math.round((1 - Math.pow(salvage / cost, 1 / life)) * 1000) / 1000.0;
            double first = cost * rate * month / 12;
            if (period == 1) {
                return first;
            }
            double depreciation = (cost - first) * Math.pow(1 - rate, period - 2) * rate;
            return period > life ? depreciation * (12 - month) / 12 : depreciation;
        }
    };

    /** DDB(cost, salvage, life, period, [factor]) */
    public static final Function DDB = new DepreciationFunction(4, 5, 2) {
        @Override
        protected double calculate(double[] args) throws EvaluationException {
            double cost = args[0];
            double salvage = args[1];
            double life = args[2];
            double period = args[3];
            double factor = args[4];
            check(cost >= 0 && salvage >= 0 && life > 0 && period > 0 && period <= life && factor > 0);
            double rate = Math.min(1, factor / life);
            // the first period may be a fraction of one, which does not change the result
            double before = cost * Math.pow(1 - rate, Math.max(0, period - 1));
            return decliningBalance(before, salvage, rate);
        }
    };

    /** VDB(cost, salvage, life, start_period, end_period, [factor], [no_switch]) */
    public static final Function VDB = new DepreciationFunction(5, 7, 2, 0) {
        @Override
        protected double calculate(double[] args) throws EvaluationException {
            double cost = args[0];
            double salvage = args[1];
            double life = args[2];
            double start = args[3];
            double end = args[4];
            double factor = args[5];
            boolean isSwitching = args[6] == 0;
            check(cost >= 0 && salvage >= 0 && life > 0 && factor > 0);
            check(start >= 0 && start <= end && end <= life && end <= MAX_PERIODS);

            double rate = Math.min(1, factor / life);
            double value = cost;
            double total = 0;
            // Excel counts whole periods from the fractional part of start: with a start of 4.875 there is a first
            // period of 0.875, and then ones that end at 1.875, 2.875 and so on
            double wholeStart = Math.floor(start);
            double fraction = start - wholeStart;
            double time = 0;
            for (int period = fraction > 0 ? -1 : 0; time < end; period++) {
                // the last period is a shorter one if life is not a whole number
                double length = Math.min(1, life - time);
                double periodEnd = period < 0 ? fraction : Math.min(end, time + length);
                double depreciation = decliningBalance(value, salvage, rate);
                if (isSwitching) {
                    // switch to straight line depreciation of what is left, once that is more
                    depreciation = Math.max(depreciation, (value - salvage) / (life - time) * length);
                }
                depreciation *= (periodEnd - time) / length;
                if (period >= wholeStart) {
                    total += depreciation;
                }
                value -= depreciation;
                time = period < 0 ? fraction : fraction + period + 1;
            }
            return total;
        }
    };

    /** ISPMT(rate, per, nper, pv) */
    public static final Function ISPMT = new DepreciationFunction(4, 4) {
        @Override
        protected double calculate(double[] args) throws EvaluationException {
            if (args[2] == 0) {
                throw new EvaluationException(ErrorEval.DIV_ZERO);
            }
            return args[3] * args[0] * (args[1] / args[2] - 1);
        }
    };

    private final int minArgs;
    private final int maxArgs;
    private final double[] defaults;

    /** @param defaults the values of the optional arguments, the ones after minArgs, if they are left out */
    private DepreciationFunction(int minArgs, int maxArgs, double... defaults) {
        this.minArgs = minArgs;
        this.maxArgs = maxArgs;
        this.defaults = defaults;
    }

    /** @param args all the arguments, including the ones that were left out */
    protected abstract double calculate(double[] args) throws EvaluationException;

    @Override
    protected double eval(ValueEval[] args, int srcCellRow, int srcCellCol) throws EvaluationException {
        if (args.length < minArgs || args.length > maxArgs) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }
        double[] values = new double[maxArgs];
        for (int i = 0; i < maxArgs; i++) {
            if (i < args.length && args[i] != MissingArgEval.instance) {
                values[i] = singleOperandEvaluate(args[i], srcCellRow, srcCellCol);
            } else if (i >= minArgs) {
                values[i] = defaults[i - minArgs];
            }
        }
        double result = calculate(values);
        checkValue(result);
        return result;
    }

    private static double decliningBalance(double value, double salvage, double rate) {
        return Math.max(0, Math.min(value * rate, value - salvage));
    }

    private static void check(boolean condition) throws EvaluationException {
        if (!condition) {
            throw new EvaluationException(ErrorEval.NUM_ERROR);
        }
    }
}
