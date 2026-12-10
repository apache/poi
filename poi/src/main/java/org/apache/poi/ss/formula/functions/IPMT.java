/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.ss.formula.functions;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Implementation of Excel's IPMT(rate, per, nper, pv, [fv], [type]) function,
 * which returns the interest portion of the payment for a given period.
 */
public class IPMT extends NumericFunction {

    @Override
    public double eval(ValueEval[] args, int srcCellRow, int srcCellCol) throws EvaluationException {

        if (args.length < 4 || args.length > 6) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }

        double interestRate = argToDouble(args[0], srcCellRow, srcCellCol);
        int period = argToInt(args[1], srcCellRow, srcCellCol);
        int numberPayments = argToInt(args[2], srcCellRow, srcCellCol);
        double PV = argToDouble(args[3], srcCellRow, srcCellCol);
        double FV = args.length > 4 ? optionalArgToDouble(args[4], srcCellRow, srcCellCol) : 0;
        int type = args.length > 5 ? optionalArgToType(args[5], srcCellRow, srcCellCol) : 0;

        double result = Finance.ipmt(interestRate, period, numberPayments, PV, FV, type);

        checkValue(result);

        return result;
    }

    static double argToDouble(ValueEval arg, int srcCellRow, int srcCellCol) throws EvaluationException {
        ValueEval ve = OperandResolver.getSingleValue(arg, srcCellRow, srcCellCol);
        return OperandResolver.coerceValueToDouble(ve);
    }

    static int argToInt(ValueEval arg, int srcCellRow, int srcCellCol) throws EvaluationException {
        ValueEval ve = OperandResolver.getSingleValue(arg, srcCellRow, srcCellCol);
        return OperandResolver.coerceValueToInt(ve);
    }

    /**
     * fv is optional and defaults to 0.
     */
    static double optionalArgToDouble(ValueEval arg, int srcCellRow, int srcCellCol) throws EvaluationException {
        if (arg == MissingArgEval.instance) {
            return 0;
        }
        return argToDouble(arg, srcCellRow, srcCellCol);
    }

    /**
     * type is optional and defaults to 0 (payment at the end of the period); like the other
     * financial functions, any non-zero value means payment at the beginning of the period.
     */
    static int optionalArgToType(ValueEval arg, int srcCellRow, int srcCellCol) throws EvaluationException {
        return optionalArgToDouble(arg, srcCellRow, srcCellCol) != 0 ? 1 : 0;
    }
}
