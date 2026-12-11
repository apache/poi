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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;

public final class Mode implements Function {

    /**
     * MODE.MULT, which returns all of the most frequent values, one below the other
     * @since 6.1.0
     */
    public static final FreeRefFunction MULT = (args, ec) -> {
        try {
            Map<Double, Integer> counts = new LinkedHashMap<>();
            for (ValueEval arg : args) {
                List<Double> values = new ArrayList<>();
                collectValues(arg, values);
                for (double value : values) {
                    // 0 and -0 are the same
                    counts.merge(value + 0.0, 1, Integer::sum);
                }
            }
            int max = counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            if (max < 2) {
                return ErrorEval.NA;
            }
            ValueEval[] modes = counts.entrySet().stream().filter(e -> e.getValue() == max)
                    .map(e -> new NumberEval(e.getKey())).toArray(ValueEval[]::new);
            int row = ec.getRowIndex();
            int column = ec.getColumnIndex();
            return new CacheAreaEval(row, column, row + modes.length - 1, column, modes);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    };

    /**
     * if v is zero length or contains no duplicates, return value is
     * Double.NaN. Else returns the value that occurs most times and if there is
     * a tie, returns the first such value.
     *
     * @param v An array of values on which the mode is computed.
     */
    public static double evaluate(double[] v) throws EvaluationException {
        if (v.length < 2) {
            throw new EvaluationException(ErrorEval.NA);
        }

        // very naive impl, may need to be optimized
        int[] counts = new int[v.length];
        Arrays.fill(counts, 1);
        for (int i = 0, iSize = v.length; i < iSize; i++) {
            for (int j = i + 1, jSize = v.length; j < jSize; j++) {
                if (v[i] == v[j])
                    counts[i]++;
            }
        }
        double maxv = 0;
        int maxc = 0;
        for (int i = 0, iSize = counts.length; i < iSize; i++) {
            if (counts[i] > maxc) {
                maxv = v[i];
                maxc = counts[i];
            }
        }
        if (maxc > 1) {
            return maxv;
        }
        throw new EvaluationException(ErrorEval.NA);

    }

    public ValueEval evaluate(ValueEval[] args, int srcCellRow, int srcCellCol) {
        double result;
        try {
            List<Double> temp = new ArrayList<>();
            for (ValueEval arg : args) {
                collectValues(arg, temp);
            }
            double[] values = new double[temp.size()];
            for (int i = 0; i < values.length; i++) {
                values[i] = temp.get(i).doubleValue();
            }
            result = evaluate(values);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        return new NumberEval(result);
    }

    private static void collectValues(ValueEval arg, List<Double> temp) throws EvaluationException {
        if (arg instanceof TwoDEval ae) {
            int width = ae.getWidth();
            int height = ae.getHeight();
            for (int rrIx = 0; rrIx < height; rrIx++) {
                for (int rcIx = 0; rcIx < width; rcIx++) {
                    ValueEval ve1 = ae.getValue(rrIx, rcIx);
                    collectValue(ve1, temp, false);
                }
            }
            return;
        }
        if (arg instanceof RefEval re) {
            final int firstSheetIndex = re.getFirstSheetIndex();
            final int lastSheetIndex = re.getLastSheetIndex();
            for (int sIx = firstSheetIndex; sIx <= lastSheetIndex; sIx++) {
                collectValue(re.getInnerValueEval(sIx), temp, true);
            }
            return;
        }
        collectValue(arg, temp, true);

    }

    private static void collectValue(ValueEval arg, List<Double> temp, boolean mustBeNumber)
            throws EvaluationException {
        if (arg instanceof ErrorEval ee) {
            throw new EvaluationException(ee);
        }
        if (arg == BlankEval.instance || arg instanceof BoolEval || arg instanceof StringEval) {
            if (mustBeNumber) {
                throw EvaluationException.invalidValue();
            }
            return;
        }
        if (arg instanceof NumberEval ne) {
            temp.add(Double.valueOf(ne.getNumberValue()));
            return;
        }
        throw new IllegalStateException("Unexpected value type (" + arg.getClass().getName() + ")");
    }
}
