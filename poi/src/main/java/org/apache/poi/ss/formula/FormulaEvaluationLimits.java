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

package org.apache.poi.ss.formula;

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * The limits that formula evaluation keeps to, which apply to all workbooks.
 * <ul>
 * <li>The length of the text that an operator or a function results in. A formula can make text much
 * longer than the text it reads, e.g. each formula of a chain of {@code =A1&A1} doubles it, so that
 * a small workbook could otherwise evaluate to as much text as there is memory for.
 * A longer result is #VALUE!, as it is in Excel.</li>
 * <li>The length of the text that is read as a number. Longer text is not a number.</li>
 * </ul>
 *
 * @since 6.1.0
 */
public final class FormulaEvaluationLimits {

    /**
     * The number of characters that a cell holds: {@link SpreadsheetVersion#getMaxTextLength()}
     * of {@link SpreadsheetVersion#EXCEL2007}.
     */
    public static final int DEFAULT_MAX_TEXT_LENGTH = SpreadsheetVersion.EXCEL2007.getMaxTextLength();

    /**
     * Far more characters than it takes to write any number that fits a {@code double}.
     * The same as the default of XMLBeans for the numbers that it reads.
     */
    public static final int DEFAULT_MAX_NUMBER_TEXT_LENGTH = 1024;

    private static volatile int maxTextLength = DEFAULT_MAX_TEXT_LENGTH;
    private static volatile int maxNumberTextLength = DEFAULT_MAX_NUMBER_TEXT_LENGTH;

    private FormulaEvaluationLimits() {
        // no instances of this class
    }

    /**
     * @param length the most characters that the text result of an operator or a function may have
     *               (defaults to {@link #DEFAULT_MAX_TEXT_LENGTH}); a longer result is #VALUE!
     * @throws IllegalArgumentException if {@code length} is negative
     */
    public static void setMaxTextLength(int length) {
        if (length < 0) {
            throw new IllegalArgumentException("length must not be negative: " + length);
        }
        maxTextLength = length;
    }

    /**
     * @return the most characters that the text result of an operator or a function may have
     * @see #setMaxTextLength(int)
     */
    public static int getMaxTextLength() {
        return maxTextLength;
    }

    /**
     * @param length the most characters, including any spaces around the number, that text may have for
     *               it to be read as a number (defaults to {@link #DEFAULT_MAX_NUMBER_TEXT_LENGTH});
     *               longer text is not a number
     * @throws IllegalArgumentException if {@code length} is negative
     */
    public static void setMaxNumberTextLength(int length) {
        if (length < 0) {
            throw new IllegalArgumentException("length must not be negative: " + length);
        }
        maxNumberTextLength = length;
    }

    /**
     * @return the most characters that text may have for it to be read as a number
     * @see #setMaxNumberTextLength(int)
     */
    public static int getMaxNumberTextLength() {
        return maxNumberTextLength;
    }

    /**
     * To be called before text is built, with the length that it is going to have, so that text
     * beyond the limit is not allocated.
     *
     * @throws EvaluationException (#VALUE!) if text of that length is longer than {@link #getMaxTextLength()}
     */
    public static void checkTextLength(long length) throws EvaluationException {
        if (length > maxTextLength) {
            throw EvaluationException.invalidValue();
        }
    }

    /**
     * Appends to the text that an operator or a function results in, unless that makes it longer
     * than {@link #getMaxTextLength()}.
     *
     * @throws EvaluationException (#VALUE!) if the text would be longer than {@link #getMaxTextLength()}
     */
    public static void append(StringBuilder result, CharSequence text) throws EvaluationException {
        checkTextLength(result.length() + (long) text.length());
        result.append(text);
    }

    /**
     * @return the text as a result, or #VALUE! if it is longer than {@link #getMaxTextLength()}
     */
    public static ValueEval textResult(String text) {
        return text.length() > maxTextLength ? ErrorEval.VALUE_INVALID : new StringEval(text);
    }

    /**
     * @return whether the text is short enough to be read as a number, see {@link #getMaxNumberTextLength()}
     */
    public static boolean isNumberTextLengthAllowed(CharSequence text) {
        return text.length() <= maxNumberTextLength;
    }
}
