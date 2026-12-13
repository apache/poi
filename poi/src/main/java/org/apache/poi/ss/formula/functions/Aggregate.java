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

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.LazyRefEval;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.SheetRange;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.RefListEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Implementation of the Excel function AGGREGATE, which applies another function to the values of references, or of
 * an array, without some of them.
 *
 * <p><b>Syntax:</b><br>
 * AGGREGATE(<b>function_num</b>, <b>options</b>, <b>ref1</b>, ref2 ...) for the functions 1 to 13<br>
 * AGGREGATE(<b>function_num</b>, <b>options</b>, <b>array</b>, <b>k</b>) for the functions 14 to 19</p>
 *
 * <p>The functions are 1 AVERAGE, 2 COUNT, 3 COUNTA, 4 MAX, 5 MIN, 6 PRODUCT, 7 STDEV.S, 8 STDEV.P, 9 SUM, 10 VAR.S,
 * 11 VAR.P, 12 MEDIAN, 13 MODE.SNGL, 14 LARGE, 15 SMALL, 16 PERCENTILE.INC, 17 QUARTILE.INC, 18 PERCENTILE.EXC and
 * 19 QUARTILE.EXC.</p>
 *
 * <p>The options are what to ignore:</p>
 * <ul>
 *   <li>0: cells that use SUBTOTAL or AGGREGATE</li>
 *   <li>1: these, and hidden rows</li>
 *   <li>2: these, and errors</li>
 *   <li>3: these, hidden rows and errors</li>
 *   <li>4: nothing</li>
 *   <li>5: hidden rows</li>
 *   <li>6: errors</li>
 *   <li>7: hidden rows and errors</li>
 * </ul>
 * Only errors are ignored in an array that is not a reference.
 *
 * @see Subtotal
 * @since 6.1.0
 */
public final class Aggregate implements FreeRefFunction, ArrayMode {

    public static final FreeRefFunction instance = new Aggregate();

    /** the first of the functions that have an array and k as arguments */
    private static final int FIRST_ARRAY_FUNCTION = 14;

    private Aggregate() {
        // enforce singleton
    }

