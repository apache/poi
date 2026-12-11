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
import static org.apache.poi.ss.formula.functions.EngineeringArgs.numberFunction;

import org.apache.poi.ss.formula.eval.EvaluationException;

/**
 * The Bessel functions BESSELI, BESSELK and BESSELY.
 *
 * @see BesselJ
 * @since 6.1.0
 */
public final class BesselFunctions {

    private static final double EULER_GAMMA = 0.577215664901532860607;
    /** from here on, an asymptotic series is precise */
    private static final double ASYMPTOTIC = 25;
    /** the sine and cosine of larger numbers are #NUM! */
    private static final double MAX_ANGLE = 0x1p27;

    private interface Bessel {
        double value(double x, int order);
    }

    public static final FreeRefFunction BESSELI = numberFunction(2, 2, args -> {
        double x = args.strictNumber(0);
        return besselI(x, evaluateOrder(args));
    });

    public static final FreeRefFunction BESSELK = ofPositive(BesselFunctions::besselK);
    public static final FreeRefFunction BESSELY = ofPositive(BesselFunctions::besselY);

    private BesselFunctions() {
        // no instances of this class
    }

    private static FreeRefFunction ofPositive(Bessel function) {
        return numberFunction(2, 2, args -> {
            double x = args.strictNumber(0);
            int order = evaluateOrder(args);
            check(x > 0);
            return function.value(x, order);
        });
    }

    private static int evaluateOrder(EngineeringArgs args) throws EvaluationException {
        double order = args.strictInteger(1);
        check(order >= 0 && order <= Integer.MAX_VALUE);
        return (int) order;
    }

    /**
     * the sum of (x/2)^(2k+n) / (k! (k+n)!), whose terms are all positive
     */
    static double besselI(double x, int n) {
        double half = Math.abs(x) / 2;
        double term = 1;
        for (int i = 1; i <= n && term != 0; i++) {
            term *= half / i;
        }
        double sum = term;
        for (int k = 1; term > sum * 1e-17 && !Double.isInfinite(sum); k++) {
            term *= half / k * (half / ((double) k + n));
            sum += term;
        }
        return x < 0 && n % 2 != 0 ? -sum : sum;
    }

    static double besselK(double x, int n) {
        double previous = besselKIntegral(x, 0);
        if (n == 0) {
            return previous;
        }
        double current = besselKIntegral(x, 1);
        for (int k = 1; k < n && current != 0 && !Double.isInfinite(current); k++) {
            double next = previous + 2 * k / x * current;
            previous = current;
            current = next;
        }
        return current;
    }

    /**
     * the integral of exp(-x cosh t) cosh(nt) from 0 to infinity: for a function like this one, the trapezoidal
     * rule converges very fast, if the steps are not wide for the peak at 0
     */
    private static double besselKIntegral(double x, int n) {
        double step = Math.min(1 / 16.0, 0.5 / Math.sqrt(x));
        double sum = 0.5;
        for (int i = 1; ; i++) {
            double t = i * step;
            // cosh t - 1
            double sinh = Math.sinh(t / 2);
            double term = Math.exp(-2 * x * sinh * sinh) * Math.cosh(n * t);
            sum += term;
            if (term < sum * 1e-18) {
                return Math.exp(-x) * sum * step;
            }
        }
    }

    static double besselY(double x, int n) {
        if (x >= MAX_ANGLE) {
            return Double.NaN;
        }
        double[] y = x < ASYMPTOTIC ? besselYSeries(x) : besselYAsymptotic(x);
        double previous = y[0];
        if (n == 0) {
            return previous;
        }
        double current = y[1];
        for (int k = 1; k < n && !Double.isInfinite(current); k++) {
            double next = 2 * k / x * current - previous;
            previous = current;
            current = next;
        }
        return current;
    }

    /**
     * Y0 and Y1 as sums of J0, J1, J2... (Neumann series)
     */
    private static double[] besselYSeries(double x) {
        // each J is computed from the two after it, starting where they are tiny
        int last = 2 * (int) (x / 2 + 20 + 3 * Math.sqrt(x));
        double[] j = new double[last + 2];
        j[last] = 1e-200;
        double sum = 2 * j[last];
        for (int k = last - 1; k >= 0; k--) {
            j[k] = 2 * (k + 1) / x * j[k + 1] - j[k + 2];
            if (Math.abs(j[k]) > 1e200) {
                for (int i = k; i <= last; i++) {
                    j[i] *= 1e-300;
                }
                sum *= 1e-300;
            }
            if (k % 2 == 0) {
                sum += k == 0 ? j[k] : 2 * j[k];
            }
        }
        // J0 + 2 J2 + 2 J4 + ... is 1
        for (int k = 0; k < j.length; k++) {
            j[k] /= sum;
        }

        double log = Math.log(x / 2) + EULER_GAMMA;
        double y0 = log * j[0];
        double y1 = -j[0] / x + (log - 1) * j[1];
        for (int k = 1; 2 * k + 1 < j.length; k++) {
            double sign = k % 2 == 0 ? -1 : 1;
            y0 += sign * 2 * j[2 * k] / k;
            y1 += sign * (2 * k + 1) * j[2 * k + 1] / ((double) k * (k + 1));
        }
        return new double[]{y0 * 2 / Math.PI, y1 * 2 / Math.PI};
    }

    /**
     * Y0 and Y1 from Hankel's asymptotic series
     */
    private static double[] besselYAsymptotic(double x) {
        double[] y = new double[2];
        double sin = Math.sin(x);
        double cos = Math.cos(x);
        // of x - pi / 4
        double sin0 = (sin - cos) * Math.sqrt(0.5);
        double cos0 = (sin + cos) * Math.sqrt(0.5);
        for (int n = 0; n <= 1; n++) {
            double p = 1;
            double q = 0;
            double term = 1;
            for (int k = 1; ; k++) {
                int odd = 2 * k - 1;
                double next = term * (4.0 * n * n - (double) odd * odd) / (k * 8 * x);
                if (Math.abs(next) >= Math.abs(term) || Math.abs(next) < 1e-18) {
                    break;
                }
                term = next;
                double signed = k % 4 < 2 ? term : -term;
                if (k % 2 == 0) {
                    p += signed;
                } else {
                    q += signed;
                }
            }
            double scale = Math.sqrt(2 / (Math.PI * x));
            y[n] = scale * (n == 0 ? p * sin0 + q * cos0 : q * sin0 - p * cos0);
        }
        return y;
    }
}
