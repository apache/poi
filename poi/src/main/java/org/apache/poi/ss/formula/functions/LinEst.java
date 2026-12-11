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

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * LINEST and LOGEST (known_y's, [known_x's], [const], [stats]): the line, or the exponential curve, that fits the
 * known values best, by the method of least squares. The result is an array: the first row has the coefficients, with
 * the one of the first variable next to last, and the constant last. With stats, there are rows below it with
 * <ul>
 * <li>the standard errors of those</li>
 * <li>r squared, and the standard error of y</li>
 * <li>F, and the degrees of freedom</li>
 * <li>the regression sum of squares, and the residual sum of squares</li>
 * </ul>
 * and #N/A in the rest of the cells.
 */
public final class LinEst implements Function {
    public static final Function LINEST = new LinEst(false);
    public static final Function LOGEST = new LinEst(true);

    /** a variable is redundant if less of it than this is independent of the others */
    private static final double REDUNDANT = 1e-9;

    private final boolean isExponential;

    private LinEst(boolean isExponential) {
        this.isExponential = isExponential;
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length < 1 || args.length > 4) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            double[][] yArray = Trend.evalToArray(args[0]);
            double[][] xArray = args.length < 2 ? new double[0][0] : Trend.evalToArray(args[1]);
            if (yArray.length == 0) {
                return ErrorEval.VALUE_INVALID;
            }
            boolean hasConstant = flag(args, 2, true, srcRowIndex, srcColumnIndex);
            boolean hasStats = flag(args, 3, false, srcRowIndex, srcColumnIndex);

            double[] y = flatten(yArray);
            if (isExponential) {
                for (int i = 0; i < y.length; i++) {
                    if (y[i] <= 0) {
                        return ErrorEval.NUM_ERROR;
                    }
                    y[i] = Math.log(y[i]);
                }
            }
            double[][] variables = variables(xArray, yArray);
            ValueEval[][] rows = new Regression(y, variables, hasConstant).rows(hasStats, isExponential);
            int width = variables.length + 1;
            ValueEval[] values = new ValueEval[rows.length * width];
            Arrays.fill(values, ErrorEval.NA);
            for (int r = 0; r < rows.length; r++) {
                System.arraycopy(rows[r], 0, values, r * width, rows[r].length);
            }
            return new CacheAreaEval(srcRowIndex, srcColumnIndex,
                    srcRowIndex + rows.length - 1, srcColumnIndex + width - 1, values);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static boolean flag(ValueEval[] args, int index, boolean defaultValue, int row, int column)
            throws EvaluationException {
        if (index >= args.length || args[index] == MissingArgEval.instance) {
            return defaultValue;
        }
        Boolean flag = OperandResolver.coerceValueToBoolean(
                OperandResolver.getSingleValue(args[index], row, column), false);
        return flag != null && flag;
    }

    private static double[] flatten(double[][] array) {
        return Arrays.stream(array).flatMapToDouble(Arrays::stream).toArray();
    }

    /** @return the values of each of the variables */
    private static double[][] variables(double[][] x, double[][] y) throws EvaluationException {
        int height = y.length;
        int width = y[0].length;
        if (x.length == 0) {
            double[] counting = new double[height * width];
            Arrays.setAll(counting, i -> i + 1);
            return new double[][]{counting};
        }
        if (x.length == height && x[0].length == width) {
            return new double[][]{flatten(x)};
        }
        if (height == 1 && x[0].length == width) {
            return x;
        }
        if (width == 1 && x.length == height) {
            double[][] columns = new double[x[0].length][height];
            for (int c = 0; c < columns.length; c++) {
                for (int r = 0; r < height; r++) {
                    columns[c][r] = x[r][c];
                }
            }
            return columns;
        }
        throw new EvaluationException(ErrorEval.REF_INVALID);
    }

    private static final class Regression {
        private final boolean hasConstant;
        private final double[] coefficients;
        /** relative to the standard error of y */
        private final double[] errors;
        private final double constant;
        private final double constantError;
        private final int rank;
        private final int degreesOfFreedom;
        private double regressionSum;
        private double residualSum;

