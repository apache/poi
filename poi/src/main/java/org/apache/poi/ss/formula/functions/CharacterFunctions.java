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

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Functions that convert characters: UNICHAR, UNICODE, ASC and DBCS (which is called JIS in Japanese).
 */
public final class CharacterFunctions {

    private CharacterFunctions() {
        // no instances of this class
    }

    /** the half-width katakana, from U+FF61, as full-width ones */
    private static final String KATAKANA =
            "\u3002\u300c\u300d\u3001\u30fb\u30f2\u30a1\u30a3\u30a5\u30a7\u30a9\u30e3\u30e5\u30e7\u30c3\u30fc"
            + "\u30a2\u30a4\u30a6\u30a8\u30aa\u30ab\u30ad\u30af\u30b1\u30b3\u30b5\u30b7\u30b9\u30bb\u30bd\u30bf"
            + "\u30c1\u30c4\u30c6\u30c8\u30ca\u30cb\u30cc\u30cd\u30ce\u30cf\u30d2\u30d5\u30d8\u30db\u30de\u30df"
            + "\u30e0\u30e1\u30e2\u30e4\u30e6\u30e8\u30e9\u30ea\u30eb\u30ec\u30ed\u30ef\u30f3\u309b\u309c";
    private static final char FIRST_HALF_WIDTH_KATAKANA = '\uff61';
    private static final char VOICED_MARK = '\uff9e';
    private static final char SEMI_VOICED_MARK = '\uff9f';

    private static final char IDEOGRAPHIC_SPACE = '\u3000';
    /** from a half-width ASCII character to a full-width one */
    private static final int ASCII_OFFSET = 0xFEE0;

    public static final FreeRefFunction UNICHAR = (args, ec) -> {
        if (args.length != 1) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            int codePoint = TextFunction.evaluateIntArg(args[0], ec.getRowIndex(), ec.getColumnIndex());
            if (codePoint < 1 || codePoint > Character.MAX_CODE_POINT) {
                return ErrorEval.VALUE_INVALID;
            }
            if (codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE
                    || codePoint == 0xFFFE || codePoint == 0xFFFF) {
                // not a character
                return ErrorEval.NA;
            }
            return new StringEval(Character.toString(codePoint));
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    };

    public static final FreeRefFunction UNICODE = (args, ec) -> {
        if (args.length != 1) {
            return ErrorEval.VALUE_INVALID;
        }
        try {
            String text = TextFunction.evaluateStringArg(args[0], ec.getRowIndex(), ec.getColumnIndex());
            return text.isEmpty() ? ErrorEval.VALUE_INVALID : new NumberEval(text.codePointAt(0));
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    };

    /** full-width characters to half-width ones */
    public static final Function ASC = new Fixed1ArgFunction() {
        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0) {
            try {
                return new StringEval(toHalfWidth(TextFunction.evaluateStringArg(arg0, srcRowIndex, srcColumnIndex)));
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        }
    };

    /** half-width characters to full-width ones */
    public static final Function DBCS = new Fixed1ArgFunction() {
        @Override
        public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0) {
            try {
                return new StringEval(toFullWidth(TextFunction.evaluateStringArg(arg0, srcRowIndex, srcColumnIndex)));
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        }
    };

    private static String toHalfWidth(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c == IDEOGRAPHIC_SPACE) {
                sb.append(' ');
            } else if (c >= '!' + ASCII_OFFSET && c <= '~' + ASCII_OFFSET) {
                sb.append((char) (c - ASCII_OFFSET));
            } else if (KATAKANA.indexOf(c) >= 0) {
                appendKatakana(sb, c);
            } else if (isVoiced(c)) {
                appendKatakana(sb, unvoiced(c));
                sb.append(VOICED_MARK);
            } else if (isSemiVoiced(c)) {
                appendKatakana(sb, (char) (c - 2));
                sb.append(SEMI_VOICED_MARK);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static void appendKatakana(StringBuilder sb, char fullWidth) {
        sb.append((char) (FIRST_HALF_WIDTH_KATAKANA + KATAKANA.indexOf(fullWidth)));
    }

    private static String toFullWidth(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                sb.append(IDEOGRAPHIC_SPACE);
            } else if (c >= '!' && c <= '~') {
                sb.append((char) (c + ASCII_OFFSET));
            } else if (c >= FIRST_HALF_WIDTH_KATAKANA && c <= SEMI_VOICED_MARK) {
                char fullWidth = KATAKANA.charAt(c - FIRST_HALF_WIDTH_KATAKANA);
                char next = i + 1 < text.length() ? text.charAt(i + 1) : 0;
                if (next == VOICED_MARK && isVoiced(voiced(fullWidth))) {
                    sb.append(voiced(fullWidth));
                    i++;
                } else if (next == SEMI_VOICED_MARK && isSemiVoiced((char) (fullWidth + 2))) {
                    sb.append((char) (fullWidth + 2));
                    i++;
                } else {
                    sb.append(fullWidth);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // most voiced katakana come after the unvoiced one, and VU is the exception

    private static char voiced(char katakana) {
        return katakana == '\u30a6' ? '\u30f4' : (char) (katakana + 1);
    }

    private static char unvoiced(char katakana) {
        return katakana == '\u30f4' ? '\u30a6' : (char) (katakana - 1);
    }

    /** from GA to DO, the B series, and VU */
    private static boolean isVoiced(char c) {
        return "\u30ac\u30ae\u30b0\u30b2\u30b4\u30b6\u30b8\u30ba\u30bc\u30be\u30c0\u30c2\u30c5\u30c7\u30c9"
                .indexOf(c) >= 0 || "\u30d0\u30d3\u30d6\u30d9\u30dc\u30f4".indexOf(c) >= 0;
    }

    /** the P series */
    private static boolean isSemiVoiced(char c) {
        return "\u30d1\u30d4\u30d7\u30da\u30dd".indexOf(c) >= 0;
    }
}
