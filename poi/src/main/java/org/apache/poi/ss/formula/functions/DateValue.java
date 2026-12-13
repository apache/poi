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

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ss.formula.eval.*;

import java.time.DateTimeException;

/**
 * Implementation for the DATEVALUE() Excel function.<p>
 *
 * <b>Syntax:</b><br>
 * <b>DATEVALUE</b>(<b>date_text</b>)
 * <p>
 * The <b>DATEVALUE</b> function converts a date that is stored as text to a serial number that Excel
 * recognizes as a date. For example, the formula <b>=DATEVALUE("1/1/2008")</b> returns 39448, the
 * serial number of the date 1/1/2008. Any time element is ignored (see {@link TimeValue}).
 * Remember, though, that your computer's system date setting may
 * cause the results of a <b>DATEVALUE</b> function to vary from this example
 * <p>
 * The <b>DATEVALUE</b> function is helpful in cases where a worksheet contains dates in a text format
 * that you want to filter, sort, or format as dates, or use in date calculations.
 * <p>
 * To view a date serial number as a date, you must apply a date format to the cell. Find links to more
 * information about displaying numbers as dates in the See Also section.
 */
public class DateValue extends Fixed1ArgFunction {

    private static final Logger LOG = PoiLogManager.getLogger(DateValue.class);

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval dateTextArg) {
        try {
            String dateText = OperandResolver.coerceValueToString(
                    OperandResolver.getSingleValue(dateTextArg, srcRowIndex, srcColumnIndex));

            if (dateText == null || dateText.isEmpty()) {
                return ErrorEval.VALUE_INVALID;
            }

            Double dateTime = ExcelDates.parseDateTime(dateText);
            if (dateTime == null) {
                return ErrorEval.VALUE_INVALID;
            }
            // text with only a time has the date 0, like a time of 24 hours or more
            return new NumberEval(ExcelDates.isTime(dateText) ? 0 : Math.floor(dateTime));
        } catch (DateTimeException dte) {
            LOG.atInfo().log("Failed to parse date", dte);
            return ErrorEval.VALUE_INVALID;
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }
}
