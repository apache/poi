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
import java.util.List;

import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.StatisticalFunction.Args;
import org.apache.poi.ss.formula.functions.StatisticalFunction.Calculation;

import static org.apache.poi.ss.formula.functions.StatisticalFunction.check;

/**
 * Statistics of samples: hypothesis tests, quantiles and regression.
 */
public final class SampleFunctions {

    private SampleFunctions() {
        // no instances of this class
    }

    // hypothesis tests

    public static final StatisticalFunction CHISQ_TEST = function(2, 2, args -> {
        ValueEval actual = args.get(0);
        ValueEval expected = args.get(1);
        int rows = height(actual);
        int columns = width(actual);
        check(rows == height(expected) && columns == width(expected) && rows * columns > 1, ErrorEval.NA);
        double[][] pairs = pairs(args);
        check(pairs[0].length > 0, ErrorEval.DIV_ZERO);
        double sum = 0;
        for (int i = 0; i < pairs[0].length; i++) {
            double e = pairs[1][i];
            check(e != 0, ErrorEval.DIV_ZERO);
            check(e > 0);
            sum += (pairs[0][i] - e) * (pairs[0][i] - e) / e;
        }
        double degrees = rows == 1 || columns == 1 ? rows * columns - 1.0 : (rows - 1.0) * (columns - 1.0);
        return DistributionFunctions.chiSquaredUpper(sum, degrees);
    });

    public static final StatisticalFunction F_TEST = function(2, 2, args -> {
        double[] a = args.numbers(0);
        double[] b = args.numbers(1);
        double variance1 = variance(a);
        double variance2 = variance(b);
        check(variance1 > 0 && variance2 > 0, ErrorEval.DIV_ZERO);
        double f = variance1 / variance2;
        double df1 = a.length - 1.0;
        double df2 = b.length - 1.0;
        return 2 * Math.min(Distributions.fLower(f, df1, df2), Distributions.fUpper(f, df1, df2));
    });

    public static final StatisticalFunction T_TEST = function(4, 4, args -> {
        int tails = args.count(2, 1);
        int type = args.count(3, 1);
        check(tails <= 2 && type <= 3);
        double t;
        double degrees;
        if (type == 1) {
            double[][] pairs = pairs(args);
            double[] differences = new double[pairs[0].length];
            for (int i = 0; i < differences.length; i++) {
                differences[i] = pairs[0][i] - pairs[1][i];
            }
            degrees = differences.length - 1.0;
            t = MathX.average(differences) / Math.sqrt(variance(differences) / differences.length);
        } else {
            double[] a = args.numbers(0);
            double[] b = args.numbers(1);
            double variance1 = variance(a);
            double variance2 = variance(b);
            // the squares of the standard errors
            double error1;
            double error2;
            if (type == 2) {
                degrees = a.length + b.length - 2.0;
                double pooled = (variance1 * (a.length - 1) + variance2 * (b.length - 1)) / degrees;
                error1 = pooled / a.length;
                error2 = pooled / b.length;
            } else {
                error1 = variance1 / a.length;
                error2 = variance2 / b.length;
                degrees = (error1 + error2) * (error1 + error2)
                        / (error1 * error1 / (a.length - 1) + error2 * error2 / (b.length - 1));
            }
            t = (MathX.average(a) - MathX.average(b)) / Math.sqrt(error1 + error2);
        }
        check(!Double.isNaN(t) && !Double.isInfinite(t), ErrorEval.DIV_ZERO);
        return tails * Distributions.tUpper(Math.abs(t), degrees);
    });

    public static final StatisticalFunction Z_TEST = function(2, 3, args -> {
        double[] values = args.numbers(0);
        check(values.length > 0, ErrorEval.NA);
        double x = args.number(1);
        double stdev = args.has(2) ? args.positive(2) : Math.sqrt(variance(values));
        check(stdev > 0, ErrorEval.DIV_ZERO);
        return NormDist.probability((x - MathX.average(values)) / (stdev / Math.sqrt(values.length)), 0, 1, true);
    });

    // probability

    public static final StatisticalFunction PROB = function(3, 4, args -> {
        double[][] pairs = pairs(args);
        double low = args.number(2);
        double high = args.number(3, low);
        check(pairs[0].length > 0, ErrorEval.DIV_ZERO);
        double total = 0;
        double result = 0;
        for (int i = 0; i < pairs[0].length; i++) {
            double p = pairs[1][i];
            check(p >= 0 && p <= 1);
            total += p;
            if (pairs[0][i] >= low && pairs[0][i] <= high) {
                result += p;
            }
        }
        check(Math.abs(total - 1) < 1e-9);
        return result;
    });

