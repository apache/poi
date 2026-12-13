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

package org.apache.poi.ss.formula;

import java.util.Arrays;
import java.util.Set;

import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.RefListEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.ArrayFunction;
import org.apache.poi.ss.formula.ptg.AbstractFunctionPtg;
import org.apache.poi.ss.formula.ptg.OperationPtg;
import org.apache.poi.ss.formula.ptg.Ptg;

/**
 * Evaluates operators and functions once for each element of the arrays that they get instead of single values.
 * <p>
 * In an array formula, and in an argument of a function such as SUMPRODUCT, the arrays include the ranges of cells.
 * In other formulas, these are reduced to the cell in the row or column of the formula, but arrays that are not ranges
 * are still arrays: {@code SUM({1,2}*A1:A3)} in row 2 is the sum of {@code {1,2}*A2}.
 */
final class ArrayEvaluator {

    private static final int IF = 1;
    private static final int INDEX = 29;
    private static final int OFFSET = 78;
    private static final int TYPE = 86;
    private static final int CHOOSE = 100;
    private static final int HLOOKUP = 101;
    private static final int VLOOKUP = 102;
    /** they have arguments that are single values, according to their metadata, but handle arrays in their own way */
    private static final Set<Integer> EXCLUDED = Set.of(IF, INDEX, OFFSET, TYPE, CHOOSE);

    interface SingleEvaluation {
        ValueEval evaluate(ValueEval[] args);
    }

    private ArrayEvaluator() {
        // no instances of this class
    }

    /** @return whether the value is an array of several values, and not a range of cells */
    static boolean isArray(ValueEval value) {
        return value instanceof CacheAreaEval && isSeveral(value);
    }

    private static boolean isSeveral(ValueEval value) {
        return value instanceof AreaEval area && (area.getWidth() > 1 || area.getReferencedHeight() > 1);
    }

    private static boolean hasArray(ValueEval[] args) {
        for (ValueEval arg : args) {
            if (isArray(arg)) {
                return true;
            }
        }
        return false;
    }

    /** @return whether the function is an IF or CHOOSE, and what it depends on is an array */
    static boolean isConditional(OperationPtg ptg, ValueEval[] args) {
        return ptg instanceof AbstractFunctionPtg function
                && (function.getFunctionIndex() == IF || function.getFunctionIndex() == CHOOSE)
                && args.length > 0 && isArray(args[0]);
    }

    /**
     * Evaluates an operator that is not in array mode.
     *
     * @return the result, or {@code null} if none of the operands is an array
     */
    static ValueEval evaluateOperator(ArrayFunction operator, ValueEval[] args, OperationEvaluationContext ec) {
        if (!hasArray(args)) {
            return null;
        }
        ValueEval[] operands = args.clone();
        for (int i = 0; i < operands.length; i++) {
            if (!isArray(operands[i])) {
                try {
                    operands[i] = OperandResolver.getSingleValue(operands[i], ec.getRowIndex(), ec.getColumnIndex());
                } catch (EvaluationException e) {
                    operands[i] = e.getErrorEval();
                }
            }
        }
        return operator.evaluateArray(operands, ec.getRowIndex(), ec.getColumnIndex());
    }

    /**
     * Evaluates a built-in function.
     *
     * @return the result, or {@code null} if none of the arguments is an array that has to be a single value
     */
    static ValueEval evaluateFunction(AbstractFunctionPtg ptg, ValueEval[] args, OperationEvaluationContext ec,
                                      SingleEvaluation function) {
        if (EXCLUDED.contains((int) ptg.getFunctionIndex())) {
            return null;
        }
        boolean[] single = null;
        for (int i = 0; i < args.length; i++) {
            if (isSeveral(args[i]) && isSingleValue(ptg, i)) {
                if (single == null) {
                    single = new boolean[args.length];
                }
                single[i] = true;
            }
        }
        return single == null ? null : evaluate(args, single, ec, function);
    }

