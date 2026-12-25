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

import org.apache.commons.math3.exception.MathIllegalArgumentException;
import org.apache.commons.math3.exception.MathIllegalStateException;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * A function that calculates a number. It is #VALUE! if the number of arguments is wrong, and #NUM! if the
 * result is not a finite number.
 */
public final class StatisticalFunction implements Function, FreeRefFunction {

    /** the calculation of a function, without the handling of errors and of the number of arguments */
    @FunctionalInterface
    interface Calculation {
        double calculate(Args args) throws EvaluationException;
    }

    private final int minArgs;
    private final int maxArgs;
    private final Calculation calculation;

    StatisticalFunction(int minArgs, int maxArgs, Calculation calculation) {
        this.minArgs = minArgs;
        this.maxArgs = maxArgs;
        this.calculation = calculation;
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length < minArgs || args.length > maxArgs) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            double result = calculation.calculate(new Args(args, srcRowIndex, srcColumnIndex));
            NumericFunction.checkValue(result);
            // adding 0 turns -0 into 0
            return new NumberEval(result + 0.0);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        } catch (MathIllegalArgumentException | MathIllegalStateException e) {
            // extreme arguments for which the library does not find a result
            return ErrorEval.NUM_ERROR;
        }
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        return evaluate(args, ec.getRowIndex(), ec.getColumnIndex());
    }

    /**
     * @throws EvaluationException (#NUM!) if the condition is not met
     */
    static void check(boolean condition) throws EvaluationException {
        check(condition, ErrorEval.NUM_ERROR);
    }

    static void check(boolean condition, ErrorEval error) throws EvaluationException {
        if (!condition) {
            throw new EvaluationException(error);
        }
    }

    /** the most degrees of freedom that Excel takes */
    static final double MAX_DEGREES = 1e10;

    /** the arguments of a call */
    static final class Args {
        private final ValueEval[] args;
        private final int row;
        private final int column;

        private Args(ValueEval[] args, int row, int column) {
            this.args = args;
            this.row = row;
            this.column = column;
        }

        boolean has(int index) {
            return index < args.length;
        }

        ValueEval get(int index) throws EvaluationException {
            if (args[index] == MissingArgEval.instance) {
                throw new EvaluationException(ErrorEval.VALUE_INVALID);
            }
            return args[index];
        }

        /** an argument that is 0 if it is left empty */
        double number(int index) throws EvaluationException {
            if (args[index] == MissingArgEval.instance) {
                return 0;
            }
            return OperandResolver.coerceValueToDouble(OperandResolver.getSingleValue(args[index], row, column));
        }

        double number(int index, double defaultValue) throws EvaluationException {
            return has(index) ? number(index) : defaultValue;
        }

        double positive(int index) throws EvaluationException {
            double number = number(index);
            check(number > 0);
            return number;
        }

        double notNegative(int index) throws EvaluationException {
            double number = number(index);
            check(number >= 0);
            return number;
        }

        /** a number from 0 to 1 */
        double probability(int index) throws EvaluationException {
            double number = number(index);
            check(number >= 0 && number <= 1);
            return number;
        }

        /** a number that is truncated to an integer */
        double integer(int index) throws EvaluationException {
            double number = number(index);
            return number < 0 ? Math.ceil(number) : Math.floor(number);
        }

        /**
         * a number that is truncated to an integer from min to 2147483646, the largest count that Excel takes;
         * a negative number is an error although it is truncated to 0
         */
        int count(int index, int min) throws EvaluationException {
            double number = number(index);
            check(number >= min);
            number = Math.floor(number);
            check(number < Integer.MAX_VALUE);
            return (int) number;
        }

        /** a number of at least min that is truncated to an integer, which has no upper limit */
        double largeCount(int index, int min) throws EvaluationException {
            double number = number(index);
            check(number >= min);
            return Math.floor(number);
        }

        /** degrees of freedom */
        double degrees(int index) throws EvaluationException {
            double degrees = integer(index);
            check(degrees >= 1 && degrees <= MAX_DEGREES);
            return degrees;
        }

        boolean bool(int index) throws EvaluationException {
            return NormDist.evaluateCumulative(args[index], row, column);
        }

        /** the numbers of an argument; text, logical values and empty cells are left out of those of an area */
        double[] numbers(int index) throws EvaluationException {
            return AggregateFunction.ValueCollector.collectValues(get(index));
        }
    }
}
