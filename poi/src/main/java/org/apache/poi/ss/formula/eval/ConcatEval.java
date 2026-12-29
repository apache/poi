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

package org.apache.poi.ss.formula.eval;

import org.apache.poi.ss.formula.FormulaEvaluationLimits;
import org.apache.poi.ss.formula.functions.ArrayFunction;
import org.apache.poi.ss.formula.functions.Fixed2ArgFunction;
import org.apache.poi.ss.formula.functions.Function;

/**
 * Implementation of Excel formula token '&amp;'.
 */
public final class ConcatEval  extends Fixed2ArgFunction implements ArrayFunction {

    public static final Function instance = new ConcatEval();

    private ConcatEval() {
        // enforce singleton
    }

    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1) {
        ValueEval ve0;
        ValueEval ve1;
        try {
            ve0 = OperandResolver.getSingleValue(arg0, srcRowIndex, srcColumnIndex);
            ve1 = OperandResolver.getSingleValue(arg1, srcRowIndex, srcColumnIndex);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        String text0 = getText(ve0);
        String text1 = getText(ve1);
        // checked before the text is built: each formula of a chain of =A1&A1 doubles its length
        if (text0.length() + (long) text1.length() > FormulaEvaluationLimits.getMaxTextLength()) {
            return ErrorEval.VALUE_INVALID;
        }
        return new StringEval(text0 + text1);
    }

    @Override
    public ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length != 2) {
            return ErrorEval.VALUE_INVALID;
        }
        return evaluateTwoArrayArgs(args[0], args[1], srcRowIndex, srcColumnIndex, (valA, valB) ->
                evaluate(srcRowIndex, srcColumnIndex, valA, valB)
        );
    }

    private static String getText(ValueEval ve) {
        if (ve instanceof StringValueEval sve) {
            return sve.getStringValue();
        }
        if (ve == BlankEval.instance) {
            return "";
        }
        throw new IllegalArgumentException("Unexpected value type ("
                    + ve.getClass().getName() + ")");
    }
}
