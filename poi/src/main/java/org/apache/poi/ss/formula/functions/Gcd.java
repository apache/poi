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

import org.apache.commons.math3.util.ArithmeticUtils;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Implementation for Excel GCD() function.
 * <p>
 *   <b>Syntax</b>:<br> <b>GCD  </b>(<b>number</b>, ...)<br>
 * </p>
 * <p>
 *   Returns the greatest common divisor of two or more integers. The greatest common divisor is the largest integer that divides both number1 and number2 without a remainder.
 * </p>
 * <p>
 *   See https://support.microsoft.com/en-us/office/gcd-function-d5107a51-69e3-461f-8e4c-ddfc21b5073a
 * </p>
 */
public class Gcd implements FreeRefFunction {

    public static final Gcd instance = new Gcd();

    private static final long MAX_INPUT = (long)Math.pow(2, 53);

    private static final FreeRefFunction FUNCTION = EngineeringArgs.numberFunction(1, 255, args -> {
        long result = 0;
        for (long number : args.wholeNumbers(MAX_INPUT)) {
            result = ArithmeticUtils.gcd(result, number);
        }
        return result;
    });

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        return FUNCTION.evaluate(args, ec);
    }
}
