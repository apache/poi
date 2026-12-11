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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;

import org.apache.poi.POIDataSamples;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties;

class TestXDDFTextParagraph {

    private interface ParagraphTest {
        void run(XDDFTextParagraph paragraph, CTTextParagraphProperties pPr);
    }

    private static void onNewParagraph(ParagraphTest test) throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFTextShape shape = ppt.createSlide().createAutoShape();
            XSLFTextParagraph paragraph = shape.addNewTextParagraph();
            test.run(paragraph, paragraph.getXmlObject().getPPr());
        }
    }

    @Test
    void testRawIndentLevel() throws IOException {
        onNewParagraph((p, pPr) -> {
            // raw level 0 is a valid level and is not treated as unset
            p.setIndentLevel(0);
            assertEquals(0, p.getIndentLevel());
            assertEquals(1, p.getIndentationLevel());
            assertEquals(0, pPr.getLvl());

            p.setIndentLevel(2);
            assertEquals(2, p.getIndentLevel());
            assertEquals(3, p.getIndentationLevel());
            assertEquals(2, pPr.getLvl());

            p.setIndentLevel(8);
            assertEquals(8, p.getIndentLevel());
            assertEquals(8, pPr.getLvl());

            assertThrows(IllegalArgumentException.class, () -> p.setIndentLevel(-1));
            assertThrows(IllegalArgumentException.class, () -> p.setIndentLevel(9));

            // the 1-based XDDF level is unset with null
            p.setIndentationLevel(null);
            assertEquals(0, p.getIndentLevel());
            assertEquals(0, p.getIndentationLevel());
        });
    }

    @Test
    void testMarginUnsetVsZero() {
        XDDFTextBody body = new XDDFTextBody(null, CTTextBody.Factory.newInstance());
        XDDFTextParagraph p = new XDDFTextParagraph(CTTextParagraph.Factory.newInstance(), body);

        // an unset margin is distinguishable from an explicit zero margin
        assertNull(p.getMarginLeft());
        assertNull(p.getMarginRight());

        p.setMarginLeft(0.0);
        assertEquals(0.0, p.getMarginLeft(), 0);
        p.setMarginRight(0.0);
        assertEquals(0.0, p.getMarginRight(), 0);

        p.setMarginLeft(12.5);
        assertEquals(12.5, p.getMarginLeft(), 0);

        p.setMarginLeft(null);
        assertNull(p.getMarginLeft());
        p.setMarginRight(null);
        assertNull(p.getMarginRight());
    }

    @Test
    void testExplicitSpaceBeforeAndAfter() throws IOException {
        onNewParagraph((p, pPr) -> {
            p.setSpaceBeforePoints(12.5);
            assertEquals(1250, pPr.getSpcBef().getSpcPts().getVal());
            assertEquals(12.5, p.getSpaceBeforePoints(), 0);

            p.setSpaceBeforePercent(150.0);
            assertEquals(150_000, pPr.getSpcBef().getSpcPct().getVal());
            assertNull(p.getSpaceBeforePoints());

            p.setSpaceAfterPoints(3.0);
            assertEquals(300, pPr.getSpcAft().getSpcPts().getVal());
            assertEquals(3.0, p.getSpaceAfterPoints(), 0);

            p.setSpaceAfterPercent(75.0);
            assertEquals(75_000, pPr.getSpcAft().getSpcPct().getVal());
            assertNull(p.getSpaceAfterPoints());

            p.setSpaceBeforePoints(null);
            p.setSpaceAfterPercent(null);
            assertNull(pPr.getSpcBef());
            assertNull(pPr.getSpcAft());
        });
    }

    @Test
    void testExplicitLineSpacing() throws IOException {
        onNewParagraph((p, pPr) -> {
            p.setLineSpacingPoints(24.0);
            assertEquals(2400, pPr.getLnSpc().getSpcPts().getVal());

            p.setLineSpacingPercent(120.0);
            assertEquals(120_000, pPr.getLnSpc().getSpcPct().getVal());

            p.setLineSpacingPoints(null);
            assertNull(pPr.getLnSpc());
        });
    }

    @Test
    void testLineSpacingPercentWithAutoFitReduction() throws IOException {
        onNewParagraph((p, pPr) -> {
            XDDFBodyProperties bodyProps = p.getParentBody().getBodyProperties();
            bodyProps.setAutoFit(new XDDFNormalAutoFit());
            ((XDDFNormalAutoFit) bodyProps.getAutoFit()).setLineSpaceReduction(20_000);

            p.setLineSpacingPercent(120.0);
            // the reduction is applied exactly once: 120% * (1 - 20000/100000)
            assertEquals(96.0, p.getLineSpacing(), 0);
        });
    }

    @Test
    void testFontAccessWithoutBodyProperties() {
        XDDFTextBody body = new XDDFTextBody(null, CTTextBody.Factory.newInstance());
        XDDFTextParagraph p = new XDDFTextParagraph(CTTextParagraph.Factory.newInstance(), body);
        XDDFTextRun run = p.appendRegularRun("x");

        // the text body has no bodyPr element - the default autofit values are used
        assertEquals(11.0, run.getFontSize(), 0);

        p.setLineSpacingPercent(120.0);
        assertEquals(120.0, p.getLineSpacing(), 0);
    }

    @Test
    void testCharacterSpacingNullWhenUnset() {
        XDDFTextBody body = new XDDFTextBody(null, CTTextBody.Factory.newInstance());
        XDDFTextParagraph p = new XDDFTextParagraph(CTTextParagraph.Factory.newInstance(), body);
        XDDFTextRun run = p.appendRegularRun("x");

        // follows the null-when-unset convention of the other optional run properties
        assertNull(run.getCharacterSpacing());
        run.setCharacterSpacing(3.0);
        assertEquals(3.0, run.getCharacterSpacing(), 0);
        run.setCharacterSpacing(null);
        assertNull(run.getCharacterSpacing());
    }

    @Test
    void testSetTextWithoutRunProperties() {
        XDDFTextBody body = new XDDFTextBody(null, CTTextBody.Factory.newInstance());
        CTTextParagraph ctParagraph = CTTextParagraph.Factory.newInstance();
        ctParagraph.addNewR().setT("hi");
        XDDFTextParagraph p = new XDDFTextParagraph(ctParagraph, body);

        // the last run has no rPr and the paragraph has no default run properties
        p.setText("bye");

        assertEquals("bye", p.getText());
    }

    @Test
    void testWrappingDoesNotModifyParagraph() throws IOException {
        // bug: the constructor created defRPr and endParaRPr while wrapping existing paragraphs
        POIDataSamples pds = POIDataSamples.getSlideShowInstance();
        try (InputStream is = pds.openResourceAsStream("bug63290.pptx");
             XMLSlideShow ppt = new XMLSlideShow(is)) {
            int wrapped = 0;
            for (XSLFShape shape : ppt.getSlides().get(0).getShapes()) {
                if (!(shape instanceof XSLFTextShape textShape)) {
                    continue;
                }
                XDDFTextBody body = textShape.getTextBody();
                for (XDDFTextParagraph paragraph : body.getParagraphs()) {
                    CTTextParagraph ctParagraph = paragraph.getXmlObject();
                    String before = ctParagraph.xmlText();
                    new XDDFTextParagraph(ctParagraph, body);
                    assertEquals(before, ctParagraph.xmlText());
                    wrapped++;
                }
            }
            assertTrue(wrapped > 0);
        }
    }

    @Test
    void testSetBulletStyleWithCurrentObject() throws IOException {
        onNewParagraph((p, pPr) -> {
            XDDFParagraphBulletProperties bullet = p.getOrCreateBulletProperties();
            bullet.setBulletStyle(new XDDFBulletStyleCharacter("\u2022"));
            // resetting with the currently attached object must not throw
            bullet.setBulletStyle(bullet.getBulletStyle());
            assertEquals("\u2022", ((XDDFBulletStyleCharacter) bullet.getBulletStyle()).getCharacter());
        });
    }

    @Test
    void testBulletFontColor() throws IOException {
        onNewParagraph((p, pPr) -> {
            p.setBulletFontColor(new Color(255, 127, 0, 42));
            assertArrayEquals(new byte[]{(byte) 255, 127, 0}, pPr.getBuClr().getSrgbClr().getVal());
            assertEquals(16471, pPr.getBuClr().getSrgbClr().getAlphaArray(0).getVal());

            // an opaque color has no alpha transform
            p.setBulletFontColor(Color.RED);
            assertArrayEquals(new byte[]{(byte) 255, 0, 0}, pPr.getBuClr().getSrgbClr().getVal());
            assertEquals(0, pPr.getBuClr().getSrgbClr().sizeOfAlphaArray());

            p.setBulletFontColor(null);
            assertNull(pPr.getBuClr());
        });
    }
}
