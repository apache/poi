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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.formula.EvaluationWorkbook;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.StringValueEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.usermodel.DataFormatter;

public abstract class TextFunction implements Function {
    protected static final DataFormatter formatter = new DataFormatter();

    /**
     * The longest text a formula may result in. A cell holds at most that many characters, in both
     * {@link org.apache.poi.ss.SpreadsheetVersion}s, so a longer result is #VALUE!.
     *
     * @since POI 6.1.0
     */
    public static final int MAX_RESULT_LENGTH = 32767;

    protected static String evaluateStringArg(ValueEval eval, int srcRow, int srcCol) throws EvaluationException {
        ValueEval ve = OperandResolver.getSingleValue(eval, srcRow, srcCol);
        return OperandResolver.coerceValueToString(ve);
    }

    protected static int evaluateIntArg(ValueEval arg, int srcCellRow, int srcCellCol) throws EvaluationException {
        ValueEval ve = OperandResolver.getSingleValue(arg, srcCellRow, srcCellCol);
        try {
            return OperandResolver.coerceValueToInt(ve);
        } catch (EvaluationException e) {
            // a count or position beyond the int range is #VALUE! in the text functions
            throw EvaluationException.invalidValue();
        }
    }

    protected static double evaluateDoubleArg(ValueEval arg, int srcCellRow, int srcCellCol) throws EvaluationException {
        ValueEval ve = OperandResolver.getSingleValue(arg, srcCellRow, srcCellCol);
        return OperandResolver.coerceValueToDouble(ve);
    }

