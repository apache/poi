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

import org.apache.commons.math3.distribution.BinomialDistribution;
import org.apache.commons.math3.distribution.HypergeometricDistribution;
import org.apache.commons.math3.special.Gamma;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.functions.StatisticalFunction.Args;
import org.apache.poi.ss.formula.functions.StatisticalFunction.Calculation;

import static org.apache.poi.ss.formula.functions.StatisticalFunction.check;

/**
 * The functions of probability distributions, other than the normal, Poisson and t distributions that have
 * classes of their own.
 */
public final class DistributionFunctions {

    private DistributionFunctions() {
        // no instances of this class
    }

    // beta

    public static final StatisticalFunction BETADIST = function(3, 5, args -> betaDist(args, 3, true));
    public static final StatisticalFunction BETA_DIST = function(4, 6, args -> betaDist(args, 4, args.bool(3)));
    public static final StatisticalFunction BETA_INV = function(3, 5, args -> {
        double p = args.probability(0);
        check(p > 0 && p < 1);
        double a = args.positive(1);
        double b = args.positive(2);
        double low = args.number(3, 0);
        double high = args.number(4, 1);
        check(low < high);
        return low + (high - low) * Distributions.betaInverse(p, a, b);
    });

    private static double betaDist(Args args, int lowIndex, boolean cumulative) throws EvaluationException {
        double x = args.number(0);
        double a = args.positive(1);
        double b = args.positive(2);
        double low = args.number(lowIndex, 0);
        double high = args.number(lowIndex + 1, 1);
        check(low < high && x >= low && x <= high);
        double scaled = (x - low) / (high - low);
        // Excel has no density at an end where it is neither 0 nor infinite, if the ends are 0 and 1
        check(cumulative || low != 0 || high != 1 || !(x == 0 && a == 1 || x == 1 && b == 1));
        return cumulative ? Distributions.beta(scaled, a, b) : Distributions.betaDensity(scaled, a, b) / (high - low);
    }

    // binomial

