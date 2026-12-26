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

import org.apache.commons.math3.exception.MathArithmeticException;
import org.apache.commons.math3.util.ArithmeticUtils;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Implementation for Excel LCM() function.
 * <p>
 *   <b>Syntax</b>:<br> <b>LCM  </b>(<b>number</b>, ...)<br>
 * </p>
 * <p>
 *   Returns the least common multiple of integers. The least common multiple is the smallest positive integer that is a multiple of all integer arguments number1, number2, and so on. Use LCM to add fractions with different denominators.
 * </p>
 * <p>
 *   See https://support.microsoft.com/en-us/office/lcm-function-7152b67a-8bb5-4075-ae5c-06ede5563c94
 * </p>
 */
public class Lcm implements FreeRefFunction {

    public static final Lcm instance = new Lcm();

    private static final long MAX_OUTPUT = (long)Math.pow(2, 53);

    private static final FreeRefFunction FUNCTION = EngineeringArgs.numberFunction(1, 255, args -> {
        long result = 1;
        // a number beyond 2^53 cannot be a factor of a result that is within it, and does not fit in a long
        for (long number : args.wholeNumbers(MAX_OUTPUT)) {
            try {
                result = ArithmeticUtils.lcm(result, number);
            } catch (MathArithmeticException e) {
                // the multiple does not fit in a long
                throw new EvaluationException(ErrorEval.NUM_ERROR);
            }
            EngineeringArgs.check(result <= MAX_OUTPUT);
        }
        return result;
    });

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        return FUNCTION.evaluate(args, ec);
    }
}
