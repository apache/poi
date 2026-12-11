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
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Implementation of Excel TYPE(): 1 for a number or a blank cell, 2 for text, 4 for TRUE or FALSE, 16 for an error
 * and 64 for an array or a range of cells.
 *
 * @since 6.1.0
 */
public final class Type extends Fixed1ArgFunction {

    /** an array is one even if it only has one element, but a reference to one cell is not */
    private static boolean isArray(ValueEval arg) {
        return arg instanceof CacheAreaEval
                || arg instanceof TwoDEval area && (area.getWidth() > 1 || area.getReferencedHeight() > 1);
    }

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0) {
        ValueEval arg = arg0;
        if (arg instanceof RefEval ref) {
            arg = ref.getInnerValueEval(ref.getFirstSheetIndex());
        }
        int type;
        if (isArray(arg)) {
            type = 64;
        } else {
            if (arg instanceof TwoDEval area) {
                arg = area.getValue(0, 0);
            }
            if (arg instanceof ErrorEval) {
                type = 16;
            } else if (arg instanceof BoolEval) {
                type = 4;
            } else {
                type = arg instanceof StringEval ? 2 : 1;
            }
        }
        return new NumberEval(type);
    }
}
