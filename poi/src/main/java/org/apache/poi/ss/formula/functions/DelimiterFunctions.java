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
import java.util.List;

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Functions that take text apart at delimiters: TEXTBEFORE, TEXTAFTER and TEXTSPLIT.
 */
public final class DelimiterFunctions {

    private DelimiterFunctions() {
        // no instances of this class
    }

    public static final FreeRefFunction TEXTBEFORE = (args, ec) -> evaluateBeforeOrAfter(args, ec, true);
    public static final FreeRefFunction TEXTAFTER = (args, ec) -> evaluateBeforeOrAfter(args, ec, false);
    public static final FreeRefFunction TEXTSPLIT = DelimiterFunctions::evaluateSplit;

    private static ValueEval evaluateBeforeOrAfter(ValueEval[] args, OperationEvaluationContext ec, boolean before) {
        if (args.length < 2 || args.length > 6) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            String text = text(args[0], ec);
            List<String> delimiters = delimiters(args[1], ec);
            int instance = isOmitted(args, 2) ? 1
                    : TextFunction.evaluateIntArg(args[2], ec.getRowIndex(), ec.getColumnIndex());
            boolean ignoreCase = flag(args, 3, ec);
            boolean matchEnd = flag(args, 4, ec);
            if (instance == 0 || Math.abs((long) instance) > Math.max(1, text.length())) {
                return ErrorEval.VALUE_INVALID;
            }
            boolean fromEnd = instance < 0;
            // where the delimiters start and end
            List<int[]> matches;
            if (delimiters.contains("")) {
                // nothing is found at once, at whichever end the search starts
                int at = fromEnd ? text.length() : 0;
                matches = List.of(new int[]{at, at});
            } else {
                matches = find(text, delimiters, ignoreCase);
                if (matchEnd) {
                    // the other end of the text counts as a delimiter
                    if (fromEnd) {
                        matches.add(0, new int[]{0, 0});
                    } else {
                        matches.add(new int[]{text.length(), text.length()});
                    }
                }
            }
            int index = fromEnd ? matches.size() + instance : instance - 1;
            if (index < 0 || index >= matches.size()) {
                return isOmitted(args, 5) ? ErrorEval.NA
                        : OperandResolver.getSingleValue(args[5], ec.getRowIndex(), ec.getColumnIndex());
            }
            int[] match = matches.get(index);
            return new StringEval(before ? text.substring(0, match[0]) : text.substring(match[1]));
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static ValueEval evaluateSplit(ValueEval[] args, OperationEvaluationContext ec) {
        if (args.length < 2 || args.length > 6) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            String text = text(args[0], ec);
            List<String> columnDelimiters = isOmitted(args, 1) ? List.of() : delimiters(args[1], ec);
            List<String> rowDelimiters = isOmitted(args, 2) ? List.of() : delimiters(args[2], ec);
            boolean ignoreEmpty = flag(args, 3, ec);
            boolean ignoreCase = flag(args, 4, ec);
            if (columnDelimiters.isEmpty() && rowDelimiters.isEmpty()
                    || columnDelimiters.contains("") || rowDelimiters.contains("")) {
                return ErrorEval.VALUE_INVALID;
            }
            ValueEval pad = isOmitted(args, 5) ? ErrorEval.NA : value(args[5], ec);

            List<List<String>> rows = new ArrayList<>();
            int width = 0;
            for (String row : split(text, rowDelimiters, ignoreEmpty, ignoreCase)) {
                List<String> cells = split(row, columnDelimiters, ignoreEmpty, ignoreCase);
                if (!cells.isEmpty()) {
                    rows.add(cells);
                    width = Math.max(width, cells.size());
                }
            }
            if (rows.isEmpty()) {
                return ErrorEval.VALUE_INVALID;
            }
            ValueEval[] values = new ValueEval[rows.size() * width];
            for (int i = 0; i < values.length; i++) {
                List<String> cells = rows.get(i / width);
                values[i] = i % width < cells.size() ? new StringEval(cells.get(i % width)) : pad;
            }
            if (values.length == 1) {
                return values[0];
            }
            return new CacheAreaEval(ec.getRowIndex(), ec.getColumnIndex(),
                    ec.getRowIndex() + rows.size() - 1, ec.getColumnIndex() + width - 1, values);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static List<String> split(String text, List<String> delimiters, boolean ignoreEmpty, boolean ignoreCase) {
        List<String> parts = new ArrayList<>();
        int start = 0;
        List<int[]> matches = find(text, delimiters, ignoreCase);
        matches.add(new int[]{text.length(), text.length()});
        for (int[] match : matches) {
            if (!ignoreEmpty || match[0] > start) {
                parts.add(text.substring(start, match[0]));
            }
            start = match[1];
        }
        return parts;
    }

    /**
     * @return where each of the delimiters in the text starts and ends
     */
    private static List<int[]> find(String text, List<String> delimiters, boolean ignoreCase) {
        String folded = ignoreCase ? TextFunction.foldCase(text) : text;
        List<String> sorted = new ArrayList<>();
        for (String delimiter : delimiters) {
            sorted.add(ignoreCase ? TextFunction.foldCase(delimiter) : delimiter);
        }
        // the longest of the delimiters at a position counts
        sorted.sort((a, b) -> b.length() - a.length());
        List<int[]> matches = new ArrayList<>();
        int i = 0;
        while (i < folded.length()) {
            int length = 0;
            for (String delimiter : sorted) {
                if (folded.startsWith(delimiter, i)) {
                    length = delimiter.length();
                    break;
                }
            }
            if (length > 0) {
                matches.add(new int[]{i, i + length});
            }
            i += Math.max(1, length);
        }
        return matches;
    }

    private static boolean isOmitted(ValueEval[] args, int index) {
        return index >= args.length || args[index] == MissingArgEval.instance;
    }

    private static ValueEval value(ValueEval arg, OperationEvaluationContext ec) {
        try {
            return OperandResolver.getSingleValue(arg, ec.getRowIndex(), ec.getColumnIndex());
        } catch (EvaluationException e) {
            // an error is a value like any other
            return e.getErrorEval();
        }
    }

    private static String text(ValueEval arg, OperationEvaluationContext ec) throws EvaluationException {
        return TextFunction.evaluateStringArg(arg, ec.getRowIndex(), ec.getColumnIndex());
    }

    private static boolean flag(ValueEval[] args, int index, OperationEvaluationContext ec) throws EvaluationException {
        if (isOmitted(args, index)) {
            return false;
        }
        Boolean flag = OperandResolver.coerceValueToBoolean(
                OperandResolver.getSingleValue(args[index], ec.getRowIndex(), ec.getColumnIndex()), false);
        return flag != null && flag;
    }

    /** there may be several delimiters, in an area or an array */
    private static List<String> delimiters(ValueEval arg, OperationEvaluationContext ec) throws EvaluationException {
        if (!(arg instanceof TwoDEval area)) {
            return List.of(text(arg, ec));
        }
        List<String> delimiters = new ArrayList<>();
        for (int r = 0; r < area.getHeight(); r++) {
            for (int c = 0; c < area.getWidth(); c++) {
                delimiters.add(text(area.getValue(r, c), ec));
            }
        }
        return delimiters;
    }
}
