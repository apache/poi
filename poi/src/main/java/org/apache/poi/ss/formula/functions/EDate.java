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


import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.usermodel.DateUtil;

/**
 * Implementation for Excel EDATE () function.
 */
public class EDate implements FreeRefFunction {
    public static final FreeRefFunction instance = new EDate();

    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        if (args.length != 2) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            double startDateAsNumber = getValue(args[0], ec);
            int offsetInMonthAsNumber = OperandResolver.coerceDoubleToInt(getValue(args[1], ec));

            if (startDateAsNumber < 0 || startDateAsNumber >= DateUtil.MAX_EXCEL_DATE_SERIAL + 1) {
                return ErrorEval.NUM_ERROR;
            }
            int[] fields = ExcelDates.toFields(startDateAsNumber);
            long month = (long) fields[1] + offsetInMonthAsNumber;
            int day = Math.min(fields[2], ExcelDates.lengthOfMonth(fields[0], month));
            double result = ExcelDates.toSerial(fields[0], month, day);
            if (result < 0 || result >= DateUtil.MAX_EXCEL_DATE_SERIAL + 1) {
                return ErrorEval.NUM_ERROR;
            }
            return new NumberEval(result);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static double getValue(ValueEval arg, OperationEvaluationContext ec) throws EvaluationException {
        if (arg == MissingArgEval.instance) {
            throw new EvaluationException(ErrorEval.NA);
        }
        ValueEval ve = OperandResolver.getSingleValue(arg, ec == null ? 0 : ec.getRowIndex(),
                ec == null ? 0 : ec.getColumnIndex());
        if (ve instanceof NumberEval || ve instanceof StringEval || ve instanceof BlankEval) {
            return OperandResolver.coerceValueToDouble(ve);
        }
        // as in Excel, this function does not take a logical value
        throw new EvaluationException(ErrorEval.VALUE_INVALID);
    }
}