    public static final StatisticalFunction BINOM_DIST = function(4, 4, args -> {
        int successes = args.count(0, 0);
        int trials = args.count(1, 0);
        double p = args.probability(2);
        check(successes <= trials);
        return args.bool(3) ? binomial(successes, trials, p) : binomialDensity(successes, trials, p);
    });
    public static final StatisticalFunction BINOM_DIST_RANGE = function(3, 4, args -> {
        int trials = args.count(0, 0);
        double p = args.probability(1);
        int from = args.count(2, 0);
        int to = args.has(3) ? args.count(3, from) : from;
        check(to <= trials);
        if (to - from > 1000) {
            return binomial(to, trials, p) - binomial(from - 1, trials, p);
        }
        double sum = 0;
        for (int i = from; i <= to; i++) {
            sum += binomialDensity(i, trials, p);
        }
        return Math.min(sum, 1);
    });
    public static final StatisticalFunction BINOM_INV = function(3, 3, args -> {
        int trials = args.count(0, 0);
        double p = args.positive(1);
        check(p < 1);
        double alpha = args.positive(2);
        check(alpha < 1);
        // the cumulative probability is calculated to about this precision
        double target = alpha * (1 - 1e-13);
        int low = 0;
        int high = trials;
        while (low < high) {
            int middle = low + (high - low) / 2;
            if (binomial(middle, trials, p) >= target) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return low;
    });

    private static double binomial(int successes, int trials, double p) {
        if (successes < 0) {
            return 0;
        }
        return successes >= trials ? 1 : Distributions.beta(1 - p, (double) trials - successes, successes + 1.0);
    }

    private static double binomialDensity(int successes, int trials, double p) {
        return new BinomialDistribution(null, trials, p).probability(successes);
    }

    public static final StatisticalFunction NEGBINOMDIST = function(3, 3, args -> negativeBinomial(args, false));
    public static final StatisticalFunction NEGBINOM_DIST = function(4, 4,
            args -> negativeBinomial(args, args.bool(3)));

    private static double negativeBinomial(Args args, boolean cumulative) throws EvaluationException {
        // unlike those of the binomial distribution, the counts have no limit in Excel
        double failures = args.largeCount(0, 0);
        double successes = args.largeCount(1, 1);
        double p = args.positive(2);
        check(p < 1);
        if (cumulative) {
            return Distributions.beta(p, successes, failures + 1.0);
        }
        double trials = failures + successes;
        double density = trials < Integer.MAX_VALUE ? binomialDensity((int) successes, (int) trials, p)
                : Distributions.binomialDensity(successes, trials, p);
        return density * successes / trials;
    }

    // chi-squared

    public static final StatisticalFunction CHISQ_DIST = function(3, 3, args -> {
        double x = args.notNegative(0);
        double shape = args.degrees(1) / 2;
        return args.bool(2) ? Distributions.gammaLower(x / 2, shape) : Distributions.gammaDensity(x / 2, shape) / 2;
    });
    public static final StatisticalFunction CHISQ_DIST_RT = function(2, 2,
            args -> chiSquaredUpper(args.notNegative(0), args.degrees(1)));
    public static final StatisticalFunction CHISQ_INV = function(2, 2,
            args -> 2 * Distributions.gammaInverse(args.probability(0), args.degrees(1) / 2, false));
    public static final StatisticalFunction CHISQ_INV_RT = function(2, 2,
            args -> 2 * Distributions.gammaInverse(args.probability(0), args.degrees(1) / 2, true));

    static double chiSquaredUpper(double x, double degrees) {
        return Distributions.gammaUpper(x / 2, degrees / 2);
    }

    // confidence intervals

    public static final StatisticalFunction CONFIDENCE_NORM = function(3, 3, args -> {
        double alpha = args.positive(0);
        check(alpha < 1);
        double stdev = args.positive(1);
        return -NormInv.inverse(alpha / 2, 0, 1) * stdev / Math.sqrt(args.largeCount(2, 1));
    });
    public static final StatisticalFunction CONFIDENCE_T = function(3, 3, args -> {
        double alpha = args.positive(0);
        check(alpha < 1);
        double stdev = args.positive(1);
        double size = args.largeCount(2, 1);
        check(size > 1, ErrorEval.DIV_ZERO);
        check(size - 1 <= StatisticalFunction.MAX_DEGREES);
        return Distributions.tInverseTwoTails(alpha, size - 1) * stdev / Math.sqrt(size);
    });

    // error function

    public static final StatisticalFunction ERF = function(1, 2, args -> {
        double x = Distributions.erf(args.number(0));
        return args.has(1) ? Distributions.erf(args.number(1)) - x : x;
    });
    public static final StatisticalFunction ERF_PRECISE = function(1, 1, args -> Distributions.erf(args.number(0)));
    public static final StatisticalFunction ERFC = function(1, 1, args -> Distributions.erfc(args.number(0)));

    // exponential

    public static final StatisticalFunction EXPON_DIST = function(3, 3, args -> {
        double x = args.notNegative(0);
        double lambda = args.positive(1);
        return args.bool(2) ? -Math.expm1(-lambda * x) : lambda * Math.exp(-lambda * x);
    });

    // F

    public static final StatisticalFunction F_DIST = function(4, 4, args -> {
        double x = args.notNegative(0);
        double df1 = args.degrees(1);
        double df2 = args.degrees(2);
        return args.bool(3) ? Distributions.fLower(x, df1, df2) : Distributions.fDensity(x, df1, df2);
    });
    public static final StatisticalFunction F_DIST_RT = function(3, 3,
            args -> Distributions.fUpper(args.notNegative(0), args.degrees(1), args.degrees(2)));
    public static final StatisticalFunction F_INV = function(3, 3,
            args -> Distributions.fInverse(args.probability(0), args.degrees(1), args.degrees(2), false));
    public static final StatisticalFunction F_INV_RT = function(3, 3,
            args -> Distributions.fInverse(args.probability(0), args.degrees(1), args.degrees(2), true));

    // Fisher transformation

    public static final StatisticalFunction FISHER = function(1, 1, args -> {
        double x = args.number(0);
        check(x > -1 && x < 1);
        return (Math.log1p(x) - Math.log1p(-x)) / 2;
    });
    public static final StatisticalFunction FISHERINV = function(1, 1, args -> Math.tanh(args.number(0)));

    // gamma

    public static final StatisticalFunction GAMMA = function(1, 1, args -> {
        double x = args.number(0);
        check(x > 0 || x != Math.floor(x));
        return gamma(x);
    });
    public static final StatisticalFunction GAMMALN = function(1, 1, args -> Gamma.logGamma(args.positive(0)));
    public static final StatisticalFunction GAMMA_DIST = function(4, 4, args -> {
        double x = args.notNegative(0);
        double shape = args.positive(1);
        double scale = args.positive(2);
        boolean cumulative = args.bool(3);
        // Excel has no density at 0 for the exponential distribution, where it is neither 0 nor infinite
        check(cumulative || x > 0 || shape != 1);
        return cumulative ? Distributions.gammaLower(x / scale, shape)
                : Distributions.gammaDensity(x / scale, shape) / scale;
    });
    public static final StatisticalFunction GAMMA_INV = function(3, 3, args -> {
        double p = args.probability(0);
        double shape = args.positive(1);
        return args.positive(2) * Distributions.gammaInverse(p, shape, false);
    });

    // hypergeometric

    public static final StatisticalFunction HYPGEOMDIST = function(4, 4, args -> hypergeometric(args, false));
    public static final StatisticalFunction HYPGEOM_DIST = function(5, 5,
            args -> hypergeometric(args, args.bool(4)));

    private static double hypergeometric(Args args, boolean cumulative) throws EvaluationException {
        int sampleSuccesses = args.count(0, 0);
        int sample = args.count(1, 0);
        int successes = args.count(2, 0);
        int population = args.count(3, 0);
        int lowest = Math.max(0, sample - (population - successes));
        check(sample <= population && successes <= population);
        // fewer successes than are possible have a probability of 0, but more of them are an error
        check(sampleSuccesses <= Math.min(sample, successes));
        if (lowest == Math.min(sample, successes)) {
            // only one number of successes is possible, for which commons-math has no probability
            return sampleSuccesses == lowest ? 1 : 0;
        }
        HypergeometricDistribution distribution =
                new HypergeometricDistribution(null, population, successes, sample);
        double sum = 0;
        for (int i = cumulative ? lowest : sampleSuccesses; i <= sampleSuccesses; i++) {
            sum += distribution.probability(i);
        }
        return Math.min(sum, 1);
    }

    // lognormal

    public static final StatisticalFunction LOGNORMDIST = function(3, 3, args -> logNormal(args, true));
    public static final StatisticalFunction LOGNORM_DIST = function(4, 4, args -> logNormal(args, args.bool(3)));
    public static final StatisticalFunction LOGNORM_INV = function(3, 3, args -> {
        double p = args.positive(0);
        check(p < 1);
        double mean = args.number(1);
        return Math.exp(NormInv.inverse(p, mean, args.positive(2)));
    });

    private static double logNormal(Args args, boolean cumulative) throws EvaluationException {
        double x = args.positive(0);
        double mean = args.number(1);
        double probability = NormDist.probability(Math.log(x), mean, args.positive(2), cumulative);
        return cumulative ? probability : probability / x;
    }

    // standard normal

    public static final StatisticalFunction GAUSS = function(1, 1,
            args -> Distributions.erf(args.number(0) / Math.sqrt(2)) / 2);
    public static final StatisticalFunction PHI = function(1, 1,
            args -> NormDist.probability(args.number(0), 0, 1, false));

    // permutations

    public static final StatisticalFunction PERMUT = function(2, 2, args -> {
        double number = args.count(0, 0);
        double chosen = args.count(1, 0);
        check(chosen <= number);
        double result = 1;
        for (double i = 0; i < chosen && !Double.isInfinite(result); i++) {
            result *= number - i;
        }
        return result;
    });
    public static final StatisticalFunction PERMUTATIONA = function(2, 2, args -> {
        double number = args.count(0, 0);
        // a number chosen from -1 to 0 is truncated to 0, unlike that of PERMUT
        double chosen = args.integer(1);
        check(chosen >= 0 && chosen < Integer.MAX_VALUE);
        return Math.pow(number, chosen);
    });

    // inverse of t

    public static final StatisticalFunction T_INV = function(2, 2, args -> {
        double p = args.positive(0);
        check(p < 1);
        return Distributions.tInverse(p, args.degrees(1));
    });
    public static final StatisticalFunction T_INV_2T = function(2, 2, args -> {
        double p = args.positive(0);
        check(p <= 1);
        return Distributions.tInverseTwoTails(p, args.degrees(1));
    });

    // Weibull

    public static final StatisticalFunction WEIBULL_DIST = function(4, 4, args -> {
        double x = args.notNegative(0);
        double shape = args.positive(1);
        double scale = args.positive(2);
        double power = Math.pow(x / scale, shape);
        boolean cumulative = args.bool(3);
        if (x == 0 && !cumulative) {
            // whatever the shape is, although the density at 0 is 0 only for a shape greater than 1
            return 0;
        }
        return cumulative ? -Math.expm1(-power)
                : shape / scale * Math.pow(x / scale, shape - 1) * Math.exp(-power);
    });

    /**
     * commons-math already returns infinity for arguments from about 142, and so 0 for arguments below about -142.
     * Excel has results up to 171.6243, and down to -170.99.
     */
    private static double gamma(double x) {
        if (x >= 172) {
            return Double.POSITIVE_INFINITY;
        }
        if (x < -140) {
            // gamma(x) = -pi / (x * sin(pi * x) * gamma(-x)), and sin(pi * x) only depends on the distance to a whole number
            double nearest = Math.rint(x);
            double sine = Math.sin(Math.PI * (x - nearest));
            if (nearest % 2 != 0) {
                sine = -sine;
            }
            // 0 where gamma(-x) is too large: Excel has 0 there too, as it has for all results below the normal numbers
            return -Math.PI / (x * sine * gamma(-x));
        }
        // gamma(x) = (x - 1) * gamma(x - 1)
        double reduced = x;
        double factor = 1;
        while (reduced > 140) {
            reduced--;
            factor *= reduced;
        }
        return factor * Gamma.gamma(reduced);
    }

    private static StatisticalFunction function(int minArgs, int maxArgs, Calculation calculation) {
        return new StatisticalFunction(minArgs, maxArgs, calculation);
    }
}
