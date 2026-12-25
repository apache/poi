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

package org.apache.poi.xwpf.usermodel;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLatentStyles;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLsdException;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyles;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;

import static org.junit.jupiter.api.Assertions.*;

public final class TestXWPFStyles {
    @Test
    void testGetUsedStyles() throws IOException {
        try (XWPFDocument sampleDoc = XWPFTestDataSamples.openSampleDocument("Styles.docx")) {
            List<XWPFStyle> testUsedStyleList = new ArrayList<>();
            XWPFStyles styles = sampleDoc.getStyles();
            XWPFStyle style = styles.getStyle("berschrift1");
            testUsedStyleList.add(style);
            testUsedStyleList.add(styles.getStyle("Standard"));
            testUsedStyleList.add(styles.getStyle("berschrift1Zchn"));
            testUsedStyleList.add(styles.getStyle("Absatz-Standardschriftart"));
            style.hasSameName(style);

            List<XWPFStyle> usedStyleList = styles.getUsedStyleList(style);
            assertEquals(usedStyleList, testUsedStyleList);
        }
    }

    @Test
    void testAddStylesToDocument() throws IOException {
        try (XWPFDocument docOut = new XWPFDocument()) {
            XWPFStyles styles = docOut.createStyles();

            String strStyleId = "headline1";
            CTStyle ctStyle = CTStyle.Factory.newInstance();

            ctStyle.setStyleId(strStyleId);
            XWPFStyle s = new XWPFStyle(ctStyle);
            styles.addStyle(s);

            assertTrue(styles.styleExist(strStyleId));

            XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(docOut);

            styles = docIn.getStyles();
            assertTrue(styles.styleExist(strStyleId));
        }
    }

    @Test
    void testRemoveStyle() throws IOException {
        try (XWPFDocument sampleDoc = XWPFTestDataSamples.openSampleDocument("Styles.docx")) {
            XWPFStyles styles = sampleDoc.getStyles();
            assertEquals(12, styles.getStyles().size());
            // styles.getStyles() returns an unmodifiable list
            assertThrows(UnsupportedOperationException.class, () -> styles.getStyles().remove(0));

            XWPFStyle styleToRemove = styles.getStyle("Standard");
            assertTrue(styles.removeStyle(styles.getStyles().indexOf(styleToRemove)));
            assertEquals(11, styles.getStyles().size());

            XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(sampleDoc);
            assertEquals(11, docIn.getStyles().getStyles().size());
            assertNull(docIn.getStyles().getStyle("Standard"));
        }
    }

