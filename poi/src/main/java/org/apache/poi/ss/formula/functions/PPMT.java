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

import static org.apache.poi.ss.formula.functions.IPMT.argToDouble;
import static org.apache.poi.ss.formula.functions.IPMT.optionalArgToDouble;
import static org.apache.poi.ss.formula.functions.IPMT.optionalArgToType;

import org.apache.poi.ss.formula.eval.*;

/**
 * Implementation of Excel's PPMT(rate, per, nper, pv, [fv], [type]) function,
 * which returns the principal portion of the payment for a given period.
 */
public class PPMT extends NumericFunction {

    @Override
    public double eval(ValueEval[] args, int srcCellRow, int srcCellCol) throws EvaluationException {

        if (args.length < 4 || args.length > 6) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }

        double interestRate = argToDouble(args[0], srcCellRow, srcCellCol);
        // Excel uses fractional periods as they are, without truncating them
        double period = argToDouble(args[1], srcCellRow, srcCellCol);
        double numberPayments = argToDouble(args[2], srcCellRow, srcCellCol);
        double PV = argToDouble(args[3], srcCellRow, srcCellCol);
        double FV = args.length > 4 ? optionalArgToDouble(args[4], srcCellRow, srcCellCol) : 0;
        int type = args.length > 5 ? optionalArgToType(args[5], srcCellRow, srcCellCol) : 0;

        double result = Finance.ppmt(interestRate, period, numberPayments, PV, FV, type);

        checkValue(result);

        return result;
    }
}
