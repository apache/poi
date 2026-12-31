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

package org.apache.poi.ss.util;

import java.text.Normalizer;
import java.util.Arrays;

import org.apache.poi.util.Internal;

/**
 * Compares text in the order of the Excel operators {@code <}, {@code =} and {@code >}, which is the order that range
 * lookups and sorted data use. The rules were read from Excel for the web:
 * <ol>
 * <li>Symbols come before digits, and these before letters: Latin, Greek, Cyrillic and then other scripts.</li>
 * <li>If that is equal, letters without an accent come before those with one: "ea", "\u00e9a", "eb".</li>
 * <li>If that is equal too, hyphens and apostrophes count, which are ignored up to there: "coa", "cob", "co-z".</li>
 * </ol>
 * The case is ignored, and a ligature is equal to its letters: "\u00df" to "ss", and "\u00e6" to "ae".
 * <p>
 * This is the order for most languages. Excel has other orders for some, such as Swedish, that are not supported. For
 * characters other than those of Latin, Greek, Cyrillic and kana, it is an approximation by code point.
 *
 * @since 6.1.0
 */
@Internal
public final class TextComparer {

    // what a character is; the first level compares this, and then a value of less than 24 bits
    private static final int SYMBOL = 1 << 24;
    private static final int OTHER_SYMBOL = 2 << 24;
    private static final int NUMBER = 3 << 24;
    private static final int LETTER = 4 << 24;
    private static final int KANA = 5 << 24;
    private static final int OTHER_LETTER = 6 << 24;
    private static final int SUPPLEMENTARY = 7 << 24;
    private static final int HANGUL = 8 << 24;
    private static final int HAN = 9 << 24;

    /** the characters that only count if the rest is equal, in order; other than these it is the control characters */
    private static final String HYPHENS = "'-\u2010\u2011\u2027\u2043\u2012\u2013\u2014\u2015";

    /** the symbols that are not in the order of their code points */
    private static final String SYMBOLS = " \u202f\u00a0\t\n\u000b\f\r\u2000\u2001\u2002\u2003\u2004\u2005\u2006\u2007"
            + "\u2008\u2009\u200a\u200b\u2028\u2029!\u203c\u2049\"#$%&()*,./:;?\u2047\u2048@"
            + "[\u2045\\]\u2046^_`{|}~\u00a1\u00a6\u00a8\u00af\u00b4\u00b8\u00bf\u2016\u2017\u2018\u2019\u201a\u201b"
            + "\u201c\u201d\u201e\u201f\u2032\u2033\u2036\u2034\u2037\u2035\u2038\u2039\u203a\u203d\u203e\u203f"
            + "\u00a2\u00a3\u00a4\u00a5\u20ac+\u2044<=>\u00b1\u00ab\u00bb\u00d7\u00f7\u00a7\u00a9\u00ac\u00ae\u00b0\u00b5"
            + "\u00b6\u00b7\u2025\u2026\u2020\u2021\u2022\u2023\u2030\u2031\u203b\u2040\u2041\u2042";

    /** the letters of which the order is not that of their code points; the others are decomposed or in order */
    private static final String CYRILLIC = "\u0430\u0431\u0432\u0433\u0434\u0452\u0435\u0454\u0436\u0437\u0455\u0438\u0456"
            + "\u0458\u043a\u043b\u0459\u043c\u043d\u045a\u043e\u043f\u0440\u0441\u0442\u045b\u0443\u0444\u0445\u0446\u0447"
            + "\u045f\u0448\u0449\u044a\u044b\u044c\u044d\u044e\u044f";

    /**
     * acute, grave, dot above, circumflex, diaeresis, caron, breve, macron, tilde, ring, ogonek, cedilla, double acute
     */
    private static final String ACCENTS = "\u0301\u0300\u0307\u0302\u0308\u030c\u0306\u0304\u0303\u030a\u0328\u0327\u030b";
    /** a letter in another form, which comes before those with an accent */
    private static final int VARIANT = 1;
    private static final int STROKE = ACCENTS.length() + 2;
    private static final int LONG_S = STROKE + 1;
    private static final int OTHER_ACCENT = LONG_S + 1;

    /** the first level of the ASCII characters; negative for those that only count if the rest is equal */
    private static final int[] ASCII = new int[128];
    static {
        for (int c = 0; c < ASCII.length; c++) {
            ASCII[c] = weight(c);
        }
    }

    private TextComparer() {
    }

