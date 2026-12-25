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

import static org.apache.poi.ss.formula.functions.EngineeringArgs.check;
import static org.apache.poi.ss.formula.functions.EngineeringArgs.function;
import static org.apache.poi.ss.formula.functions.EngineeringArgs.numberFunction;

import java.util.Locale;
import java.util.function.LongBinaryOperator;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.util.ExcelArithmetic;
import org.apache.poi.util.StringUtil;

/**
 * Functions that convert numbers from one base to another (BIN2HEX, BASE, ARABIC etc.), and those that
 * work on the bits of numbers (BITAND etc.).
 *
 * @since 6.1.0
 */
public final class BaseFunctions {

    private static final int BINARY = 2;
    private static final int OCTAL = 8;
    private static final int DECIMAL_BASE = 10;
    private static final int HEXADECIMAL = 16;

    /** the most digits of a number in BIN2HEX etc.: with all of them, the first bit is the sign */
    private static final int MAX_PLACES = 10;
    private static final double LIMIT_OF_BASE = 0x1p53;
    private static final int MAX_LENGTH = 255;
    private static final double LIMIT_OF_BITS = 0x1p48;
    private static final int MAX_SHIFT = 53;
    private static final int MAX_BITS = 48;

    private static final String ROMAN_DIGITS = "IVXLCDM";
    private static final int[] ROMAN_VALUES = {1, 5, 10, 50, 100, 500, 1000};

    public static final FreeRefFunction BIN2HEX = conversion(BINARY, HEXADECIMAL);
    public static final FreeRefFunction BIN2OCT = conversion(BINARY, OCTAL);
    public static final FreeRefFunction DEC2OCT = conversion(DECIMAL_BASE, OCTAL);
    public static final FreeRefFunction HEX2BIN = conversion(HEXADECIMAL, BINARY);
    public static final FreeRefFunction HEX2OCT = conversion(HEXADECIMAL, OCTAL);
    public static final FreeRefFunction OCT2BIN = conversion(OCTAL, BINARY);
    public static final FreeRefFunction OCT2HEX = conversion(OCTAL, HEXADECIMAL);

    public static final FreeRefFunction BASE = function(2, 3, args -> {
        double number = ExcelArithmetic.truncate(args.number(0));
        check(number >= 0 && number < LIMIT_OF_BASE);
        int radix = evaluateRadix(args);
        double minLength = args.has(2) ? ExcelArithmetic.truncate(args.number(2)) : 0;
        check(minLength >= 0 && minLength <= MAX_LENGTH);
        return new StringEval(pad(Long.toString((long) number, radix), (int) minLength));
    });

    public static final FreeRefFunction DECIMAL = numberFunction(2, 2, args -> {
        String text = args.text(0);
        check(text.length() <= MAX_LENGTH, ErrorEval.VALUE_INVALID);
        int radix = evaluateRadix(args);
        double result = 0;
        // Excel ignores spaces and tabs before the number, but not after it
        int spaces = 0;
        while (spaces < text.length() && (text.charAt(spaces) == ' ' || text.charAt(spaces) == '\t')) {
            spaces++;
        }
        text = text.substring(spaces);
        int start = radix == HEXADECIMAL && (text.startsWith("0x") || text.startsWith("0X")) ? 2 : 0;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            // not the digits of other scripts, or full-width letters
            int digit = c < 0x80 ? Character.digit(c, radix) : -1;
            check(digit >= 0);
            result = result * radix + digit;
        }
        return result;
    });

    public static final FreeRefFunction ARABIC = numberFunction(1, 1, args -> {
        String text = args.text(0);
        check(text.length() <= MAX_LENGTH, ErrorEval.VALUE_INVALID);
        text = text.trim().toUpperCase(Locale.ROOT);
        boolean negative = text.startsWith("-");
        int result = 0;
        int largest = 0;
        // a digit counts as negative if a larger one is after it
        for (int i = text.length() - 1; i >= (negative ? 1 : 0); i--) {
            int digit = ROMAN_DIGITS.indexOf(text.charAt(i));
            check(digit >= 0, ErrorEval.VALUE_INVALID);
            int value = ROMAN_VALUES[digit];
            result += value < largest ? -value : value;
            largest = Math.max(largest, value);
        }
        return negative ? -result : result;
    });

    public static final FreeRefFunction BITAND = bits((a, b) -> a & b);
    public static final FreeRefFunction BITOR = bits((a, b) -> a | b);
    public static final FreeRefFunction BITXOR = bits((a, b) -> a ^ b);
    public static final FreeRefFunction BITLSHIFT = shift(1);
    public static final FreeRefFunction BITRSHIFT = shift(-1);

    private BaseFunctions() {
        // no instances of this class
    }

    private static int evaluateRadix(EngineeringArgs args) throws EvaluationException {
        double radix = ExcelArithmetic.truncate(args.number(1));
        check(radix >= Character.MIN_RADIX && radix <= Character.MAX_RADIX);
        return (int) radix;
    }

    private static FreeRefFunction conversion(int from, int to) {
        int bitsPerDigit = Integer.numberOfTrailingZeros(to);
        long limit = 1L << (MAX_PLACES * bitsPerDigit - 1);
        return function(1, 2, args -> {
            double number;
            if (from == DECIMAL_BASE) {
                number = args.strictInteger(0);
            } else {
                try {
                    number = BaseNumberUtils.convertToDecimal(args.strictText(0), from, MAX_PLACES);
                } catch (IllegalArgumentException e) {
                    return ErrorEval.NUM_ERROR;
                }
            }
            // also for a negative number, although the places do not matter to it
            double places = args.has(1) ? args.strictInteger(1) : MAX_PLACES;
            check(places >= 1 && places <= MAX_PLACES);
            check(number >= -limit && number < limit);
            long value = (long) number;
            if (value < 0) {
                value += 2 * limit;
                return new StringEval(upperCase(Long.toString(value, to)));
            }
            String digits = Long.toString(value, to);
            check(digits.length() <= places);
            return new StringEval(pad(digits, args.has(1) ? (int) places : 0));
        });
    }

    private static String pad(String digits, int length) {
        return upperCase(digits.length() < length ? StringUtil.repeat('0', length - digits.length()) + digits : digits);
    }

    private static String upperCase(String digits) {
        return digits.toUpperCase(Locale.ROOT);
    }

    private static FreeRefFunction bits(LongBinaryOperator operator) {
        return numberFunction(2, 2, args -> operator.applyAsLong(evaluateBits(args, 0), evaluateBits(args, 1)));
    }

    private static FreeRefFunction shift(int direction) {
        return numberFunction(2, 2, args -> {
            long number = evaluateBits(args, 0);
            double shift = direction * ExcelArithmetic.truncate(args.number(1));
            check(Math.abs(shift) <= MAX_SHIFT);
            if (shift > MAX_BITS) {
                // all the bits are shifted out of the 48 that Excel keeps, which is not the error that it is
                // if only some of them are
                return 0;
            }
            double result = Math.floor(Math.scalb((double) number, (int) shift));
            check(result < LIMIT_OF_BITS);
            return result;
        });
    }

    private static long evaluateBits(EngineeringArgs args, int index) throws EvaluationException {
        double number = args.number(index);
        check(number >= 0 && number < LIMIT_OF_BITS && number == Math.floor(number));
        return (long) number;
    }
}
