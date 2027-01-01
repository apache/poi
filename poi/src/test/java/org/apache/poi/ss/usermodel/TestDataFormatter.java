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

package org.apache.poi.ss.usermodel;

import static org.apache.poi.POITestCase.assertContains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.text.DateFormat;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Format;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.apache.poi.POITestCase;
import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.hssf.usermodel.TestHSSFDataFormatter;
import org.apache.poi.ss.format.CellFormat;
import org.apache.poi.ss.format.CellFormatResult;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.ss.util.NumberToTextConverter;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.SuppressForbidden;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests of {@link DataFormatter}
 *
 * See {@link TestHSSFDataFormatter} too for
 *  more tests.
 */
@Isolated // modifies the default locale and we don't want to affect other tests running in parallel
class TestDataFormatter {
    private static final double _15_MINUTES = 0.041666667;

    @BeforeAll
    @SuppressForbidden
    public static void setUpClass() {
        // some pre-checks to hunt for a problem in the Maven build
        // these checks ensure that the correct locale is set, so a failure here
        // usually indicates an invalid locale during test-execution

        assertFalse(DateUtil.isADateFormat(-1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));
        Locale ul = LocaleUtil.getUserLocale();
        assertTrue(Locale.ROOT.equals(ul) || Locale.getDefault().equals(ul));
        final String textValue = NumberToTextConverter.toText(1234.56);
        assertEquals(-1, textValue.indexOf('E'));
        Object cellValueO = 1234.56;

        /*CellFormat cellFormat = new CellFormat("_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-");
        CellFormatResult result = cellFormat.apply(cellValueO);
        assertEquals("    1,234.56 ", result.text);*/

        CellFormat cfmt = CellFormat.getInstance("_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-");
        CellFormatResult result = cfmt.apply(cellValueO);
        assertEquals("    1,234.56 ", result.text,
            "This failure can indicate that the wrong locale is used during test-execution, "
                    + "ensure you run with english/US via -Duser.language=en -Duser.country=US. "
                    + "Having: " + System.getProperty("user.language") + "/" + System.getProperty("user.country"));
    }

    @Test
    void setEmulateCSV() {
        DataFormatter dataFormatter = new DataFormatter();
        assertFalse(dataFormatter.isEmulateCSV());
        dataFormatter.setEmulateCSV(true);
        assertTrue(dataFormatter.isEmulateCSV());
        dataFormatter.setEmulateCSV(false);
        assertFalse(dataFormatter.isEmulateCSV());
    }

    @Test
    void setUse4DigitYearsInAllDateFormats() {
        DataFormatter dataFormatter = new DataFormatter();
        assertFalse(dataFormatter.use4DigitYearsInAllDateFormats());
        dataFormatter.setUse4DigitYearsInAllDateFormats(true);
        assertTrue(dataFormatter.use4DigitYearsInAllDateFormats());
        dataFormatter.setUse4DigitYearsInAllDateFormats(false);
        assertFalse(dataFormatter.use4DigitYearsInAllDateFormats());
    }

    @Test
    void useCachedValuesForFormulaCells() {
        DataFormatter dataFormatter = new DataFormatter();
        // the default changed to true in POI 6.0.0
        assertTrue(dataFormatter.useCachedValuesForFormulaCells());
        dataFormatter.setUseCachedValuesForFormulaCells(false);
        assertFalse(dataFormatter.useCachedValuesForFormulaCells());
        dataFormatter.setUseCachedValuesForFormulaCells(true);
        assertTrue(dataFormatter.useCachedValuesForFormulaCells());
    }

    @Test
    void testDouble() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("1.005", dfUS.formatRawCellContents(1.005d, -1, "@"));
        assertEquals("-1.005", dfUS.formatRawCellContents(-1.005d, -1, "@"));
    }

    @Disabled
    @Test
    void testFloat() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("1.005", dfUS.formatRawCellContents(1.005f, -1, "@"));
        assertEquals("-1.005", dfUS.formatRawCellContents(-1.005f, -1, "@"));
    }

    /**
     * Test that we use the specified locale when deciding
     *   how to format normal numbers
     */
    @Test
    void testLocale() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        DataFormatter dfFR = new DataFormatter(Locale.FRENCH);

        assertEquals("1234", dfUS.formatRawCellContents(1234, -1, "@"));
        assertEquals("1234", dfFR.formatRawCellContents(1234, -1, "@"));

        assertEquals("12.34", dfUS.formatRawCellContents(12.34, -1, "@"));
        assertEquals("12,34", dfFR.formatRawCellContents(12.34, -1, "@"));
    }

    /**
     * At the moment, we don't decode the locale strings into
     *  a specific locale, but we should format things as if
     *  the locale (eg '[$-1010409]') isn't there
     */
    @Test
    void testLocaleBasedFormats() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // Standard formats
        assertEquals("63", dfUS.formatRawCellContents(63.0, -1, "[$-1010409]General"));
        assertEquals("63", dfUS.formatRawCellContents(63.0, -1, "[$-1010409]@"));

        // Regular numeric style formats
        assertEquals("63", dfUS.formatRawCellContents(63.0, -1, "[$-1010409]##"));
        assertEquals("63", dfUS.formatRawCellContents(63.0, -1, "[$-1010409]00"));
    }


    /**
     * Test that we use the specified locale when deciding
     *   how to format normal numbers
     */
    @Test
    void testGrouping() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        DataFormatter dfDE = new DataFormatter(Locale.GERMAN);

        assertEquals("1,234.57", dfUS.formatRawCellContents(1234.567, -1, "#,##0.00"));
        assertEquals("1'234.57", dfUS.formatRawCellContents(1234.567, -1, "#'##0.00"));
        assertEquals("1 234.57", dfUS.formatRawCellContents(1234.567, -1, "# ##0.00"));

        assertEquals("1.234,57", dfDE.formatRawCellContents(1234.567, -1, "#,##0.00"));
        assertEquals("1'234,57", dfDE.formatRawCellContents(1234.567, -1, "#'##0.00"));
        assertEquals("1 234,57", dfDE.formatRawCellContents(1234.567, -1, "# ##0.00"));
    }

    /**
     * Ensure that colours get correctly
     *  zapped from within the format strings
     */
    @Test
    void testColours() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        String[] formats = {
                "##.##",
                "[WHITE]##.##",
                "[BLACK]##.##;[RED]-##.##",
                "[COLOR11]##.##;[COLOR 43]-##.00",
        };
        for (String format : formats) {
            assertEquals(
                "12.34",
                dfUS.formatRawCellContents(12.343, -1, format),
                "Wrong format for: " + format
            );
            assertEquals(
                "-12.34",
                dfUS.formatRawCellContents(-12.343, -1, format),
                "Wrong format for: " + format
            );
        }

        // Ensure that random square brackets remain
        assertEquals("12.34[a]", dfUS.formatRawCellContents(12.343, -1, "##.##[a]"));
        assertEquals("[ab]12.34[x]", dfUS.formatRawCellContents(12.343, -1, "[ab]##.##[x]"));
    }

    @Test
    void testColoursAndBrackets() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // Without currency symbols
        String[] formats = { "#,##0.00;[Blue](#,##0.00)" };
        for (String format : formats) {
            assertEquals(
                "12.34",
                dfUS.formatRawCellContents(12.343, -1, format),
                "Wrong format for: " + format
            );
            assertEquals(
                "(12.34)",
                dfUS.formatRawCellContents(-12.343, -1, format),
                "Wrong format for: " + format
            );
        }

        // With
        formats = new String[] { "$#,##0.00;[Red]($#,##0.00)" };
        for (String format : formats) {
            assertEquals(
                "$12.34",
                dfUS.formatRawCellContents(12.343, -1, format),
                "Wrong format for: " + format
            );
            assertEquals(
                "($12.34)",
                dfUS.formatRawCellContents(-12.343, -1, format),
                "Wrong format for: " + format
            );
        }
    }

    @Test
    void testConditionalRanges() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        String format = "[>=10]#,##0;[<10]0.0";
        assertEquals("17,876", dfUS.formatRawCellContents(17876.000, -1, format), "Wrong format for " + format);
        assertEquals("9.7", dfUS.formatRawCellContents(9.71, -1, format), "Wrong format for " + format);

        assertEquals("[1.2]", dfUS.formatRawCellContents(1.23, -1, "[<1.5]\"[\"0.0\"]\""));
        assertEquals("[0.6]", dfUS.formatRawCellContents(0.55, -1, "[>=.5]\"[\"0.0\"]\""));
    }

    @Test
    void testConditionalRangeWithLongNumber() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // an unterminated condition with many digits used to backtrack polynomially in rangeConditionalPattern
        String format = "[<" + "1".repeat(50_000);
        String result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> dfUS.formatRawCellContents(1.5, -1, format));
        assertEquals("1.5", result);
    }

    @Test
    void testManyColours() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // each colour used to be removed by searching again from the start of the format, which was quadratic
        String format = "#".repeat(25_000) + "[Red]".repeat(5_000);
        String result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> dfUS.formatRawCellContents(1.5, -1, format));
        assertEquals("2", result);

        // removing a colour can make another one
        assertEquals("2", dfUS.formatRawCellContents(1.5, -1, "[Re[Blue]d]0"));
    }

    @Test
    void testLocaleWithoutEnd() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // a "[$" with no '-' or ']' after it used to be retried from every "[$", which was quadratic
        String format = "0" + "[$".repeat(25_000);
        String result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> dfUS.formatRawCellContents(1.5, -1, format));
        assertEquals("2" + "[$".repeat(25_000), result);
    }

    @Test
    void testManyCommasNotAtEnd() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // a long run of commas that is not at the end used to be tried from every comma, which was quadratic
        String commas = ",".repeat(50_000);
        String format = "0\"x" + commas + "y\"";
        String result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> dfUS.formatRawCellContents(1.5, -1, format));
        assertEquals("2x" + commas + "y", result);

        // scaling commas straight after the digits
        String scaling = "0" + ",".repeat(50_000) + "x";
        result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> dfUS.formatRawCellContents(1.5, -1, scaling));
        assertEquals("1.5", result);
    }

    @Test
    void testLongDateLikeFormat() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // '/' is allowed both in the date part and in the AM/PM part, which used to backtrack quadratically
        String format = "y" + "/".repeat(50_000) + "x";
        String result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> dfUS.formatRawCellContents(1.5, -1, format));
        assertEquals("1.5", result);
    }

    /**
     * Test how we handle negative and zeros.
     * Note - some tests are disabled as DecimalFormat
     *  and Excel differ, and workarounds are not
     *  yet in place for all of these
     */
    @Test
    void testNegativeZero() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        String all2dp = "00.00";
        String alln1dp = "(00.0)";
        String p1dp_n1dp = "00.0;(00.0)";
        String p2dp_n1dp = "00.00;(00.0)";
        String p2dp_n1dp_z0 = "00.00;(00.0);0";
        String all2dpTSP = "00.00_x";
        String p2dp_n2dpTSP = "00.00_x;(00.00)_x";
        //String p2dp_n1dpTSP = "00.00_x;(00.0)_x";

        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, all2dp));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, p2dp_n1dp));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, p2dp_n1dp_z0));

        assertEquals("(12.3)", dfUS.formatRawCellContents(12.343, -1, alln1dp));
        assertEquals("-(12.3)", dfUS.formatRawCellContents(-12.343, -1, alln1dp));
        assertEquals("12.3", dfUS.formatRawCellContents(12.343, -1, p1dp_n1dp));
        assertEquals("(12.3)", dfUS.formatRawCellContents(-12.343, -1, p1dp_n1dp));

        assertEquals("-12.34", dfUS.formatRawCellContents(-12.343, -1, all2dp));
        // TODO - fix case of negative subpattern differing from the
        //  positive one by more than just the prefix+suffix, which
        //  is all DecimalFormat supports...
//        assertEquals("(12.3)", dfUS.formatRawCellContents(-12.343, -1, p2dp_n1dp));
//        assertEquals("(12.3)", dfUS.formatRawCellContents(-12.343, -1, p2dp_n1dp_z0));

        assertEquals("00.00", dfUS.formatRawCellContents(0, -1, all2dp));
        assertEquals("00.00", dfUS.formatRawCellContents(0, -1, p2dp_n1dp));
        assertEquals("0", dfUS.formatRawCellContents(0, -1, p2dp_n1dp_z0));

        // Spaces are skipped
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, all2dpTSP));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, p2dp_n2dpTSP));
        assertEquals("(12.34)", dfUS.formatRawCellContents(-12.343, -1, p2dp_n2dpTSP));
//        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, p2dp_n1dpTSP));
//        assertEquals("(12.3)", dfUS.formatRawCellContents(-12.343, -1, p2dp_n1dpTSP));
    }

    /**
     * Test that we correctly handle fractions in the
     *  format string, eg # #/#
     */
    @Test
    void testFractions() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // Excel often prefers "# #/#"
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "# #/#"));
        assertEquals("321 26/81", dfUS.formatRawCellContents(321.321, -1, "# #/##"));
        assertEquals("26027/81",  dfUS.formatRawCellContents(321.321, -1, "#/##"));

        // OOo seems to like the "# ?/?" form
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "# ?/?"));
        assertEquals("321 26/81", dfUS.formatRawCellContents(321.321, -1, "# ?/??"));
        assertEquals("26027/81",  dfUS.formatRawCellContents(321.321, -1, "?/??"));

        // p;n;z;s parts
        assertEquals("321 1/3",  dfUS.formatRawCellContents(321.321,  -1, "# #/#;# ##/#;0;xxx"));
        assertEquals("321 1/3",  dfUS.formatRawCellContents(-321.321, -1, "# #/#;# ##/#;0;xxx")); // Note the lack of - sign!
        assertEquals("0",        dfUS.formatRawCellContents(0,       -1, "# #/#;# ##/#;0;xxx"));