        Regression(double[] y, double[][] variables, boolean hasConstant) {
            this.hasConstant = hasConstant;
            int n = y.length;
            int k = variables.length;
            double yMean = hasConstant ? mean(y) : 0;
            double[] xMeans = new double[k];

            // the Gram-Schmidt process makes orthonormal vectors q of the variables, less their means, so that
            // each variable is the sum of r[i][j] * q[i]. Like Excel, always take the longest vector that is left
            // next, which decides which of the variables are redundant.
            double[][] rest = new double[k][n];
            double[] minimum = new double[k];
            for (int j = 0; j < k; j++) {
                xMeans[j] = hasConstant ? mean(variables[j]) : 0;
                for (int i = 0; i < n; i++) {
                    rest[j][i] = variables[j][i] - xMeans[j];
                }
                minimum[j] = Math.max(length(variables[j]) * 1e-14, length(rest[j]) * REDUNDANT);
            }
            double[][] q = new double[k][];
            double[][] r = new double[k][k];
            // the variables that are not redundant, in the order of the vectors
            int[] order = new int[k];
            int vectors = 0;
            while (vectors < k) {
                int longest = -1;
                double longestLength = 0;
                for (int j = 0; j < k; j++) {
                    double length = rest[j] == null ? 0 : length(rest[j]);
                    if (length <= (rest[j] == null ? 0 : minimum[j])) {
                        rest[j] = null;
                    } else if (length > longestLength) {
                        longest = j;
                        longestLength = length;
                    }
                }
                if (longest < 0) {
                    break;
                }
                double[] v = rest[longest];
                rest[longest] = null;
                for (int i = 0; i < n; i++) {
                    v[i] /= longestLength;
                }
                r[vectors][longest] = longestLength;
                q[vectors] = v;
                order[vectors] = longest;
                vectors++;
                for (int j = 0; j < k; j++) {
                    if (rest[j] != null) {
                        // the second time is for what rounding left
                        for (int pass = 0; pass < 2; pass++) {
                            for (int i = 0; i < vectors; i++) {
                                double part = dot(q[i], rest[j]);
                                r[i][j] += part;
                                addTimes(rest[j], -part, q[i]);
                            }
                        }
                    }
                }
            }
            rank = vectors;
            degreesOfFreedom = n - rank - (hasConstant ? 1 : 0);

            // the inverse of r, with the variables in the order of the vectors
            double[][] inverse = new double[rank][rank];
            for (int j = 0; j < rank; j++) {
                inverse[j][j] = 1 / r[j][order[j]];
                for (int i = j - 1; i >= 0; i--) {
                    double sum = 0;
                    for (int m = i + 1; m <= j; m++) {
                        sum += r[i][order[m]] * inverse[m][j];
                    }
                    inverse[i][j] = -sum / r[i][order[i]];
                }
            }

            coefficients = new double[k];
            errors = new double[k];
            double[] residuals = new double[n];
            for (int i = 0; i < n; i++) {
                residuals[i] = y[i] - yMean;
            }
            double meanError = hasConstant ? 1.0 / n : 0;
            double constantValue = yMean;
            for (int j = 0; j < rank; j++) {
                double part = dot(q[j], residuals);
                addTimes(residuals, -part, q[j]);
                regressionSum += part * part;
                double meanPart = 0;
                for (int i = 0; i <= j; i++) {
                    coefficients[order[i]] += inverse[i][j] * part;
                    errors[order[i]] += inverse[i][j] * inverse[i][j];
                    meanPart += inverse[i][j] * xMeans[order[i]];
                }
                meanError += meanPart * meanPart;
            }
            for (int j = 0; j < k; j++) {
                constantValue -= coefficients[j] * xMeans[j];
                errors[j] = Math.sqrt(errors[j]);
            }
            constant = constantValue;
            constantError = Math.sqrt(meanError);
            // without degrees of freedom, the rest is only a matter of rounding
            residualSum = degreesOfFreedom == 0 ? 0 : dot(residuals, residuals);
        }

        ValueEval[][] rows(boolean hasStats, boolean isExponential) {
            int k = coefficients.length;
            ValueEval[][] rows = new ValueEval[hasStats ? 5 : 1][2];
            rows[0] = new ValueEval[k + 1];
            for (int j = 0; j < k; j++) {
                rows[0][k - 1 - j] = number(isExponential ? Math.exp(coefficients[j]) : coefficients[j]);
            }
            rows[0][k] = number(isExponential ? Math.exp(constant) : constant);
            if (hasStats) {
                double yError = degreesOfFreedom == 0 ? 0 : Math.sqrt(residualSum / degreesOfFreedom);
                rows[1] = new ValueEval[k + 1];
                for (int j = 0; j < k; j++) {
                    rows[1][k - 1 - j] = number(errors[j] * yError);
                }
                rows[1][k] = hasConstant ? number(constantError * yError) : ErrorEval.NA;
                double total = regressionSum + residualSum;
                rows[2][0] = number(total == 0 ? 1 : regressionSum / total);
                rows[2][1] = number(yError);
                rows[3][0] = number(regressionSum / rank / (residualSum / degreesOfFreedom));
                rows[3][1] = number(degreesOfFreedom);
                rows[4][0] = number(regressionSum);
                rows[4][1] = number(residualSum);
            }
            return rows;
        }

        private static ValueEval number(double value) {
            return Double.isNaN(value) || Double.isInfinite(value) ? ErrorEval.NUM_ERROR : new NumberEval(value);
        }

        private static double mean(double[] values) {
            return Arrays.stream(values).average().orElse(0);
        }

        private static double length(double[] vector) {
            return Math.sqrt(dot(vector, vector));
        }

        private static double dot(double[] a, double[] b) {
            double sum = 0;
            for (int i = 0; i < a.length; i++) {
                sum += a[i] * b[i];
            }
            return sum;
        }

        private static void addTimes(double[] a, double factor, double[] b) {
            for (int i = 0; i < a.length; i++) {
                a[i] += factor * b[i];
            }
        }
    }
}
