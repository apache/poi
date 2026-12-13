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

import static org.apache.poi.ss.formula.functions.EngineeringArgs.check;
import static org.apache.poi.ss.formula.functions.EngineeringArgs.function;
import static org.apache.poi.ss.formula.functions.EngineeringArgs.numberFunction;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.util.ExcelArithmetic;

/**
 * Some functions of numbers: the trigonometric ones that are not as old as SIN, GESTEP, SERIESSUM, MULTINOMIAL,
 * COMBINA and MUNIT.
 *
 * @since 6.1.0
 */
public final class EngineeringFunctions {

    /** the largest matrix that MUNIT makes, to limit the memory that it needs */
    private static final int MAX_MUNIT = 2048;
    /** Excel does not calculate the sine etc. of larger numbers */
    private static final double MAX_ANGLE = 0x1p27;

    public static final FreeRefFunction ACOT = oneNumber(x -> Math.PI / 2 - Math.atan(x));
    // NaN unless x is larger than 1 or less than -1
    public static final FreeRefFunction ACOTH = oneNumber(x -> Math.log1p(2 / (x - 1)) / 2);
    public static final FreeRefFunction COT = reciprocal(Math::tan, MAX_ANGLE);
    public static final FreeRefFunction COTH = reciprocal(Math::tanh, Double.POSITIVE_INFINITY);
    public static final FreeRefFunction CSC = reciprocal(Math::sin, MAX_ANGLE);
    public static final FreeRefFunction CSCH = reciprocal(Math::sinh, Double.POSITIVE_INFINITY);
    public static final FreeRefFunction SEC = reciprocal(Math::cos, MAX_ANGLE);
    public static final FreeRefFunction SECH = reciprocal(Math::cosh, Double.POSITIVE_INFINITY);

    public static final FreeRefFunction GESTEP = numberFunction(1, 2, args -> {
        double number = args.strictNumber(0);
        double step = args.has(1) ? args.strictNumber(1) : 0;
        return number >= step ? 1 : 0;
    });

    public static final FreeRefFunction SERIESSUM = numberFunction(4, 4, args -> {
        double x = args.strictNumber(0);
        double n = args.strictNumber(1);
        double m = args.strictNumber(2);
        // the sum, and the number of coefficients
        double[] state = new double[2];
        args.forEach(3, value -> {
            double exponent = n + state[1] * m;
            // like POWER, 0 to the power of 0 is an error
            check(x != 0 || exponent != 0);
            state[0] += EngineeringArgs.strictNumber(value) * Math.pow(x, exponent);
            state[1]++;
        });
        return state[0];
    });

    public static final FreeRefFunction MULTINOMIAL = numberFunction(1, 255, args -> {
        // the sum of the numbers, and the result
        double[] state = {0, 1};
        for (int i = 0; i < args.count(); i++) {
            args.forEach(i, value -> {
                double number = ExcelArithmetic.truncate(EngineeringArgs.strictNumber(value));
                check(number >= 0);
                state[0] += number;
                state[1] *= combinations(state[0], number);
            });
        }
        return state[1];
    });

    public static final FreeRefFunction COMBINA = numberFunction(2, 2, args -> {
        double n = ExcelArithmetic.truncate(args.number(0));
        double k = ExcelArithmetic.truncate(args.number(1));
        check(n >= 0 && k >= 0 && n <= Integer.MAX_VALUE && k <= Integer.MAX_VALUE);
        if (n == 0) {
            check(k == 0);
            return 1;
        }
        return combinations(n + k - 1, k);
    });

    public static final FreeRefFunction MUNIT = function(1, 1, args -> {
        double dimension = ExcelArithmetic.truncate(args.number(0));
        check(dimension >= 1 && dimension <= MAX_MUNIT, ErrorEval.VALUE_INVALID);
        int n = (int) dimension;
        ValueEval[] values = new ValueEval[n * n];
        Arrays.fill(values, NumberEval.ZERO);
        NumberEval one = new NumberEval(1);
        for (int i = 0; i < n; i++) {
            values[i * n + i] = one;
        }
        return new CacheAreaEval(args.row(), args.column(), args.row() + n - 1, args.column() + n - 1, values);
    });

    private EngineeringFunctions() {
        // no instances of this class
    }

    /** in how many ways k of n can be chosen */
    private static double combinations(double n, double k) {
        double smaller = Math.min(k, n - k);
        double result = 1;
        // as this at least doubles each time, there are never many steps before the result is too large
        for (double i = 1; i <= smaller && !Double.isInfinite(result); i++) {
            result = result * (n - smaller + i) / i;
        }
        return result;
    }

    private static FreeRefFunction oneNumber(DoubleUnaryOperator operator) {
        return numberFunction(1, 1, args -> operator.applyAsDouble(args.number(0)));
    }

    private static FreeRefFunction reciprocal(DoubleUnaryOperator operator, double limit) {
        return numberFunction(1, 1, args -> {
            double x = args.number(0);
            check(Math.abs(x) < limit);
            return reciprocal(operator.applyAsDouble(x));
        });
    }

    private static double reciprocal(double value) throws EvaluationException {
        check(value != 0, ErrorEval.DIV_ZERO);
        return 1 / value;
    }
}
