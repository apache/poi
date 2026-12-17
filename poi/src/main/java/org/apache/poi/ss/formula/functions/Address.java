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

import org.apache.poi.ss.formula.SheetNameFormatter;
import org.apache.poi.ss.formula.eval.*;
import org.apache.poi.ss.util.CellReference;

/**
 * Creates a text reference as text, given specified row and column numbers.
 */
public class Address implements Function {
    public static final int REF_ABSOLUTE = 1;
    public static final int REF_ROW_ABSOLUTE_COLUMN_RELATIVE = 2;
    public static final int REF_ROW_RELATIVE_RELATIVE_ABSOLUTE = 3;
    public static final int REF_RELATIVE = 4;

    public ValueEval evaluate(ValueEval[] args, int srcRowIndex,
                              int srcColumnIndex) {
        if(args.length < 2 || args.length > 5) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            boolean pAbsRow, pAbsCol;

            int row = OperandResolver.coerceDoubleToInt(NumericFunction.singleOperandEvaluate(args[0], srcRowIndex, srcColumnIndex));
            int col = OperandResolver.coerceDoubleToInt(NumericFunction.singleOperandEvaluate(args[1], srcRowIndex, srcColumnIndex));
            if (row < 1 || col < 1) {
                return ErrorEval.VALUE_INVALID;
            }

            int refType;
            if (args.length > 2  &&  args[2] != MissingArgEval.instance) {
                refType = OperandResolver.coerceDoubleToInt(NumericFunction.singleOperandEvaluate(args[2], srcRowIndex, srcColumnIndex));
            } else {
                refType = REF_ABSOLUTE;     // this is also the default if parameter is not given
            }
            switch (refType){
                case REF_ABSOLUTE:
                    pAbsRow = true;
                    pAbsCol = true;
                    break;
                case REF_ROW_ABSOLUTE_COLUMN_RELATIVE:
                    pAbsRow = true;
                    pAbsCol = false;
                    break;
                case REF_ROW_RELATIVE_RELATIVE_ABSOLUTE:
                    pAbsRow = false;
                    pAbsCol = true;
                    break;
                case REF_RELATIVE:
                    pAbsRow = false;
                    pAbsCol = false;
                    break;
                default:
                    throw new EvaluationException(ErrorEval.VALUE_INVALID);
            }

            boolean a1 = true;
            if (args.length > 3) {
                ValueEval ve = OperandResolver.getSingleValue(args[3], srcRowIndex, srcColumnIndex);
                if (ve != MissingArgEval.instance) {
                    // a1 is FALSE for R1C1 style references; a blank argument counts as FALSE
                    Boolean b = OperandResolver.coerceValueToBoolean(ve, false);
                    a1 = b != null && b;
                }
            }

            String sheetName;
            if(args.length == 5){
                ValueEval ve = OperandResolver.getSingleValue(args[4], srcRowIndex, srcColumnIndex);
                sheetName = ve == MissingArgEval.instance ? null : OperandResolver.coerceValueToString(ve);
            } else {
                sheetName = null;
            }

            StringBuilder sb = new StringBuilder(32);
            if(sheetName != null) {
                SheetNameFormatter.appendFormat(sb, sheetName);
                sb.append('!');
            }
            if (a1) {
                sb.append(new CellReference(row - 1, col - 1, pAbsRow, pAbsCol).formatAsString());
            } else {
                // R1C1 style: Excel puts the row and column numbers themselves in brackets for
                // the relative parts, e.g. ADDRESS(2,3,4,FALSE) is R[2]C[3]
                appendR1C1Part(sb, 'R', row, pAbsRow);
                appendR1C1Part(sb, 'C', col, pAbsCol);
            }

            return new StringEval(sb.toString());

        } catch (EvaluationException e){
            return e.getErrorEval();
        }
    }

    private static void appendR1C1Part(StringBuilder sb, char prefix, int value, boolean absolute) {
        sb.append(prefix);
        if (absolute) {
            sb.append(value);
        } else {
            sb.append('[').append(value).append(']');
        }
    }
}
