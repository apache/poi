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
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Functions that show values as text: VALUETOTEXT and ARRAYTOTEXT. Their second argument is 0 for the concise
 * format, or 1 for the strict one, which is that of formulas.
 */
public final class ToTextFunctions {

    private ToTextFunctions() {
        // no instances of this class
    }

    public static final FreeRefFunction VALUETOTEXT = (args, ec) -> evaluate(args, ec, false);
    public static final FreeRefFunction ARRAYTOTEXT = (args, ec) -> evaluate(args, ec, true);

    private static ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec, boolean isArray) {
        if (args.length < 1 || args.length > 2) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            int format = args.length < 2 ? 0
                    : TextFunction.evaluateIntArg(args[1], ec.getRowIndex(), ec.getColumnIndex());
            if (format != 0 && format != 1) {
                return ErrorEval.VALUE_INVALID;
            }
            boolean strict = format == 1;
            if (!isArray) {
                return result(toText(value(args[0], ec), strict));
            }
            StringBuilder sb = new StringBuilder();
            if (args[0] instanceof TwoDEval area) {
                for (int r = 0; r < area.getHeight(); r++) {
                    for (int c = 0; c < area.getWidth(); c++) {
                        if (r > 0 || c > 0) {
                            sb.append(strict ? c == 0 ? ";" : "," : ", ");
                        }
                        sb.append(toText(area.getValue(r, c), strict));
                        if (sb.length() > TextFunction.MAX_RESULT_LENGTH) {
                            return ErrorEval.VALUE_INVALID;
                        }
                    }
                }
            } else {
                sb.append(toText(value(args[0], ec), strict));
            }
            return result(strict ? "{" + sb + "}" : sb.toString());
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    /**
     * @return the text, or #VALUE! if it is longer than the characters a cell holds
     */
    private static ValueEval result(String text) {
        return text.length() > TextFunction.MAX_RESULT_LENGTH ? ErrorEval.VALUE_INVALID : new StringEval(text);
    }

    private static ValueEval value(ValueEval arg, OperationEvaluationContext ec) {
        try {
            return OperandResolver.getSingleValue(arg, ec.getRowIndex(), ec.getColumnIndex());
        } catch (EvaluationException e) {
            // an error is a value like any other
            return e.getErrorEval();
        }
    }

    private static String toText(ValueEval value, boolean strict) {
        if (value instanceof ErrorEval error) {
            return error.getErrorString();
        }
        String text = OperandResolver.coerceValueToString(value);
        if (strict && value instanceof StringEval) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }
}
