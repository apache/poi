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

import org.apache.poi.ss.formula.eval.*;
import org.apache.poi.ss.util.NumberToTextConverter;
import org.apache.poi.util.Internal;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Implementation of 'the Excel function PERCENTRANK()
 *
 * <b>Syntax</b>:<br>
 * <b>PERCENTRANK</b>(<b>array</b>, <b>X</b>, <b>[significance]</b>)<p>
 *
 * <b>array</b>  The array or range of data with numeric values that defines relative standing.<br>
 * <b>X</b>  The value for which you want to know the rank.<br>
 * <b>significance</b>  Optional. A value that identifies the number of significant digits for the returned percentage value.
 * If omitted, PERCENTRANK uses three digits (0.xxx).<br>
 * <br>
 * Returns a number between 0 and 1 representing a percentage.
 *
 * @since 5.1.0
 */
public final class PercentRank implements Function {

    public static final Function instance = new PercentRank();

    private PercentRank() {
        // Enforce singleton
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        return evaluate(args, srcRowIndex, srcColumnIndex, PercentRank::calculateRank);
    }

    /** the calculation that differs between PERCENTRANK and PERCENTRANK.EXC */
    @Internal
    @FunctionalInterface
    public interface Ranking {
        ValueEval calculateRank(double[] numbers, double x, int significance);
    }

    /**
     * Evaluates the arguments. As in Excel, an error in one of them comes before an error among the
     * values of the array, and both come before the limits of x and of the significance.
     */
    @Internal
    public static ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex, Ranking ranking) {
        if (args.length < 2 || args.length > 3) {
            return ErrorEval.VALUE_INVALID;
        }
        if (args[0] instanceof ErrorEval error) {
            return error;
        }
        try {
            double x = OperandResolver.coerceValueToDouble(
                    OperandResolver.getSingleValue(args[1], srcRowIndex, srcColumnIndex));
            int significance = 3;
            if (args.length > 2 && args[2] != MissingArgEval.instance) {
                significance = OperandResolver.coerceValueToInt(
                        OperandResolver.getSingleValue(args[2], srcRowIndex, srcColumnIndex));
            }
            // text and booleans of an area are left out
            double[] numbers = AggregateFunction.ValueCollector.collectValues(args[0]);
            boolean below = false;
            boolean above = false;
            for (double d : numbers) {
                below |= d <= x;
                above |= d >= x;
            }
            if (!below || !above) {
                // there are no numbers, or x is not between them
                return ErrorEval.NA;
            }
            if (significance < 1) {
                return ErrorEval.NUM_ERROR;
            }
            return ranking.calculateRank(numbers, x, significance);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static ValueEval calculateRank(double[] numbers, double x, int significance) {
        double closestMatchBelow = -Double.MAX_VALUE;
        double closestMatchAbove = Double.MAX_VALUE;
        int lessThanCount = 0;
        for (double d : numbers) {
            if (d <= x && d > closestMatchBelow) closestMatchBelow = d;
            if (d > x && d < closestMatchAbove) closestMatchAbove = d;
            if (d < x) lessThanCount++;
        }
        if (closestMatchBelow == x) {
            if (numbers.length == 1) {
                // Excel gives 1 for the only number
                return new NumberEval(1);
            }
            // equal numbers have the rank of the first of them: PERCENTRANK({1,2,2,3},2) is 1/3
            BigDecimal result = BigDecimal.valueOf((double)lessThanCount / (double)(numbers.length - 1));
            return new NumberEval(round(result, significance));
        }
        // x is between two neighbours in the sorted numbers, equal numbers have a position each
        int intermediateSignificance = significance < 5 ? 8 : significance + 3;
        double last = numbers.length - 1;
        NumberEval belowRank = new NumberEval(round(BigDecimal.valueOf((lessThanCount - 1) / last), intermediateSignificance));
        NumberEval aboveRank = new NumberEval(round(BigDecimal.valueOf(lessThanCount / last), intermediateSignificance));
        return interpolate(x, closestMatchBelow, closestMatchAbove, belowRank, aboveRank, significance);
    }

    @Internal
    public static NumberEval interpolate(double x, double closestMatchBelow, double closestMatchAbove,
                                         NumberEval belowRank, NumberEval aboveRank, int significance) {
        double diff = closestMatchAbove - closestMatchBelow;
        double pos = x - closestMatchBelow;
        BigDecimal rankDiff = new BigDecimal(NumberToTextConverter.toText(aboveRank.getNumberValue() - belowRank.getNumberValue()));
        BigDecimal result = BigDecimal.valueOf(belowRank.getNumberValue()).add(rankDiff.multiply(BigDecimal.valueOf(pos / diff)));
        return new NumberEval(round(result, significance));
    }

    /**
     * A double has at most 17 significant digits, so rounding to more places than this changes
     * nothing (and a huge count would make setScale build a number with billions of digits).
     */
    private static final int MAX_SIGNIFICANCE = 20;

    @Internal
    public static double round(BigDecimal bd, int significance) {
        //the rounding in https://support.microsoft.com/en-us/office/percentrank-function-f1b5836c-9619-4847-9fc9-080ec9024442
        //is very inconsistent, this hodge podge of rounding modes is the only way to match Excel results
        significance = Math.min(significance, MAX_SIGNIFICANCE);
        BigDecimal bd2 = bd.setScale(significance + 3, RoundingMode.HALF_UP);
        return bd2.setScale(significance, RoundingMode.DOWN).doubleValue();
    }
}
