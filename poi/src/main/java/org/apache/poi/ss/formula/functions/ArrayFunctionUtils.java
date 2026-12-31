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
import org.apache.poi.ss.formula.ThreeDEval;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class ArrayFunctionUtils {

    /**
     * Checks an argument that is a single value or refers to a single cell. Larger areas, and arrays
     * of any size, are not checked here, nor is a cell of several sheets.
     *
     * @throws EvaluationException if the argument is an error, or can not be used: an empty cell, a
     * missing argument or a union
     */
    static void checkSingleValue(ValueEval arg) throws EvaluationException {
        ValueEval ve = arg;
        if (arg instanceof RefEval re) {
            if (re.getNumberOfSheets() > 1) {
                return;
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
     * As in Excel, only numbers count: a pair with a text, a boolean or an empty cell is left out,
     * also if the text could be converted to a number.
     *
     * @return the numbers of both operands, where both have one
     * @throws EvaluationException for a single value that can not be used, then (#N/A) for different
     * sizes, and then for an error among the values
     */
    static List<DoubleList> getNumberArrays(ValueEval operand0, ValueEval operand1) throws EvaluationException {
        checkSingleValue(operand0);
        checkSingleValue(operand1);
        // two areas of the same size may have been cut short at different rows, as whole-column
        // ranges of different sheets are
        int rows = -1;
        if (operand0 instanceof TwoDEval td0 && operand1 instanceof TwoDEval td1 && td0.getWidth() == td1.getWidth()) {
            rows = ClippedAreas.rowsToVisit(td0, td1);
            if (rows < 0) {
                throw new EvaluationException(ErrorEval.NA);
            }
        }
        List<ValueEval> values0 = collectValues(operand0, rows);
        List<ValueEval> values1 = collectValues(operand1, rows);
        if (values0.size() != values1.size()) {
            throw new EvaluationException(ErrorEval.NA);
        }
        throwFirstError(values0);
        throwFirstError(values1);
        DoubleList filtered0 = new DoubleList();
        DoubleList filtered1 = new DoubleList();
        for (int i = 0; i < values0.size(); i++) {
            if (values0.get(i) instanceof NumberEval n0 && values1.get(i) instanceof NumberEval n1) {
                filtered0.add(n0.getNumberValue());
                filtered1.add(n1.getNumberValue());
            }
        }
        return Arrays.asList(filtered0, filtered1);
    }

    private static void throwFirstError(List<ValueEval> values) throws EvaluationException {
        for (ValueEval ve : values) {
            if (ve instanceof ErrorEval ee) {
                throw new EvaluationException(ee);
            }
        }
    }

    /**
     * @param rows the number of rows of an area to read, or -1 for its height
     */
    private static List<ValueEval> collectValues(ValueEval operand, int rows) {
        List<ValueEval> values = new ArrayList<>();
        if (operand instanceof ThreeDEval ae) {
            int height = rows < 0 ? ae.getHeight() : rows;
            for (int sIx = ae.getFirstSheetIndex(); sIx <= ae.getLastSheetIndex(); sIx++) {
                for (int rrIx = 0; rrIx < height; rrIx++) {
                    for (int rcIx = 0; rcIx < ae.getWidth(); rcIx++) {
                        values.add(ae.getValue(sIx, rrIx, rcIx));
                    }
                }
            }
        } else if (operand instanceof TwoDEval ae) {
            int height = rows < 0 ? ae.getHeight() : rows;
            for (int rrIx = 0; rrIx < height; rrIx++) {
                for (int rcIx = 0; rcIx < ae.getWidth(); rcIx++) {
                    values.add(ae.getValue(rrIx, rcIx));
                }
            }
        } else if (operand instanceof RefEval re) {
            for (int sIx = re.getFirstSheetIndex(); sIx <= re.getLastSheetIndex(); sIx++) {
                values.add(re.getInnerValueEval(sIx));
            }
        } else {
            values.add(operand);
        }
        return values;
    }
}