    @Override
    public final ValueEval evaluate(ValueEval[] args, int srcCellRow, int srcCellCol) {
        try {
            return evaluateFunc(args, srcCellRow, srcCellCol);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    protected abstract ValueEval evaluateFunc(ValueEval[] args, int srcCellRow, int srcCellCol) throws EvaluationException;

    /* ---------------------------------------------------------------------- */

    private static abstract class SingleArgTextFunc extends Fixed1ArgFunction {

        protected SingleArgTextFunc() {
            // no fields to initialise
        }
        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0) {
            String arg;
            try {
                arg = evaluateStringArg(arg0, srcRowIndex, srcColumnIndex);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
            return evaluate(arg);
        }
        protected abstract ValueEval evaluate(String arg);
    }

    /**
     * Returns the character specified by a number.
     */
    public static final Function CHAR = new Fixed1ArgFunction() {
        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0) {
            int arg;
            try {
                arg = evaluateIntArg(arg0, srcRowIndex, srcColumnIndex);
                if (arg < 1 || arg >= 256) {
                    throw new EvaluationException(ErrorEval.VALUE_INVALID);
                }

            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
            return new StringEval(String.valueOf(CharacterFunctions.fromAnsi(arg)));
        }
    };

    public static final Function LEN = new SingleArgTextFunc() {
        @Override
        protected ValueEval evaluate(String arg) {
            return new NumberEval(arg.length());
        }
    };

    public static final Function LOWER = new SingleArgTextFunc() {
        @Override
        protected ValueEval evaluate(String arg) {
            return new StringEval(arg.toLowerCase(Locale.ROOT));
        }
    };

    public static final Function UPPER = new SingleArgTextFunc() {
        @Override
        protected ValueEval evaluate(String arg) {
            // each character on its own: in Excel, unlike in Java, the upper case of "\u00df" is not "SS"
            StringBuilder sb = new StringBuilder(arg.length());
            arg.codePoints().map(Character::toUpperCase).forEach(sb::appendCodePoint);
            return new StringEval(sb.toString());
        }
    };

    /**
     * Implementation of the PROPER function:
     * Normalizes all words (separated by non-word characters) by
     * making the first letter upper and the rest lower case.
     *
     * This is nearly equivalent to toTitleCase if the Java language had it
     */
    public static final Function PROPER = new SingleArgTextFunc() {
        @Override
        protected ValueEval evaluate(String text) {
            StringBuilder sb = new StringBuilder();
            boolean shouldMakeUppercase = true;
            for(final char ch : text.toCharArray()) {

                // Note: we are using String.toUpperCase() here on purpose as it handles certain things
                // better than Character.toUpperCase(), e.g. German "scharfes s" is translated
                // to "SS" (i.e. two characters), if uppercased properly!
                if (shouldMakeUppercase) {
                    sb.append(String.valueOf(ch).toUpperCase(Locale.ROOT));
                }
                else {
                    sb.append(String.valueOf(ch).toLowerCase(Locale.ROOT));
                }
                shouldMakeUppercase = !Character.isLetter(ch);
            }
            return new StringEval(sb.toString());
        }
    };

    /**
     * An implementation of the TRIM function:
     * Removes leading and trailing spaces from value if evaluated operand
     *  value is string. Since POI 5.1.0, this also trims double spaces so that only 1
     *  is kept, and other white space such as tabs is not removed (https://bz.apache.org/bugzilla/show_bug.cgi?id=65230).
     * Author: Manda Wilson &lt; wilson at c bio dot msk cc dot org &gt;
     */
    public static final Function TRIM = new SingleArgTextFunc() {
        @Override
        protected ValueEval evaluate(String arg) {
            return new StringEval(arg.replaceAll(" +", " ").replaceAll("^ | \\z", ""));
        }
    };

    /**
     * An implementation of the CLEAN function:
     * In Excel, the Clean function removes all non-printable characters from a string.
     *
     * Author: Aniket Banerjee(banerjee@google.com)
     */
    public static final Function CLEAN = new SingleArgTextFunc() {
        @Override
        protected ValueEval evaluate(String arg) {
            StringBuilder result = new StringBuilder();
            for (final char c : arg.toCharArray()) {
                if (isPrintable(c)) {
                    result.append(c);
                }
            }
            return new StringEval(result.toString());
        }

        /**
         * From Excel docs: The CLEAN function was designed to remove the first 32 nonprinting characters
         * in the 7-bit ASCII code (values 0 through 31) from text. In the Unicode character set,
         * there are additional nonprinting characters (values 127, 129, 141, 143, 144, and 157). By itself,
         * the CLEAN function does not remove these additional  nonprinting characters. To do this task,
         * use the SUBSTITUTE function to replace the higher value Unicode characters with the 7-bit ASCII
         * characters for which the TRIM and CLEAN functions were designed.
         *
         * @param c the character to test
         * @return  whether the character is printable
         */
        private boolean isPrintable(char c){
            return c >= 32;
        }
    };

    /**
     * An implementation of the MID function<br>
     * MID returns a specific number of
     * characters from a text string, starting at the specified position.<p>
     *
     * <b>Syntax</b>:<br> <b>MID</b>(<b>text</b>, <b>start_num</b>,
     * <b>num_chars</b>)<br>
     *
     * Author: Manda Wilson &lt; wilson at c bio dot msk cc dot org &gt;
     */
    public static final Function MID = new Fixed3ArgFunction() {

        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0,
                ValueEval arg1, ValueEval arg2) {
            String text;
            int startCharNum;
            int numChars;
            try {
                text = evaluateStringArg(arg0, srcRowIndex, srcColumnIndex);
                startCharNum = evaluateIntArg(arg1, srcRowIndex, srcColumnIndex);
                numChars = evaluateIntArg(arg2, srcRowIndex, srcColumnIndex);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
            int startIx = startCharNum - 1; // convert to zero-based

            // Note - for start_num arg, blank/zero causes error(#VALUE!),
            // but for num_chars causes empty string to be returned.
            if (startIx < 0) {
                return ErrorEval.VALUE_INVALID;
            }
            if (numChars < 0) {
                return ErrorEval.VALUE_INVALID;
            }
            int len = text.length();
            if (startIx > len) {
                return new StringEval("");
            }
            int endIx = (int) Math.min((long) startIx + numChars, len);
            String result = text.substring(startIx, endIx);
            return new StringEval(result);
        }
    };

    private static final class LeftRight extends Var1or2ArgFunction {
        private static final ValueEval DEFAULT_ARG1 = new NumberEval(1.0);
        private final boolean _isLeft;

        protected LeftRight(boolean isLeft) {
            _isLeft = isLeft;
        }

        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0) {
            return evaluate(srcRowIndex, srcColumnIndex, arg0, DEFAULT_ARG1);
        }

        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0,
                ValueEval arg1) {
            String arg;
            int index;
            try {
                arg = evaluateStringArg(arg0, srcRowIndex, srcColumnIndex);
                index = evaluateIntArg(arg1, srcRowIndex, srcColumnIndex);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }

            if(index < 0) {
                return ErrorEval.VALUE_INVALID;
            }

            String result;
            if (_isLeft) {
                result = arg.substring(0, Math.min(arg.length(), index));
            } else {
                result = arg.substring(Math.max(0, arg.length()-index));
            }
            return new StringEval(result);
        }
    }

