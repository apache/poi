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

import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.FreeRefFunction;

/**
 * Reads and checks the arguments of the financial functions.
 */
final class FinancialArgs {

    /** the calculation of a function, without the handling of errors and of the number of arguments */
    @FunctionalInterface
    interface Calculation {
        double calculate(FinancialArgs args) throws EvaluationException;
    }

    private final ValueEval[] args;
    private final int row;
    private final int column;

    private FinancialArgs(ValueEval[] args, OperationEvaluationContext ec) {
        this.args = args;
        this.row = ec.getRowIndex();
        this.column = ec.getColumnIndex();
    }

    /**
     * @return a function that is #VALUE! unless it has between minArgs and maxArgs arguments, and #NUM! if
     *      its result is not a finite number
     */
    static FreeRefFunction function(int minArgs, int maxArgs, Calculation calculation) {
        return (args, ec) -> {
            if (args.length < minArgs || args.length > maxArgs) {
                return ErrorEval.VALUE_INVALID;
            }
            try {
                double result = calculation.calculate(new FinancialArgs(args, ec));
                check(!Double.isNaN(result) && !Double.isInfinite(result));
                return new NumberEval(result);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        };
    }

    /**
     * @throws EvaluationException (#NUM!) if the condition is not met
     */
    static void check(boolean condition) throws EvaluationException {
        if (!condition) {
            throw new EvaluationException(ErrorEval.NUM_ERROR);
        }
    }

    private boolean isOmitted(int index) {
        return index >= args.length || args[index] == MissingArgEval.instance;
    }

    /** an argument that is 0 if it is left empty */
    double number(int index) throws EvaluationException {
        return number(index, 0);
    }

    double number(int index, double defaultValue) throws EvaluationException {
        if (isOmitted(index)) {
            return defaultValue;
        }
        return OperandResolver.coerceValueToDouble(OperandResolver.getSingleValue(args[index], row, column));
    }

    /** a number that is truncated to an integer */
    int integer(int index, int defaultValue) throws EvaluationException {
        return OperandResolver.coerceDoubleToInt(number(index, defaultValue));
    }

    /** a date, as a whole Excel serial number */
    int date(int index) throws EvaluationException {
        check(!isOmitted(index));
        return (int) Math.floor(ArgumentsEvaluator.instance.evaluateDateArg(args[index], row, column));
    }

    /** the day count basis: 0 (the default) to 4 */
    int basis(int index) throws EvaluationException {
        int basis = integer(index, 0);
        check(basis >= 0 && basis <= 4);
        return basis;
    }

    /** the number of coupons a year: 1, 2 or 4 */
    int frequency(int index) throws EvaluationException {
        int frequency = integer(index, 0);
        check(frequency == 1 || frequency == 2 || frequency == 4);
        return frequency;
    }

    /** @return all the numbers of an area, a reference or a single value */
    double[] numbers(int index) throws EvaluationException {
        List<ValueEval> values = values(index);
        double[] numbers = new double[values.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = OperandResolver.coerceValueToDouble(checkNotError(values.get(i)));
        }
        return numbers;
    }

    /** @return all the dates of an area, a reference or a single value */
    int[] dates(int index) throws EvaluationException {
        List<ValueEval> values = values(index);
        int[] dates = new int[values.size()];
        for (int i = 0; i < dates.length; i++) {
            dates[i] = (int) Math.floor(
                    ArgumentsEvaluator.instance.evaluateDateArg(checkNotError(values.get(i)), row, column));
        }
        return dates;
    }

    private List<ValueEval> values(int index) throws EvaluationException {
        check(!isOmitted(index));
        List<ValueEval> values = new ArrayList<>();
        ValueEval arg = args[index];
        if (arg instanceof TwoDEval area) {
            for (int r = 0; r < area.getHeight(); r++) {
                for (int c = 0; c < area.getWidth(); c++) {
                    values.add(area.getValue(r, c));
                }
            }
        } else if (arg instanceof RefEval ref) {
            values.add(ref.getInnerValueEval(ref.getFirstSheetIndex()));
        } else {
            values.add(arg);
        }
        return values;
    }

    private static ValueEval checkNotError(ValueEval value) throws EvaluationException {
        if (value instanceof ErrorEval error) {
            throw new EvaluationException(error);
        }
        return value;
    }
}
