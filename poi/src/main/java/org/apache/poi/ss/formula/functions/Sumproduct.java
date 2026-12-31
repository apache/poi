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
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;


/**
 * Implementation for the Excel function SUMPRODUCT<p>
 *
 * Syntax : <br>
 *  SUMPRODUCT ( array1[, array2[, array3[, ...]]])
 *    <table>
 *      <caption>Parameter descriptions</caption>
 *      <tr><th>array1, ... arrayN&nbsp;&nbsp;</th><td>typically area references,
 *      possibly cell references or scalar values</td></tr>
 *    </table><br>
 *
 * Let A<b>n</b><sub>(<b>i</b>,<b>j</b>)</sub> represent the element in the <b>i</b>th row <b>j</b>th column
 * of the <b>n</b>th array<br>
 * Assuming each array has the same dimensions (W, H), the result is defined as:<br>
 * SUMPRODUCT = &Sigma;<sub><b>i</b>: 1..H</sub> &nbsp;
 *  (&nbsp; &Sigma;<sub><b>j</b>: 1..W</sub> &nbsp;
 *    (&nbsp; &Pi;<sub><b>n</b>: 1..N</sub>
 *          A<b>n</b><sub>(<b>i</b>,<b>j</b>)</sub>&nbsp;
 *    )&nbsp;
 *  )
 *
 * <p>
 *     The current implementation supports array-mode expressions within SUMPRODUCT arguments,
 *     including boolean coercion patterns like
 *     <code>SUMPRODUCT((B2:B9=B12)*(C2:C9=C12)*D2:D9)</code> (see example 3 in
 *     https://support.microsoft.com/en-us/office/sumproduct-function-16753e75-9f68-4874-94ac-4d2145a2fd2e).
 * </p>
 */
public final class Sumproduct implements Function, ArrayMode {


    @Override
    public ValueEval evaluate(ValueEval[] args, int srcCellRow, int srcCellCol) {

        if(args.length < 1) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            // as in Excel, first the single values are checked in order, then the errors in areas
            // come before different sizes
            boolean allSingle = true;
            boolean allAreas = true;
            for (ValueEval arg : args) {
                checkSingleValue(arg);
                if (arg instanceof TwoDEval ae) {
                    allSingle &= ae.isRow() && ae.isColumn();
                } else {
                    allAreas = false;
                }
            }
            if (allSingle) {
                return evaluateSingleProduct(args);
            }
            if (allAreas) {
                return evaluateAreaSumProduct(Arrays.copyOf(args, args.length, TwoDEval[].class));
            }
            // single values together with larger areas
            return differentSizes(args);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    /**
     * Checks an argument that is a single value or refers to a single cell. Larger areas, and arrays
     * of any size, are not checked here.
     *
     * @throws EvaluationException if the argument is an error, or can not be used: an empty cell, a
     * missing argument or a union
     */
    private static void checkSingleValue(ValueEval arg) throws EvaluationException {
        ValueEval ve = arg;
        if (arg instanceof RefEval re) {
            if (re.getNumberOfSheets() > 1) {
                throw new EvaluationException(ErrorEval.VALUE_INVALID);
            }
            ve = re.getInnerValueEval(re.getFirstSheetIndex());
        } else if (arg instanceof TwoDEval area) {
            if (area instanceof CacheAreaEval || !area.isRow() || !area.isColumn()) {
                return;
            }
            ve = area.getValue(0, 0);
        }
        if (ve instanceof ErrorEval ee) {
            throw new EvaluationException(ee);
        }
        if (!(ve instanceof NumericValueEval || ve instanceof StringEval)) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }
    }

    /**
     * @return {@code #VALUE!}, the result if the arguments are not all the same size
     * @throws EvaluationException with the first error in an area, which comes before that
     */
    private static ValueEval differentSizes(ValueEval[] args) throws EvaluationException {
        for (ValueEval arg : args) {
            if (arg instanceof TwoDEval area) {
                throwFirstError(area);
            }
        }
        return ErrorEval.VALUE_INVALID;
    }

    private static ValueEval evaluateSingleProduct(ValueEval[] evalArgs) throws EvaluationException {
        int maxN = evalArgs.length;

        double term = 1D;
        for (ValueEval evalArg : evalArgs) {
            double val = getScalarValue(evalArg);
            term *= val;
        }
        NumericFunction.checkValue(term);
        return new NumberEval(term);
    }

