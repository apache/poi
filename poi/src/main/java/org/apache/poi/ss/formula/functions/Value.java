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

import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.util.DateParser;
import org.apache.poi.util.StringUtil;

import java.time.DateTimeException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementation for Excel VALUE() function.<p>
 *
 * <b>Syntax</b>:<br> <b>VALUE</b>(<b>text</b>)<br>
 * <p>
 * Converts the text argument to a number. Leading and/or trailing whitespace is
 * ignored. Currency symbols and thousands separators are stripped out.
 * Scientific notation is also supported. If the supplied text does not convert
 * properly the result is <b>#VALUE!</b> error. Blank string converts to zero.
 */
public final class Value extends Fixed1ArgFunction implements ArrayFunction {

    /**
     * "1,0000" is valid, "1,00" is not
     */
    private static final int MIN_DISTANCE_BETWEEN_THOUSANDS_SEPARATOR = 4;
    private static final Pattern EXPONENT = Pattern.compile("[eE][+-]?[0-9]+");
    private static final Pattern BRACKETS = Pattern.compile("\\(([ $0-9.].*)\\)");
    private static final Pattern FRACTION = Pattern.compile("([+-]?)([0-9]+) +([0-9]{1,5})/([0-9]{1,5})");
    /** a date, possibly with a time after it; an abbreviated month has at least three letters */
    private static final Pattern DATE = Pattern.compile("((?:[0-9]+|[A-Za-z]{3,})[-/]\\S+)(?: +(\\S.*))?");
    private static final int MAX_DIGITS = 15;
    private static final Double ZERO = Double.valueOf(0.0);

    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0) {
        ValueEval veText;
        try {
            veText = OperandResolver.getSingleValue(arg0, srcRowIndex, srcColumnIndex);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        String strText = OperandResolver.coerceValueToString(veText);
        if (veText == BlankEval.instance) {
            return new NumberEval(0.0);
        }
        if (StringUtil.isBlank(strText)) {
            return ErrorEval.VALUE_INVALID;
        }
        Double result = convertTextToNumber(strText);
        if (result == null) result = parseBracketsOrFraction(strText.trim());
        if (result == null) result = parseDateTime(strText);
        if (result == null) result = parseDate(strText.trim());
        if (result == null) {
            return ErrorEval.VALUE_INVALID;
        }
        return new NumberEval(result.doubleValue());
    }

    @Override
    public ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length != 1) {
            return ErrorEval.VALUE_INVALID;
        }
        return evaluateOneArrayArg(args[0], srcRowIndex, srcColumnIndex, (valA) ->
                evaluate(srcRowIndex, srcColumnIndex, valA)
        );
    }

    /**
     * @return the value of text such as "(5)", which is -5, or "1 1/2"; <code>null</code> if it is something else
     */
    private static Double parseBracketsOrFraction(String text) {
        Matcher brackets = BRACKETS.matcher(text);
        if (brackets.matches()) {
            Double number = convertTextToNumber(brackets.group(1));
            return number == null ? null : Double.valueOf(-number);
        }
        Matcher fraction = FRACTION.matcher(text);
        if (!fraction.matches()) {
            return null;
        }
        double denominator = Double.parseDouble(fraction.group(4));
        if (denominator == 0) {
            return null;
        }
        double number = Double.parseDouble(fraction.group(2)) + Double.parseDouble(fraction.group(3)) / denominator;
        return fraction.group(1).equals("-") ? -number : number;
    }

    /**
     * @return the value of a date in a format that DATEVALUE accepts, possibly with a time after it
     */
    private static Double parseDate(String text) {
        Matcher matcher = DATE.matcher(text);
        if (!matcher.matches()) {
            return null;
        }
        try {
            double date = DateUtil.getExcelDate(DateParser.parseLocalDate(matcher.group(1)));
            if (date < 0) {
                return null;
            }
            if (matcher.group(2) == null) {
                return date;
            }
            Double time = parseDateTime(matcher.group(2));
            return time == null || time >= 1 ? null : Double.valueOf(date + time);
        } catch (DateTimeException | EvaluationException e) {
            return null;
        }
    }

    /**
     * TODO see if the same functionality is needed in {@link OperandResolver#parseDouble(String)}
     *
     * @return <code>null</code> if there is any problem converting the text
     */
    public static Double convertTextToNumber(String strText) {
        boolean foundCurrency = false;
        boolean foundUnaryPlus = false;
        boolean foundUnaryMinus = false;
        boolean foundPercentage = false;

        int len = strText.length();
        int i;
        for (i = 0; i < len; i++) {
            char ch = strText.charAt(i);
            if (Character.isDigit(ch) || ch == '.') {
                break;
            }
            switch (ch) {
                case ' ':
                    // intervening spaces between '$', '-', '+' are OK
                    continue;
                case '$':
                    if (foundCurrency) {
                        // only one currency symbols is allowed
                        return null;
                    }
                    foundCurrency = true;
                    continue;
                case '+':
                    if (foundUnaryMinus || foundUnaryPlus) {
                        return null;
                    }
                    foundUnaryPlus = true;
                    continue;
                case '-':
                    if (foundUnaryMinus || foundUnaryPlus) {
                        return null;
                    }
                    foundUnaryMinus = true;
                    continue;
                default:
                    // all other characters are illegal
                    return null;
            }
        }
        if (i >= len) {
            // didn't find digits or '.'
            if (foundCurrency || foundUnaryMinus || foundUnaryPlus) {
                return null;
            }
            return ZERO;
        }

        // remove thousands separators

        boolean foundDecimalPoint = false;
        int lastThousandsSeparatorIndex = Short.MIN_VALUE;

        StringBuilder sb = new StringBuilder(len);
        for (; i < len; i++) {
            char ch = strText.charAt(i);
            if (Character.isDigit(ch)) {
                sb.append(ch);
                continue;
            }
            switch (ch) {
                case ' ':
                    String remainingTextTrimmed = strText.substring(i).trim();
                    // support for value[space]%
                    if (remainingTextTrimmed.equals("%")) {
                        foundPercentage = true;
                        break;
                    }
                    if (!remainingTextTrimmed.isEmpty()) {
                        // intervening spaces not allowed once the digits start
                        return null;
                    }
                    break;
                case '.':
                    if (foundDecimalPoint) {
                        return null;
                    }
                    if (i - lastThousandsSeparatorIndex < MIN_DISTANCE_BETWEEN_THOUSANDS_SEPARATOR) {
                        return null;
                    }
                    foundDecimalPoint = true;
                    sb.append('.');
                    continue;
                case ',':
                    if (foundDecimalPoint) {
                        // thousands separators not allowed after '.' or 'E'
                        return null;
                    }
                    int distanceBetweenThousandsSeparators = i - lastThousandsSeparatorIndex;
                    // as long as there are 3 or more digits between
                    if (distanceBetweenThousandsSeparators < MIN_DISTANCE_BETWEEN_THOUSANDS_SEPARATOR) {
                        return null;
                    }
                    lastThousandsSeparatorIndex = i;
                    // don't append ','
                    continue;

                case 'E':
                case 'e':
                    if (i - lastThousandsSeparatorIndex < MIN_DISTANCE_BETWEEN_THOUSANDS_SEPARATOR) {
                        return null;
                    }
                    // append rest of strText and skip to end of loop
                    String exponent = strText.substring(i).trim();
                    if (!EXPONENT.matcher(exponent).matches()) {
                        // Double.parseDouble would accept "1E5d"
                        return null;
                    }
                    sb.append(exponent);
                    i = len;
                    break;
                case '%':
                    foundPercentage = true;
                    break;
                default:
                    // all other characters are illegal
                    return null;
            }
        }
        if (!foundDecimalPoint) {
            if (i - lastThousandsSeparatorIndex < MIN_DISTANCE_BETWEEN_THOUSANDS_SEPARATOR) {
                return null;
            }
        }
        double d;
        try {
            d = Double.parseDouble(to15Digits(sb));
        } catch (NumberFormatException e) {
            // still a problem parsing the number - probably out of range
            return null;
        }
        if (Double.isInfinite(d)) {
            // beyond the double range, e.g. "1E400": Excel has no infinite numbers
            return null;
        }
        double result = foundUnaryMinus ? -d : d;
        return foundPercentage ? result / 100. : result;
    }

    /**
     * Excel reads 15 significant digits: it replaces the ones after them with 0.
     */
    private static String to15Digits(CharSequence number) {
        StringBuilder sb = new StringBuilder(number);
        int digits = 0;
        for (int i = 0; i < sb.length(); i++) {
            char c = sb.charAt(i);
            if (c == 'e' || c == 'E') {
                break;
            }
            if (c != '.' && (digits > 0 || c != '0') && ++digits > MAX_DIGITS) {
                sb.setCharAt(i, '0');
            }
        }
        return sb.toString();
    }

    public static Double parseDateTime(String pText) {

        try {
            return DateUtil.parseDateTime(pText);
        } catch (DateTimeException e) {
            return null;
        }

    }
}
