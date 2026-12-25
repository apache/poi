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

import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.ThreeDEval;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.util.ExcelArithmetic;

/**
 * The arguments of an engineering function. Unlike most functions, the older ones of these do not take
 * TRUE and FALSE for numbers.
 */
final class EngineeringArgs {

    interface Body {
        ValueEval evaluate(EngineeringArgs args) throws EvaluationException;
    }

    interface NumberBody {
        double evaluate(EngineeringArgs args) throws EvaluationException;
    }

    interface ValueConsumer {
        void accept(ValueEval value) throws EvaluationException;
    }

    private final ValueEval[] args;
    private final OperationEvaluationContext ec;

    private EngineeringArgs(ValueEval[] args, OperationEvaluationContext ec) {
        this.args = args;
        this.ec = ec;
    }

    static FreeRefFunction function(int minArgs, int maxArgs, Body body) {
        return (args, ec) -> {
            if (args.length < minArgs || args.length > maxArgs) {
                return ErrorEval.VALUE_INVALID;
            }
            try {
                return body.evaluate(new EngineeringArgs(args, ec));
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        };
    }

    static FreeRefFunction numberFunction(int minArgs, int maxArgs, NumberBody body) {
        return function(minArgs, maxArgs, args -> {
            double result = body.evaluate(args);
            NumericFunction.checkValue(result);
            return new NumberEval(result);
        });
    }

    int count() {
        return args.length;
    }

    int row() {
        return ec.getRowIndex();
    }

    int column() {
        return ec.getColumnIndex();
    }

    /** @return whether there is an argument at this index, which is not an empty one */
    boolean has(int index) {
        return index < args.length && args[index] != MissingArgEval.instance;
    }

    ValueEval value(int index) throws EvaluationException {
        return OperandResolver.getSingleValue(args[index], ec.getRowIndex(), ec.getColumnIndex());
    }

    /** a number, for which TRUE and FALSE are accepted */
    double number(int index) throws EvaluationException {
        return finite(OperandResolver.coerceValueToDouble(value(index)));
    }

    /** a number, for which TRUE and FALSE are not accepted */
    double strictNumber(int index) throws EvaluationException {
        return strictNumber(value(index));
    }

    static double strictNumber(ValueEval value) throws EvaluationException {
        if (value instanceof BoolEval) {
            throw EvaluationException.invalidValue();
        }
        return finite(OperandResolver.coerceValueToDouble(value));
    }

    /** a number without its fraction */
    double strictInteger(int index) throws EvaluationException {
        return ExcelArithmetic.truncate(strictNumber(index));
    }

    /** text, for which TRUE and FALSE are not accepted */
    String strictText(int index) throws EvaluationException {
        ValueEval value = value(index);
        if (value instanceof BoolEval) {
            throw EvaluationException.invalidValue();
        }
        return text(value);
    }

    String text(int index) throws EvaluationException {
        return text(value(index));
    }

    private static String text(ValueEval value) {
        return value == MissingArgEval.instance || value == BlankEval.instance ? ""
                : OperandResolver.coerceValueToString(value);
    }

    /**
     * Calls the consumer with each value of an argument that may be an array or a range, except the blank cells.
     */
    void forEach(int index, ValueConsumer consumer) throws EvaluationException {
        forEach(index, false, consumer);
    }

    private void forEach(int index, boolean blankInRangeIsZero, ValueConsumer consumer) throws EvaluationException {
        ValueEval arg = args[index];
        if (arg instanceof TwoDEval area) {
            boolean blankIsZero = blankInRangeIsZero && (area.getReferencedHeight() > 1 || area.getWidth() > 1);
            // an area such as A:A is cut short at the last row in use. The rows after it are all the same, so one
            // of them stands for the others
            int rows = blankIsZero ? Math.min(area.getHeight() + 1, area.getReferencedHeight()) : area.getHeight();
            // an area of several sheets, such as Sheet1:Sheet3!A1:A3, has these cells in each of the sheets
            ThreeDEval sheets = area instanceof ThreeDEval threeD ? threeD : null;
            int firstSheet = sheets == null ? 0 : sheets.getFirstSheetIndex();
            int lastSheet = sheets == null ? 0 : sheets.getLastSheetIndex();
            for (int s = firstSheet; s <= lastSheet; s++) {
                for (int r = 0; r < rows; r++) {
                    for (int c = 0; c < area.getWidth(); c++) {
                        ValueEval value = sheets == null ? area.getValue(r, c) : sheets.getValue(s, r, c);
                        accept(blankIsZero && value == BlankEval.instance ? NumberEval.ZERO : value, consumer);
                    }
                }
            }
        } else if (arg instanceof RefEval ref) {
            for (int s = ref.getFirstSheetIndex(); s <= ref.getLastSheetIndex(); s++) {
                accept(ref.getInnerValueEval(s), consumer);
            }
        } else {
            accept(arg, consumer);
        }
    }

    /**
     * The numbers of all arguments without their fractions, for GCD and LCM. In a range of more than one cell,
     * a blank cell is 0. A reference to a single blank cell is left out, as an empty argument is.
     *
     * @throws EvaluationException with the first error or text among the arguments, otherwise with #NUM! if a number
     *      is negative or larger than max, or with #VALUE! if there is no number
     */
    List<Long> wholeNumbers(long max) throws EvaluationException {
        List<Long> numbers = new ArrayList<>();
        boolean[] outOfRange = new boolean[1];
        for (int i = 0; i < args.length; i++) {
            forEach(i, true, value -> {
                double d = strictNumber(value);
                if (d < 0 || d > max) {
                    // not thrown yet: an error or a text in a later argument comes before it, as in Excel
                    outOfRange[0] = true;
                } else {
                    numbers.add((long) ExcelArithmetic.truncate(d));
                }
            });
        }
        check(!outOfRange[0]);
        check(!numbers.isEmpty(), ErrorEval.VALUE_INVALID);
        return numbers;
    }

    private static void accept(ValueEval value, ValueConsumer consumer) throws EvaluationException {
        if (value instanceof ErrorEval error) {
            throw new EvaluationException(error);
        }
        if (value != BlankEval.instance && value != MissingArgEval.instance) {
            consumer.accept(value);
        }
    }

    static void check(boolean condition) throws EvaluationException {
        check(condition, ErrorEval.NUM_ERROR);
    }

    static void check(boolean condition, ErrorEval error) throws EvaluationException {
        if (!condition) {
            throw new EvaluationException(error);
        }
    }

    private static double finite(double value) throws EvaluationException {
        NumericFunction.checkValue(value);
        return value;
    }
}