    public static final Function LEFT = new LeftRight(true);
    public static final Function RIGHT = new LeftRight(false);

    /**
     * Appends to a text result, which has to stay within {@link #MAX_RESULT_LENGTH} characters.
     *
     * @return whether the text was appended
     */
    private static boolean appendToResult(StringBuilder result, String text) {
        if (result.length() + (long) text.length() > MAX_RESULT_LENGTH) {
            return false;
        }
        result.append(text);
        return true;
    }

    public static final FreeRefFunction CONCAT = (args, ec) -> {
        StringBuilder sb = new StringBuilder();
        for (ValueEval arg : args) {
            try {
                if (arg instanceof AreaEval area) {
                    for (int rn=0; rn<area.getHeight(); rn++) {
                        for (int cn=0; cn<area.getWidth(); cn++) {
                            ValueEval ve = area.getRelativeValue(rn, cn);
                            if (!appendToResult(sb, evaluateStringArg(ve, ec.getRowIndex(), ec.getColumnIndex()))) {
                                return ErrorEval.VALUE_INVALID;
                            }
                        }
                    }
                } else if (!appendToResult(sb, evaluateStringArg(arg, ec.getRowIndex(), ec.getColumnIndex()))) {
                    return ErrorEval.VALUE_INVALID;
                }
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        }
        return new StringEval(sb.toString());
    };

    public static final Function CONCATENATE = (args, srcRowIndex, srcColumnIndex) -> {
        StringBuilder sb = new StringBuilder();
        for (ValueEval arg : args) {
            try {
                if (!appendToResult(sb, evaluateStringArg(arg, srcRowIndex, srcColumnIndex))) {
                    return ErrorEval.VALUE_INVALID;
                }
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        }
        return new StringEval(sb.toString());
    };

    public static final Function EXACT = new Fixed2ArgFunction() {

        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0,
                ValueEval arg1) {
            String s0;
            String s1;
            try {
                s0 = evaluateStringArg(arg0, srcRowIndex, srcColumnIndex);
                s1 = evaluateStringArg(arg1, srcRowIndex, srcColumnIndex);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
            return BoolEval.valueOf(s0.equals(s1));
        }
    };

    /**
     * An implementation of the TEXT function<br>
     * TEXT returns a number value formatted with the given number formatting string.
     * This function is not a complete implementation of the Excel function, but
     *  handles most of the common cases. All work is passed down to
     *  {@link DataFormatter} to be done, as this works much the same as the
     *  display focused work that that does.
     *
     * <b>Syntax</b>:<br> <b>TEXT</b>(<b>value</b>, <b>format_text</b>)<br>
     */
    public static final Function TEXT = new Text();

    private static final class Text extends Fixed2ArgFunction implements FreeRefFunction {
        /** how much less the serial number of a date is in the 1904 date system */
        private static final int DAYS_1900_TO_1904 = 1462;

        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1) {
            return evaluate(srcRowIndex, srcColumnIndex, arg0, arg1, false);
        }

        /**
         * Formats dates in the date system of the workbook that is being evaluated.
         */
        @Override
        public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
            if (args.length != 2) {
                return ErrorEval.VALUE_INVALID;
            }
            EvaluationWorkbook workbook = ec.getWorkbook();
            return evaluate(ec.getRowIndex(), ec.getColumnIndex(), args[0], args[1],
                    workbook != null && workbook.isDate1904());
        }

        private ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1,
                boolean date1904) {
            ValueEval valueEval;

            try {
                ValueEval valueVe = OperandResolver.getSingleValue(arg0, srcRowIndex, srcColumnIndex);
                ValueEval formatVe = OperandResolver.getSingleValue(arg1, srcRowIndex, srcColumnIndex);
                try {
                    Double valueDouble = null;
                    String evaluated = null;
                    boolean use1904Windowing = date1904;

                    if (valueVe == BlankEval.instance || valueVe == MissingArgEval.instance) {
                        valueDouble = 0.0;
                    } else if (valueVe instanceof BoolEval be) {
                        evaluated = be.getStringValue();
                    } else if (valueVe instanceof NumericValueEval ne) {
                        valueDouble = ne.getNumberValue();
                    } else if (valueVe instanceof StringEval se) {
                        evaluated = se.getStringValue();
                        valueDouble = OperandResolver.parseDouble(evaluated);
                        if (valueDouble == null) {
                            try {
                                valueDouble = OperandResolver.parseDateTime(evaluated);
                            } catch (Exception ignored) {
                            }
                            if (valueDouble != null && date1904) {
                                // the text was read as a date of the 1900 date system
                                if (valueDouble >= DAYS_1900_TO_1904) {
                                    valueDouble -= DAYS_1900_TO_1904;
                                } else if (valueDouble >= 1) {
                                    // a date that the 1904 date system does not have
                                    use1904Windowing = false;
                                }
                            }
                        }
                    }
                    if (valueDouble != null) {
                        String format = formatPatternValueEval2String(formatVe);
                        evaluated = formatter.formatRawCellContents(valueDouble, -1, format, use1904Windowing);
                    }

                    valueEval = new StringEval(evaluated);
                } catch (Exception e) {
                    valueEval = ErrorEval.VALUE_INVALID;
                }
            } catch (EvaluationException e) {
                valueEval = e.getErrorEval();
            }

            return valueEval;
        }

