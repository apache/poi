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

import java.util.function.DoubleUnaryOperator;

import org.apache.commons.math3.special.Beta;
import org.apache.commons.math3.special.Erf;
import org.apache.commons.math3.special.Gamma;

/**
 * Probability distributions. Each tail is calculated on its own, rather than as 1 minus the other one, so
 * that small probabilities keep their precision.
 */
final class Distributions {

    private static final double TWO_OVER_SQRT_PI = 2 / Math.sqrt(Math.PI);

    private Distributions() {
        // no instances of this class
    }

    // error function

    static double erf(double x) {
        // the library squares x, which underflows
        return Math.abs(x) < 1e-8 ? x * TWO_OVER_SQRT_PI : Erf.erf(x);
    }

    static double erfc(double x) {
        return Erf.erfc(x);
    }

    // gamma distribution with a scale of 1: the chi-squared distribution is twice one with half the shape

    static double gammaLower(double x, double shape) {
        return isBeyondGamma(x, shape) ? 1 : Gamma.regularizedGammaP(shape, x);
    }

    static double gammaUpper(double x, double shape) {
        return isBeyondGamma(x, shape) ? 0 : Gamma.regularizedGammaQ(shape, x);
    }

    /** whether the upper tail is too small for a double */
    private static boolean isBeyondGamma(double x, double shape) {
        return x > 2 * shape + 2000;
    }

    static double gammaDensity(double x, double shape) {
        if (x == 0) {
            return shape == 1 ? 1 : shape < 1 ? Double.POSITIVE_INFINITY : 0;
        }
        return Math.exp((shape - 1) * Math.log(x) - x - Gamma.logGamma(shape));
    }

    /**
     * @param p the probability of the lower tail, or of the upper tail if upper is true
     */
    static double gammaInverse(double p, double shape, boolean upper) {
        return inverse(x -> gammaLower(x, shape), x -> gammaUpper(x, shape), p, upper, Double.MAX_VALUE,
                Double.POSITIVE_INFINITY);
    }

    // beta distribution

    /** the lower tail; that of 1-x with a and b swapped is the upper tail */
    static double beta(double x, double a, double b) {
        if (x <= 0) {
            return 0;
        }
        return x >= 1 ? 1 : Beta.regularizedBeta(x, a, b);
    }

    static double betaDensity(double x, double a, double b) {
        return Math.exp(xLogY(a - 1, x) + xLogY(b - 1, 1 - x) - Beta.logBeta(a, b));
    }

    private static double xLogY(double x, double y) {
        return x == 0 ? 0 : x * Math.log(y);
    }

    static double betaInverse(double p, double a, double b) {
        return inverse(x -> beta(x, a, b), x -> beta(1 - x, b, a), p, false, 1, 1);
    }

    // F distribution

    static double fLower(double x, double df1, double df2) {
        return beta(1 / (1 + df2 / (df1 * x)), df1 / 2, df2 / 2);
    }

    static double fUpper(double x, double df1, double df2) {
        return beta(1 / (1 + df1 * x / df2), df2 / 2, df1 / 2);
    }

    static double fDensity(double x, double df1, double df2) {
        if (x == 0) {
            return df1 == 2 ? 1 : df1 < 2 ? Double.POSITIVE_INFINITY : 0;
        }
        double r = df1 * x / df2;
        return Math.exp(df1 / 2 * Math.log(r) - (df1 + df2) / 2 * Math.log1p(r) - Beta.logBeta(df1 / 2, df2 / 2)) / x;
    }

    static double fInverse(double p, double df1, double df2, boolean upper) {
        return inverse(x -> fLower(x, df1, df2), x -> fUpper(x, df1, df2), p, upper, Double.MAX_VALUE,
                Double.POSITIVE_INFINITY);
    }

    // binomial and Poisson distributions with counts that are too large for commons-math, which takes an int

    private static final double LOG_SQRT_TWO_PI = Math.log(2 * Math.PI) / 2;

    /**
     * The probability of x successes in n trials, by the saddle point expansion of Catherine Loader, which
     * commons-math uses too.
     */
    static double binomialDensity(double x, double n, double p) {
        if (x == 0) {
            return Math.exp(n * Math.log1p(-p));
        }
        if (x == n) {
            return Math.exp(n * Math.log(p));
        }
        double logDensity = stirlingError(n) - stirlingError(x) - stirlingError(n - x)
                - deviance(x, n * p) - deviance(n - x, n * (1 - p));
        return Math.exp(logDensity) * Math.sqrt(n / (2 * Math.PI * x * (n - x)));
    }