    private static Function findFunction(int number) throws EvaluationException {
        return switch (number) {
            case 1 -> AggregateFunction.AVERAGE;
            case 2 -> new Count();
            case 3 -> new Counta();
            case 4 -> AggregateFunction.MAX;
            case 5 -> AggregateFunction.MIN;
            case 6 -> AggregateFunction.PRODUCT;
            case 7 -> AggregateFunction.STDEV;
            case 8 -> AggregateFunction.STDEVP;
            case 9 -> AggregateFunction.SUM;
            case 10 -> AggregateFunction.VAR;
            case 11 -> AggregateFunction.VARP;
            case 12 -> AggregateFunction.MEDIAN;
            case 13 -> new Mode();
            case 14 -> AggregateFunction.LARGE;
            case 15 -> AggregateFunction.SMALL;
            case 16 -> SampleFunctions.PERCENTILE_INC;
            case 17 -> SampleFunctions.QUARTILE_INC;
            case 18 -> SampleFunctions.PERCENTILE_EXC;
            case 19 -> SampleFunctions.QUARTILE_EXC;
            default -> throw EvaluationException.invalidValue();
        };
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        if (args.length < 3) {
            return ErrorEval.VALUE_INVALID;
        }
        int row = ec.getRowIndex();
        int column = ec.getColumnIndex();
        try {
            int number = evaluateInt(args[0], row, column);
            Function function = findFunction(number);
            int options = evaluateInt(args[1], row, column);
            if (options < 0 || options > 7) {
                return ErrorEval.VALUE_INVALID;
            }
            Values values = new Values(options);
            if (number >= FIRST_ARRAY_FUNCTION) {
                if (args.length != 4) {
                    return ErrorEval.VALUE_INVALID;
                }
                values.add(args[2]);
                TwoDEval area = values.toArea();
                if (args[3] instanceof CacheAreaEval array) {
                    // a result for each k
                    return ArrayFunction._evaluateOneArrayArg(array, row, column,
                            k -> function.evaluate(new ValueEval[]{area, k}, row, column));
                }
                return function.evaluate(new ValueEval[]{area, args[3]}, row, column);
            }
            for (int i = 2; i < args.length; i++) {
                values.addReference(args[i]);
            }
            if (function instanceof Counta) {
                // COUNTA counts every value of an array, also the empty one that stands for nothing
                return new NumberEval(values.list.size());
            }
            return function.evaluate(new ValueEval[]{values.toArea()}, row, column);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static int evaluateInt(ValueEval arg, int row, int column) throws EvaluationException {
        return OperandResolver.coerceValueToInt(OperandResolver.getSingleValue(arg, row, column));
    }

    /**
     * Collects the values that are not ignored
     */
    private static final class Values {
        private final boolean ignoreSubtotals;
        private final boolean ignoreHiddenRows;
        private final boolean ignoreErrors;
        private final List<ValueEval> list = new ArrayList<>();

        Values(int options) {
            ignoreSubtotals = options < 4;
            ignoreHiddenRows = (options & 1) != 0;
            ignoreErrors = (options & 2) != 0;
        }

        void addReference(ValueEval arg) throws EvaluationException {
            if (arg instanceof ErrorEval error) {
                throw new EvaluationException(error);
            }
            boolean isArea = arg instanceof TwoDEval && !(arg instanceof CacheAreaEval);
            if (!isArea && !(arg instanceof RefEval) && !(arg instanceof RefListEval)) {
                throw EvaluationException.invalidValue();
            }
            add(arg);
        }

        void add(ValueEval arg) throws EvaluationException {
            if (arg instanceof SheetRange sheets && sheets.getFirstSheetIndex() != sheets.getLastSheetIndex()) {
                // not with references to several sheets
                throw EvaluationException.invalidValue();
            }
            if (arg instanceof RefListEval references) {
                for (ValueEval reference : references.getList()) {
                    addReference(reference);
                }
            } else if (arg instanceof TwoDEval area) {
                addArea(area);
            } else if (arg instanceof RefEval ref) {
                ValueEval value = ref.getInnerValueEval(ref.getFirstSheetIndex());
                addCell(value, ref instanceof LazyRefEval cell && isIgnored(cell));
            } else {
                addCell(arg, false);
            }
        }

        private void addArea(TwoDEval area) {
            int height = area.getHeight();
            for (int r = 0; r < height; r++) {
                boolean hidden = ignoreHiddenRows && area.isRowHidden(r);
                for (int c = 0; c < area.getWidth(); c++) {
                    // even if the cell is ignored, the result depends on it: it may stop being a subtotal
                    ValueEval value = area.getValue(r, c);
                    addCell(value, hidden || ignoreSubtotals && area.isSubTotal(r, c));
                }
            }
            // the rows that an area was cut short by are all the same: blank in an area of a sheet, but not
            // always in an array that was calculated from one
            int notVisited = area.getReferencedHeight() - height;
            for (int c = 0; notVisited > 0 && c < area.getWidth(); c++) {
                ValueEval value = area.getValue(height, c);
                for (int i = 0; i < notVisited && !isSkipped(value); i++) {
                    list.add(value);
                }
            }
        }

        private boolean isIgnored(LazyRefEval cell) {
            return ignoreHiddenRows && cell.isRowHidden() || ignoreSubtotals && cell.isSubTotal();
        }

        private void addCell(ValueEval value, boolean ignored) {
            if (!ignored && !isSkipped(value)) {
                list.add(value);
            }
        }

        /** none of the functions use blank cells */
        private boolean isSkipped(ValueEval value) {
            return value == BlankEval.instance || value == MissingArgEval.instance
                    || ignoreErrors && value instanceof ErrorEval;
        }

        TwoDEval toArea() {
            if (list.isEmpty()) {
                list.add(BlankEval.instance);
            }
            return new CacheAreaEval(0, 0, list.size() - 1, 0, list.toArray(new ValueEval[0]));
        }
    }
}