        /**
         * Using it instead of {@link OperandResolver#coerceValueToString(ValueEval)} in order to handle booleans differently.
         */
        private String formatPatternValueEval2String(ValueEval ve) {
            final String format;
            if (!(ve instanceof BoolEval) && (ve instanceof StringValueEval sve)) {
                format = sve.getStringValue();
            } else if (ve == BlankEval.instance || ve == MissingArgEval.instance) {
                format = "";
            } else {
                throw new IllegalArgumentException("Unexpected eval class (" + ve.getClass().getName() + ")");
            }

            return format;
        }
    }

    /**
     * Folds the case of each character on its own, so that positions stay the same: the upper case of a string
     * may be longer than it, as that of "\u00df" is "SS".
     */
    static String foldCase(String text) {
        char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            chars[i] = (char) Character.toLowerCase(Character.toUpperCase((int) chars[i]));
        }
        return new String(chars);
    }

    private static final class SearchFind extends Var2or3ArgFunction {

        /** pattern token for {@code ?}: any single character */
        private static final int ANY_CHAR = -1;

        private final boolean _isCaseSensitive;

        public SearchFind(boolean isCaseSensitive) {
            _isCaseSensitive = isCaseSensitive;
        }

        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1) {
            try {
                String needle = TextFunction.evaluateStringArg(arg0, srcRowIndex, srcColumnIndex);
                String haystack = TextFunction.evaluateStringArg(arg1, srcRowIndex, srcColumnIndex);
                return eval(haystack, needle, 0);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        }

        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1,
                ValueEval arg2) {
            try {
                String needle = TextFunction.evaluateStringArg(arg0, srcRowIndex, srcColumnIndex);
                String haystack = TextFunction.evaluateStringArg(arg1, srcRowIndex, srcColumnIndex);
                // evaluate third arg and convert from 1-based to 0-based index
                int startpos = TextFunction.evaluateIntArg(arg2, srcRowIndex, srcColumnIndex) - 1;
                if (startpos < 0) {
                    return ErrorEval.VALUE_INVALID;
                }
                return eval(haystack, needle, startpos);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        }

        private ValueEval eval(String haystack, String needle, int startIndex) {
            if (startIndex > haystack.length()) {
                return ErrorEval.VALUE_INVALID;
            }
            int result;
            if (_isCaseSensitive) {
                result = haystack.indexOf(needle, startIndex);
            } else if (hasWildcard(needle)) {
                result = wildcardIndexOf(foldCase(haystack), foldCase(needle), startIndex);
            } else {
                result = foldCase(haystack).indexOf(foldCase(needle), startIndex);
            }
            if (result == -1) {
                return ErrorEval.VALUE_INVALID;
            }
            return new NumberEval(result + 1.);
        }

        private static boolean hasWildcard(String needle) {
            return needle.indexOf('?') >= 0 || needle.indexOf('*') >= 0 || needle.indexOf('~') >= 0;
        }

        /**
         * Search with the Excel wildcards (callers fold the case of both strings first): {@code ?} matches any single character,
         * {@code *} any sequence of characters, and {@code ~} is dropped and makes the character after it
         * literal (so {@code ~?}, {@code ~*} and {@code ~~} match {@code ?}, {@code *} and {@code ~}, and
         * {@code ~b} matches {@code b}). A {@code ~} at the end of the pattern is kept as a plain character.
         * <p>
         * The pattern is split at each {@code *}. The first part must match at the returned position,
         * and each later part is taken at its earliest occurrence after the previous one. If that fails
         * for the first position where the first part matches, it fails for every later position too.
         *
         * @return the 0-based index of the first match at or after {@code startIndex}, or -1
         */
        private static int wildcardIndexOf(String haystack, String pattern, int startIndex) {
            List<int[]> parts = new ArrayList<>();
            int[] part = new int[pattern.length()];
            int partLength = 0;
            for (int i = 0; i < pattern.length(); i++) {
                char ch = pattern.charAt(i);
                if (ch == '*') {
                    parts.add(Arrays.copyOf(part, partLength));
                    partLength = 0;
                    continue;
                }
                if (ch == '?') {
                    part[partLength++] = ANY_CHAR;
                    continue;
                }
                if (ch == '~' && i + 1 < pattern.length()) {
                    // Excel drops the tilde and takes the next character literally, whatever it is
                    i++;
                    ch = pattern.charAt(i);
                }
                part[partLength++] = ch;
            }
            parts.add(Arrays.copyOf(part, partLength));

            int[] first = parts.get(0);
            for (int start = startIndex; start + first.length <= haystack.length(); start++) {
                if (!matchesAt(haystack, start, first)) {
                    continue;
                }
                int pos = start + first.length;
                for (int p = 1; p < parts.size(); p++) {
                    int[] next = parts.get(p);
                    while (pos + next.length <= haystack.length() && !matchesAt(haystack, pos, next)) {
                        pos++;
                    }
                    if (pos + next.length > haystack.length()) {
                        return -1;
                    }
                    pos += next.length;
                }
                return start;
            }
            return -1;
        }

        private static boolean matchesAt(String haystack, int start, int[] part) {
            for (int i = 0; i < part.length; i++) {
                if (part[i] != ANY_CHAR && part[i] != haystack.charAt(start + i)) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * Implementation of the FIND() function.<p>
     *
     * <b>Syntax</b>:<br>
     * <b>FIND</b>(<b>find_text</b>, <b>within_text</b>, start_num)<p>
     *
     * FIND returns the character position of the first (case sensitive) occurrence of
     * {@code find_text} inside {@code within_text}.  The third parameter,
     * {@code start_num}, is optional (default=1) and specifies where to start searching
     * from.  Character positions are 1-based.<p>
     *
     * Author: Torstein Tauno Svendsen (torstei@officenet.no)
     */
    public static final Function FIND = new SearchFind(true);

    /**
     * Implementation of the SEARCH() function.<p>
     *
     * <b>Syntax</b>:<br>
     * <b>SEARCH</b>(<b>find_text</b>, <b>within_text</b>, start_num)<p>
     *
     * SEARCH is a case-insensitive version of FIND() that also accepts the wildcards {@code ?}
     * (any single character) and {@code *} (any sequence of characters) in {@code find_text}.
     * A tilde ({@code ~}) is dropped and makes the character after it literal, so {@code ~?}, {@code ~*}
     * and {@code ~~} find {@code ?}, {@code *} and {@code ~}.
     */
    public static final Function SEARCH = new SearchFind(false);
}