    // quantiles

    public static final StatisticalFunction PERCENTILE_INC = function(2, 2,
            args -> percentile(args, args.number(1), false));
    public static final StatisticalFunction PERCENTILE_EXC = function(2, 2,
            args -> percentile(args, args.number(1), true));
    public static final StatisticalFunction QUARTILE_INC = function(2, 2,
            args -> percentile(args, Math.floor(args.number(1)) / 4, false));
    public static final StatisticalFunction QUARTILE_EXC = function(2, 2,
            args -> percentile(args, Math.floor(args.number(1)) / 4, true));

    private static double percentile(Args args, double k, boolean exclusive) throws EvaluationException {
        double[] sorted = sorted(args.numbers(0));
        // counted from 0
        double position = exclusive ? k * (sorted.length + 1) - 1 : k * (sorted.length - 1);
        check(sorted.length > 0 && k >= 0 && k <= 1 && position >= 0 && position <= sorted.length - 1);
        int index = (int) position;
        if (index == sorted.length - 1) {
            return sorted[index];
        }
        return sorted[index] + (position - index) * (sorted[index + 1] - sorted[index]);
    }

    public static final StatisticalFunction TRIMMEAN = function(2, 2, args -> {
        double[] sorted = sorted(args.numbers(0));
        double percent = args.notNegative(1);
        check(percent < 1 && sorted.length > 0);
        int trimmed = (int) (sorted.length * percent / 2);
        return MathX.average(Arrays.copyOfRange(sorted, trimmed, sorted.length - trimmed));
    });

    private static double[] sorted(double[] values) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted;
    }

    // regression

    public static final StatisticalFunction RSQ = function(2, 2, args -> {
        double[][] pairs = pairs(args);
        double[] sums = sumsOfSquares(pairs);
        check(pairs[0].length > 1 && sums[0] > 0 && sums[1] > 0, ErrorEval.DIV_ZERO);
        double correlation = sums[2] / Math.sqrt(sums[0]) / Math.sqrt(sums[1]);
        return Math.min(correlation * correlation, 1);
    });

    public static final StatisticalFunction STEYX = function(2, 2, args -> {
        double[][] pairs = pairs(args);
        double[] sums = sumsOfSquares(pairs);
        int size = pairs[0].length;
        check(size > 2 && sums[1] > 0, ErrorEval.DIV_ZERO);
        double slope = sums[2] / sums[1];
        double yMean = MathX.average(pairs[0]);
        double xMean = MathX.average(pairs[1]);
        double sum = 0;
        for (int i = 0; i < size; i++) {
            double error = pairs[0][i] - yMean - slope * (pairs[1][i] - xMean);
            sum += error * error;
        }
        return Math.sqrt(sum / (size - 2));
    });

    /** @return the sums of squares of y and x, and of their products */
    private static double[] sumsOfSquares(double[][] pairs) {
        double yMean = MathX.average(pairs[0]);
        double xMean = MathX.average(pairs[1]);
        double[] sums = new double[3];
        for (int i = 0; i < pairs[0].length; i++) {
            double y = pairs[0][i] - yMean;
            double x = pairs[1][i] - xMean;
            sums[0] += y * y;
            sums[1] += x * x;
            sums[2] += x * y;
        }
        return sums;
    }

    /** the sample variance */
    private static double variance(double[] values) throws EvaluationException {
        check(values.length > 1, ErrorEval.DIV_ZERO);
        return StatsLib.var(values);
    }

    /** @return the numbers of the first two arguments, where both have one */
    private static double[][] pairs(Args args) throws EvaluationException {
        List<DoubleList> lists = ArrayFunctionUtils.getNumberArrays(args.get(0), args.get(1));
        return new double[][]{lists.get(0).toArray(), lists.get(1).toArray()};
    }

    private static int height(ValueEval value) {
        return value instanceof TwoDEval area ? area.getReferencedHeight() : 1;
    }

    private static int width(ValueEval value) {
        return value instanceof TwoDEval area ? area.getWidth() : 1;
    }

    private static StatisticalFunction function(int minArgs, int maxArgs, Calculation calculation) {
        return new StatisticalFunction(minArgs, maxArgs, calculation);
    }
}