    /**
     * @return a negative number, 0 or a positive number if {@code a} is less than, equal to or greater than {@code b}
     */
    public static int compare(String a, String b) {
        if (a.equals(b)) {
            return 0;
        }
        if (isAscii(a) && isAscii(b)) {
            return compareAscii(a, b);
        }
        Key keyA = new Key(a);
        Key keyB = new Key(b);
        int cmp = Arrays.compare(keyA.weights, 0, keyA.size, keyB.weights, 0, keyB.size);
        if (cmp == 0) {
            cmp = Arrays.compare(keyA.accents, 0, keyA.size, keyB.accents, 0, keyB.size);
        }
        if (cmp == 0) {
            cmp = Arrays.compare(keyA.forms, 0, keyA.size, keyB.forms, 0, keyB.size);
        }
        return cmp == 0 ? compareHyphens(keyA.all, keyA.allSize, keyB.all, keyB.allSize) : cmp;
    }

    private static boolean isAscii(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 128) {
                return false;
            }
        }
        return true;
    }

    /** the same as for other text, but without the need for arrays */
    private static int compareAscii(String a, String b) {
        int i = 0;
        int j = 0;
        while (true) {
            int wa = 0;
            while (i < a.length() && (wa = ASCII[a.charAt(i++)]) < 0) {
                wa = 0;
            }
            int wb = 0;
            while (j < b.length() && (wb = ASCII[b.charAt(j++)]) < 0) {
                wb = 0;
            }
            if (wa != wb) {
                return Integer.compare(wa, wb);
            }
            if (wa == 0) {
                break;
            }
        }
        for (int k = 0; k < a.length() && k < b.length(); k++) {
            int cmp = compareHyphen(ASCII[a.charAt(k)], ASCII[b.charAt(k)]);
            if (cmp != 0) {
                return cmp;
            }
        }
        return Integer.compare(a.length(), b.length());
    }

    private static int compareHyphens(int[] a, int sizeA, int[] b, int sizeB) {
        for (int k = 0; k < sizeA && k < sizeB; k++) {
            int cmp = compareHyphen(a[k], b[k]);
            if (cmp != 0) {
                return cmp;
            }
        }
        return Integer.compare(sizeA, sizeB);
    }

    /**
     * Compares the first level of characters of text that is equal other than for hyphens: the text with a hyphen at the
     * first difference is the greater one.
     */
    private static int compareHyphen(int a, int b) {
        // the numbers of hyphens are negative
        return a < 0 || b < 0 ? Integer.compare(b, a) : 0;
    }

    /**
     * @return the first level of a character that is not decomposed: positive, negative for the characters that only
     * count if the rest is equal, or 0 for those that never do
     */
    private static int weight(int cp) {
        if (cp < 128 && Character.isLetter(cp)) {
            // there are letters in between, see Key.addLetter
            return LETTER + 2 * (Character.toLowerCase(cp) - 'a');
        }
        int hyphen = HYPHENS.indexOf(cp);
        if (hyphen >= 0) {
            return -256 - hyphen;
        }
        int symbol = SYMBOLS.indexOf(cp);
        if (symbol >= 0) {
            return SYMBOL + symbol;
        }
        if (cp < 32 || cp == 127) {
            return -1 - cp;
        }
        if (cp < 0xa0 && !Character.isDigit(cp)) {
            return SYMBOL + SYMBOLS.length() + cp;
        }
        return switch (Character.getType(cp)) {
            case Character.DECIMAL_DIGIT_NUMBER, Character.OTHER_NUMBER, Character.LETTER_NUMBER -> {
                int value = Character.getNumericValue(cp);
                yield value >= 0 ? NUMBER + 4 * value : NUMBER + 1;
            }
            case Character.FORMAT -> 0;
            case Character.UPPERCASE_LETTER, Character.LOWERCASE_LETTER, Character.TITLECASE_LETTER,
                 Character.MODIFIER_LETTER, Character.OTHER_LETTER, Character.NON_SPACING_MARK,
                 Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> letterWeight(cp);
            default -> (Character.isSupplementaryCodePoint(cp) ? SUPPLEMENTARY : OTHER_SYMBOL) + cp;
        };
    }

    private static int letterWeight(int cp) {
        if (Character.isIdeographic(cp)) {
            return HAN + cp;
        }
        if (isHangul(cp)) {
            return HANGUL + cp;
        }
        if (cp >= 0x3040 && cp < 0x3100) {
            return KANA + cp;
        }
        if (Character.isSupplementaryCodePoint(cp)) {
            return SUPPLEMENTARY + cp;
        }
        int cyrillic = CYRILLIC.indexOf(cp);
        if (cyrillic >= 0) {
            return LETTER + 0x430 + cyrillic;
        }
        // Greek and Cyrillic are before kana, and Hebrew after it
        return (cp < 0x590 ? LETTER : OTHER_LETTER) + cp;
    }

    private static boolean isHangul(int cp) {
        return cp >= 0xac00 && cp < 0xd7b0;
    }

    /** the characters of a text, by level */
    private static final class Key {
        private int[] weights;
        private int[] accents;
        private int[] forms;
        private int size;
        /** the weights with those that only count if the rest is equal */
        private int[] all;
        private int allSize;

        Key(String s) {
            int capacity = s.length() + 8;
            weights = new int[capacity];
            accents = new int[capacity];
            forms = new int[capacity];
            all = new int[capacity];
            for (int i = 0; i < s.length(); ) {
                int cp = s.codePointAt(i);
                i += Character.charCount(cp);
                add(cp);
            }
        }

        private void add(int cp) {
            if (cp < 128) {
                add(ASCII[cp], 0, 0);
                return;
            }
            if (cp >= 0xff01 && cp <= 0xff5e) {
                // the wide forms of ASCII
                add(ASCII[cp - 0xfee0], 0, cp);
                return;
            }
            switch (cp) {
                case 0xbc, 0xbd, 0xbe -> add(NUMBER + 1 + cp - 0xbc, 0, 0);
                case 0xaa -> add(ASCII['a'], VARIANT, 0);
                case 0xba -> add(ASCII['o'], VARIANT, 0);
                default -> {
                    int type = Character.getType(cp);
                    if (type == Character.NON_SPACING_MARK && size > 0) {
                        int accent = ACCENTS.indexOf(cp);
                        accents[size - 1] += accent >= 0 ? accent + 2 : OTHER_ACCENT + (cp & 0xfff);
                    } else if (cp == 0x130 || cp == 0x131 || cp == 0x17f) {
                        // not the same as "i" and "s", which they are in another case
                        addLetter(cp);
                    } else if ((Character.isLetter(cp) || cp == 0x2122) && SYMBOLS.indexOf(cp) < 0) {
                        addLetter(Character.toLowerCase(Character.toUpperCase(cp)));
                    } else if (type == Character.SPACE_SEPARATOR && SYMBOLS.indexOf(cp) < 0) {
                        add(ASCII[' '], 0, cp);
                    } else {
                        int weight = weight(cp);
                        add(weight, 0, weight >= NUMBER && weight < LETTER ? cp : 0);
                    }
                }
            }
        }

        private void addLetter(int cp) {
            switch (cp) {
                case 0xdf, 0x1e9e -> addAscii("ss");
                case 0xe6 -> addAscii("ae");
                case 0x153 -> addAscii("oe");
                case 0xfe -> addAscii("th");
                case 0xf0 -> add(ASCII['d'], STROKE + 1, 0);
                case 0x111 -> add(ASCII['d'], STROKE, 0);
                case 0xf8 -> add(ASCII['o'], STROKE, 0);
                case 0x127 -> add(ASCII['h'], STROKE, 0);
                case 0x142 -> add(ASCII['l'], STROKE, 0);
                case 0x131 -> add(ASCII['i'], VARIANT, 0);
                case 0x138 -> add(ASCII['k'], VARIANT, 0);
                case 0x149 -> add(ASCII['n'], STROKE, 0);
                case 0x140 -> add(ASCII['l'], ACCENTS.indexOf('\u0307') + 2, 0);
                case 0x17f -> add(ASCII['s'], LONG_S, 0);
                case 0x14b -> add(ASCII['n'] + 1, 0, 0);
                case 0x167 -> add(ASCII['t'] + 1, 0, 0);
                case 0x3c2 -> add(weight(0x3c3), 0, 0);
                default -> {
                    if (cp >= 0x3041 && cp <= 0x3096) {
                        // hiragana comes after the same katakana
                        addDecomposed(cp + 0x60, cp);
                    } else if (isHangul(cp) || Character.isIdeographic(cp)) {
                        add(weight(cp), 0, 0);
                    } else {
                        addDecomposed(cp, 0);
                    }
                }
            }
        }

        private void addDecomposed(int cp, int form) {
            String s = Character.toString(cp);
            String decomposed = Normalizer.normalize(s, Normalizer.Form.NFKD);
            if (decomposed.equals(s)) {
                add(weight(cp), 0, form);
                return;
            }
            for (int i = 0; i < decomposed.length(); ) {
                int part = decomposed.codePointAt(i);
                i += Character.charCount(part);
                if (Character.isLetter(part) && part >= 128) {
                    add(weight(Character.toLowerCase(part)), 0, form);
                } else {
                    add(part);
                }
            }
        }

        private void addAscii(String s) {
            for (int i = 0; i < s.length(); i++) {
                add(ASCII[s.charAt(i)], 0, 0);
            }
        }

        private void add(int weight, int accent, int form) {
            if (weight == 0) {
                return;
            }
            if (allSize == all.length) {
                int capacity = allSize * 2;
                weights = Arrays.copyOf(weights, capacity);
                accents = Arrays.copyOf(accents, capacity);
                forms = Arrays.copyOf(forms, capacity);
                all = Arrays.copyOf(all, capacity);
            }
            all[allSize++] = weight;
            if (weight > 0) {
                weights[size] = weight;
                accents[size] = accent;
                forms[size++] = form;
            }
        }
    }
}