    /**
     * Bug #52449 - We should be able to write a file containing
     * both regular and glossary styles without error
     */
    @Test
    void test52449() throws Exception {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("52449.docx")) {
            XWPFStyles styles = doc.getStyles();
            assertNotNull(styles);

            XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc);
            styles = docIn.getStyles();
            assertNotNull(styles);
        }
    }


    /**
     * YK: tests below don't make much sense,
     * they exist only to copy xml beans to pi-ooxml-lite.jar
     */
    @Test
    void testLanguages() throws IOException {
        try (XWPFDocument docOut = new XWPFDocument()) {
            XWPFStyles styles = docOut.createStyles();
            styles.setEastAsia("Chinese");
            styles.setSpellingLanguage("English");

            CTFonts def = CTFonts.Factory.newInstance();
            styles.setDefaultFonts(def);

            assertEquals(1, styles.getDefaultRunStyle().getRPr().sizeOfRFontsArray());
        }
    }

    @Test
    void testType() {
        CTStyle ctStyle = CTStyle.Factory.newInstance();
        XWPFStyle style = new XWPFStyle(ctStyle);

        style.setType(STStyleType.PARAGRAPH);
        assertEquals(STStyleType.PARAGRAPH, style.getType());
    }

    @Test
    void testLatentStyles() {
        CTLatentStyles latentStyles = CTLatentStyles.Factory.newInstance();
        CTLsdException ex = latentStyles.addNewLsdException();
        ex.setName("ex1");
        XWPFLatentStyles ls = new XWPFLatentStyles(latentStyles);
        assertTrue(ls.isLatentStyle("ex1"));
        assertFalse(ls.isLatentStyle("notex1"));
    }

    @Test
    void testSetStyles_Bug57254() throws IOException {
        try (XWPFDocument docOut = new XWPFDocument()) {
            XWPFStyles styles = docOut.createStyles();

            CTStyles ctStyles = CTStyles.Factory.newInstance();
            String strStyleId = "headline1";
            CTStyle ctStyle = ctStyles.addNewStyle();

            ctStyle.setStyleId(strStyleId);
            styles.setStyles(ctStyles);

            assertTrue(styles.styleExist(strStyleId));

            XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(docOut);

            styles = docIn.getStyles();
            assertTrue(styles.styleExist(strStyleId));
        }
    }

    @Test
    void testEasyAccessToStyles() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("SampleDoc.docx")) {
            XWPFStyles styles = doc.getStyles();
            assertNotNull(styles);

            // Has 3 paragraphs on page one, a break, and 3 on page 2
            assertEquals(7, doc.getParagraphs().size());

            // Check the first three have no run styles, just default paragraph style
            for (int i = 0; i < 3; i++) {
                XWPFParagraph p = doc.getParagraphs().get(i);
                assertNull(p.getStyle());
                assertNull(p.getStyleID());
                assertEquals(1, p.getRuns().size());

                XWPFRun r = p.getRuns().get(0);
                assertNull(r.getColor());
                assertNull(r.getFontFamily());
                assertNull(r.getFontName());
                assertNull(r.getFontSizeAsDouble());
            }

            // On page two, has explicit styles, but on runs not on
            //  the paragraph itself
            for (int i = 4; i < 7; i++) {
                XWPFParagraph p = doc.getParagraphs().get(i);
                assertNull(p.getStyle());
                assertNull(p.getStyleID());
                assertEquals(1, p.getRuns().size());

                XWPFRun r = p.getRuns().get(0);
                assertEquals("Arial Black", r.getFontFamily());
                assertEquals("Arial Black", r.getFontName());
                assertEquals(16.0, r.getFontSizeAsDouble(), 0.01);
                assertEquals("548DD4", r.getColor());
            }

            // Check the document styles
            // Should have a style defined for each type
            assertEquals(4, styles.getNumberOfStyles());
            assertNotNull(styles.getStyle("Normal"));
            assertNotNull(styles.getStyle("DefaultParagraphFont"));
            assertNotNull(styles.getStyle("TableNormal"));
            assertNotNull(styles.getStyle("NoList"));

            // We can't do much yet with latent styles
            assertEquals(137, styles.getLatentStyles().getNumberOfStyles());

            // Check the default styles
            assertNotNull(styles.getDefaultRunStyle());
            assertNotNull(styles.getDefaultParagraphStyle());

            assertEquals(11.0, styles.getDefaultRunStyle().getFontSizeAsDouble(), 0.01);
            assertEquals(11.0, styles.getDefaultRunStyle().getFontSizeAsDouble(), 0.01);
            assertEquals(200, styles.getDefaultParagraphStyle().getSpacingAfter());
        }
    }

    // Bug 60329: style with missing StyleID throws NPE
    @Test
    void testMissingStyleId() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("60329.docx")) {
            XWPFStyles styles = doc.getStyles();
            // Styles exist in the test document in this order, EmptyCellLayoutStyle
            // is missing a StyleId
            assertNotNull(styles.getStyle("NoList"));
            assertNull(styles.getStyle("EmptyCellLayoutStyle"));
            assertNotNull(styles.getStyle("BalloonText"));

            // Bug 64600: styleExist throws NPE
            assertTrue(styles.styleExist("NoList"));
            assertFalse(styles.styleExist("EmptyCellLayoutStyle"));
            assertTrue(styles.styleExist("BalloonText"));
        }
    }

    @Test
    void testGetStyleByName() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("SampleDoc.docx")) {
            XWPFStyles styles = doc.getStyles();
            assertNotNull(styles);

            String styleName = "Normal Table";
            XWPFStyle style = styles.getStyleWithName(styleName);
            assertNotNull(style, "Expected to find style \"" + styleName + "\"");
            assertEquals(styleName, style.getName());
        }
    }


    private static XWPFStyle addStyle(XWPFStyles styles, String id, String basedOn, String link, String next) {
        CTStyle ctStyle = CTStyle.Factory.newInstance();
        ctStyle.setStyleId(id);
        if (basedOn != null) {
            ctStyle.addNewBasedOn().setVal(basedOn);
        }
        if (link != null) {
            ctStyle.addNewLink().setVal(link);
        }
        if (next != null) {
            ctStyle.addNewNext().setVal(next);
        }
        XWPFStyle style = new XWPFStyle(ctStyle, styles);
        styles.addStyle(style);
        return style;
    }

    private static List<String> ids(List<XWPFStyle> styles) {
        List<String> ids = new ArrayList<>();
        for (XWPFStyle style : styles) {
            ids.add(style.getStyleId());
        }
        return ids;
    }

    @Test
    void testGetUsedStyleListOrder() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFStyles styles = doc.createStyles();
            // the style a style is based on and the ones that one refers to, then its linked
            // style and the ones of that, then its next style
            addStyle(styles, "a", "b", "c", "d");
            addStyle(styles, "b", "e", "d", "a");
            addStyle(styles, "c", "c", "f", "missing");
            addStyle(styles, "d", null, null, "g");
            addStyle(styles, "e", "a", null, null);
            addStyle(styles, "f", null, "b", null);
            addStyle(styles, "g", null, null, null);
            addStyle(styles, "unused", "a", "b", "c");
            // a second style with an id is not the one that is found
            addStyle(styles, "g", "unused", null, null);

            assertEquals(Arrays.asList("a", "b", "e", "d", "g", "c", "f"),
                    ids(styles.getUsedStyleList(styles.getStyle("a"))));
            assertEquals(Arrays.asList("d", "g"), ids(styles.getUsedStyleList(styles.getStyle("d"))));
            assertEquals(Arrays.asList("c", "f", "b", "e", "a", "d", "g"),
                    ids(styles.getUsedStyleList(styles.getStyle("c"))));

            // a style that is not one of the styles, and one without an id
            XWPFStyle other = new XWPFStyle(CTStyle.Factory.newInstance(), styles);
            assertEquals(Collections.singletonList(other), styles.getUsedStyleList(other));
            other.getCTStyle().addNewBasedOn().setVal("d");
            List<XWPFStyle> used = styles.getUsedStyleList(other);
            assertSame(other, used.get(0));
            assertEquals(Arrays.asList(null, "d", "g"), ids(used));
        }
    }

    @Test
    @Timeout(60)
    void testGetUsedStyleListWithManyStyles() throws IOException {
        int count = 50_000;
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFStyles styles = doc.createStyles();
            CTStyles ctStyles = CTStyles.Factory.newInstance();
            for (int i = 0; i < count; i++) {
                CTStyle ctStyle = ctStyles.addNewStyle();
                ctStyle.setStyleId("s" + i);
                // each based on the one before it, with the first as next style
                if (i > 0) {
                    ctStyle.addNewBasedOn().setVal("s" + (i - 1));
                }
                ctStyle.addNewNext().setVal("s0");
            }
            styles.setStyles(ctStyles);

            List<XWPFStyle> used = styles.getUsedStyleList(styles.getStyle("s" + (count - 1)));
            assertEquals(count, used.size());
            for (int i = 0; i < count; i++) {
                assertEquals("s" + (count - 1 - i), used.get(i).getStyleId());
            }
            for (int i = 0; i < count; i++) {
                assertSame(styles.getStyles().get(i), styles.getStyle("s" + i));
            }
        }
    }

    @Test
    void testGetStyleAfterChanges() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFStyles styles = doc.createStyles();
            XWPFStyle first = addStyle(styles, "first", null, null, null);
            XWPFStyle second = addStyle(styles, "second", null, null, null);
            assertSame(first, styles.getStyle("first"));
            assertSame(second, styles.getStyle("second"));
            assertNull(styles.getStyle("third"));
            assertNull(styles.getStyle(null));
            assertFalse(styles.styleExist("third"));

            // a style added after a lookup
            XWPFStyle third = addStyle(styles, "third", null, null, null);
            assertSame(third, styles.getStyle("third"));

            // an id set after a lookup
            second.setStyleId("renamed");
            assertSame(second, styles.getStyle("renamed"));
            assertNull(styles.getStyle("second"));

            // the first of two styles with an id
            XWPFStyle fourth = addStyle(styles, "renamed", null, null, null);
            assertSame(second, styles.getStyle("renamed"));

            // a removed style
            assertTrue(styles.removeStyle(styles.getStyles().indexOf(second)));
            assertSame(fourth, styles.getStyle("renamed"));
            assertTrue(styles.removeStyle(styles.getStyles().indexOf(fourth)));
            assertNull(styles.getStyle("renamed"));
            assertSame(first, styles.getStyle("first"));
            assertSame(third, styles.getStyle("third"));
        }
    }
}
