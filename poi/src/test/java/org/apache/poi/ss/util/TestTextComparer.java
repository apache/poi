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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The expected results were read from Excel for the web (December 2026).
 */
final class TestTextComparer {

    /** the number of characters of U+0020 to U+00FF that are less than each of these */
    private static final int[] LATIN_1 = {
        4, 6, 7, 8, 9, 10, 11, 2, 12, 13, 14, 43, 15, 3, 16, 17, 92, 96, 98, 100, 102, 103, 104, 105, 106, 107,
        18, 19, 44, 45, 46, 20, 21, 108, 125, 127, 131, 135, 145, 147, 149, 151, 161, 163, 165, 167, 169, 173,
        188, 190, 192, 194, 197, 201, 211, 213, 215, 217, 222, 22, 23, 24, 25, 26, 27, 108, 125, 127, 131, 135,
        145, 147, 149, 151, 161, 163, 165, 167, 169, 173, 188, 190, 192, 194, 197, 201, 211, 213, 215, 217, 222,
        28, 29, 30, 31, 1, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79, 80,
        81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 91, 5, 32, 39, 40, 41, 42, 33, 52, 34, 53, 110, 48, 54, 0, 55,
        35, 56, 47, 99, 101, 36, 57, 58, 59, 37, 97, 175, 49, 93, 94, 95, 38, 113, 111, 115, 119, 117, 121, 123,
        129, 139, 137, 141, 143, 155, 153, 157, 159, 133, 171, 178, 176, 180, 184, 182, 50, 186, 205, 203, 207,
        209, 219, 199, 196, 113, 111, 115, 119, 117, 121, 123, 129, 139, 137, 141, 143, 155, 153, 157, 159, 133,
        171, 178, 176, 180, 184, 182, 51, 186, 205, 203, 207, 209, 219, 199, 221
    };

    /** the same for U+0100 to U+017F, compared to these, a to z and U+00FA to U+00FF */
    private static final int[] LATIN_EXTENDED_A = {
        3, 3, 1, 1, 5, 5, 9, 9, 13, 13, 11, 11, 15, 15, 18, 18, 20, 20, 29, 29, 27, 27, 23, 23, 31, 31, 25, 25,
        37, 37, 39, 39, 35, 35, 41, 41, 44, 44, 46, 46, 55, 55, 53, 53, 51, 51, 57, 57, 50, 49, 59, 59, 62, 62,
        66, 66, 65, 69, 69, 75, 75, 73, 73, 71, 71, 77, 77, 81, 81, 85, 85, 83, 83, 87, 88, 88, 93, 93, 91, 91,
        95, 95, 97, 97, 102, 102, 106, 106, 104, 104, 109, 109, 111, 111, 115, 115, 113, 113, 121, 121, 119,
        119, 124, 124, 134, 134, 132, 132, 130, 130, 136, 136, 140, 140, 138, 138, 144, 144, 149, 149, 151, 154,
        154, 156, 156, 158, 158, 117
    };

    /** the same for U+0400 to U+042F, compared to U+0400 to U+045F */
    private static final int[] CYRILLIC = {
        16, 18, 12, 8, 20, 26, 34, 36, 38, 46, 52, 64, 42, 30, 68, 78, 0, 2, 4, 6, 10, 14, 22, 24, 28, 32, 40,
        44, 48, 50, 54, 56, 58, 60, 62, 66, 70, 72, 74, 76, 80, 82, 84, 86, 88, 90, 92, 94
    };

    @ParameterizedTest
    @ValueSource(strings = {
            "co-op>coop", "co-op<coor", "-a>a", "a->a", "a-<aa", "a-b>ab", "it's>its", "it's<it-s", "a-b>a'b",
            "->'", "-<a", "-1>1", "-5>3", "\u00e9>e", "\u00e9a<eb", "\u00e9b>ea", "e\u00e9<\u00e9e",
            "\u00e9ee>ee\u00e9", "ee\u00e9<e\u00e8e", "\u00e9a<e-b", "ae=\u00e6", "\u00e6<af", "\u00e6a<aeb",
            "ss=\u00df", "\u00dfa<ssb", "\u00f8>o", "\u00f8a<ob", "\u0142>l", "\u0142a<lb", "\u0111a<db",
            "\u00f0a<db", "\u00fe>t", "\u00fe=th", "\u00fe<z", "\u0439>\u0438", "\u0439\u0430<\u0438\u044f",
            "\u0451\u0430<\u0435\u044f", "\u03ac>\u03b1", "\u03ac\u03b1<\u03b1\u03b2", "\u03c2=\u03c3",
            "\u0131>i", "\u0130>i", "\uff21>a", "\uff11>1", "\u00b2>2", "\u00bd<1", "\u2460>1", "10<9",
            "a1<a-1", "\u65e5>\u4e2d", "\u3042>\u30a2", "x\u00b2>x2", "A-b>ab", "a\u2013b>ab", "a\u2019b<ab",
            "a_b<ab", "a.b<ab", "\u00e9\u00e9<\u00e9\u00e8", "a-b->a-b", "-ab>a-b", "a-b>ab-", "\u0153=oe",
            "a'b<a-b", "\u00e9a->e-a", "x\u00b2a<x2b", "\uff21b>aa", "\u3042b>\u30a2a", "\u00bd<1/2",
            "\u0133=ij", "\ufb01=fi", "\u01c6=d\u017e", "\u014ba>nb", "a\u00adb=ab", "e\u0301=\u00e9",
            "a\u200bb<ab", "a\tb<ab", "a\u0001b>ab", "a\u2010b>ab", "a\u2011b>a-b", "a\u2012b>a-b",
            "a\u2014b>a\u2013b", "a\u00adb<a-b"
    })
    void testPairs(String pair) {
        int i = 1;
        while ("<=>".indexOf(pair.charAt(i)) < 0) {
            i++;
        }
        assertComparison("<=>".indexOf(pair.charAt(i)) - 1, pair.substring(0, i), pair.substring(i + 1));
    }