    /** the probability of x events, which is more than 0, where the mean is positive */
    static double poissonDensity(double x, double mean) {
        return Math.exp(-stirlingError(x) - deviance(x, mean)) / Math.sqrt(2 * Math.PI * x);
    }

    /** log(x!) less the approximation of Stirling, log(sqrt(2 pi x)) + x log(x) - x */
    private static double stirlingError(double x) {
        if (x < 16) {
            return Gamma.logGamma(x + 1) - (x + 0.5) * Math.log(x) + x - LOG_SQRT_TWO_PI;
        }
        double square = x * x;
        return (1 / 12.0 - (1 / 360.0 - (1 / 1260.0 - 1 / 1680.0 / square) / square) / square) / x;
    }

    /** x log(x / mean) + mean - x, which loses its precision in that form where x is near to the mean */
    private static double deviance(double x, double mean) {
        if (Math.abs(x - mean) < 0.1 * (x + mean)) {
            double ratio = (x - mean) / (x + mean);
            double sum = (x - mean) * ratio;
            double term = 2 * x * ratio;
            for (int i = 1; i < 1000; i++) {
                term *= ratio * ratio;
                double next = sum + term / (2 * i + 1);
                if (next == sum) {
                    break;
                }
                sum = next;
            }
            return sum;
        }
        return x * Math.log(x / mean) + mean - x;
    }

    // Student's t distribution

    /** the density, which commons-math loses with many degrees of freedom; as R calculates it */
    static double tDensity(double t, double df) {
        double logConstant = -deviance(df / 2, (df + 1) / 2) + stirlingError((df + 1) / 2) - stirlingError(df / 2);
        double r = t * t / df;
        double logPower = r > 0.2 ? Math.log1p(r) * df / 2 : -deviance(df / 2, (df + t * t) / 2) + t * t / 2;
        return Math.exp(logConstant - logPower) / Math.sqrt(2 * Math.PI * (1 + r));
    }

    /** the probability of a value further from 0 than t */
    static double tTwoTails(double t, double df) {
        double r = t * t / df;
        return Math.abs(t) < 0.5 ? 1 - tCentral(t, df) : beta(1 / (1 + r), df / 2, 0.5);
    }

    /** the probability of a value nearer to 0 than t */
    private static double tCentral(double t, double df) {
        double r = t * t / df;
        return Math.abs(t) < 0.5 ? beta(r / (1 + r), 0.5, df / 2) : 1 - tTwoTails(t, df);
    }

    /** the probability of a value greater than t */
    static double tUpper(double t, double df) {
        double tail = tTwoTails(t, df) / 2;
        return t < 0 ? 1 - tail : tail;
    }

    /** the t that is not negative and has the given probability of a value further from 0 */
    static double tInverseTwoTails(double p, double df) {
        return inverse(t -> tCentral(t, df), t -> tTwoTails(t, df), p, true, Double.MAX_VALUE,
                Double.POSITIVE_INFINITY);
    }

    /** the t that has the given probability of a lower value */
    static double tInverse(double p, double df) {
        if (p == 0.5) {
            return 0;
        }
        return p < 0.5 ? -tInverseTwoTails(2 * p, df) : tInverseTwoTails(2 * (1 - p), df);
    }

    /**
     * Finds the x from 0 to max at which a tail has a probability, whichever of the two tails is smaller.
     *
     * @param atEnd the x for a lower tail of 1
     */
    private static double inverse(DoubleUnaryOperator lower, DoubleUnaryOperator upper, double p, boolean isUpper,
                                  double max, double atEnd) {
        boolean useUpper = isUpper == p <= 0.5;
        double target = p <= 0.5 ? p : 1 - p;
        if (target == 0) {
            return useUpper ? atEnd : 0;
        }
        // the bits of positive doubles are in the order of their values, so this is at most 63 steps
        // to the nearest double, whatever its magnitude
        long low = 0;
        long high = Double.doubleToLongBits(max);
        while (high - low > 1) {
            long middle = low + (high - low) / 2;
            double x = Double.longBitsToDouble(middle);
            boolean isLow = useUpper ? upper.applyAsDouble(x) > target : lower.applyAsDouble(x) < target;
            if (isLow) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return Double.longBitsToDouble(high);
    }
}
