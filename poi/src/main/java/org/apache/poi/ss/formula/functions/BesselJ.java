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

import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Implementation for Excel BESSELJ() function.
 * <p>
 * https://support.microsoft.com/en-us/office/besselj-function-839cb181-48de-408b-9d80-bd02982d94f7
 */
public final class BesselJ extends Fixed2ArgFunction implements FreeRefFunction {

    public static final FreeRefFunction instance = new BesselJ();

    /** Excel has a result for the order 10,000,000 and #NUM! for 10,000,001 */
    private static final double MAX_ORDER = 1e7;
    private static final int LARGE_ORDER = 1000000;
    private static final double MAX_X_OF_LARGE_ORDER = 1e4;

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg1, ValueEval arg2) {
        try {
            Double xval = evaluateValue(arg1, srcRowIndex, srcColumnIndex);
            if (xval == null) {
                return ErrorEval.VALUE_INVALID;
            }
            Double orderDouble = evaluateValue(arg2, srcRowIndex, srcColumnIndex);
            if (orderDouble == null) {
                return ErrorEval.VALUE_INVALID;
            }
            if (orderDouble < 0 || orderDouble >= Integer.MAX_VALUE) {
                return ErrorEval.NUM_ERROR;
            }
            if (orderDouble > MAX_ORDER) {
                return ErrorEval.NUM_ERROR;
            }
            int order = orderDouble.intValue();
            if (order > LARGE_ORDER) {
                // commons-math would allocate an array of that many numbers for a result that is far below
                // the smallest double: it takes x up to 10,000
                return Math.abs(xval) > MAX_X_OF_LARGE_ORDER ? ErrorEval.NUM_ERROR : new NumberEval(0);
            }

            double result;
            try {
                // commons-math only takes x >= 0; J_n(-x) = (-1)^n * J_n(x)
                result = org.apache.commons.math3.special.BesselJ.value(order, Math.abs(xval));
                if (xval < 0 && order % 2 != 0) {
                    result = -result;
                }
            } catch (RuntimeException e) {
                // commons-math cannot evaluate very large |x| (MathIllegalArgumentException) or orders
                // (it allocates an array of order+1 elements): report #NUM! rather than throwing
                return ErrorEval.NUM_ERROR;
            }
            NumericFunction.checkValue(result);
            return new NumberEval(result);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
         if (args.length == 2) {
            return evaluate(ec.getRowIndex(), ec.getColumnIndex(), args[0], args[1]);
        }

        return ErrorEval.VALUE_INVALID;
    }

    private static Double evaluateValue(ValueEval arg, int srcRowIndex, int srcColumnIndex) throws EvaluationException {
        ValueEval veText = OperandResolver.getSingleValue(arg, srcRowIndex, srcColumnIndex);
        String strText1 = OperandResolver.coerceValueToString(veText);
        return OperandResolver.parseDouble(strText1);
    }
}