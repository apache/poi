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

import org.apache.poi.ss.formula.ThreeDEval;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.StringValueEval;
import org.apache.poi.ss.formula.eval.ValueEval;

import java.util.Arrays;
import java.util.List;

final class ArrayFunctionUtils {

    static List<DoubleList> getNumberArrays(ValueEval operand0, ValueEval operand1) throws EvaluationException {
        // two areas of the same size may have been cut short at different rows, as whole-column
        // ranges of different sheets are
        int rows = -1;
        if (operand0 instanceof TwoDEval td0 && operand1 instanceof TwoDEval td1 && td0.getWidth() == td1.getWidth()) {
            rows = ClippedAreas.rowsToVisit(td0, td1);
            if (rows < 0) {
                throw new EvaluationException(ErrorEval.NA);
            }
        }
        double[] retval0 = collectValuesWithBlanks(operand0, rows).toArray();
        double[] retval1 = collectValuesWithBlanks(operand1, rows).toArray();
        if (retval0.length != retval1.length) {
            throw new EvaluationException(ErrorEval.NA);
        }
        DoubleList filtered0 = new DoubleList();
        DoubleList filtered1 = new DoubleList();
        int len = Math.min(retval0.length, retval1.length);
        for (int i = 0; i < len; i++) {
            if (Double.isNaN(retval0[i]) || Double.isNaN(retval1[i])) {
                //ignore
            } else {
                filtered0.add(retval0[i]);
                filtered1.add(retval1[i]);
            }
        }
        return Arrays.asList(filtered0, filtered1);
    }

    /**
     * @param rows the number of rows of an area to read, or -1 for its height
     */
    private static DoubleList collectValuesWithBlanks(ValueEval operand, int rows) throws EvaluationException {
        DoubleList doubleList = new DoubleList();
        if (operand instanceof ThreeDEval ae) {
            for (int sIx = ae.getFirstSheetIndex(); sIx <= ae.getLastSheetIndex(); sIx++) {
                int width = ae.getWidth();
                int height = rows < 0 ? ae.getHeight() : rows;
                for (int rrIx = 0; rrIx < height; rrIx++) {
                    for (int rcIx = 0; rcIx < width; rcIx++) {
                        ValueEval ve = ae.getValue(sIx, rrIx, rcIx);
                        Double d = collectValue(ve);
                        if (d == null) {
                            doubleList.add(Double.NaN);
                        } else {
                            doubleList.add(d.doubleValue());
                        }
                    }
                }
            }
            return doubleList;
        }
        if (operand instanceof TwoDEval ae) {
            int width = ae.getWidth();
            int height = rows < 0 ? ae.getHeight() : rows;
            for (int rrIx = 0; rrIx < height; rrIx++) {
                for (int rcIx = 0; rcIx < width; rcIx++) {
                    ValueEval ve = ae.getValue(rrIx, rcIx);
                    Double d = collectValue(ve);
                    if (d == null) {
                        doubleList.add(Double.NaN);
                    } else {
                        doubleList.add(d.doubleValue());
                    }
                }
            }
            return doubleList;
        }
        if (operand instanceof RefEval re) {
            for (int sIx = re.getFirstSheetIndex(); sIx <= re.getLastSheetIndex(); sIx++) {
                Double d = collectValue(re.getInnerValueEval(sIx));
                if (d == null) {
                    doubleList.add(Double.NaN);
                } else {
                    doubleList.add(d.doubleValue());
                }
            }
            return doubleList;
        }
        Double d = collectValue(operand);
        if (d == null) {
            doubleList.add(Double.NaN);
        } else {
            doubleList.add(d.doubleValue());
        }
        return doubleList;
    }

    private static Double collectValue(ValueEval ve) throws EvaluationException {
        if (ve == null) {
            throw new IllegalArgumentException("ve must not be null");
        }
        if (ve instanceof NumericValueEval ne) {
            return ne.getNumberValue();
        }
        if (ve instanceof StringValueEval sve) {
            String s = sve.getStringValue().trim();
            return OperandResolver.parseDouble(s);
        }
        if (ve instanceof ErrorEval errorEval) {
            throw new EvaluationException(errorEval);
        }
        if (ve == BlankEval.instance) {
            return null;
        }
        throw new IllegalStateException("Invalid ValueEval type passed for conversion: ("
                + ve.getClass() + ")");
    }

}