    @Test
    void testSpaces() {
        String spaces = " \u202f\u00a0\t\n\u000b\f\r\u2000\u2003\u200a\u200b\u2028\u2029!";
        for (int i = 1; i < spaces.length(); i++) {
            assertComparison(-1, spaces.substring(i - 1, i), spaces.substring(i, i + 1));
        }
        assertComparison(1, "a\u00a0b", "a b");
        assertComparison(1, "a\nb", "a\tb");
        assertComparison(1, "- ", "-");
        assertComparison(1, "-", "");
        assertComparison(-1, "a b", "a-b");
        assertComparison(-1, "a b", "ab");
    }

    @Test
    void testCharacters() {
        assertRanks(0x20, LATIN_1);
        assertRanks(0x100, LATIN_EXTENDED_A);
        assertRanks(0x400, CYRILLIC);
    }

    private static void assertRanks(int first, int[] ranks) {
        for (int i = 0; i < ranks.length; i++) {
            for (int j = 0; j < ranks.length; j++) {
                assertComparison(Integer.compare(ranks[i], ranks[j]), Character.toString(first + i), Character.toString(first + j));
            }
        }
    }

    static Stream<Arguments> generatedPairs() {
        return Stream.of(
            arguments(0, 0, "abe\u00e9\u00e8\u00ea\u00eb-'1", new int[] {
                2184, 58970, 529334, 474576, 58970, 529334, 474576, 58970, 529334, 474576,
                58968, 360846, 176912, 525122, 360846, 176912, 525122, 360846, 176912, 525122}),
            arguments(1, 0, "s\u00dfeo\u0153\u00f8th\u00feaz\u00e6-", new int[] {
                360360, 176906, 525122, 360846, 58808, 524906, 359388, 6324, 170756, 360362,
                511784, 13824, 373274, 512432, 19656, 530738, 512486, 6534, 176420, 511838}),
            arguments(2, 0, "cC\u00e7\u010d\u0107n\u00f1\u0148d\u0111\u00f0-l\u0142", new int[] {
                478872, 512460, 525114, 56888, 18980, 356402, 513918, 511992, 54000, 473094,
                524958, 56888, 19466, 356402, 474552, 511992, 56940, 58328, 360780, 122552}),
            arguments(3, 0, "ab _.\u2019\u2013-'\u00b2210+<", new int[] {
                474576, 58970, 529334, 474576, 58970, 529334, 474576, 41066, 360846, 176912,
                525122, 360846, 176912, 525122, 360846, 176912, 525122, 360852, 158192, 19656}),
            arguments(1, 1000, "s\u00dfeo\u0153\u00f8th\u00feaz\u00e6-", new int[] {
                52712, 358902, 176912, 170828, 360846, 176910, 524960, 356472, 19440, 524888,
                360296, 511838, 2160, 18978, 512270, 19656, 491372, 512486, 19656, 412622}),
            arguments(2, 1000, "cC\u00e7\u010d\u0107n\u00f1\u0148d\u0111\u00f0-l\u0142", new int[] {
                360776, 513918, 525114, 174986, 18980, 360620, 473094, 511992, 52566, 54,
                525114, 56940, 58346, 360782, 474498, 512478, 56940, 58346, 19442, 474504})
        );
    }

    /**
     * Compares pairs of short text of the letters. Excel calculated the same text, and the results, which are the
     * digits 0 to 2 of numbers of base 3: 12 results each.
     */
    @ParameterizedTest
    @MethodSource("generatedPairs")
    void testGeneratedPairs(int group, int offset, String letters, int[] expected) {
        for (int i = 0; i < expected.length; i++) {
            String results = Integer.toString(expected[i], 3);
            results = "0".repeat(12 - results.length()) + results;
            for (int j = 0; j < 12; j++) {
                int k = offset + i * 12 + j;
                assertComparison(results.charAt(j) - '1', text(group, letters, k), text(group, letters, k + 500));
            }
        }
    }

    private static String text(int group, String letters, int k) {
        int x = (k * 7919 + group * 104729 + 13) % 1000003;
        int length = 2 + x % 3;
        x /= 3;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            int count = i == 0 ? 3 : letters.length();
            sb.append(letters.charAt(x % count));
            x /= count;
        }
        return sb.toString();
    }

    private static void assertComparison(int expected, String a, String b) {
        assertEquals(expected, Integer.signum(TextComparer.compare(a, b)), () -> a + " and " + b);
        assertEquals(-expected, Integer.signum(TextComparer.compare(b, a)), () -> b + " and " + a);
    }
}