//        assertEquals(".",        dfUS.formatRawCellContents(0,       -1, "# #/#;# ##/#;#.#;xxx")); // Currently shows as 0. not .

        // Custom formats with text
        assertEquals("+ve",       dfUS.formatRawCellContents(1,        -1, "+ve;-ve;zero;xxx"));
        assertEquals("-ve",       dfUS.formatRawCellContents(-1,       -1, "-ve;-ve;zero;xxx"));
        assertEquals("zero",      dfUS.formatRawCellContents(0,        -1, "zero;-ve;zero;xxx"));

        // Custom formats - quoted and escaped text is shown, as Excel does, e.g. NumberFormatTests.xlsx
        // has TEXT(23.75, "|#\:#/#|") = "|23:3/4|"; multiple unquoted spaces are collapsed
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "#   #/#"));
        assertEquals("321   1/3", dfUS.formatRawCellContents(321.321, -1, "#\"  \" #/#"));
        assertEquals("321FRED 1/3", dfUS.formatRawCellContents(321.321, -1, "#\"FRED\" #/#"));
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "#\\ #/#"));
        assertEquals("321 q1/3",  dfUS.formatRawCellContents(321.321, -1, "# \\q#/#"));

        // Cases that were very slow
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "0\" \"?/?;?/?")); // 0" "?/?;?/?     - length of -ve part was used
        assertEquals("321 ###1/3", dfUS.formatRawCellContents(321.321, -1, "0 \"#\"\\#\\#?/?")); // 0 "#"\#\#?/? - length of text was used

        assertEquals("321 295/919",  dfUS.formatRawCellContents(321.321, -1, "# #/###"));
        assertEquals("321 321/1000",  dfUS.formatRawCellContents(321.321, -1, "# #/####")); // Code limits to #### as that is as slow as we want to get
        assertEquals("321 321/1000",  dfUS.formatRawCellContents(321.321, -1, "# #/##########"));

        // Not a valid fraction formats (too many #/# or ?/?) - hence the strange expected results
