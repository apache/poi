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
import org.apache.poi.ss.formula.eval.*;
import org.apache.poi.ss.util.ExcelArithmetic;

import java.math.BigInteger;

/**
 * Implementation for Excel FACTDOUBLE() function.
 * <p>
 * <b>Syntax</b>:<br> <b>FACTDOUBLE  </b>(<b>number</b>)<br>
 * <p>
 * Returns the double factorial of a number.
 * <p>
 * Number is the value for which to return the double factorial. If number is not an integer, it is truncated.
 * <p>
 * Remarks
 * <ul>
 * <li>If number is nonnumeric, FACTDOUBLE returns the #VALUE! error value.</li>
 * <li>If number is negative, FACTDOUBLE returns the #NUM! error value.</li>
 * <li>If the result is too large to represent (number &gt; 300), FACTDOUBLE returns the #NUM! error value.</li>
 * </ul>
 * The double factorials that Excel can represent (0 to 300) are calculated once, when the class is loaded.
 */
public class FactDouble extends Fixed1ArgFunction implements FreeRefFunction {

    public static final FreeRefFunction instance = new FactDouble();

    // 300!! is about 8.2E307; 301!! and 302!! overflow a double
    private static final int MAX_NUMBER = 300;

    // The double factorials of 0 to MAX_NUMBER. Filled when the class is loaded and never changed afterwards,
    // so that it can be read by any number of threads.
    private static final BigInteger[] TABLE = new BigInteger[MAX_NUMBER + 1];

    static {
        TABLE[0] = BigInteger.ONE;
        TABLE[1] = BigInteger.ONE;
        for (int i = 2; i <= MAX_NUMBER; i++) {
            TABLE[i] = BigInteger.valueOf(i).multiply(TABLE[i - 2]);
        }
    }

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval numberVE) {
        double number;
        try {
            ValueEval ve = OperandResolver.getSingleValue(numberVE, srcRowIndex, srcColumnIndex);
            number = OperandResolver.coerceValueToDouble(ve);
            if (number < -1) {
                return ErrorEval.NUM_ERROR;
            }
            // Excel has 1 for -1, as it has for 0
            number = Math.max(0, ExcelArithmetic.truncate(number));
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }

        if (number < 0 || number > MAX_NUMBER) {
            return ErrorEval.NUM_ERROR;
        }

        return new NumberEval(factorial((int) number).doubleValue());
    }

    /**
     * @param n the number, anything below 1 gives 1
     * @return the double factorial of <code>n</code>: n * (n - 2) * (n - 4) * ...
     */
    public static BigInteger factorial(int n) {
        if (n <= 0) {
            return BigInteger.ONE;
        }
        if (n <= MAX_NUMBER) {
            return TABLE[n];
        }

        // beyond what FACTDOUBLE needs: continue from the last table entry of the same parity
        int start = MAX_NUMBER - ((n - MAX_NUMBER) & 1);
        BigInteger result = TABLE[start];
        for (int i = start + 2; i <= n; i += 2) {
            result = result.multiply(BigInteger.valueOf(i));
        }
        return result;
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        if (args.length != 1) {
            return ErrorEval.VALUE_INVALID;
        }
        return evaluate(ec.getRowIndex(), ec.getColumnIndex(), args[0]);
    }
}
