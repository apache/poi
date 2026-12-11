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

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.ArrayFunction;
import org.apache.poi.ss.formula.functions.ArrayMode;
import org.apache.poi.ss.formula.functions.FreeRefFunction;

/**
 * Implementation of Excel function FILTER(): the rows or the columns of an array that are included.
 * <p>
 * <b>Syntax</b><br>
 * <b>FILTER</b>(<b>array</b>, <b>include</b>, <b>[if_empty]</b>)
 * <p>
 * <b>include</b> is a column as high as the array, to choose its rows, or a row as wide as the array, to choose its
 * columns. Excel gives #CALC! when nothing is included and there is no <b>if_empty</b>: POI has no such error and
 * gives #VALUE!.
 *
 * @see <a href="https://support.microsoft.com/en-us/office/filter-function-f4f7cb66-82eb-4767-8f7c-4877ad80c759">FILTER function</a>
 * @since 6.1.0
 */
final class FilterFunction implements FreeRefFunction, ArrayFunction, ArrayMode {

    static final FilterFunction instance = new FilterFunction();

    private FilterFunction() {
        // enforces singleton
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        return evaluateArray(args, ec.getRowIndex(), ec.getColumnIndex());
    }

    @Override
    public ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length < 2 || args.length > 3) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            TwoDEval array = toArray(args[0]);
            TwoDEval include = toArray(args[1]);
            int height = array.getHeight();
            int width = array.getWidth();
            boolean byRows;
            if (include.getWidth() == 1 && include.getHeight() == height) {
                byRows = true;
            } else if (include.getHeight() == 1 && include.getWidth() == width) {
                byRows = false;
            } else {
                return ErrorEval.VALUE_INVALID;
            }

            List<Integer> included = new ArrayList<>();
            for (int i = 0; i < (byRows ? height : width); i++) {
                if (isIncluded(byRows ? include.getValue(i, 0) : include.getValue(0, i))) {
                    included.add(i);
                }
            }
            if (included.isEmpty()) {
                if (args.length < 3 || args[2] == MissingArgEval.instance) {
                    return ErrorEval.VALUE_INVALID;
                }
                return args[2] instanceof RefEval
                        ? OperandResolver.getSingleValue(args[2], srcRowIndex, srcColumnIndex) : args[2];
            }

            int resultHeight = byRows ? included.size() : height;
            int resultWidth = byRows ? width : included.size();
            ValueEval[] values = new ValueEval[resultHeight * resultWidth];
            for (int r = 0; r < resultHeight; r++) {
                for (int c = 0; c < resultWidth; c++) {
                    ValueEval value = byRows ? array.getValue(included.get(r), c) : array.getValue(r, included.get(c));
                    // like the other dynamic arrays of Excel, an empty cell gives 0
                    values[r * resultWidth + c] = value == BlankEval.instance ? NumberEval.ZERO : value;
                }
            }
            if (values.length == 1) {
                return values[0];
            }
            return new CacheAreaEval(srcRowIndex, srcColumnIndex,
                    srcRowIndex + resultHeight - 1, srcColumnIndex + resultWidth - 1, values);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static TwoDEval toArray(ValueEval eval) {
        if (eval instanceof TwoDEval twoDEval) {
            return twoDEval;
        }
        if (eval instanceof RefEval refEval) {
            return refEval.offset(0, 0, 0, 0);
        }
        return new CacheAreaEval(0, 0, 0, 0, new ValueEval[]{eval});
    }

    private static boolean isIncluded(ValueEval value) throws EvaluationException {
        if (value instanceof ErrorEval error) {
            throw new EvaluationException(error);
        }
        if (value instanceof BoolEval bool) {
            return bool.getBooleanValue();
        }
        if (value instanceof NumericValueEval number) {
            return number.getNumberValue() != 0;
        }
        if (value == BlankEval.instance || value == MissingArgEval.instance) {
            return false;
        }
        // text
        throw EvaluationException.invalidValue();
    }
}