/*
        assertEquals("321 / ?/?",   dfUS.formatRawCellContents(321.321, -1, "# #/# ?/?"));
        assertEquals("321 / /",     dfUS.formatRawCellContents(321.321, -1, "# #/# #/#"));
        assertEquals("321 ?/? ?/?",   dfUS.formatRawCellContents(321.321, -1, "# ?/? ?/?"));
        assertEquals("321 ?/? / /",   dfUS.formatRawCellContents(321.321, -1, "# ?/? #/# #/#"));
*/

        //Bug54686 patch sets default behavior of # #/## if there is a failure to parse
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "# #/# ?/?"));
        assertEquals("321 1/3",     dfUS.formatRawCellContents(321.321, -1, "# #/# #/#"));
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "# ?/? ?/?"));
        assertEquals("321 1/3",   dfUS.formatRawCellContents(321.321, -1, "# ?/? #/# #/#"));

        // Where +ve has a fraction, but -ve doesn't, we currently show both
        assertEquals("123 1/3", dfUS.formatRawCellContents( 123.321, -1, "0 ?/?;0"));
        //assertEquals("123",     dfUS.formatRawCellContents(-123.321, -1, "0 ?/?;0"));

        //Bug54868 patch has a hit on the first string before the ";"
        assertEquals("-123 1/3", dfUS.formatRawCellContents(-123.321, -1, "0 ?/?;0"));
        assertEquals("123 1/3", dfUS.formatRawCellContents(123.321, -1, "0 ?/?;0"));

        //Bug53150 formatting a whole number with fractions should just give the number
        assertEquals("1",   dfUS.formatRawCellContents(1.0, -1, "# #/#"));
        assertEquals("11",   dfUS.formatRawCellContents(11.0, -1, "# #/#"));
    }

    @Test
    void testFractionWithLongRun() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // a long run of # or digits before a '/' used to backtrack quadratically in fractionPattern
        for (String format : new String[] {"#".repeat(50_000) + "/", "0" + "#".repeat(50_000) + "/", "1".repeat(50_000) + " #/"}) {
            String result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                    () -> dfUS.formatRawCellContents(1.5, -1, format));
            assertEquals("1 1/2", result);
        }
    }

    @Test
    void testFractionWithTextAndLongDenominator() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // text in a fraction goes to CellFormat, where more than 9 denominator digits overflowed and the format threw
        assertEquals("3:         1/4", dfUS.formatRawCellContents(3.25, -1, "#\\:??????????/??????????"));
    }

    @Test
    void testFractionWithTextValueTooLargeForInt() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // the numerator of the improper fraction does not fit in an int
        assertEquals("13=/=4", dfUS.formatRawCellContents(3.25, -1, "??\\=/=??"));
        assertEquals("6000000001=/=2", dfUS.formatRawCellContents(3e9 + 0.5, -1, "??\\=/=??"));
    }

    @Test
    void testFractionWithTextFirstValueTooLargeForInt() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        // the first value does not decide the cached format for later values
        assertEquals("6000000001=/=2", dfUS.formatRawCellContents(3e9 + 0.5, -1, "??\\=/=??"));
        assertEquals("13=/=4", dfUS.formatRawCellContents(3.25, -1, "??\\=/=??"));
    }

    /**
     * Test that _x (blank with the space taken by "x")
     *  and *x (fill to the column width with "x"s) are
     *  correctly ignored by us.
     */
    @Test
    void testPaddingSpaces() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##_ "));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##_1"));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##_)"));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "_-##.##"));

        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##* "));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##*1"));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##*)"));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "*-##.##"));
    }

    /**
     * DataFormatter is the CSV mode preserves spaces
     */
    @Test
    void testPaddingSpacesCSV() {
        DataFormatter dfUS = new DataFormatter(Locale.US, true);
        assertEquals("12.34 ", dfUS.formatRawCellContents(12.343, -1, "##.##_ "));
        assertEquals("-12.34 ", dfUS.formatRawCellContents(-12.343, -1, "##.##_ "));
        assertEquals(". ", dfUS.formatRawCellContents(0.0, -1, "##.##_ "));
        assertEquals("12.34 ", dfUS.formatRawCellContents(12.343, -1, "##.##_1"));
        assertEquals("-12.34 ", dfUS.formatRawCellContents(-12.343, -1, "##.##_1"));
        assertEquals(". ", dfUS.formatRawCellContents(0.0, -1, "##.##_1"));
        assertEquals("12.34 ", dfUS.formatRawCellContents(12.343, -1, "##.##_)"));
        assertEquals("-12.34 ", dfUS.formatRawCellContents(-12.343, -1, "##.##_)"));
        assertEquals(". ", dfUS.formatRawCellContents(0.0, -1, "##.##_)"));
        assertEquals(" 12.34", dfUS.formatRawCellContents(12.343, -1, "_-##.##"));
        assertEquals("- 12.34", dfUS.formatRawCellContents(-12.343, -1, "_-##.##"));
        assertEquals(" .", dfUS.formatRawCellContents(0.0, -1, "_-##.##"));

        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##* "));
        assertEquals("-12.34", dfUS.formatRawCellContents(-12.343, -1, "##.##* "));
        assertEquals(".", dfUS.formatRawCellContents(0.0, -1, "##.##* "));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##*1"));
        assertEquals("-12.34", dfUS.formatRawCellContents(-12.343, -1, "##.##*1"));
        assertEquals(".", dfUS.formatRawCellContents(0.0, -1, "##.##*1"));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "##.##*)"));
        assertEquals("-12.34", dfUS.formatRawCellContents(-12.343, -1, "##.##*)"));
        assertEquals(".", dfUS.formatRawCellContents(0.0, -1, "##.##*)"));
        assertEquals("12.34", dfUS.formatRawCellContents(12.343, -1, "*-##.##"));
        assertEquals("-12.34", dfUS.formatRawCellContents(-12.343, -1, "*-##.##"));
        assertEquals(".", dfUS.formatRawCellContents(0.0, -1, "*-##.##"));
    }

    /**
     * Test that the special Excel month format MMMMM
     *  gets turned into the first letter of the month
     */
    @Test
    void testMMMMM() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        Calendar c = LocaleUtil.getLocaleCalendar(2010, 5, 1, 2, 0, 0);

        assertEquals("2010-J-1 2:00:00", dfUS.formatRawCellContents(
                DateUtil.getExcelDate(c, false), -1, "YYYY-MMMMM-D h:mm:ss"
        ));
    }

    /**
     * Tests that we do AM/PM handling properly
     */
    @Test
    void testAMPM() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        assertEquals("06:00", dfUS.formatRawCellContents(0.25, -1, "hh:mm"));
        assertEquals("18:00", dfUS.formatRawCellContents(0.75, -1, "hh:mm"));

        assertEquals("06:00 AM", dfUS.formatRawCellContents(0.25, -1, "hh:mm AM/PM"));
        assertEquals("06:00 PM", dfUS.formatRawCellContents(0.75, -1, "hh:mm AM/PM"));

        assertEquals("1904-01-01 06:00:00 AM", dfUS.formatRawCellContents(0.25, -1, "yyyy-mm-dd hh:mm:ss AM/PM", true));
        assertEquals("1904-01-01 06:00:00 PM", dfUS.formatRawCellContents(0.75, -1, "yyyy-mm-dd hh:mm:ss AM/PM", true));
    }

    /**
     * Test that we can handle elapsed time,
     *  eg formatting 1 day 4 hours as 28 hours
     */
    @Test
    void testElapsedTime() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        double hour = 1.0/24.0;

        assertEquals("01:00", dfUS.formatRawCellContents(1*hour, -1, "hh:mm"));
        assertEquals("05:00", dfUS.formatRawCellContents(5*hour, -1, "hh:mm"));
        assertEquals("20:00", dfUS.formatRawCellContents(20*hour, -1, "hh:mm"));
        assertEquals("23:00", dfUS.formatRawCellContents(23*hour, -1, "hh:mm"));
        assertEquals("00:00", dfUS.formatRawCellContents(24*hour, -1, "hh:mm"));
        assertEquals("02:00", dfUS.formatRawCellContents(26*hour, -1, "hh:mm"));
        assertEquals("20:00", dfUS.formatRawCellContents(44*hour, -1, "hh:mm"));
        assertEquals("02:00", dfUS.formatRawCellContents(50*hour, -1, "hh:mm"));

        assertEquals("01:00", dfUS.formatRawCellContents(1*hour, -1, "[hh]:mm"));
        assertEquals("05:00", dfUS.formatRawCellContents(5*hour, -1, "[hh]:mm"));
        assertEquals("20:00", dfUS.formatRawCellContents(20*hour, -1, "[hh]:mm"));
        assertEquals("23:00", dfUS.formatRawCellContents(23*hour, -1, "[hh]:mm"));
        assertEquals("24:00", dfUS.formatRawCellContents(24*hour, -1, "[hh]:mm"));
        assertEquals("26:00", dfUS.formatRawCellContents(26*hour, -1, "[hh]:mm"));
        assertEquals("44:00", dfUS.formatRawCellContents(44*hour, -1, "[hh]:mm"));
        assertEquals("50:00", dfUS.formatRawCellContents(50*hour, -1, "[hh]:mm"));

        assertEquals("01", dfUS.formatRawCellContents(1*hour, -1, "[hh]"));
        assertEquals("05", dfUS.formatRawCellContents(5*hour, -1, "[hh]"));
        assertEquals("20", dfUS.formatRawCellContents(20*hour, -1, "[hh]"));
        assertEquals("23", dfUS.formatRawCellContents(23*hour, -1, "[hh]"));
        assertEquals("24", dfUS.formatRawCellContents(24*hour, -1, "[hh]"));
        assertEquals("26", dfUS.formatRawCellContents(26*hour, -1, "[hh]"));
        assertEquals("44", dfUS.formatRawCellContents(44*hour, -1, "[hh]"));
        assertEquals("50", dfUS.formatRawCellContents(50*hour, -1, "[hh]"));

        double minute = 1.0/24.0/60.0;
        assertEquals("01:00", dfUS.formatRawCellContents(1*minute, -1, "[mm]:ss"));
        assertEquals("05:00", dfUS.formatRawCellContents(5*minute, -1, "[mm]:ss"));
        assertEquals("20:00", dfUS.formatRawCellContents(20*minute, -1, "[mm]:ss"));
        assertEquals("23:00", dfUS.formatRawCellContents(23*minute, -1, "[mm]:ss"));
        assertEquals("24:00", dfUS.formatRawCellContents(24*minute, -1, "[mm]:ss"));
        assertEquals("26:00", dfUS.formatRawCellContents(26*minute, -1, "[mm]:ss"));
        assertEquals("44:00", dfUS.formatRawCellContents(44*minute, -1, "[mm]:ss"));
        assertEquals("50:00", dfUS.formatRawCellContents(50*minute, -1, "[mm]:ss"));
        assertEquals("59:00", dfUS.formatRawCellContents(59*minute, -1, "[mm]:ss"));
        assertEquals("60:00", dfUS.formatRawCellContents(60*minute, -1, "[mm]:ss"));
        assertEquals("61:00", dfUS.formatRawCellContents(61*minute, -1, "[mm]:ss"));
        assertEquals("119:00", dfUS.formatRawCellContents(119*minute, -1, "[mm]:ss"));
        assertEquals("120:00", dfUS.formatRawCellContents(120*minute, -1, "[mm]:ss"));
        assertEquals("121:00", dfUS.formatRawCellContents(121*minute, -1, "[mm]:ss"));

        assertEquals("01", dfUS.formatRawCellContents(1*minute, -1, "[mm]"));
        assertEquals("05", dfUS.formatRawCellContents(5*minute, -1, "[mm]"));
        assertEquals("20", dfUS.formatRawCellContents(20*minute, -1, "[mm]"));
        assertEquals("23", dfUS.formatRawCellContents(23*minute, -1, "[mm]"));
        assertEquals("24", dfUS.formatRawCellContents(24*minute, -1, "[mm]"));
        assertEquals("26", dfUS.formatRawCellContents(26*minute, -1, "[mm]"));
        assertEquals("44", dfUS.formatRawCellContents(44*minute, -1, "[mm]"));
        assertEquals("50", dfUS.formatRawCellContents(50*minute, -1, "[mm]"));
        assertEquals("59", dfUS.formatRawCellContents(59*minute, -1, "[mm]"));
        assertEquals("60", dfUS.formatRawCellContents(60*minute, -1, "[mm]"));
        assertEquals("61", dfUS.formatRawCellContents(61*minute, -1, "[mm]"));
        assertEquals("119", dfUS.formatRawCellContents(119*minute, -1, "[mm]"));
        assertEquals("120", dfUS.formatRawCellContents(120*minute, -1, "[mm]"));
        assertEquals("121", dfUS.formatRawCellContents(121*minute, -1, "[mm]"));

        double second = 1.0/24.0/60.0/60.0;
        assertEquals("86400", dfUS.formatRawCellContents(86400*second, -1, "[ss]"));
        assertEquals("01", dfUS.formatRawCellContents(1*second, -1, "[ss]"));
        assertEquals("05", dfUS.formatRawCellContents(5*second, -1, "[ss]"));
        assertEquals("20", dfUS.formatRawCellContents(20*second, -1, "[ss]"));
        assertEquals("23", dfUS.formatRawCellContents(23*second, -1, "[ss]"));
        assertEquals("24", dfUS.formatRawCellContents(24*second, -1, "[ss]"));
        assertEquals("26", dfUS.formatRawCellContents(26*second, -1, "[ss]"));
        assertEquals("44", dfUS.formatRawCellContents(44*second, -1, "[ss]"));
        assertEquals("50", dfUS.formatRawCellContents(50*second, -1, "[ss]"));
        assertEquals("59", dfUS.formatRawCellContents(59*second, -1, "[ss]"));
        assertEquals("60", dfUS.formatRawCellContents(60*second, -1, "[ss]"));
        assertEquals("61", dfUS.formatRawCellContents(61*second, -1, "[ss]"));
        assertEquals("119", dfUS.formatRawCellContents(119*second, -1, "[ss]"));
        assertEquals("120", dfUS.formatRawCellContents(120*second, -1, "[ss]"));
        assertEquals("121", dfUS.formatRawCellContents(121*second, -1, "[ss]"));

        // 1.1376 days is 27:18:08.64, which Excel rounds to the nearest second
        assertEquals("27:18:09", dfUS.formatRawCellContents(1.1376, -1, "[h]:mm:ss"));
        assertEquals("28:48:00", dfUS.formatRawCellContents(1.2, -1,  "[h]:mm:ss"));
        assertEquals("29:31:12", dfUS.formatRawCellContents(1.23, -1, "[h]:mm:ss"));
        assertEquals("31:26:24", dfUS.formatRawCellContents(1.31, -1, "[h]:mm:ss"));

        assertEquals("27:18:09", dfUS.formatRawCellContents(1.1376, -1, "[hh]:mm:ss"));
        assertEquals("28:48:00", dfUS.formatRawCellContents(1.2, -1,  "[hh]:mm:ss"));
        assertEquals("29:31:12", dfUS.formatRawCellContents(1.23, -1, "[hh]:mm:ss"));
        assertEquals("31:26:24", dfUS.formatRawCellContents(1.31, -1, "[hh]:mm:ss"));

        assertEquals("57:07.2", dfUS.formatRawCellContents(.123, -1, "mm:ss.0;@"));
        assertEquals("57:41.8", dfUS.formatRawCellContents(.1234, -1, "mm:ss.0;@"));
        assertEquals("57:41.76", dfUS.formatRawCellContents(.1234, -1, "mm:ss.00;@"));
        assertEquals("57:41.760", dfUS.formatRawCellContents(.1234, -1, "mm:ss.000;@"));
        assertEquals("24:00.0", dfUS.formatRawCellContents(123456.6, -1, "mm:ss.0"));
    }

    @Test
    void testDateWindowing() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        assertEquals("1899-12-31 00:00:00", dfUS.formatRawCellContents(0.0, -1, "yyyy-mm-dd hh:mm:ss"));
        assertEquals("1899-12-31 00:00:00", dfUS.formatRawCellContents(0.0, -1, "yyyy-mm-dd hh:mm:ss", false));
        assertEquals("1904-01-01 00:00:00", dfUS.formatRawCellContents(0.0, -1, "yyyy-mm-dd hh:mm:ss", true));
    }

    @Test
    void testScientificNotation() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        assertEquals("1.23E+01", dfUS.formatRawCellContents(12.343, -1, "0.00E+00"));
        assertEquals("-1.23E+01", dfUS.formatRawCellContents(-12.343, -1, "0.00E+00"));
        assertEquals("0.00E+00", dfUS.formatRawCellContents(0.0, -1, "0.00E+00"));
    }

    @Test
    void testInvalidDate() {
        DataFormatter df1 = new DataFormatter(Locale.US);
        // shown as a plain number, in Excel's General format
        assertEquals("-1", df1.formatRawCellContents(-1, -1, "mm/dd/yyyy"));

        DataFormatter df2 = new DataFormatter(Locale.US, true);
        assertEquals("###############################################################################################################################################################################################################################################################",
                df2.formatRawCellContents(-1, -1, "mm/dd/yyyy"));
    }

    @Test
    void testEscapes() {
        DataFormatter dfUS = new DataFormatter(Locale.US);

        assertEquals("1901-01-01", dfUS.formatRawCellContents(367.0, -1, "yyyy-mm-dd"));
        assertEquals("1901-01-01", dfUS.formatRawCellContents(367.0, -1, "yyyy\\-mm\\-dd"));

        assertEquals("1901.01.01", dfUS.formatRawCellContents(367.0, -1, "yyyy.mm.dd"));
        assertEquals("1901.01.01", dfUS.formatRawCellContents(367.0, -1, "yyyy\\.mm\\.dd"));

        assertEquals("1901/01/01", dfUS.formatRawCellContents(367.0, -1, "yyyy/mm/dd"));
        assertEquals("1901/01/01", dfUS.formatRawCellContents(367.0, -1, "yyyy\\/mm\\/dd"));
    }

    @Test
    void testFormatsWithPadding() {
        DataFormatter dfUS = new DataFormatter(Locale.US, true);

        // These request space-padding, based on the cell width
        // There should always be one space after, variable (non-zero) amount before
        // Because the Cell Width isn't available, this gets emulated with
        //  4 leading spaces, or a minus then 3 leading spaces
        // This isn't all that consistent, but it's the best we can really manage...
        assertEquals("    1,234.56 ", dfUS.formatRawCellContents( 1234.56, -1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));
        assertEquals("-   1,234.56 ", dfUS.formatRawCellContents(-1234.56, -1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));
        assertEquals("    12.34 ", dfUS.formatRawCellContents( 12.34, -1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));
        assertEquals("-   12.34 ", dfUS.formatRawCellContents(-12.34, -1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));

        assertEquals("    0.10 ", dfUS.formatRawCellContents( 0.1, -1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));
        assertEquals("-   0.10 ", dfUS.formatRawCellContents(-0.1, -1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));
        // Repeating fill character `* ` doesn't really fill because we do not know the cell's width.
        // We just repeat it 3 times.
        assertEquals("    -   ", dfUS.formatRawCellContents(0.0, -1, "_-* #,##0.00_-;-* #,##0.00_-;_-* \"-\"??_-;_-@_-"));

        assertEquals(" $   1.10 ", dfUS.formatRawCellContents( 1.1, -1, "_-$* #,##0.00_-;-$* #,##0.00_-;_-$* \"-\"??_-;_-@_-"));
        assertEquals("-$   1.10 ", dfUS.formatRawCellContents(-1.1, -1, "_-$* #,##0.00_-;-$* #,##0.00_-;_-$* \"-\"??_-;_-@_-"));
        // Repeating fill character `* ` doesn't really fill because we do not know the cell's width.
        // We just repeat it 3 times.
        assertEquals(" $   -   ", dfUS.formatRawCellContents( 0.0, -1, "_-$* #,##0.00_-;-$* #,##0.00_-;_-$* \"-\"??_-;_-@_-"));
    }

    @Test
    void testErrors() throws IOException {
        DataFormatter dfUS = new DataFormatter(Locale.US, true);

        // Create a spreadsheet with some formula errors in it
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet s = wb.createSheet();
            Row r = s.createRow(0);
            Cell c = r.createCell(0, CellType.ERROR);

            c.setCellErrorValue(FormulaError.DIV0.getCode());
            assertEquals(FormulaError.DIV0.getString(), dfUS.formatCellValue(c));

            c.setCellErrorValue(FormulaError.REF.getCode());
            assertEquals(FormulaError.REF.getString(), dfUS.formatCellValue(c));
        }
    }

    @Test
    void testBoolean() throws IOException {
        DataFormatter formatter = new DataFormatter();

        // Create a spreadsheet with some TRUE/FALSE boolean values in it
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet s = wb.createSheet();
            Row r = s.createRow(0);
            Cell c = r.createCell(0);

            c.setCellValue(true);
            assertEquals("TRUE", formatter.formatCellValue(c));

            c.setCellValue(false);
            assertEquals("FALSE", formatter.formatCellValue(c));
        }
    }

    /**
     * While we don't currently support using a locale code at
     *  the start of a format string to format it differently, we
     *  should at least handle it as it if wasn't there
     */
    @Test
    void testDatesWithLocales() {
        DataFormatter dfUS = new DataFormatter(Locale.US, true);

        String dateFormatEnglish = "[$-409]mmmm dd yyyy  h:mm AM/PM";
        String dateFormatChinese = "[$-804]mmmm dd yyyy  h:mm AM/PM";

        // Check we format the English one correctly
        double date = 26995.477777777778;
        assertEquals(
            "November 27 1973  11:28 AM",
            dfUS.formatRawCellContents(date, -1, dateFormatEnglish)
        );

        // Check that, in the absence of locale support, we handle
        //  the Chinese one the same as the English one
        assertEquals(
            "November 27 1973  11:28 AM",
            dfUS.formatRawCellContents(date, -1, dateFormatChinese)
        );
    }

    /**
     * TODO Fix these so that they work
     */
    @Test
    @Disabled
    void testCustomFormats() {
        DataFormatter dfUS = new DataFormatter(Locale.US, true);
        String fmt;

        fmt = "\"At\" H:MM AM/PM \"on\" DDDD MMMM D\",\" YYYY";
        assertEquals(
            "At 4:20 AM on Thursday May 17, 2007",
            dfUS.formatRawCellContents(39219.1805636921, -1, fmt)
        );

        fmt = "0 \"dollars and\" .00 \"cents\"";
        assertEquals("19 dollars and .99 cents", dfUS.formatRawCellContents(19.99, -1, fmt));
    }

    /**
     * ExcelStyleDateFormatter should work for Milliseconds too
     */
    @Test
    void testExcelStyleDateFormatterStringOnMillis() {
        // Test directly with the .000 style
        DateFormat formatter1 = new ExcelStyleDateFormatter("ss.000");

        assertEquals("00.001", formatter1.format(new Date(1L)));
        assertEquals("00.010", formatter1.format(new Date(10L)));
        assertEquals("00.100", formatter1.format(new Date(100L)));
        assertEquals("01.000", formatter1.format(new Date(1000L)));
        assertEquals("01.001", formatter1.format(new Date(1001L)));
        assertEquals("10.000", formatter1.format(new Date(10000L)));
        assertEquals("10.001", formatter1.format(new Date(10001L)));

        // Test directly with the .SSS style
        DateFormat formatter2 = new ExcelStyleDateFormatter("ss.SSS");

        assertEquals("00.001", formatter2.format(new Date(1L)));
        assertEquals("00.010", formatter2.format(new Date(10L)));
        assertEquals("00.100", formatter2.format(new Date(100L)));
        assertEquals("01.000", formatter2.format(new Date(1000L)));
        assertEquals("01.001", formatter2.format(new Date(1001L)));
        assertEquals("10.000", formatter2.format(new Date(10000L)));
        assertEquals("10.001", formatter2.format(new Date(10001L)));


        // Test via DataFormatter
        DataFormatter dfUS = new DataFormatter(Locale.US, true);
        assertEquals("01.010", dfUS.formatRawCellContents(0.0000116898, -1, "ss.000"));
    }

    @Test
    void testBug54786() {
        DataFormatter formatter = new DataFormatter();
        String format = "[h]\"\"h\"\" m\"\"m\"\"";
        assertTrue(DateUtil.isADateFormat(-1,format));
        assertTrue(DateUtil.isValidExcelDate(_15_MINUTES));

        assertEquals("1h 0m", formatter.formatRawCellContents(_15_MINUTES, -1, format, false));
        assertEquals("0.041666667", formatter.formatRawCellContents(_15_MINUTES, -1, "[h]'h'", false));
        assertEquals("1h 0m\"", formatter.formatRawCellContents(_15_MINUTES, -1, "[h]\"\"h\"\" m\"\"m\"\"\"", false));
        assertEquals("1h", formatter.formatRawCellContents(_15_MINUTES, -1, "[h]\"\"h\"\"", false));
        assertEquals("h1", formatter.formatRawCellContents(_15_MINUTES, -1, "\"\"h\"\"[h]", false));
        assertEquals("h1", formatter.formatRawCellContents(_15_MINUTES, -1, "\"\"h\"\"h", false));
        assertEquals(" 60", formatter.formatRawCellContents(_15_MINUTES, -1, " [m]", false));
        assertEquals("h60", formatter.formatRawCellContents(_15_MINUTES, -1, "\"\"h\"\"[m]", false));
        assertEquals("m1", formatter.formatRawCellContents(_15_MINUTES, -1, "\"\"m\"\"h", false));

        // an invalid date format, i.e. trailing quoting, falls back to a number format
        assertEquals("0.041666667",
            formatter.formatRawCellContents(_15_MINUTES, -1, "[h]\"\"h\"\" m\"\"m\"\"\"\"", false));
    }

    @Test
    void testIsADateFormat() {
        // first check some cases that should not be a date, also call multiple times to ensure the cache is used
        assertFalse(DateUtil.isADateFormat(-1, null));
        assertFalse(DateUtil.isADateFormat(-1, null));
        assertFalse(DateUtil.isADateFormat(123, null));
        assertFalse(DateUtil.isADateFormat(123, ""));
        assertFalse(DateUtil.isADateFormat(124, ""));
        assertFalse(DateUtil.isADateFormat(-1, ""));
        assertFalse(DateUtil.isADateFormat(-1, ""));
        assertFalse(DateUtil.isADateFormat(-1, "nodateformat"));
        // declared for the index of a built-in date format, but not shown as a date
        assertFalse(DateUtil.isADateFormat(0x0e, ""));
        assertFalse(DateUtil.isADateFormat(0x0e, " "));

        // then also do the same for some valid date formats
        assertTrue(DateUtil.isADateFormat(0x0e, null));
        assertTrue(DateUtil.isADateFormat(0x2f, null));
        assertTrue(DateUtil.isADateFormat(-1, "yyyy"));
        assertTrue(DateUtil.isADateFormat(-1, "yyyy"));
        assertTrue(DateUtil.isADateFormat(-1, "dd/mm/yy;[red]dd/mm/yy"));
        assertTrue(DateUtil.isADateFormat(-1, "dd/mm/yy;[red]dd/mm/yy"));
        assertTrue(DateUtil.isADateFormat(-1, "[h]"));
    }

    @Test
    void testLargeNumbersAndENotation() throws IOException{
        assertFormatsTo("1E+86", 99999999999999999999999999999999999999999999999999999999999999999999999999999999999999d);
        assertFormatsTo("1E-84", 0.000000000000000000000000000000000000000000000000000000000000000000000000000000000001d);
        // Smallest double
        // See https://bugs.openjdk.org/browse/JDK-8291240
        assertFormatsTo(POITestCase.getJDKVersion() >= 19 ? "9.9E-324" : "1E-323",
                0.00000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000001d);

        // "up to 11 numeric characters, with the decimal point counting as a numeric character"
        // https://support.microsoft.com/en-us/kb/65903
        assertFormatsTo( "12345678911",   12345678911d);
        assertFormatsTo( "1.23457E+11",   123456789112d);  // 12th digit of integer -> scientific
        assertFormatsTo( "-12345678911", -12345678911d);
        assertFormatsTo( "-1.23457E+11", -123456789112d);
        assertFormatsTo( "0.1",           0.1);
        assertFormatsTo( "0.000000001",   0.000000001);
        assertFormatsTo( "1E-10",         0.0000000001);  // 12th digit
        assertFormatsTo( "-0.000000001", -0.000000001);
        assertFormatsTo( "-1E-10",       -0.0000000001);
        assertFormatsTo( "123.4567892",   123.45678919);  // excess decimals are simply rounded away
        assertFormatsTo("-123.4567892",  -123.45678919);
        assertFormatsTo( "1.234567893",   1.2345678925);  // rounding mode is half-up
        assertFormatsTo("-1.234567893",  -1.2345678925);
        assertFormatsTo( "1.23457E+19",   12345650000000000000d);
        assertFormatsTo("-1.23457E+19",  -12345650000000000000d);
        assertFormatsTo( "1.23457E-19",   0.0000000000000000001234565d);
        assertFormatsTo("-1.23457E-19",  -0.0000000000000000001234565d);
        assertFormatsTo( "1.000000001",   1.000000001);
        assertFormatsTo( "1",             1.0000000001);
        assertFormatsTo( "1234.567891",   1234.567891123456789d);
        assertFormatsTo( "1234567.891",   1234567.891123456789d);
        assertFormatsTo( "12345678912",   12345678911.63456789d);  // integer portion uses all 11 digits
        assertFormatsTo( "12345678913",   12345678912.5d);  // half-up here too
        assertFormatsTo("-12345678913",  -12345678912.5d);
        assertFormatsTo( "1.23457E+11",   123456789112.3456789d);
    }

    private static void assertFormatsTo(String expected, double input) throws IOException {
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet s1 = wb.createSheet();
            Row row = s1.createRow(0);
            Cell rawValue = row.createCell(0);
            rawValue.setCellValue(input);
            CellStyle newStyle = wb.createCellStyle();
            DataFormat dataFormat = wb.createDataFormat();
            newStyle.setDataFormat(dataFormat.getFormat("General"));
            String actual = new DataFormatter().formatCellValue(rawValue);
            assertEquals(expected, actual,
                    "Failed for input " + input);
        }
    }

    @Test
    public void testJDK19() {
        // See https://bugs.openjdk.org/browse/JDK-8291240
        assertEquals(POITestCase.getJDKVersion() >= 19 ? "9.9E-324" : "1.0E-323",
                Double.toString(0.00000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000001d));
    }

    @Test
    void testFormulaEvaluation() throws IOException {
        try (Workbook wb = HSSFTestDataSamples.openSampleWorkbook("FormulaEvalTestData.xls")) {
            CellReference ref = new CellReference("D47");

            Cell cell = wb.getSheetAt(0).getRow(ref.getRow()).getCell(ref.getCol());
            assertEquals(CellType.FORMULA, cell.getCellType());
            assertEquals("G9:K9 I7:I12", cell.getCellFormula());

            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            assertEquals("5.6789", formatter.formatCellValue(cell, evaluator));
        }
    }

    @Test
    void testFormulaEvaluationWithoutFormulaEvaluator() throws IOException {
        String formula = "G9:K9 I7:I12";
        try (Workbook wb = HSSFTestDataSamples.openSampleWorkbook("FormulaEvalTestData.xls")) {
            CellReference ref = new CellReference("D47");

            Cell cell = wb.getSheetAt(0).getRow(ref.getRow()).getCell(ref.getCol());
            assertEquals(CellType.FORMULA, cell.getCellType());
            assertEquals(formula, cell.getCellFormula());

            DataFormatter formatter = new DataFormatter();
            // the cached value is used by default since POI 6.0.0
            assertEquals("5.6789", formatter.formatCellValue(cell));
            formatter.setUseCachedValuesForFormulaCells(false);
            assertEquals(formula, formatter.formatCellValue(cell));
            formatter.setUseCachedValuesForFormulaCells(true);
            assertEquals("5.6789", formatter.formatCellValue(cell));
        }
    }

    @Test
    void testFormatWithTrailingDotsUS() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("1,000,000", dfUS.formatRawCellContents(1000000, -1, "#,##0"));
        assertEquals("1,000", dfUS.formatRawCellContents(1000000, -1, "#,##0,"));
        assertEquals("1", dfUS.formatRawCellContents(1000000, -1, "#,##0,,"));
        assertEquals("1,000,000.0", dfUS.formatRawCellContents(1000000, -1, "#,##0.0"));
        assertEquals("1,000.0", dfUS.formatRawCellContents(1000000, -1, "#,##0.0,"));
        assertEquals("1.0", dfUS.formatRawCellContents(1000000, -1, "#,##0.0,,"));
        assertEquals("1,000,000.00", dfUS.formatRawCellContents(1000000, -1, "#,##0.00"));
        assertEquals("1,000.00", dfUS.formatRawCellContents(1000000, -1, "#,##0.00,"));
        assertEquals("1.00", dfUS.formatRawCellContents(1000000, -1, "#,##0.00,,"));
        assertEquals("1,000,000", dfUS.formatRawCellContents(1e24, -1, "#,##0,,,,,,"));
    }

    @Test
    void testFormatWithTrailingCommasAndDecimals() throws IOException {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("1,234.6", dfUS.formatRawCellContents(1234567, -1, "#,##0.0,"));
        assertEquals("9.2", dfUS.formatRawCellContents(9234, -1, "0.0,"));
        assertEquals("1.23", dfUS.formatRawCellContents(1234567, -1, "0.00,,"));
        assertEquals("-1,234.6", dfUS.formatRawCellContents(-1234567, -1, "#,##0.0,"));

        try (Workbook wb = new HSSFWorkbook()) {
            Cell cell = wb.createSheet().createRow(0).createCell(0);
            CellStyle style = wb.createCellStyle();
            style.setDataFormat(wb.createDataFormat().getFormat("#,##0.0,"));
            cell.setCellStyle(style);
            cell.setCellValue(1234567);
            assertEquals("1,234.6", dfUS.formatCellValue(cell));
        }
    }

    @Test
    void testFormatWithLiteralBetweenDigits() throws IOException {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        // a literal dot is not a decimal point, the digits either side of it are all integer digits
        assertEquals("923.4", dfUS.formatRawCellContents(9234, -1, "0\\.0"));
        assertEquals("123.5", dfUS.formatRawCellContents(1234567, -1, "0\\.0,"));
        assertEquals("0.9", dfUS.formatRawCellContents(9234, -1, "0\\.0,"));
        assertEquals("-0.9", dfUS.formatRawCellContents(-9234, -1, "0\\.0,"));
        assertEquals("123.5", dfUS.formatRawCellContents(1234567, -1, "0\".\"0,"));
        assertEquals("123.0", dfUS.formatRawCellContents(1230000, -1, "0\\.#,"));
        assertEquals("123.05", dfUS.formatRawCellContents(1234567, -1, "0\".0\"0,"));
        assertEquals("12.35", dfUS.formatRawCellContents(1234567, -1, "0\\.00,;-0\\.0,"));
        assertEquals("-123.5", dfUS.formatRawCellContents(-1234567, -1, "0\\.00,;-0\\.0,"));

        try (Workbook wb = new HSSFWorkbook()) {
            Cell cell = wb.createSheet().createRow(0).createCell(0);
            CellStyle style = wb.createCellStyle();
            style.setDataFormat(wb.createDataFormat().getFormat("0\\.0,"));
            cell.setCellStyle(style);
            cell.setCellValue(1234567);
            assertEquals("123.5", dfUS.formatCellValue(cell));
        }
    }

    /** Excel shows some characters between digit placeholders as literal text without quotes or a backslash */
    @Test
    void testFormatWithUnquotedLiteralBetweenDigits() throws IOException {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("555-123-4567", dfUS.formatRawCellContents(5551234567d, -1, "000-000-0000"));
        assertEquals("(555) 123-4567", dfUS.formatRawCellContents(5551234567d, -1, "(000) 000-0000"));
        assertEquals("(555) 123-4567", dfUS.formatRawCellContents(5551234567d, -1, "(###) ###-####"));
        assertEquals("00-1-555-123-4567", dfUS.formatRawCellContents(15551234567d, -1, "00-0-000-000-0000"));
        assertEquals("555-1234", dfUS.formatRawCellContents(5551234, -1, "000-0000"));
        assertEquals("1234-567", dfUS.formatRawCellContents(1234567, -1, "000-000"));
        assertEquals("2020-01-31", dfUS.formatRawCellContents(20200131, -1, "0000-00-00"));
        assertEquals("09:30", dfUS.formatRawCellContents(930, -1, "00:00"));
        assertEquals("01 23 45 67 89", dfUS.formatRawCellContents(123456789, -1, "00 00 00 00 00"));
        assertEquals("123 456 789", dfUS.formatRawCellContents(123456789, -1, "000 000 000"));
        assertEquals("2020 0131", dfUS.formatRawCellContents(20200131, -1, "0000 0000"));
        assertEquals("123+45", dfUS.formatRawCellContents(12345, -1, "0+00"));
        assertEquals("12(3", dfUS.formatRawCellContents(123, -1, "0(0"));
        assertEquals("12)3", dfUS.formatRawCellContents(123, -1, "0)0"));
        // a negative value, in one section and in two
        assertEquals("-555-1234", dfUS.formatRawCellContents(-5551234, -1, "000-0000"));
        assertEquals("(555-1234)", dfUS.formatRawCellContents(-5551234, -1, "000-0000;(000-0000)"));

        // these were not affected: grouping with a space, the sign of an exponent, and text around the digits
        assertEquals("1 234 567", dfUS.formatRawCellContents(1234567, -1, "# ##0"));
        assertEquals("1 234 567", dfUS.formatRawCellContents(1234567, -1, "000 000"));
        assertEquals("$ 1 234 567", dfUS.formatRawCellContents(1234567, -1, "$ 000 000"));
        assertEquals("1 234 567", dfUS.formatRawCellContents(1234567, -1, "000 000;-000 000"));
        assertEquals("1 234 567 ", dfUS.formatRawCellContents(1234567, -1, "# ##0 ;-# ##0"));
        assertEquals("-1 234 567", dfUS.formatRawCellContents(-1234567, -1, "# ##0 ;-# ##0"));
        assertEquals("1.23E03", dfUS.formatRawCellContents(1234.5, -1, "##0E-00"));
        assertEquals("1.23E+03", dfUS.formatRawCellContents(1234.5, -1, "0.00E+00"));
        assertEquals("(42) ", dfUS.formatRawCellContents(42, -1, "(0) "));

        try (Workbook wb = new HSSFWorkbook()) {
            Cell cell = wb.createSheet().createRow(0).createCell(0);
            cell.setCellFormula("TEXT(20200131,\"0000-00-00\")");
            assertEquals("2020-01-31", wb.getCreationHelper().createFormulaEvaluator().evaluate(cell).getStringValue());
        }
    }

    /** The expected values were checked with the TEXT function of Excel for the web */
    @Test
    void testFormatWithUnquotedLiteralAgainstExcel() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        // the format, and how it shows 1234567, -42 and 1234.567
        String[][] formats = {
            {"000-000-0000", "000-123-4567", "-000-000-0042", "000-000-1235"},
            {"(000) 000-0000", "(000) 123-4567", "-(000) 000-0042", "(000) 000-1235"},
            {"000-00000-000", "000-01234-567", "-000-00000-042", "000-00001-235"},
            {"###-####", "123-4567", "--42", "-1235"},
            {"0+00", "12345+67", "-0+42", "12+35"},
            {"0.0 - 0.0", "1234567.0 - 0.0", "-42.0 - 0.0", "1234.5 - 6.7"},
            {"0 x 00", "12345 x 67", "-0 x 42", "12 x 35"},
            {"0 000 000", "1 234 567", "-0 000 042", "0 001 235"},
            {"000 000 000", "001 234 567", "-000 000 042", "000 001 235"},
            {"# ,##0", "1234 ,567", "- ,42", "1 ,235"},
            // Excel shows a space before the last value of these two, but DataFormatter trims the text
            {"# ### ##0", "1 234 567", "-  42", "1 235"},
            {"# #,##0.00", "1,23 4,567.00", "- 42.00", "1,234.57"},
            // an escaped percent sign does not scale the value
            {"000-000\\%", "1234-567%", "-000-042%", "001-235%"},
        };
        double[] values = {1234567, -42, 1234.567};
        for (String[] format : formats) {
            for (int i = 0; i < values.length; i++) {
                assertEquals(format[i + 1], dfUS.formatRawCellContents(values[i], -1, format[0]),
                        format[0] + " with " + values[i]);
            }
        }
    }

    /**
     * Excel does not accept a number format with a date letter that is not quoted, but other software can
     * write one: the number must not be shown as a date
     */
    @ParameterizedTest
    @ValueSource(strings = {"0 m 00", "000-0000 m", "000-0000 days", "0 - 0 days", "0 (0 h)", "00-00 yd",
            "0\\-00 m", "0\"-\"00 s", "0-00 m;(0-00 m)", "#-00;0-00 m"})
    void testDateLetterInNumberFormatWithLiteral(String format) {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        for (double value : new double[]{1234567, -1234567}) {
            String text = dfUS.formatRawCellContents(value, -1, format);
            assertEquals("1234567", text.replaceAll("[^0-9]", ""), format + " shows " + text);
        }
    }

    /** A section with a # placeholder is always a number to CellFormat, so it can show the letters */
    @Test
    void testDateLetterInNumberFormatWithOptionalDigits() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("12345-67 m", dfUS.formatRawCellContents(1234567, -1, "#-00 m"));
        assertEquals("12345-67 m", dfUS.formatRawCellContents(1234567, -1, "#\\-00 m"));
        assertEquals("12345-67 m", dfUS.formatRawCellContents(1234567, -1, "0-00 \"m\""));
    }

    /**
     * Literal text after trailing scaling commas, which DecimalFormat cannot show.
     * The expected values were checked with Excel's TEXT function.
     */
    @Test
    void testFormatWithLiteralAfterTrailingCommas() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("1234.6\u4e07", dfUS.formatRawCellContents(1234567, -1, "0.0,\"\u4e07\""));
        assertEquals("1M", dfUS.formatRawCellContents(1234567, -1, "#,##0,,\"M\""));
        // a quoted comma is literal text, not a trailing comma
        assertEquals("1,234.6,", dfUS.formatRawCellContents(1234567, -1, "#,##0.0,\",\""));
        assertEquals("1,234.6K", dfUS.formatRawCellContents(1234567, -1, "#,##0.0,\\K"));
        assertEquals("-1,235K", dfUS.formatRawCellContents(-1234567, -1, "#,##0,\"K\""));
        // grouping commas are not trailing commas
        assertEquals("1,234,567 units", dfUS.formatRawCellContents(1234567, -1, "#,##0\" units\""));
    }

    /**
     * Bug 61638: a '0' placeholder before '#' placeholders, which DecimalFormat does not accept.
     * The expected values were checked with Excel's TEXT function.
     */
    @Test
    void testZeroBeforeOptionalDigits() throws IOException {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        // the 6 is literal text; the 0 is shown only in its own position
        assertEquals("60166609647", dfUS.formatRawCellContents(166609647, -1, "60#########"));
        assertEquals("6012345678", dfUS.formatRawCellContents(12345678, -1, "60#########"));
        assertEquals("60012345678", dfUS.formatRawCellContents(12345678, -1, "60000000000"));
        assertEquals("05", dfUS.formatRawCellContents(5, -1, "0##"));
        assertEquals("123", dfUS.formatRawCellContents(123, -1, "0##"));
        assertEquals("1234", dfUS.formatRawCellContents(1234, -1, "0##"));

        try (Workbook wb = new HSSFWorkbook()) {
            Cell cell = wb.createSheet().createRow(0).createCell(0);
            CellStyle style = wb.createCellStyle();
            style.setDataFormat(wb.createDataFormat().getFormat("60#########"));
            cell.setCellStyle(style);
            cell.setCellValue(166609647);
            assertEquals("60166609647", dfUS.formatCellValue(cell));
        }
    }

    @Test
    void testFormatWithExclamationEscape() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        // '!' displays the next character literally, like '\'
        assertEquals("923.4", dfUS.formatRawCellContents(9234, -1, "0!.0"));
        assertEquals("0.9", dfUS.formatRawCellContents(9234, -1, "0!.0,"));
        assertEquals("1.2345", dfUS.formatRawCellContents(12345, -1, "0!.0000"));
        assertEquals("5.0万", dfUS.formatRawCellContents(50000, -1, "0!.0,\"万\""));
        assertEquals("1.2", dfUS.formatRawCellContents(12345, -1, "[Red]0!.0,"));
        assertEquals("5!", dfUS.formatRawCellContents(5, -1, "0!!"));
        // a '!' that is quoted or escaped is a literal
        assertEquals("5!", dfUS.formatRawCellContents(5, -1, "0\\!"));
        assertEquals("5 Hi!", dfUS.formatRawCellContents(5, -1, "0\" Hi!\""));
    }

    /**
     * Bug 54686: text after the digits that has characters DecimalFormat treats as special,
     * e.g. a currency abbreviation that ends with a dot
     */
    @Test
    void testFormatWithSpecialCharactersInLiteral() {
        String currency = "#,##0.000000000\"тг.\"";
        String accounting = "_-* #,##0.000000000\"тг.\"_-;\\-* #,##0.000000000\"тг.\"_-;_-* \"-\"?????????\"тг.\"_-;_-@_-";

        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("0.00x.", dfUS.formatRawCellContents(0.001, -1, "0.00\"x.\""));
        assertEquals("1.5.", dfUS.formatRawCellContents(1.5, -1, "0.0\\."));
        assertEquals("0.001000000тг.", dfUS.formatRawCellContents(0.001, -1, currency));
        assertEquals("0.001000000тг.", dfUS.formatRawCellContents(0.001, -1, accounting));
        // a quoted comma does not scale the value, a quoted percent sign does not multiply it
        assertEquals("1.5 ,", dfUS.formatRawCellContents(1.5, -1, "0.0\" ,\""));
        assertEquals("5 %", dfUS.formatRawCellContents(5, -1, "0\" %\""));
        assertEquals("5's", dfUS.formatRawCellContents(5, -1, "0\"'s\""));

        // the quoted dot is not the decimal separator, which is a comma in Kazakhstan
        DataFormatter dfKZ = new DataFormatter(Locale.forLanguageTag("kk-KZ"));
        assertEquals("0,00x.", dfKZ.formatRawCellContents(0.001, -1, "0.00\"x.\""));
        assertEquals("1,5.", dfKZ.formatRawCellContents(1.5, -1, "0.0\\."));
        assertEquals("0,001000000тг.", dfKZ.formatRawCellContents(0.001, -1, currency));
        assertEquals("0,001000000тг.", dfKZ.formatRawCellContents(0.001, -1, accounting));
    }

    /**
     * Bug 70146: the language info of a currency string is optional, e.g. [$USD]
     */
    @Test
    void testCurrencyStringWithoutLanguageInfo() {
        DataFormatter dfUS = new DataFormatter(Locale.US);
        // the formats of the bug's attachment
        assertEquals("12,345.00 USD", dfUS.formatRawCellContents(12345, -1, "#,##0.00\\ [$USD];\\-#,##0.00\\ [$USD]"));
        assertEquals("-12,345.00 USD", dfUS.formatRawCellContents(-12345, -1, "#,##0.00\\ [$USD];\\-#,##0.00\\ [$USD]"));
        assertEquals("HKD $12,345", dfUS.formatRawCellContents(12345, -1, "[$HKD $]#,##0"));
        assertEquals("12,345.00 USD", dfUS.formatRawCellContents(12345, -1, "#,##0.00 [$USD]"));
        // currency strings with date letters are not a date format
        assertEquals("USD 5", dfUS.formatRawCellContents(5, -1, "[$USD] 0"));
        assertEquals("EUR 12,345.00", dfUS.formatRawCellContents(12345, -1, "[$EUR] #,##0.00"));
        assertEquals("USD 5", dfUS.formatRawCellContents(5, -1, "[$USD] 0;[$EUR] -0"));
        assertEquals("EUR -5", dfUS.formatRawCellContents(-5, -1, "[$USD] 0;[$EUR] -0"));
        // with the language info
        assertEquals("$12,345.00", dfUS.formatRawCellContents(12345, -1, "[$$-1009]#,##0.00"));
        assertEquals("Bs. 12,345.00", dfUS.formatRawCellContents(12345, -1, "[$Bs.-400A] #,##0.00"));
        assertEquals("12,345.00 €", dfUS.formatRawCellContents(12345, -1, "#,##0.00 [$€-407]"));
        // with 3 or more sections, CellFormat formats it
        assertEquals("12,345.00 USD", dfUS.formatRawCellContents(12345, -1, "#,##0.00 [$USD];-#,##0.00 [$USD];0 [$USD]"));
    }

    /**
     * Chinese date and time formats. Most of these are the zh-CN built-in number formats
     * from ECMA-376 Part 1, 18.8.30 (numFmt), e.g. ids 31 to 35.
     * 45000.6 is 2023-03-15 14:24
     */
    @Test
    void testChineseDateFormats() {
        for (Locale locale : new Locale[] {Locale.CHINA, Locale.US}) {
            DataFormatter formatter = new DataFormatter(locale);
            // quoted literals
            assertEquals("2023年3月15日", formatter.formatRawCellContents(45000.6, -1, "yyyy\"年\"m\"月\"d\"日\""));
            assertEquals("3月15日", formatter.formatRawCellContents(45000.6, -1, "m\"月\"d\"日\""));
            // hours, minutes and seconds, quoted or not
            assertEquals("14时24分", formatter.formatRawCellContents(45000.6, -1, "h\"时\"mm\"分\""));
            assertEquals("14时24分00秒", formatter.formatRawCellContents(45000.6, -1, "h\"时\"mm\"分\"ss\"秒\""));
            assertEquals("14时24分00秒", formatter.formatRawCellContents(45000.6, -1, "h时mm分ss秒"));
            assertEquals("2023年3月15日 14时24分",
                formatter.formatRawCellContents(45000.6, -1, "yyyy\"年\"m\"月\"d\"日\" h\"时\"mm\"分\""));
            // Japanese hour
            assertEquals("14時24分", formatter.formatRawCellContents(45000.6, -1, "h\"時\"mm\"分\""));
            // the Chinese AM/PM marker, shown whatever the locale
            assertEquals("下午2时24分", formatter.formatRawCellContents(45000.6, -1, "上午/下午h\"时\"mm\"分\""));
            assertEquals("下午2时24分00秒",
                formatter.formatRawCellContents(45000.6, -1, "上午/下午h\"时\"mm\"分\"ss\"秒\""));
            assertEquals("上午9:05", formatter.formatRawCellContents(45000 + (9 * 60 + 5) / 1440.0, -1, "上午/下午h:mm"));
            assertEquals("2023/3/15 下午2:24", formatter.formatRawCellContents(45000.6, -1, "yyyy/m/d 上午/下午h:mm"));
        }
    }

    @Test
    void testQuotedLiteralsInDateFormats() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        assertEquals("15-Mar", formatter.formatRawCellContents(45000.6, -1, "d\"-\"mmm"));
        // letters in quotes are not pattern letters
        assertEquals("14h24", formatter.formatRawCellContents(45000.6, -1, "hh\"h\"mm"));
    }

    @Test
    void testDBNum() {
        // Excel shows Chinese numerals for these; Arabic digits are shown instead
        for (String format : new String[] {"[DBNum1]yyyy\"年\"m\"月\"d\"日\"",
                "[DBNum1][$-804]yyyy\"年\"m\"月\"d\"日\"", "[$-804][DBNum1]yyyy\"年\"m\"月\"d\"日\""}) {
            assertTrue(DateUtil.isADateFormat(-1, format), format);
            assertEquals("2023年3月15日", new DataFormatter(Locale.CHINA).formatRawCellContents(45000.6, -1, format));
        }
        assertEquals("45000.60", new DataFormatter(Locale.CHINA).formatRawCellContents(45000.6, -1, "[DBNum2]0.00"));
        assertEquals("45000.60", new DataFormatter(Locale.CHINA).formatRawCellContents(45000.6, -1, "[DBNum3]0.00"));
    }

    @Test
    void testNotChineseDateFormat() {
        String format = "0.00\"m/秒\"";
        assertFalse(DateUtil.isADateFormat(-1, format));
        assertEquals("1.50m/秒", new DataFormatter(Locale.US).formatRawCellContents(1.5, -1, format));
    }

    @Test
    void testFormatWithTrailingDotsOtherLocale() {
        DataFormatter dfIT = new DataFormatter(Locale.ITALY);
        assertEquals("1.000.000", dfIT.formatRawCellContents(1000000, -1, "#,##0"));
        assertEquals("1.000", dfIT.formatRawCellContents(1000000, -1, "#,##0,"));
        assertEquals("1", dfIT.formatRawCellContents(1000000, -1, "#,##0,,"));
        assertEquals("1.000.000,0", dfIT.formatRawCellContents(1000000, -1, "#,##0.0"));
        assertEquals("1.000,0", dfIT.formatRawCellContents(1000000, -1, "#,##0.0,"));
        assertEquals("1,0", dfIT.formatRawCellContents(1000000, -1, "#,##0.0,,"));
        assertEquals("1.000.000,00", dfIT.formatRawCellContents(1000000, -1, "#,##0.00"));
        assertEquals("1.000,00", dfIT.formatRawCellContents(1000000, -1, "#,##0.00,"));
        assertEquals("1,00", dfIT.formatRawCellContents(1000000, -1, "#,##0.00,,"));
        assertEquals("1.000.000", dfIT.formatRawCellContents(1e24, -1, "#,##0,,,,,,"));
    }

    /**
     * bug 60031: DataFormatter parses months incorrectly when put at the end of date segment
     */
    @Test
    void testBug60031() {
        // 23-08-2016 08:51:01 which is 42605.368761574071 as double was parsed
        // with format "yyyy-dd-MM HH:mm:ss" into "2016-23-51 08:51:01".
        DataFormatter dfUS = new DataFormatter(Locale.US);
        assertEquals("2016-23-08 08:51:01", dfUS.formatRawCellContents(42605.368761574071, -1, "yyyy-dd-MM HH:mm:ss"));
        assertEquals("2016-23 08:51:01 08", dfUS.formatRawCellContents(42605.368761574071, -1, "yyyy-dd HH:mm:ss MM"));
        // 42747.412892397523 is 09:54:33.903, which Excel rounds to the nearest second
        assertEquals("2017-12-01 January 09:54:34", dfUS.formatRawCellContents(42747.412892397523, -1, "yyyy-dd-MM MMMM HH:mm:ss"));
        assertEquals("08", dfUS.formatRawCellContents(42605.368761574071, -1, "MM"));
        assertEquals("01", dfUS.formatRawCellContents(42605.368761574071, -1, "ss"));

        // From Excel help:
        /*
            The "m" or "mm" code must appear immediately after the "h" or"hh"
            code or immediately before the "ss" code; otherwise, Microsoft
            Excel displays the month instead of minutes."
          */
        assertEquals("08", dfUS.formatRawCellContents(42605.368761574071, -1, "mm"));
        assertEquals("08:51", dfUS.formatRawCellContents(42605.368761574071, -1, "hh:mm"));
        assertEquals("51:01", dfUS.formatRawCellContents(42605.368761574071, -1, "mm:ss"));
    }

    @Test
    void testDateFormattingWithLocales() {
        // 2017-12-01 09:54:33.903 which is 42747.412892397523 as double, and Excel shows rounded to 09:54:34
        DataFormatter dfDE = new DataFormatter(Locale.GERMANY);
        DataFormatter dfZH = new DataFormatter(Locale.PRC);
        DataFormatter dfIE = new DataFormatter(new Locale.Builder().setLanguage("GA").setRegion("IE").build());
        double date = 42747.412892397523;
        String format = "dd MMMM yyyy HH:mm:ss";
        assertEquals("12 Januar 2017 09:54:34", dfDE.formatRawCellContents(date, -1, format));
        assertEquals("12 \u4E00\u6708 2017 09:54:34", dfZH.formatRawCellContents(date, -1, format));
        assertEquals("12 Ean\u00E1ir 2017 09:54:34", dfIE.formatRawCellContents(date, -1, format));
    }

    /**
     * bug 60422 : simple number formats seem ok
     */
    @Test
    void testSimpleNumericFormatsInGermanyLocale() {
        Locale[] locales = new Locale[] {Locale.GERMANY, Locale.US, Locale.ROOT};
        for (Locale locale : locales) {
            //show that LocaleUtil has no effect on these tests
            LocaleUtil.setUserLocale(locale);
            try {
                char euro = '\u20AC';
                DataFormatter df = new DataFormatter(Locale.GERMANY);
                assertEquals("4,33", df.formatRawCellContents(4.33, -1, "#,##0.00"));
                assertEquals("1.234,33", df.formatRawCellContents(1234.333, -1, "#,##0.00"));
                assertEquals("-1.234,33", df.formatRawCellContents(-1234.333, -1, "#,##0.00"));
                assertEquals("1.234,33 " + euro, df.formatRawCellContents(1234.33, -1, "#,##0.00 " + euro));
                assertEquals("1.234,33 " + euro, df.formatRawCellContents(1234.33, -1, "#,##0.00 \"" + euro + "\""));
            } finally {
                LocaleUtil.resetUserLocale();
            }
        }
    }

    /**
     * bug 60422 : DataFormatter has issues with a specific NumberFormat in Germany default locale
≈    */
    @Test
    void testBug60422() {
        char euro = '\u20AC';
        DataFormatter df = new DataFormatter(Locale.GERMANY);
        String formatString = String.format(Locale.ROOT,
                "_-* #,##0.00\\ \"%s\"_-;\\-* #,##0.00\\ \"%s\"_-;_-* \"-\"??\\ \"%s\"_-;_-@_-",
                euro, euro, euro);
        assertEquals("4,33 " + euro, df.formatRawCellContents(4.33, 178, formatString));
        assertEquals("1.234,33 " + euro, df.formatRawCellContents(1234.33, 178, formatString));
    }

    @Test
    void testBug62839() throws IOException {
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            Cell cell = row.createCell(0);
            cell.setCellFormula("FLOOR(-123,10)");
            DataFormatter df = new DataFormatter(Locale.GERMANY);

            String value = df.formatCellValue(cell, wb.getCreationHelper().createFormulaEvaluator());
            assertEquals("-130", value);
        }
    }

    /**
     * Bug #63292
     */
    @Test
    void test1904With4PartFormat() {
        Date date = new Date();
        int formatIndex = 105;
        String formatString1 = "[$-F400]m/d/yy h:mm:ss\\ AM/PM";
        String formatString4 = "[$-F400]m/d/yy h:mm:ss\\ AM/PM;[$-F400]m/d/yy h:mm:ss\\ AM/PM;_-* \"\"??_-;_-@_-";

        String s1900, s1904;

        // These two format calls return the same thing, as expected:
        // The assertEquals() passes with 1-part format
        s1900 = format(date, formatIndex, formatString1, false);
        s1904 = format(date, formatIndex, formatString1, true);
        assertEquals(s1900, s1904);  // WORKS

        // These two format calls should return the same thing but don't:
        // It fails with 4-part format because the call to CellFormat ignores 'use1904Windowing'
        s1900 = format(date, formatIndex, formatString4, false);
        s1904 = format(date, formatIndex, formatString4, true);
        assertEquals(s1900, s1904);  // FAILS before fix for #63292
    }

    private String format(Date date, int formatIndex, String formatString, boolean use1904Windowing) {
        DataFormatter formatter = new DataFormatter();
        double n = DateUtil.getExcelDate(date, use1904Windowing);
        return formatter.formatRawCellContents(n, formatIndex, formatString, use1904Windowing);
    }

    @Test
    void testConcurrentCellFormat() throws Exception {
        DataFormatter formatter1 = new DataFormatter();
        DataFormatter formatter2 = new DataFormatter();
        doFormatTestSequential(formatter1);
        doFormatTestConcurrent(formatter1, formatter2);
    }

    /**
     * Bug #64319
     *
     * A custom format string like TRUE shouldn't be E+
     * A numeric format string like 0E0 shouldn't be E+
     * A numeric format string like 0E+0 should be E+
     */
    /** 2025-08-04 22:21:15 */
    private static final double AUG_4_2025_22_21_15 = 45873 + (22 * 3600 + 21 * 60 + 15) / 86400.0;

    /** Three or more "m" are the month, even straight after the hours or before the seconds, as in Excel. */
    @Test
    void testMonthNameNextToTime() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        assertEquals("22:Aug", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "hh:mmm"));
        assertEquals("22:August", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "hh:mmmm"));
        assertEquals("22:A", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "hh:mmmmm"));
        assertEquals("Aug:15", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "mmm:ss"));
        assertEquals("A:15", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "mmmmm:ss"));
        assertEquals("22:21 A", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "hh:mm mmmmm"));
        assertEquals("A 21:15", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "mmmmm mm:ss"));
        assertEquals("Aug-A-08", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "mmm-mmmmm-mm"));
        assertEquals("22:21:15 AUG", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "HH:MM:SS MMM").toUpperCase(Locale.ROOT));

        // one or two are still the minutes there
        assertEquals("22:21", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "hh:mm"));
        assertEquals("22:21", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "h:m"));
        assertEquals("21:15", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "mm:ss"));
        assertEquals("22:21 04/08/2025", formatter.formatRawCellContents(AUG_4_2025_22_21_15, -1, "hh:mm dd/mm/yyyy"));
    }

    /** A time is rounded to the second before it is shown, also when the seconds are not shown, as in Excel. */
    @Test
    void testTimeWithoutSecondsRoundsToSeconds() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        double almostTwo = 7199.7 / 86400;
        assertEquals("2:00", formatter.formatRawCellContents(almostTwo, -1, "h:mm"));
        assertEquals("02:00", formatter.formatRawCellContents(almostTwo, -1, "hh:mm"));
        assertEquals("2:00", formatter.formatRawCellContents(almostTwo, -1, "[h]:mm"));
        assertEquals("120", formatter.formatRawCellContents(almostTwo, -1, "[m]"));
        assertEquals("2:00 AM", formatter.formatRawCellContents(almostTwo, -1, "h:mm AM/PM"));
        assertEquals("2:00:00", formatter.formatRawCellContents(almostTwo, -1, "h:mm:ss"));
        assertEquals("1:59:59.7", formatter.formatRawCellContents(almostTwo, -1, "h:mm:ss.0"));
        assertEquals("2025-08-05 00:00",
                formatter.formatRawCellContents(45873 + 86399.7 / 86400, -1, "yyyy-mm-dd hh:mm"));

        // hours and minutes are not rounded up otherwise
        assertEquals("1:59", formatter.formatRawCellContents(7199.4 / 86400, -1, "h:mm"));
        assertEquals("1:59", formatter.formatRawCellContents(7199.4 / 86400, -1, "[h]:mm"));
        assertEquals("1:30", formatter.formatRawCellContents(5445 / 86400.0, -1, "h:mm"));
        assertEquals("1:30", formatter.formatRawCellContents(5445 / 86400.0, -1, "[h]:mm"));
        assertEquals("1", formatter.formatRawCellContents(1.6 / 24, -1, "[h]"));
        assertEquals("1", formatter.formatRawCellContents(90 / 86400.0, -1, "[m]"));

        // a format without a time is not affected
        assertEquals("2025-08-04", formatter.formatRawCellContents(45873 + 86399.7 / 86400, -1, "yyyy-mm-dd"));
    }

    /** Rounding the fraction of a second carries into the seconds, minutes and hours. Expected texts are from Excel. */
    @Test
    void testFractionOfSecondCarries() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        double time = 0.3709953503703704; // 8:54:13.998
        assertEquals("54:14.0", formatter.formatRawCellContents(time, -1, "mm:ss.0"));
        assertEquals("54:14.00", formatter.formatRawCellContents(time, -1, "mm:ss.00"));
        assertEquals("54:13.998", formatter.formatRawCellContents(time, -1, "mm:ss.000"));
        assertEquals("8:54:14.0", formatter.formatRawCellContents(time, -1, "h:mm:ss.0"));
        assertEquals("534:14.0", formatter.formatRawCellContents(time, -1, "[mm]:ss.0"));
        assertEquals("32054.00", formatter.formatRawCellContents(time, -1, "[ss].00"));

        double almostMidnight = 0.9999999; // 23:59:59.991
        assertEquals("0:00:00.0", formatter.formatRawCellContents(almostMidnight, -1, "h:mm:ss.0"));
        assertEquals("1440:00.0", formatter.formatRawCellContents(almostMidnight, -1, "[mm]:ss.0"));
        assertEquals("59:59.99", formatter.formatRawCellContents(almostMidnight, -1, "mm:ss.00"));
        assertEquals("86399.99", formatter.formatRawCellContents(almostMidnight, -1, "[ss].00"));
        assertEquals("1900-01-01 00:00:00.0",
                formatter.formatRawCellContents(almostMidnight, -1, "yyyy-mm-dd hh:mm:ss.0"));

        assertEquals("1904-01-01 8:54:14.0",
                formatter.formatRawCellContents(time, -1, "yyyy-mm-dd h:mm:ss.0", true));

        // the value is rounded once, not to milliseconds first: this is 0.94999997 seconds
        assertEquals("00:00.9", formatter.formatRawCellContents(0.00001099537, -1, "mm:ss.0"));
        assertEquals("00:00.95", formatter.formatRawCellContents(0.00001099537, -1, "mm:ss.00"));
        assertEquals("1:43:06", formatter.formatRawCellContents(6186.4996 / 86400, -1, "h:mm:ss"));
        assertEquals("1:43:06", formatter.formatRawCellContents(6186.4996 / 86400, -1, "[h]:mm:ss"));
    }

    /**
     * A quoted text that looks like an elapsed time, in a format that shows no time.
     * The quoted part is not checked: it is still replaced by the elapsed time, other than in Excel.
     */
    @Test
    void testQuotedElapsedTime() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        assertTrue(formatter.formatRawCellContents(44000.7, -1, "yyyy-mm-dd \"[mm]\"").startsWith("2020-06-18 "));
        assertTrue(formatter.formatRawCellContents(44000.7, -1, "yyyy-mm-dd \"[H]\"").startsWith("2020-06-18 "));
        assertTrue(formatter.formatRawCellContents(44000.7, -1, "yyyy-mm-dd \"[s]\"").startsWith("2020-06-18 "));
    }

    /** Elapsed times of many days are exact. Expected texts are from Excel. */
    @Test
    void testLongElapsedTime() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        assertEquals("7201425:36", formatter.formatRawCellContents(5000.99, -1, "[mm]:ss"));
        assertEquals("1056002:57:47", formatter.formatRawCellContents(44000.123456, -1, "[h]:mm:ss"));
        assertEquals("1056002:57:47", formatter.formatRawCellContents(44000.123456, -1, "[h]:mm:ss;@"));
        assertEquals("63360177:47", formatter.formatRawCellContents(44000.123456, -1, "[mm]:ss"));
        assertEquals("63360177:46.6", formatter.formatRawCellContents(44000.123456, -1, "[mm]:ss.0"));
        assertEquals("3801610667", formatter.formatRawCellContents(44000.123456, -1, "[ss]"));
        assertEquals("3801610666.60", formatter.formatRawCellContents(44000.123456, -1, "[ss].00"));
        assertEquals("3913289280", formatter.formatRawCellContents(45292.7, -1, "[ss]"));
    }

    @Test
    void testWithEinFormat() {
        DataFormatter formatter = new DataFormatter();

        // Format string literals with an E in them shouldn't be
        //  treated as a Scientific format, so shouldn't become E+
        assertEquals("TRUE", formatter.formatRawCellContents(1.0, 170,
                       "\"TRUE\";\"FALSE\";\"ZERO\""));
        assertEquals("ZERO", formatter.formatRawCellContents(0.0, 170,
                       "\"TRUE\";\"FALSE\";\"ZERO\""));
        assertEquals("FALSE", formatter.formatRawCellContents(-1.0, 170,
                       "\"TRUE\";\"FALSE\";\"ZERO\""));

        // Explicit Scientific format does need E+
        assertEquals("1E+05", formatter.formatRawCellContents(1e05, 170,
                       "0E+00"));
        assertEquals("1E+10", formatter.formatRawCellContents(1e10, 170,
                       "0E+00"));
        assertEquals("1E-10", formatter.formatRawCellContents(1e-10, 170,
                      "0E+00"));

        // Large numbers with "General" need E+
        assertEquals("100000", formatter.formatRawCellContents(1e05, -1, "General"));
        assertEquals("1E+12", formatter.formatRawCellContents(1e12, -1, "General"));

        // Less common Scientific-like formats which don't ask for
        //  the + on >1 exponentials don't need it adding
        // (Java will put the -ve ones in for E-## automatically)
        assertEquals("1E5", formatter.formatRawCellContents(1e05, 170,
                       "0E0"));
        assertEquals("1E10", formatter.formatRawCellContents(1e10, 170,
                       "0E0"));
        assertEquals("1E-10", formatter.formatRawCellContents(1e-10, 170,
                       "0E0"));

        assertEquals("1E5", formatter.formatRawCellContents(1e05, 170,
                       "0E-0"));
        assertEquals("1E10", formatter.formatRawCellContents(1e10, 170,
                       "0E-0"));
        assertEquals("1E-10", formatter.formatRawCellContents(1e-10, 170,
                       "0E-0"));

    }

    @Test
    void bug63211() {
        DataFormatter formatter = new DataFormatter();
        // https://bz.apache.org/bugzilla/show_bug.cgi?id=63211
        // this format is an escaped % so is not the built-in percent which treats 0.125 as 12.5%
        // this escaped format just appends a % to the raw decimal - so 12.5 becomes 12.5%
        assertEquals("12.5%",
                formatter.formatRawCellContents(12.5, -1, "0.0\\%;\\-0.0\\%"));
        assertEquals("-12.5%",
                formatter.formatRawCellContents(-12.5, -1, "0.0\\%;\\-0.0\\%"));
    }

    /**
     * See https://github.com/apache/poi/issues/1482
     */
    @Test
    void percentWithNegativeSection() {
        DataFormatter formatter = new DataFormatter();
        assertEquals("20.23%", formatter.formatRawCellContents(0.202345, -1, "0.00%;[Red]-0.00%"));
        assertEquals("-20.23%", formatter.formatRawCellContents(-0.202345, -1, "0.00%;[Red]-0.00%"));
        assertEquals("1,020.23%", formatter.formatRawCellContents(10.202345, -1, "#,##0.00%;[Red]-#,##0.00%"));
        assertEquals("-1,020.23%", formatter.formatRawCellContents(-10.202345, -1, "#,##0.00%;[Red]-#,##0.00%"));
        assertEquals("2023.45%%", formatter.formatRawCellContents(0.202345, -1, "0.00%%;-0.00%%"));
        assertEquals("-2023.45%%", formatter.formatRawCellContents(-0.202345, -1, "0.00%%;-0.00%%"));
    }

    /**
     * Each section is scaled by its own percent signs
     */
    @Test
    void percentDiffersBetweenSections() {
        DataFormatter formatter = new DataFormatter();
        assertEquals("2500%%", formatter.formatRawCellContents(0.25, -1, "0%%;-0%"));
        assertEquals("-25%", formatter.formatRawCellContents(-0.25, -1, "0%%;-0%"));
        assertEquals("25%", formatter.formatRawCellContents(0.25, -1, "0%;-0%%"));
        assertEquals("-2500%%", formatter.formatRawCellContents(-0.25, -1, "0%;-0%%"));
        assertEquals("25%", formatter.formatRawCellContents(0.25, -1, "0%;-0"));
        assertEquals("-5", formatter.formatRawCellContents(-5, -1, "0%;-0"));
        assertEquals("5", formatter.formatRawCellContents(5, -1, "0;-0%"));
        assertEquals("-500%", formatter.formatRawCellContents(-5, -1, "0;-0%"));
        assertEquals("(5.0)", formatter.formatRawCellContents(-5, -1, "0.0%;(0.0)"));
    }

    @Test
    void testAdjustTo4DigitYearsIfConfigured() {
        DataFormatter dataFormatter = new DataFormatter();
        assertEquals("d/m/yy", dataFormatter.adjustTo4DigitYearsIfConfigured("d/m/yy"));

        dataFormatter.setUse4DigitYearsInAllDateFormats(true);
        assertEquals("d/m/yyyy", dataFormatter.adjustTo4DigitYearsIfConfigured("d/m/yy"));
        assertEquals("d/m/yyyy", dataFormatter.adjustTo4DigitYearsIfConfigured("d/m/yyyy"));
        //fake case with 3 digit year - just leave format as is
        assertEquals("d/m/yyy", dataFormatter.adjustTo4DigitYearsIfConfigured("d/m/yyy"));

        assertEquals("yyyy-mm-dd", dataFormatter.adjustTo4DigitYearsIfConfigured("yy-mm-dd"));
        assertEquals("yyyy-mm-dd", dataFormatter.adjustTo4DigitYearsIfConfigured("yyyy-mm-dd"));

        assertEquals("m/d/yyyy h:mm", dataFormatter.adjustTo4DigitYearsIfConfigured("m/d/yy h:mm"));
        assertEquals("m/d/yyyy h:mm", dataFormatter.adjustTo4DigitYearsIfConfigured("m/d/yyyy h:mm"));

        assertEquals("h:mm:ss AM/PM", dataFormatter.adjustTo4DigitYearsIfConfigured("h:mm:ss AM/PM"));

        assertEquals("yyyy/mmm/dd yyyy", dataFormatter.adjustTo4DigitYearsIfConfigured("yyyy/mmm/dd yy"));
        assertEquals("yyyy/mmm/dd yyyy", dataFormatter.adjustTo4DigitYearsIfConfigured("yy/mmm/dd yy"));
        assertEquals("yyyy/mmm/dd yyyy", dataFormatter.adjustTo4DigitYearsIfConfigured("yyyy/mmm/dd yyyy"));

        String formatString4 = "[$-F400]m/d/yy h:mm:ss\\ AM/PM;[$-F400]m/d/yy h:mm:ss\\ AM/PM;_-* \"\"??_-;_-@_-";
        assertEquals(formatString4.replace("yy", "yyyy"), dataFormatter.adjustTo4DigitYearsIfConfigured(formatString4));

        // a 3 digit year stops the adjustment of the rest of the format
        assertEquals("yyyy/yyy/yy", dataFormatter.adjustTo4DigitYearsIfConfigured("yy/yyy/yy"));
    }

    @Test
    void testAdjustTo4DigitYearsWithLongFormat() {
        DataFormatter dataFormatter = new DataFormatter();
        dataFormatter.setUse4DigitYearsInAllDateFormats(true);

        // this used to recurse once per "yy" and throw StackOverflowError
        String format = "yy/".repeat(50_000);
        String result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> dataFormatter.adjustTo4DigitYearsIfConfigured(format));
        assertEquals("yyyy/".repeat(50_000), result);
    }

    @Test
    void testDataFormatterWithAdjustTo4DigitYears() {
        DataFormatter dataFormatter = new DataFormatter();
        dataFormatter.setUse4DigitYearsInAllDateFormats(true);
        double date = 42747.412892397523;
        assertEquals("12/1/2017",
                dataFormatter.formatRawCellContents(date, -1, "d/m/yy"));
    }

    private void doFormatTestSequential(DataFormatter formatter) {
        // 43551.50990171296 is 12:14:15.508, which Excel rounds to the nearest second
        for (int i = 0; i < 1_000; i++) {
            assertTrue(doFormatTest(formatter, 43551.50990171296, "3/27/19 12:14:16 PM", i));
            assertTrue(doFormatTest(formatter, 36104.424780092595, "11/5/98 10:11:41 AM", i));
        }
    }

    private void doFormatTestConcurrent(DataFormatter formatter1, DataFormatter formatter2) throws Exception {
        ArrayList<CompletableFuture<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 1_000; i++) {
            final int iteration = i;
            CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(
                    () -> {
                        boolean r1 = doFormatTest(formatter1, 43551.50990171296, "3/27/19 12:14:16 PM", iteration);
                        boolean r2 = doFormatTest(formatter1, 36104.424780092595, "11/5/98 10:11:41 AM", iteration);
                        return r1 && r2;
                    });
            futures.add(future);
            future = CompletableFuture.supplyAsync(
                    () -> {
                        boolean r1 = doFormatTest(formatter2, 43551.50990171296, "3/27/19 12:14:16 PM", iteration);
                        boolean r2 = doFormatTest(formatter2, 36104.424780092595, "11/5/98 10:11:41 AM", iteration);
                        return r1 && r2;
                    });
            futures.add(future);
        }
        for (CompletableFuture<Boolean> future : futures) {
            assertTrue(future.get(1, TimeUnit.MINUTES));
        }
    }

    private static boolean doFormatTest(DataFormatter formatter, double n, String expected, int iteration) {
        int formatIndex = 105;
        String formatString = "[$-F400]m/d/yy h:mm:ss\\ AM/PM;[$-F400]m/d/yy h:mm:ss\\ AM/PM;_-* \"\"??_-;_-@_-";
        String actual = formatter.formatRawCellContents(n, formatIndex, formatString);
        assertEquals(expected, actual, "Failed on iteration " + iteration);
        return true;
    }

    @Test
    public void testFormatCellValue() throws IOException {
        DataFormatter df = new DataFormatter();

        assertEquals("", df.formatCellValue(null));

        try (Workbook wb = new HSSFWorkbook()) {
            Cell cell = wb.createSheet("test").createRow(0).createCell(0);
            assertEquals("", df.formatCellValue(cell));

            cell.setCellValue(123);
            assertEquals("123", df.formatCellValue(cell));

            /* This is flaky, likely because of timezone
            cell.setCellValue(new Date(234092383));
            assertEquals("25571.75107", df.formatCellValue(cell));*/

            cell.setCellValue("abcdefgh");
            assertEquals("abcdefgh", df.formatCellValue(cell));

            cell.setCellValue(true);
            assertEquals("TRUE", df.formatCellValue(cell));

            CellStyle cellStyle = wb.createCellStyle();
            cellStyle.setDataFormat((short)14);
            cell.setCellStyle(cellStyle);
            cell.setCellValue(new Date(234092383));
            assertEquals("1/3/70", df.formatCellValue(cell));

            /* This is flaky, likely because of timezone
            cellStyle.setDataFormat((short)9999);
            assertEquals("25571.751069247686", df.formatCellValue(cell));*/
        }
    }

    @Test
    void testBug65190() {
        DataFormatter formatter = new DataFormatter(Locale.ENGLISH);

        assertEquals("12334567890",
                formatter.formatRawCellContents(12334567890.0, 0, "0"));
        assertEquals("12334567890",
                formatter.formatRawCellContents(12334567890.0, 0, "#"));
        assertEquals("12334567890",
                formatter.formatRawCellContents(12334567890.0, 0, "#0"));
        assertEquals("12334567890",
                formatter.formatRawCellContents(12334567890.0, 0, "0#"));

        assertEquals("12334567890123",
                formatter.formatRawCellContents(12334567890123.0, 0, "0"));
        assertEquals("12334567890123",
                formatter.formatRawCellContents(12334567890123.0, 0, "#"));
        assertEquals("12334567890123",
                formatter.formatRawCellContents(12334567890123.0, 0, "#0"));
        assertEquals("12334567890123",
                formatter.formatRawCellContents(12334567890123.0, 0, "0#"));
    }

    /**
     * A date-formatted cell holding a value that is not a date - negative, or past 9999-12-31 -
     * is shown by Excel as ########. It used to throw IllegalArgumentException (from the int
     * conversion in DateUtil.getJavaCalendar) for anything beyond the int range, and otherwise
     * push the raw double through the date format as milliseconds since 1970.
     */
    @Test
    void testDateFormatWithValueOutsideExcelsDateRange() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            DataFormatter dfUS = new DataFormatter(Locale.US);
            Sheet sheet = wb.createSheet();
            Cell cell = sheet.createRow(0).createCell(0);
            CellStyle style = wb.createCellStyle();
            style.setDataFormat(wb.createDataFormat().getFormat("m/d/yyyy"));
            cell.setCellStyle(style);

            cell.setCellValue(2958465);
            assertEquals("12/31/9999", dfUS.formatCellValue(cell));
            assertNotNull(cell.getDateCellValue());

            // each of these is shown as a plain number, and is not a date to the cell either
            double[] notDates = {2958466, 1E10, 1E19, 1E308, -1, -1E300};
            String[] expected = {"2958466", "10000000000", "1E+19", "1E+308", "-1", "-1E+300"};
            for (int i = 0; i < notDates.length; i++) {
                cell.setCellValue(notDates[i]);
                assertEquals(expected[i], dfUS.formatCellValue(cell), Double.toString(notDates[i]));
                assertEquals(expected[i], dfUS.formatRawCellContents(notDates[i], style.getDataFormat(), "m/d/yyyy"));
                assertFalse(DateUtil.isCellDateFormatted(cell));
                assertNull(cell.getDateCellValue());
                assertNull(cell.getLocalDateTimeCellValue());
            }

            // a valid date formatted after an invalid one still gets the date format (the number
            // format must not have been cached under the date pattern)
            cell.setCellValue(45658);
            assertEquals("1/1/2025", dfUS.formatCellValue(cell));

            // the csv emulation keeps its 255 #s
            DataFormatter csv = new DataFormatter(Locale.US, true);
            String hashes = csv.formatRawCellContents(1E10, style.getDataFormat(), "m/d/yyyy");
            assertEquals(255, hashes.length());
            assertTrue(hashes.chars().allMatch(ch -> ch == '#'));
        }
    }

    /**
     * Excel does not store the format string of built-in format 40 and displays it according
     * to its locale, so callers can set the format string that matches the workbook's locale.
     * See https://github.com/apache/poi/issues/977
     */
    @Test
    void testBuiltinFormatOverride() throws IOException {
        String german40 = "#,##0.00 _\u20ac;[Red]-#,##0.00 _\u20ac";
        DataFormatter formatter = new DataFormatter(Locale.US);
        String default40 = BuiltinFormats.getBuiltinFormat(40);
        assertEquals("(378.13)", formatter.formatRawCellContents(-378.13, 40, default40));
        assertNull(formatter.getBuiltinFormatOverride(40));

        formatter.setBuiltinFormatOverride(40, german40);
        assertEquals(german40, formatter.getBuiltinFormatOverride(40));
        assertEquals("-378.13 ", formatter.formatRawCellContents(-378.13, 40, default40));
        assertEquals("378.13 ", formatter.formatRawCellContents(378.13, 40, default40));

        // a format string that the workbook stores for the index is used as is
        assertEquals("-378.1", formatter.formatRawCellContents(-378.13, 40, "0.0"));
        // other indexes are not affected
        assertEquals("(378.00)", formatter.formatRawCellContents(-378, 39, BuiltinFormats.getBuiltinFormat(39)));

        try (Workbook wb = new HSSFWorkbook()) {
            CellStyle style = wb.createCellStyle();
            style.setDataFormat((short) 40);
            Cell cell = wb.createSheet().createRow(0).createCell(0);
            cell.setCellStyle(style);
            cell.setCellValue(-378.13);
            assertEquals("-378.13 ", formatter.formatCellValue(cell));
            assertEquals("(378.13)", new DataFormatter(Locale.US).formatCellValue(cell));
        }

        formatter.setBuiltinFormatOverride(40, null);
        assertNull(formatter.getBuiltinFormatOverride(40));
        assertEquals("(378.13)", formatter.formatRawCellContents(-378.13, 40, default40));

        assertThrows(IllegalArgumentException.class, () -> formatter.setBuiltinFormatOverride(164, german40));
        assertThrows(IllegalArgumentException.class, () -> formatter.setBuiltinFormatOverride(-1, german40));
    }

    @Test
    void testSubclassCanOverrideCreateFormat() {
        DataFormatter formatter = new DataFormatter(Locale.US) {
            @Override
            protected Format createFormat(double cellValue, int formatIndex, String sFormat) {
                if ("[custom]".equals(sFormat)) {
                    return new DecimalFormat("'custom '0.0", DecimalFormatSymbols.getInstance(Locale.ROOT));
                }
                return super.createFormat(cellValue, formatIndex, sFormat);
            }
        };
        assertEquals("custom 1.5", formatter.formatRawCellContents(1.5, 200, "[custom]"));
        assertEquals("1.50", formatter.formatRawCellContents(1.5, 201, "0.00"));
    }

    @Test
    void testSubclassCanOverrideGetFormat() {
        DataFormatter formatter = new DataFormatter(Locale.US) {
            @Override
            protected Format getFormat(double cellValue, int formatIndex, String formatStrIn, boolean use1904Windowing) {
                if ("[units]0".equals(formatStrIn)) {
                    return new DecimalFormat("0' units'", DecimalFormatSymbols.getInstance(Locale.ROOT));
                }
                return super.getFormat(cellValue, formatIndex, formatStrIn, use1904Windowing);
            }
        };
        assertEquals("2 units", formatter.formatRawCellContents(1.5, 200, "[units]0"));
        assertEquals("1.50", formatter.formatRawCellContents(1.5, 201, "0.00"));
    }

    /** A ; at either end gives an empty section, which shows nothing, as in Excel. */
    @Test
    void testEmptySectionAtEitherEnd() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        assertEquals("", formatter.formatRawCellContents(-3, -1, "0;"));
        assertEquals("3", formatter.formatRawCellContents(3, -1, "0;"));
        assertEquals("", formatter.formatRawCellContents(3, -1, ";-0"));
        assertEquals("-3", formatter.formatRawCellContents(-3, -1, ";-0"));
        assertEquals("", formatter.formatRawCellContents(3, -1, ";"));
        assertEquals("-3;", formatter.formatRawCellContents(-3, -1, "0\\;"));

        assertEquals("3;", formatter.formatRawCellContents(3, -1, "0\\;"));
        assertEquals("a;3", formatter.formatRawCellContents(3, -1, "\"a;\"0"));

        // only the hidden values are affected
        assertEquals("1,234.50", formatter.formatRawCellContents(1234.5, -1, "#,##0.00;"));
        assertEquals("", formatter.formatRawCellContents(-1234.5, -1, "#,##0.00;"));
        // a format that was added for such a format string is still used
        formatter.addFormat("0.0;", new java.text.DecimalFormat("'custom' 0.0",
                java.text.DecimalFormatSymbols.getInstance(Locale.US)));
        assertEquals("custom 3.0", formatter.formatRawCellContents(3, -1, "0.0;"));
        assertEquals("", formatter.formatRawCellContents(-3, -1, "0.0;"));
    }

    /**
     * Quoted text with one of the letters y m d h s in it, before a number format with only 0s,
     * was taken for a date format (github-1625). The expected text is what Excel shows.
     */
    @Test
    void testQuotedTextWithDateLettersBeforeNumber() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        assertEquals("Kd 4711", formatter.formatRawCellContents(4711, 200, "\"Kd \"0"));
        assertEquals("Kd 13", formatter.formatRawCellContents(12.5, 200, "\"Kd \"0"));
        assertEquals("Datum: 4711", formatter.formatRawCellContents(4711, 200, "\"Datum: \"0"));
        assertEquals("ID-4711", formatter.formatRawCellContents(4711, 200, "\"ID-\"0000"));
        assertEquals("ID-0042", formatter.formatRawCellContents(42, 200, "\"ID-\"0000"));
        assertEquals("Kd -4711", formatter.formatRawCellContents(-4711, 200, "\"Kd \"0;\"Kd \"-0"));
        assertEquals("Kd 4711", formatter.formatRawCellContents(4711, 200, "[Red]\"Kd \"0"));
        assertEquals("s4711.000", formatter.formatRawCellContents(4711, 200, "\"s\".000"));
        assertEquals("s,4711", formatter.formatRawCellContents(4711, 200, "\"s\",0"));

        // quoted text in a date format is still text
        assertEquals("Kd 23", formatter.formatRawCellContents(4711, 200, "\"Kd \"d"));
        assertEquals("23d", formatter.formatRawCellContents(4711, 200, "d\"d\""));
    }

    /**
     * General with text around it showed the number as String.valueOf(double), e.g. "4711.0",
     * without the text (github-1625).
     */
    @Test
    void testGeneralWithText() {
        DataFormatter formatter = new DataFormatter(Locale.US);
        assertEquals("Kd 4711", formatter.formatRawCellContents(4711, -1, "\"Kd \"General"));
        assertEquals("Kd 12.5", formatter.formatRawCellContents(12.5, -1, "\"Kd \"General"));
        assertEquals("Kd 0", formatter.formatRawCellContents(0, -1, "\"Kd \"General"));
        assertEquals("Kd 0.3", formatter.formatRawCellContents(0.1 + 0.2, -1, "\"Kd \"General"));
        assertEquals("Kd 4711", formatter.formatRawCellContents(4711, -1, "\"Kd \"GENERAL"));
        assertEquals("Kd 4711", formatter.formatRawCellContents(4711, -1, "[Red]\"Kd \"General"));
        assertEquals("Kd 4711", formatter.formatRawCellContents(4711, -1, "\\K\\d General"));
        assertEquals("12.5 units", formatter.formatRawCellContents(12.5, -1, "General\" units\""));
        assertEquals("a 4711 b", formatter.formatRawCellContents(4711, -1, "\"a \"General\" b\""));
        // the number is shown as for General
        assertEquals("a 1.23457E+12 b", formatter.formatRawCellContents(1234567890123.0, -1, "\"a \"General\" b\""));
        assertEquals("Kd 1E-12", formatter.formatRawCellContents(1e-12, -1, "\"Kd \"General"));
        assertEquals("Kd 12345.67891", formatter.formatRawCellContents(12345.678912345, -1, "\"Kd \"General"));
        // an E in the text is not an exponent
        assertEquals("Euro 4711", formatter.formatRawCellContents(4711, -1, "\"Euro \"General"));
        assertEquals("Euro 1.23457E+12", formatter.formatRawCellContents(1234567890123.0, -1, "\"Euro \"General"));
        // the sign comes first, as for "Kd "0
        assertEquals("-Kd 3", formatter.formatRawCellContents(-3, -1, "\"Kd \"General"));

        // General in one of two sections
        assertEquals("3", formatter.formatRawCellContents(3, -1, "General;-General"));
        assertEquals("-3", formatter.formatRawCellContents(-3, -1, "General;-General"));
        assertEquals("1.23457E+12", formatter.formatRawCellContents(1234567890123.0, -1, "General;-General"));
        assertEquals("Kd 3", formatter.formatRawCellContents(3, -1, "\"Kd \"General;\"neg \"General"));
        assertEquals("neg 3", formatter.formatRawCellContents(-3, -1, "\"Kd \"General;\"neg \"General"));
        assertEquals("3.00", formatter.formatRawCellContents(3, -1, "0.00;\"neg \"General"));
        assertEquals("neg 3", formatter.formatRawCellContents(-3, -1, "0.00;\"neg \"General"));
        assertEquals("Euro 4711", formatter.formatRawCellContents(4711, -1, "\"Euro \"General;\"Euro -\"General"));
        // and of more sections, or with a condition
        assertEquals("zero 0", formatter.formatRawCellContents(0, -1, "\"Kd \"General;\"neg \"General;\"zero \"General"));
        assertEquals("Kd 1.23457E+12",
                formatter.formatRawCellContents(1234567890123.0, -1, "\"Kd \"General;\"neg \"General;\"zero \"General"));
        assertEquals("big 4711", formatter.formatRawCellContents(4711, -1, "[>100]\"big \"General;\"small \"General"));
        assertEquals("small 12.5", formatter.formatRawCellContents(12.5, -1, "[>100]\"big \"General;\"small \"General"));

        // other text around General
        assertEquals("-(3)", formatter.formatRawCellContents(-3, -1, "(General)"));
        assertEquals("0.5%", formatter.formatRawCellContents(0.5, -1, "General%"));

        // a quoted General is text
        assertEquals("General 3", formatter.formatRawCellContents(3, -1, "\"General \"0"));
        assertEquals("General", formatter.formatRawCellContents(4711, -1, "\"General\""));
        assertEquals("-General", formatter.formatRawCellContents(-3, -1, "\"General\""));
        // a number in a format for text only is shown as General
        assertEquals("4711", formatter.formatRawCellContents(4711, -1, "\"x\"@"));
        assertEquals("1.23457E+12", formatter.formatRawCellContents(1234567890123.0, -1, "\"x\"@"));
        // and General is still General
        assertEquals("4711", formatter.formatRawCellContents(4711, -1, "General"));
        assertEquals("1.23457E+12", formatter.formatRawCellContents(1234567890123.0, -1, "General"));

        // spacing at either end is kept for CSV only
        assertEquals("4711", formatter.formatRawCellContents(4711, -1, "_(General_)"));
        assertEquals(" 4711 ", new DataFormatter(Locale.US, true).formatRawCellContents(4711, -1, "_(General_)"));
    }
}
