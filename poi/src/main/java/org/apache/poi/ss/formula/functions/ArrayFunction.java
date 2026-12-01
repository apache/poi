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

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.FormulaParseException;
import org.apache.poi.ss.formula.eval.*;

import java.util.function.BiFunction;

/**
 * Common Interface for any excel built-in function that has implemented array formula functionality.
 */

public interface ArrayFunction {

    /**
     * @param args the evaluated function arguments.  Empty values are represented with
     * {@link BlankEval} or {@link MissingArgEval}, never {@code null}.
     * @param srcRowIndex row index of the cell containing the formula under evaluation
     * @param srcColumnIndex column index of the cell containing the formula under evaluation
     * @return The evaluated result, possibly an {@link ErrorEval}, never {@code null}.
     * <b>Note</b> - Excel uses the error code <i>#NUM!</i> instead of IEEE <i>NaN</i>, so when
     * numeric functions evaluate to {@link Double#NaN} be sure to translate the result to {@link
     * ErrorEval#NUM_ERROR}.
     */

    ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex);

    /**
     * Evaluate an array function with two arguments.
     *
     * @param arg0 the first function argument. Empty values are represented with
     *        {@link BlankEval} or {@link MissingArgEval}, never {@code null}
     * @param arg1 the first function argument. Empty values are represented with
     *      {@link BlankEval} or {@link MissingArgEval}, never {@code null}
     *
     * @param srcRowIndex row index of the cell containing the formula under evaluation
     * @param srcColumnIndex column index of the cell containing the formula under evaluation
     * @return The evaluated result, possibly an {@link ErrorEval}, never {@code null}.
     * <b>Note</b> - Excel uses the error code <i>#NUM!</i> instead of IEEE <i>NaN</i>, so when
     * numeric functions evaluate to {@link Double#NaN} be sure to translate the result to {@link
     * ErrorEval#NUM_ERROR}.
     */
    default ValueEval evaluateTwoArrayArgs(ValueEval arg0, ValueEval arg1, int srcRowIndex, int srcColumnIndex,
                                           BiFunction<ValueEval, ValueEval, ValueEval> evalFunc) {
        return _evaluateTwoArrayArgs(arg0, arg1, srcRowIndex, srcColumnIndex, evalFunc);
    }

    default ValueEval evaluateOneArrayArg(ValueEval arg0, int srcRowIndex, int srcColumnIndex,
                                          java.util.function.Function<ValueEval, ValueEval> evalFunc) {
        return _evaluateOneArrayArg(arg0, srcRowIndex, srcColumnIndex, evalFunc);
    }

    static ValueEval _evaluateTwoArrayArgs(ValueEval arg0, ValueEval arg1, int srcRowIndex, int srcColumnIndex,
        BiFunction<ValueEval, ValueEval, ValueEval> evalFunc) {
        int w1, w2, h1, h2;
        int a1FirstCol = 0, a1FirstRow = 0;
        if (arg0 instanceof AreaEval ae) {
            w1 = ae.getWidth();
            h1 = ae.getHeight();
            a1FirstCol = ae.getFirstColumn();
            a1FirstRow = ae.getFirstRow();
        } else if (arg0 instanceof RefEval ref){
            w1 = 1;
            h1 = 1;
            a1FirstCol = ref.getColumn();
            a1FirstRow = ref.getRow();
        } else {
            w1 = 1;
            h1 = 1;
        }
        int a2FirstCol = 0, a2FirstRow = 0;
        if (arg1 instanceof AreaEval ae) {
            w2 = ae.getWidth();
            h2 = ae.getHeight();
            a2FirstCol = ae.getFirstColumn();
            a2FirstRow = ae.getFirstRow();
        } else if (arg1 instanceof RefEval ref){
            w2 = 1;
            h2 = 1;
            a2FirstCol = ref.getColumn();
            a2FirstRow = ref.getRow();
        } else {
            w2 = 1;
            h2 = 1;
        }

        int width = Math.max(w1, w2);
        int height = Math.max(h1, h2);

        // an area that reaches the last row of the sheet is cut short at the last row in use: the
        // rows after that are all the same, so one of them is calculated, to stand for them all
        int referencedHeight = Math.max(referencedHeight(arg0), referencedHeight(arg1));
        int rows = referencedHeight > height ? height + 1 : height;

        ValueEval[] vals = new ValueEval[rows * width];

        int idx = 0;
        for(int i = 0; i < rows; i++){
            for(int j = 0; j < width; j++){
                ValueEval vA = element(arg0, a1FirstRow, a1FirstCol, i, j);
                ValueEval vB = element(arg1, a2FirstRow, a2FirstCol, i, j);
                if(vA instanceof ErrorEval){
                    vals[idx++] = vA;
                } else if (vB instanceof ErrorEval) {
                    vals[idx++] = vB;
                } else {
                    vals[idx++] = evalFunc.apply(vA, vB);
                }

            }
        }

        return result(srcRowIndex, srcColumnIndex, height, width, referencedHeight, vals);
    }

    /**
     * @return the number of rows that the argument refers to, which is more than its height
     * when it is an area that was cut short at the last row in use
     */
    private static int referencedHeight(ValueEval arg) {
        return arg instanceof AreaEval ae ? ae.getReferencedHeight() : 1;
    }

    /**
     * @return the value of the argument that goes with the element in row i and column j of
     * the result, or the error that it comes to
     */
    private static ValueEval element(ValueEval arg, int firstRow, int firstCol, int i, int j) {
        if (arg instanceof AreaEval ae && i >= ae.getHeight() && i < ae.getReferencedHeight()) {
            // a row that the area was cut short by
            int width = ae.getWidth();
            if (width == 1) {
                return ae.getRelativeValue(i, 0);
            }
            return j < width ? ae.getRelativeValue(i, j) : ErrorEval.VALUE_INVALID;
        }
        try {
            return OperandResolver.getSingleValue(arg, firstRow + i, firstCol + j);
        } catch (FormulaParseException e) {
            return ErrorEval.NAME_INVALID;
        } catch (EvaluationException e) {
            return e.getErrorEval();
        } catch (RuntimeException e) {
            if(e.getMessage().startsWith("Don't know how to evaluate name")){
                return ErrorEval.NAME_INVALID;
            } else {
                throw e;
            }
        }
    }

    /**
     * @param vals the rows of the result, followed by the row that stands for the rows after
     * them when {@code referencedHeight} is more than {@code height}
     */
    private static ValueEval result(int srcRowIndex, int srcColumnIndex, int height, int width,
            int referencedHeight, ValueEval[] vals) {
        if (referencedHeight <= height) {
            if (vals.length == 1) {
                return vals[0];
            }
            return new CacheAreaEval(srcRowIndex, srcColumnIndex, srcRowIndex + height - 1, srcColumnIndex + width - 1, vals);
        }
        ValueEval[] body = java.util.Arrays.copyOf(vals, height * width);
        ValueEval[] rest = java.util.Arrays.copyOfRange(vals, height * width, vals.length);
        return new CacheAreaEval(srcRowIndex, srcColumnIndex, srcRowIndex + height - 1, srcColumnIndex + width - 1,
                body, rest, referencedHeight);
    }


    static ValueEval _evaluateOneArrayArg(ValueEval arg0, int srcRowIndex, int srcColumnIndex,
        java.util.function.Function<ValueEval, ValueEval> evalFunc){
        int w1, w2, h1, h2;
        int a1FirstCol = 0, a1FirstRow = 0;
        if (arg0 instanceof AreaEval ae) {
            w1 = ae.getWidth();
            h1 = ae.getHeight();
            a1FirstCol = ae.getFirstColumn();
            a1FirstRow = ae.getFirstRow();
        } else if (arg0 instanceof RefEval ref){
            w1 = 1;
            h1 = 1;
            a1FirstCol = ref.getColumn();
            a1FirstRow = ref.getRow();
        } else {
            w1 = 1;
            h1 = 1;
        }
        w2 = 1;
        h2 = 1;

        int width = Math.max(w1, w2);
        int height = Math.max(h1, h2);

        // as for two arguments, one row stands for the rows that the area was cut short by
        int referencedHeight = referencedHeight(arg0);
        int rows = referencedHeight > height ? height + 1 : height;

        ValueEval[] vals = new ValueEval[rows * width];

        int idx = 0;
        for(int i = 0; i < rows; i++){
            for(int j = 0; j < width; j++){
                ValueEval vA = element(arg0, a1FirstRow, a1FirstCol, i, j);
                vals[idx++] = evalFunc.apply(vA);
            }
        }

        return result(srcRowIndex, srcColumnIndex, height, width, referencedHeight, vals);
    }

}
