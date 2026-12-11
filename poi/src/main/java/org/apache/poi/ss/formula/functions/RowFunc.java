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

import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Implementation for the Excel function ROW
 */
public final class RowFunc {

    /**
     * ROW, which returns all the rows of an area in an array formula, or as part of the argument of an
     * {@link ArrayMode} function
     * @since 6.1.0
     */
    public static final Function instance = new ArrayInstance();

    private static final class ArrayInstance implements Function, ArrayFunction {
        @Override
        public ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
            return RowFunc.evaluate(args, srcRowIndex, srcColumnIndex);
        }

        @Override
        public ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
            if (args.length == 1 && args[0] instanceof AreaEval area && area.getReferencedHeight() > 1) {
                int height = area.getHeight();
                int referencedHeight = area.getReferencedHeight();
                // the last value is for the rows that the area was cut short by, if any
                ValueEval[] rows = new ValueEval[referencedHeight > height ? height + 1 : height];
                for (int i = 0; i < rows.length; i++) {
                    rows[i] = new NumberEval(area.getFirstRow() + i + 1.);
                }
                return ClippedAreas.result(srcRowIndex, srcColumnIndex, height, 1, referencedHeight, rows);
            }
            return evaluate(args, srcRowIndex, srcColumnIndex);
        }
    }

    public static ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length > 1) {
            return ErrorEval.VALUE_INVALID;
        }

        int rnum;
        if (args.length == 0) {
            rnum = srcRowIndex;
        } else if (args[0] instanceof AreaEval ae) {
            rnum = ae.getFirstRow();
        } else if (args[0] instanceof RefEval re) {
            rnum = re.getRow();
        } else {
            // anything else is not valid argument
            return ErrorEval.VALUE_INVALID;
        }

        return new NumberEval(rnum + 1.);
    }
}