    private static boolean isSingleValue(AbstractFunctionPtg ptg, int index) {
        int function = ptg.getFunctionIndex();
        if ((function == HLOOKUP || function == VLOOKUP) && index == 2) {
            // a reference in the metadata, but it is the number of the row or column
            return true;
        }
        return ptg.getParameterClass(index) == Ptg.CLASS_VALUE;
    }

    /**
     * Evaluates a function all of whose arguments have to be single values.
     *
     * @return the result, or {@code null} if none of the arguments is an array
     */
    static ValueEval evaluateFunction(ValueEval[] args, OperationEvaluationContext ec, SingleEvaluation function) {
        boolean[] single = null;
        for (int i = 0; i < args.length; i++) {
            if (isSeveral(args[i])) {
                if (single == null) {
                    single = new boolean[args.length];
                }
                single[i] = true;
            }
        }
        return single == null ? null : evaluate(args, single, ec, function);
    }

    private static ValueEval evaluate(ValueEval[] args, boolean[] single, OperationEvaluationContext ec,
                                      SingleEvaluation function) {
        EvaluationCell cell = ec.getWorkbook().getSheet(ec.getSheetIndex()).getCell(ec.getRowIndex(), ec.getColumnIndex());
        boolean rangesAreArrays = ec.isArraymode() || cell != null && cell.isPartOfArrayFormulaGroup();
        boolean found = false;
        int width = 1;
        int height = 1;
        int referencedHeight = 1;
        for (int i = 0; i < args.length; i++) {
            single[i] = single[i] && (rangesAreArrays || isArray(args[i]));
            if (single[i]) {
                AreaEval area = (AreaEval) args[i];
                found = true;
                width = Math.max(width, area.getWidth());
                height = Math.max(height, area.getHeight());
                referencedHeight = Math.max(referencedHeight, area.getReferencedHeight());
            }
        }
        if (!found) {
            return null;
        }
        // the rows that a range was cut short by are all the same, so one of them is evaluated to stand for them
        int rows = referencedHeight > height ? height + 1 : height;
        ValueEval[] results = new ValueEval[rows * width];
        ValueEval[] values = args.clone();
        // not the mode of what is evaluated in the function
        boolean arrayMode = ec.isArraymode();
        ec.setArrayMode(false);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < width; c++) {
                for (int i = 0; i < args.length; i++) {
                    if (single[i]) {
                        values[i] = element((AreaEval) args[i], r, c);
                    }
                }
                results[r * width + c] = singleResult(function.evaluate(values.clone()));
            }
        }
        ec.setArrayMode(arrayMode);

        int firstRow = ec.getRowIndex();
        int firstColumn = ec.getColumnIndex();
        if (referencedHeight <= height) {
            return new CacheAreaEval(firstRow, firstColumn, firstRow + height - 1, firstColumn + width - 1, results);
        }
        int size = height * width;
        return new CacheAreaEval(firstRow, firstColumn, firstRow + height - 1, firstColumn + width - 1,
                Arrays.copyOf(results, size), Arrays.copyOfRange(results, size, results.length),
                referencedHeight);
    }

    /** one row or column of values is used for all of the rows or columns */
    private static ValueEval element(AreaEval area, int row, int column) {
        int r = area.getReferencedHeight() == 1 ? 0 : row;
        int c = area.getWidth() == 1 ? 0 : column;
        if (r >= area.getReferencedHeight() || c >= area.getWidth()) {
            return ErrorEval.NA;
        }
        return area.getRelativeValue(r, c);
    }

    private static ValueEval singleResult(ValueEval result) {
        if (result instanceof RefEval ref) {
            return ref.getInnerValueEval(ref.getFirstSheetIndex());
        }
        if (result instanceof AreaEval area) {
            return area.getRelativeValue(0, 0);
        }
        return result instanceof RefListEval ? ErrorEval.VALUE_INVALID : result;
    }
}
