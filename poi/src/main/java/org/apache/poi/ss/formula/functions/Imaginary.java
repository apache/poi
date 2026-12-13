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
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.util.Removal;

import java.util.regex.Pattern;

/**
 * Implementation for Excel IMAGINARY() function.
 * <p>
 * <b>Syntax</b>:<br> <b>IMAGINARY  </b>(<b>Inumber</b>)<br>
 * <p>
 * Returns the imaginary coefficient of a complex number in x + yi or x + yj text format.
 * <p>
 * Inumber     is a complex number for which you want the imaginary coefficient.
 * <p>
 * Remarks
 * <ul>
 * <li>Use COMPLEX to convert real and imaginary coefficients into a complex number.</li>
 * </ul>
 */
public class Imaginary extends Fixed1ArgFunction implements FreeRefFunction {

    public static final FreeRefFunction instance = new Imaginary();

    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final String GROUP1_REAL_SIGN_REGEX = "([+-]?)";
    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final String GROUP2_REAL_INTEGER_OR_DOUBLE_REGEX = "([0-9]+\\.[0-9]+|[0-9]*)";
    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final String GROUP3_IMAGINARY_SIGN_REGEX = "([+-]?)";
    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final String GROUP4_IMAGINARY_INTEGER_OR_DOUBLE_REGEX = "([0-9]+\\.[0-9]+|[0-9]*)";
    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final String GROUP5_IMAGINARY_GROUP_REGEX = "([ij]?)";

    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final Pattern COMPLEX_NUMBER_PATTERN
            = Pattern.compile(GROUP1_REAL_SIGN_REGEX + GROUP2_REAL_INTEGER_OR_DOUBLE_REGEX +
            GROUP3_IMAGINARY_SIGN_REGEX + GROUP4_IMAGINARY_INTEGER_OR_DOUBLE_REGEX + GROUP5_IMAGINARY_GROUP_REGEX);

    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final int GROUP1_REAL_SIGN = 1;
    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final int GROUP2_IMAGINARY_INTEGER_OR_DOUBLE = 2;
    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final int GROUP3_IMAGINARY_SIGN = 3;
    /** @deprecated POI 6.1.0, no longer used */
    @Deprecated
    @Removal(version="7.0.0")
    public static final int GROUP4_IMAGINARY_INTEGER_OR_DOUBLE = 4;

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval inumberVE) {
        return ComplexFunctions.imaginary(inumberVE, srcRowIndex, srcColumnIndex);
    }

    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        if (args.length != 1) {
            return ErrorEval.VALUE_INVALID;
        }
        return evaluate(ec.getRowIndex(), ec.getColumnIndex(), args[0]);
    }
}
