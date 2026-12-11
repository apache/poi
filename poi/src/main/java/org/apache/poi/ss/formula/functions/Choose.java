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
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;

public final class Choose implements Function, ArrayFunction {

    @Override
    public ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length < 2 || !(args[0] instanceof AreaEval)) {
            return evaluate(args, srcRowIndex, srcColumnIndex);
        }
        int width = 1;
        int height = 1;
        int referencedHeight = 1;
        for (ValueEval arg : args) {
            if (arg instanceof AreaEval area) {
                width = Math.max(width, area.getWidth());
                height = Math.max(height, area.getHeight());
                referencedHeight = Math.max(referencedHeight, area.getReferencedHeight());
            }
        }
        int rows = referencedHeight > height ? height + 1 : height;
        ValueEval[] results = new ValueEval[rows * width];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < width; c++) {
                results[r * width + c] = evaluateElement(args, r, c);
            }
        }
        return ClippedAreas.result(srcRowIndex, srcColumnIndex, height, width, referencedHeight, results);
    }

    private static ValueEval evaluateElement(ValueEval[] args, int row, int column) {
        ValueEval index = element(args[0], row, column);
        if (index instanceof ErrorEval) {
            return index;
        }
        try {
            int ix = evaluateFirstArg(index, 0, 0);
            if (ix < 1 || ix >= args.length) {
                return ErrorEval.VALUE_INVALID;
            }
            ValueEval result = element(args[ix], row, column);
            return result == MissingArgEval.instance ? BlankEval.instance : result;
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static ValueEval element(ValueEval arg, int row, int column) {
        int firstRow = arg instanceof AreaEval area ? area.getFirstRow() : 0;
        int firstColumn = arg instanceof AreaEval area ? area.getFirstColumn() : 0;
        return ClippedAreas.element(arg, firstRow, firstColumn, row, column);
    }

    public ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length < 2) {
            return ErrorEval.VALUE_INVALID;
        }

        try {
            int ix = evaluateFirstArg(args[0], srcRowIndex, srcColumnIndex);
            if (ix < 1 || ix >= args.length) {
                return ErrorEval.VALUE_INVALID;
            }
            ValueEval result = OperandResolver.getSingleValue(args[ix], srcRowIndex, srcColumnIndex);
            if (result == MissingArgEval.instance) {
                return BlankEval.instance;
            }
            return result;
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    public static int evaluateFirstArg(ValueEval arg0, int srcRowIndex, int srcColumnIndex)
            throws EvaluationException {
        ValueEval ev = OperandResolver.getSingleValue(arg0, srcRowIndex, srcColumnIndex);
        try {
            return OperandResolver.coerceValueToInt(ev);
        } catch (EvaluationException e) {
            // an index beyond the int range is out of range of the choices: #VALUE!
            throw EvaluationException.invalidValue();
        }
    }
}
