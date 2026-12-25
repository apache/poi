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
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for {@link Gcd}
 */
final class TestGcd {

    private static final OperationEvaluationContext ec = new OperationEvaluationContext(null, null, 0, 0, 0, null);

    //https://support.microsoft.com/en-us/office/gcd-function-d5107a51-69e3-461f-8e4c-ddfc21b5073a
    @Test
    void testBasic() {
        confirmValue(Arrays.asList(5, 2), 1.0);
        confirmValue(Arrays.asList(24, 36), 12.0);
        confirmValue(Arrays.asList(7, 1), 1.0);
        confirmValue(Arrays.asList(5, 0), 5.0);
        confirmValue(Arrays.asList(10, 5, 0), 5.0);
        confirmValue(Arrays.asList(10.9, 5, 0), 5.0);
        confirmValue(Arrays.asList(Math.pow(2, 53), 2.0), 2.0);
    }

    @Test
    void testTruncatesOnExcelsFifteenDigitView() {
        // 4.999999999999999 is 5 to Excel, so it is truncated to 5 rather than 4
        confirmValue(Arrays.asList(4.999999999999999, 10), 5.0);
        confirmValue(Arrays.asList(4.999999999999999), 5.0);
        confirmValue(Arrays.asList(2490399.9999999995, 2), 2.0);
        confirmValue(Arrays.asList(5.00000000000001, 10), 5.0);
        confirmValue(Arrays.asList(4.99999999999999, 10), 2.0);
    }

    @Test
    void testNumError() {
        confirmNumError(Arrays.asList(-1));
        confirmNumError(Arrays.asList(10, -1));
        confirmNumError(Arrays.asList(Math.pow(2, 54), 2.0));
    }

    @Test
    void testInvalidError() {
        confirmInvalid(Arrays.asList());
        confirmInvalid(Arrays.asList("num"));
        confirmInvalid(Arrays.asList(3, "num"));
    }

    @Test
    void testArgumentErrorIsPassedOn() {
        final NumberEval two = new NumberEval(2);
        for (ErrorEval error : new ErrorEval[]{ErrorEval.DIV_ZERO, ErrorEval.NA, ErrorEval.NUM_ERROR, ErrorEval.REF_INVALID}) {
            assertEquals(error, Gcd.instance.evaluate(new ValueEval[]{error}, ec));
            assertEquals(error, Gcd.instance.evaluate(new ValueEval[]{error, two}, ec));
            assertEquals(error, Gcd.instance.evaluate(new ValueEval[]{two, error}, ec));
        }
        // the first error is the result
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{ErrorEval.NA, ErrorEval.DIV_ZERO}, ec));
    }

    @Test
    void testArgumentErrorComesBeforeNumError() {
        // as Excel has it: a number out of range is #NUM! only if no argument is an error or a text
        final NumberEval negative = new NumberEval(-1);
        final NumberEval tooLarge = new NumberEval(Math.pow(2, 60));
        final ValueEval text = new StringEval("abc");
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{negative, ErrorEval.NA}, ec));
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{ErrorEval.NA, negative}, ec));
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{tooLarge, ErrorEval.NA}, ec));
        assertEquals(ErrorEval.VALUE_INVALID, Gcd.instance.evaluate(new ValueEval[]{negative, text}, ec));
        assertEquals(ErrorEval.VALUE_INVALID, Gcd.instance.evaluate(new ValueEval[]{text, ErrorEval.NA}, ec));
        assertEquals(ErrorEval.NA, Gcd.instance.evaluate(new ValueEval[]{ErrorEval.NA, text}, ec));
        assertEquals(ErrorEval.NUM_ERROR, Gcd.instance.evaluate(new ValueEval[]{negative, new NumberEval(2)}, ec));
    }

    private static ValueEval invokeValue(List<Object> numberList) {
        ValueEval[] args = new ValueEval[numberList.size()];
        int i = 0;
        for (Object obj : numberList) {
            if (obj instanceof Number) {
                args[i++] = new NumberEval(((Number)obj).doubleValue());
            } else {
                args[i++] = new StringEval(obj.toString());
            }
        }
        return Gcd.instance.evaluate(args, ec);
    }

    private static void confirmValue(List<Object> numberList, double expected) {
        ValueEval result = invokeValue(numberList);
        assertEquals(NumberEval.class, result.getClass());
        assertEquals(expected, ((NumberEval) result).getNumberValue(), 0.00000000000001);
    }

    private static void confirmNumError(List<Object> numberList) {
        ValueEval result = invokeValue(numberList);
        assertEquals(ErrorEval.class, result.getClass());
        assertEquals(ErrorEval.NUM_ERROR, result);
    }

    private static void confirmInvalid(List<Object> numberList) {
        ValueEval result = invokeValue(numberList);
        assertEquals(ErrorEval.class, result.getClass());
        assertEquals(ErrorEval.VALUE_INVALID, result);
    }
}
