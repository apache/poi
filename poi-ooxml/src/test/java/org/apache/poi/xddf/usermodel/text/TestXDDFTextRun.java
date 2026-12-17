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
package org.apache.poi.xddf.usermodel.text;

import static org.apache.poi.POITestCase.assertContains;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.apache.poi.POIDataSamples;
import org.apache.poi.common.usermodel.fonts.FontGroup;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFTextParagraph;
import org.apache.poi.xssf.usermodel.XSSFTextRun;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFTextBox;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSRgbColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;

class TestXDDFTextRun {

    @Test
    void testTextRunPropertiesInSlide() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFTextShape sh = slide.createAutoShape();
            sh.addNewTextParagraph();

            XDDFTextBody body = sh.getTextBody();
            body.initialize();
            XDDFTextParagraph para = body.getParagraph(0);
            XDDFTextRun r = para.appendRegularRun("text");
            assertEquals(LocaleUtil.getUserLocale().toLanguageTag(), r.getLanguage().toLanguageTag());

            assertEquals(0., r.getCharacterSpacing(), 0);
            r.setCharacterSpacing(3.0);
            assertEquals(3., r.getCharacterSpacing(), 0);
            r.setCharacterSpacing(-3.0);
            assertEquals(-3., r.getCharacterSpacing(), 0);
            r.setCharacterSpacing(0.0);
            assertEquals(0., r.getCharacterSpacing(), 0);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> r.setCharacterSpacing(4001.0));
            assertContains(ex.getMessage(), "4001.0");
            assertEquals(0., r.getCharacterSpacing(), 0);

            ex = assertThrows(IllegalArgumentException.class,
                () -> r.setCharacterKerning(-1.0));
            assertContains(ex.getMessage(), "-1.0");

            // the run is a XSLFTextRun, so the default size comes from the slide master style
            assertEquals(18.0, r.getFontSize(), 0);
            r.setFontSize(13.0);
            assertEquals(13.0, r.getFontSize(), 0);

            assertFalse(r.isSuperscript());
            r.setSuperscript(0.8);
            assertTrue(r.isSuperscript());
            r.setSuperscript(null);
            assertFalse(r.isSuperscript());

            assertFalse(r.isSubscript());
            r.setSubscript(0.7);
            assertTrue(r.isSubscript());
            r.setSubscript(null);
            assertFalse(r.isSubscript());

            r.setBaseline(0.9);
            assertTrue(r.isSuperscript());
            r.setBaseline(-0.6);
            assertTrue(r.isSubscript());
        }
    }

    @Test
    void testTextRunPropertiesInSheet() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFDrawing drawing = sheet.createDrawingPatriarch();

            XSSFTextBox shape = drawing.createTextbox(new XSSFClientAnchor(0, 0, 0, 0, 2, 2, 3, 4));

            shape.addNewTextParagraph().addNewTextRun().setText("Line 1");

            XDDFTextBody body = shape.getTextBody();
            XDDFTextParagraph para = body.getParagraph(1);
            List<? extends XDDFTextRun> runs = para.getTextRuns();
            assertEquals(1, runs.size());

            XDDFTextRun run = runs.get(0);
            assertEquals("Line 1", run.getText());

            assertFalse(run.isStrikethrough());
            run.setStrikethrough(StrikeType.SINGLE_STRIKE);
            assertTrue(run.isStrikethrough());
            run.setStrikethrough(StrikeType.NO_STRIKE);
            assertFalse(run.isStrikethrough());

            assertFalse(run.isCapitals());
            run.setCapitals(CapitalsType.SMALL);
            assertTrue(run.isCapitals());
            run.setCapitals(CapitalsType.NONE);
            assertFalse(run.isCapitals());

            assertFalse(run.isBold());
            run.setBold(true);
            assertTrue(run.isBold());
            run.setBold(false);
            assertFalse(run.isBold());

            assertFalse(run.isItalic());
            run.setItalic(true);
            assertTrue(run.isItalic());
            run.setItalic(false);
            assertFalse(run.isItalic());

            assertFalse(run.isUnderline());
            run.setUnderline(UnderlineType.WAVY_DOUBLE);
            assertTrue(run.isUnderline());
            run.setUnderline(UnderlineType.NONE);
            assertFalse(run.isUnderline());

            assertNotNull(run.getText());
        }
    }

    @Test
    void testFontFamily() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFTextBox shape = wb.createSheet().createDrawingPatriarch()
                .createTextbox(new XSSFClientAnchor());
            XSSFTextRun run = shape.getTextParagraphs().get(0).addRegularRun("text");

            // the no-arg getters detect the font group from the first character
            run.setFont("Arial");
            assertEquals("Arial", run.getFontFamily());
            assertEquals("Arial", run.getFontFamily(FontGroup.LATIN));

            // a typeface change preserves the charset and pitch of the existing font
            run.getOrCreateFont(FontGroup.LATIN).setCharset((byte) 1);
            run.getOrCreateFont(FontGroup.LATIN).setPitchFamily((byte) 0x22);
            run.setFont("Times");
            assertEquals("Times", run.getFontFamily(FontGroup.LATIN));
            assertEquals(Byte.valueOf((byte) 1), run.getOrCreateFont(FontGroup.LATIN).getCharset());
            assertEquals(Byte.valueOf((byte) 0x22), run.getOrCreateFont(FontGroup.LATIN).getPitchFamily());
            assertEquals((byte) 0x22, run.getPitchAndFamily());

            // setFont(null) unsets all font groups
            for (FontGroup group : FontGroup.values()) {
                run.setFontFamily("Arial", group);
            }
            run.setFont(null);
            CTTextCharacterProperties rPr = ((CTRegularTextRun) run.getXmlObject()).getRPr();
            assertFalse(rPr.isSetLatin());
            assertFalse(rPr.isSetEa());
            assertFalse(rPr.isSetCs());
            assertFalse(rPr.isSetSym());
            assertEquals(XSSFFont.DEFAULT_FONT_NAME, run.getFontFamily());
        }
    }

    @Test
    void testFontFamilyDetectsGroup() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFTextBox shape = wb.createSheet().createDrawingPatriarch()
                .createTextbox(new XSSFClientAnchor());
            XSSFTextRun run = shape.getTextParagraphs().get(0).addRegularRun("\u6f22\u5b57");

            run.setFontFamily("MS Gothic");
            assertEquals("MS Gothic", run.getFontFamily());
            assertEquals("MS Gothic", run.getFontFamily(FontGroup.EAST_ASIAN));
            assertNull(run.getFontFamily(FontGroup.LATIN));

            // unsetting without a group removes the detected group only
            run.setFontFamily(null);
            assertNull(run.getFontFamily(FontGroup.EAST_ASIAN));
        }
    }

    @Test
    void testFontFamilyInheritsDefaultRunProperties() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFTextBox shape = wb.createSheet().createDrawingPatriarch()
                .createTextbox(new XSSFClientAnchor());
            XSSFTextParagraph paragraph = shape.getTextParagraphs().get(0);
            XSSFTextRun run = paragraph.addRegularRun("text");

            XDDFRunProperties defaults = new XDDFRunProperties();
            defaults.setFont(FontGroup.LATIN, "Arial");
            paragraph.setDefaultRunProperties(defaults);

            assertEquals("Arial", run.getFontFamily(FontGroup.LATIN));

            // a run specific font takes precedence and can be removed again
            run.setFontFamily("Times", FontGroup.LATIN);
            assertEquals("Times", run.getFontFamily(FontGroup.LATIN));
            run.setFontFamily(null, FontGroup.LATIN);
            assertEquals("Arial", run.getFontFamily(FontGroup.LATIN));
        }
    }

    @Test
    void testDefaultRunProperties() throws IOException {
        // bug #63290
        POIDataSamples pds = POIDataSamples.getSlideShowInstance();
        try (InputStream is = pds.openResourceAsStream("bug63290.pptx");
             XMLSlideShow ppt = new XMLSlideShow(is)) {
            XSLFSlide slide = ppt.getSlides().get(0);
            for (XSLFShape shape : slide.getShapes()) {
                if (shape instanceof  XSLFTextShape) {
                    XSLFTextShape text = (XSLFTextShape) shape;
                    XDDFTextParagraph paragraph = text.getTextBody().getParagraph(0);
                    XDDFTextRun defaultRun = paragraph.getTextRuns().get(0);
                    assertEquals("DefaultRunProperties", defaultRun.getText().trim());
                    XDDFTextRun explicitRun = paragraph.getTextRuns().get(1);
                    assertEquals("ExplicitRunProperties", explicitRun.getText().trim());
                    assertEquals(defaultRun.getDirty(), explicitRun.getDirty());
                    assertEquals(defaultRun.getFontSize(), explicitRun.getFontSize());
                    assertEquals(defaultRun.getLanguage(), explicitRun.getLanguage());
                    assertEquals(defaultRun.getSpellError(), explicitRun.getSpellError());
                    assertNotEquals(defaultRun.getFontColoring(), explicitRun.getFontColoring());
                }
            }
        }
    }

    @Test
    void testSetFontColoringPreservesAlpha() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFTextShape sh = slide.createAutoShape();
            sh.addNewTextParagraph();

            XDDFTextBody body = sh.getTextBody();
            body.initialize();
            XDDFTextRun run = body.getParagraph(0).appendRegularRun("text");

            // an opaque color has no alpha transform
            run.setFontColoring(new Color(1f, 1f, 0f));
            CTSRgbColor rgb = getSolidFillColor(run);
            assertArrayEquals(new byte[]{(byte) 255, (byte) 255, 0}, rgb.getVal());
            assertEquals(0, rgb.sizeOfAlphaArray());

            // the opacity of the color is preserved as an alpha transform
            run.setFontColoring(new Color(1f, 1f, 0f, 0.6f));
            rgb = getSolidFillColor(run);
            assertArrayEquals(new byte[]{(byte) 255, (byte) 255, 0}, rgb.getVal());
            assertEquals(60000, rgb.getAlphaArray(0).getVal());

            // a fully transparent color is kept
            run.setFontColoring(new Color(1f, 1f, 0f, 0f));
            rgb = getSolidFillColor(run);
            assertEquals(0, rgb.getAlphaArray(0).getVal());

            // setting an opaque color again removes the alpha transform
            run.setFontColoring(new Color(1f, 1f, 0f));
            assertEquals(0, getSolidFillColor(run).sizeOfAlphaArray());
        }
    }

    @Test
    void testFontSizeAutoFitScale() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFTextBox shape = wb.createSheet().createDrawingPatriarch()
                .createTextbox(new XSSFClientAnchor());
            XSSFTextParagraph p = shape.getTextParagraphs().get(0);
            XSSFTextRun r = p.addRegularRun("x");
            r.setFontSize(11.0);

            XDDFBodyProperties props = XDDFBodyProperties.of(shape.getCTShape().getTxBody().getBodyPr());
            props.setAutoFit(new XDDFNormalAutoFit());
            // XmlBeans copies the element when it is attached, so operate on the stored instance
            XDDFNormalAutoFit fit = (XDDFNormalAutoFit) props.getAutoFit();

            assertEquals(11.0, r.getFontSize(), 0);
            fit.setFontScale(50_000);
            assertEquals(5.5, r.getFontSize(), 0);
            // the line space reduction influences the line spacing, not the font size
            fit.setLineSpaceReduction(50_000);
            assertEquals(5.5, r.getFontSize(), 0);
            fit.setFontScale(200_000);
            assertEquals(22.0, r.getFontSize(), 0);
        }
    }

    @Test
    void testFontSizeRange() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFTextBox shape = wb.createSheet().createDrawingPatriarch()
                .createTextbox(new XSSFClientAnchor());
            XSSFTextRun r = shape.getTextParagraphs().get(0).addRegularRun("x");

            r.setFontSize(1.0);
            assertEquals(1.0, r.getFontSize(), 0);
            r.setFontSize(400.0);
            assertEquals(400.0, r.getFontSize(), 0);
            assertThrows(IllegalArgumentException.class, () -> r.setFontSize(0.9));
            assertThrows(IllegalArgumentException.class, () -> r.setFontSize(400.1));

            // -1 unsets the font size
            r.setFontSize(-1.0);
            assertEquals((double) XDDFFont.DEFAULT_FONT_SIZE, r.getFontSize(), 0);
        }
    }

    private static CTSRgbColor getSolidFillColor(XDDFTextRun run) {
        return ((CTRegularTextRun) run.getXmlObject()).getRPr().getSolidFill().getSrgbClr();
    }
}