    private static double getScalarValue(ValueEval arg) throws EvaluationException {

        ValueEval eval;
        if (arg instanceof RefEval re) {
            if (re.getNumberOfSheets() > 1) {
                throw new EvaluationException(ErrorEval.VALUE_INVALID);
            }
            eval = re.getInnerValueEval(re.getFirstSheetIndex());
        } else {
            eval = arg;
        }

        if (eval == null) {
            throw new IllegalStateException("parameter may not be null");
        }
        if (eval instanceof AreaEval ae) {
            // an area ref can work as a scalar value if it is 1x1
            if(!ae.isColumn() || !ae.isRow()) {
                throw new EvaluationException(ErrorEval.VALUE_INVALID);
            }
            eval = ae.getRelativeValue(0, 0);
        }

        return getProductTerm(eval, true);
    }

    private static ValueEval evaluateAreaSumProduct(TwoDEval[] args) throws EvaluationException {
        int maxN = args.length;
        TwoDEval firstArg = args[0];

        // not the height of the first area when the areas were cut short at different rows, as
        // whole-column ranges of different sheets are
        int height = ClippedAreas.rowsToVisit(args);
        int width = firstArg.getWidth(); // TODO - junit

        // first check dimensions
        if (height < 0 || !areasAllSameWidth(args, width)) {
            return differentSizes(args);
        }

        double acc = 0;

        for (int rrIx=0; rrIx<height; rrIx++) {
            for (int rcIx=0; rcIx<width; rcIx++) {
                double term = 1D;
                for(int n=0; n<maxN; n++) {
                    double val = getProductTerm(args[n].getValue(rrIx, rcIx), false);
                    term *= val;
                }
                acc += term;
            }
        }

        // the rows that every area was cut short by are all the same: blank in an area of a sheet,
        // but not in an array that was calculated from one, as in SUMPRODUCT(--(A:A=""))
        int notVisited = ClippedAreas.rowsNotVisited(height, args);
        for (int rcIx = 0; notVisited > 0 && rcIx < width; rcIx++) {
            double term = 1D;
            for (int n = 0; n < maxN; n++) {
                term *= getProductTerm(args[n].getValue(height, rcIx), false);
            }
            acc += term * notVisited;
        }

        // overflow is #NUM!, as for SUM and PRODUCT
        NumericFunction.checkValue(acc);
        return new NumberEval(acc);
    }

    private static void throwFirstError(TwoDEval areaEval) throws EvaluationException {
        int height = areaEval.getHeight();
        int width = areaEval.getWidth();
        for (int rrIx=0; rrIx<height; rrIx++) {
            for (int rcIx=0; rcIx<width; rcIx++) {
                ValueEval ve = areaEval.getValue(rrIx, rcIx);
                if (ve instanceof ErrorEval ee) {
                    throw new EvaluationException(ee);
                }
            }
        }
    }

    private static boolean areasAllSameWidth(TwoDEval[] args, int width) {
        for (TwoDEval areaEval : args) {
            if (areaEval.getWidth() != width) {
                return false;
            }
        }
        return true;
    }


    /**
     * Determines a {@code double} value for the specified {@code ValueEval}.
     * @param isScalarProduct {@code false} for SUMPRODUCTs over area refs.
     * @throws EvaluationException if {@code ve} represents an error value.
     * <p>
     * Note - as in Excel, only numbers count: strings and booleans are zero, even if they could be
     * converted to a number, and also if they are the result of a comparison.  Empty cells are
     * interpreted differently depending on {@code isScalarProduct}.  For scalar products, the error
     * (#VALUE!) is raised.  For area (sum)products, they are zero.
     */
    private static double getProductTerm(ValueEval ve, boolean isScalarProduct) throws EvaluationException {

        if(ve instanceof BlankEval || ve instanceof MissingArgEval || ve == null) {
            // TODO - shouldn't BlankEval.INSTANCE be used always instead of null?
            // null seems to occur when the blank cell is part of an area ref (but not reliably)
            if(isScalarProduct) {
                throw new EvaluationException(ErrorEval.VALUE_INVALID);
            }
            return 0;
        }

        if(ve instanceof ErrorEval ee) {
            throw new EvaluationException(ee);
        }
        if(ve instanceof StringEval || ve instanceof BoolEval) {
            return 0;
        }
        if(ve instanceof NumericValueEval nve) {
            return nve.getNumberValue();
        }
        throw new IllegalStateException("Unexpected value eval class ("
                + ve.getClass().getName() + ")");
    }
}
