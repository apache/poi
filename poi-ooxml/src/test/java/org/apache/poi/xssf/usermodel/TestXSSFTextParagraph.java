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
package org.apache.poi.xssf.usermodel;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.io.IOException;
import java.util.List;

import org.apache.poi.xddf.usermodel.text.XDDFTextRun;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextAutonumberScheme;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSRgbColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextAutonumberBullet;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextAutonumberScheme;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;

class TestXSSFTextParagraph {
    @Test
    void testXSSFTextParagraph() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFDrawing drawing = sheet.createDrawingPatriarch();

            XSSFTextBox shape = drawing.createTextbox(new XSSFClientAnchor(0, 0, 0, 0, 2, 2, 3, 4));
            XSSFRichTextString rt = new XSSFRichTextString("Test String");

            XSSFFont font = wb.createFont();
            final Color color = new Color(0, 255, 255);
            font.setColor(new XSSFColor(color, wb.getStylesSource().getIndexedColors()));
            font.setFontName("Arial");
            rt.applyFont(font);

            shape.setText(rt);

            List<XSSFTextParagraph> paras = shape.getTextParagraphs();
            assertEquals(1, paras.size());

            XSSFTextParagraph text = paras.get(0);
            assertEquals("Test String", text.getText());

            assertFalse(text.isBullet());
            assertNotNull(text.getXmlObject());
            assertEquals(shape, text.getParentShape());
            assertNotNull(text.iterator());
            assertNotNull(text.addLineBreak());

            assertNotNull(text.getTextRuns());
            assertEquals(2, text.getTextRuns().size());
            text.addNewTextRun();
            assertEquals(3, text.getTextRuns().size());

            assertEquals(TextAlign.LEFT, text.getTextAlign());
            text.setTextAlign(null);
            assertEquals(TextAlign.LEFT, text.getTextAlign());
            text.setTextAlign(TextAlign.CENTER);
            assertEquals(TextAlign.CENTER, text.getTextAlign());
            text.setTextAlign(TextAlign.RIGHT);
            assertEquals(TextAlign.RIGHT, text.getTextAlign());
            text.setTextAlign(null);
            assertEquals(TextAlign.LEFT, text.getTextAlign());

            text.setTextFontAlign(TextFontAlign.BASELINE);
            assertEquals(TextFontAlign.BASELINE, text.getTextFontAlign());
            text.setTextFontAlign(TextFontAlign.BOTTOM);
            assertEquals(TextFontAlign.BOTTOM, text.getTextFontAlign());
            text.setTextFontAlign(null);
            assertEquals(TextFontAlign.BASELINE, text.getTextFontAlign());
            text.setTextFontAlign(null);
            assertEquals(TextFontAlign.BASELINE, text.getTextFontAlign());

            assertNull(text.getBulletFont());
            text.setBulletFont("Arial");
            assertEquals("Arial", text.getBulletFont());

            assertNull(text.getBulletCharacter());
            text.setBulletCharacter(".");
            assertEquals(".", text.getBulletCharacter());

            assertNull(text.getBulletFontColor());
            text.setBulletFontColor(color);
            assertEquals(color, text.getBulletFontColor());

            final Color color2 = new Color(255, 127, 0, 42);
            text.setBulletFontColor(color2);
            assertEquals(color2, text.getBulletFontColor());

            // the color is stored as 3-byte RGB with an alpha transform
            CTSRgbColor bulletColor = text.getXmlObject().getPPr().getBuClr().getSrgbClr();
            assertArrayEquals(new byte[]{(byte) 255, 127, 0}, bulletColor.getVal());
            assertEquals(16471, bulletColor.getAlphaArray(0).getVal());

            // legacy 4-byte ARGB values are still supported
            bulletColor.setVal(new byte[]{42, (byte) 255, 127, 0});
            assertEquals(color2, text.getBulletFontColor());
            assertArrayEquals(new byte[]{42, (byte) 255, 127, 0}, text.getBulletFontColorAsBytes());

            text.setBulletFontColor(new byte[]{1, 2, 3});
            assertArrayEquals(new byte[]{1, 2, 3}, text.getBulletFontColorAsBytes());

            text.setBulletFontColor((Color) null);
            assertNull(text.getBulletFontColor());
            assertNull(text.getBulletFontColorAsBytes());

            assertEquals(100.0, text.getBulletFontSize(), 0.01);
            text.setBulletFontSize(1.0);
            assertEquals(1.0, text.getBulletFontSize(), 0.01);
            text.setBulletFontSize(1.0);
            assertEquals(1.0, text.getBulletFontSize(), 0.01);
            text.setBulletFontSize(-9.0);
            assertEquals(-9.0, text.getBulletFontSize(), 0.01);
            text.setBulletFontSize(-9.0);
            assertEquals(-9.0, text.getBulletFontSize(), 0.01);
            text.setBulletFontSize(1.0);
            assertEquals(1.0, text.getBulletFontSize(), 0.01);
            text.setBulletFontSize(-9.0);
            assertEquals(-9.0, text.getBulletFontSize(), 0.01);

            assertEquals(0.0, text.getIndent(), 0.01);
            text.setIndent(2.0);
            assertEquals(2.0, text.getIndent(), 0.01);
            text.setIndent(-1.0);
            assertEquals(0.0, text.getIndent(), 0.01);
            text.setIndent(-1.0);
            assertEquals(0.0, text.getIndent(), 0.01);

            assertNull(text.getLeftMargin());
            text.setLeftMargin(3.0);
            assertEquals(3.0, text.getLeftMargin(), 0.01);
            text.setLeftMargin(-1.0);
            assertNull(text.getLeftMargin());
            text.setLeftMargin(-1.0);
            assertNull(text.getLeftMargin());

            assertNull(text.getRightMargin());
            text.setRightMargin(4.5);
            assertEquals(4.5, text.getRightMargin(), 0.01);
            text.setRightMargin(-1.0);
            assertNull(text.getRightMargin());
            text.setRightMargin(-1.0);
            assertNull(text.getRightMargin());

            assertNull(text.getDefaultTabSize());

            assertEquals(0.0, text.getTabStop(0), 0.01);
            text.addTabStop(3.14);
            assertEquals(3.14, text.getTabStop(0), 0.01);

            assertNull(text.getLineSpacing());
            text.setLineSpacing(3.15);
            assertEquals(3.15, text.getLineSpacing(), 0.01);
            text.setLineSpacing(-2.13);
            assertEquals(-2.13, text.getLineSpacing(), 0.01);

            assertEquals(0.0, text.getSpaceBefore(), 0.01);
            text.setSpaceBefore(3.17);
            assertEquals(3.17, text.getSpaceBefore(), 0.01);
            text.setSpaceBefore(-4.7);
            assertEquals(-4.7, text.getSpaceBefore(), 0.01);

            assertEquals(0.0, text.getSpaceAfter(), 0.01);
            text.setSpaceAfter(6.17);
            assertEquals(6.17, text.getSpaceAfter(), 0.01);
            text.setSpaceAfter(-8.17);
            assertEquals(-8.17, text.getSpaceAfter(), 0.01);

            assertEquals(0, text.getLevel());
            text.setLevel(1);
            assertEquals(1, text.getLevel());
            text.setLevel(4);
            assertEquals(4, text.getLevel());

            assertTrue(text.isBullet());
            assertFalse(text.isBulletAutoNumber());
            text.setBullet(false);
            text.setBullet(false);
            assertFalse(text.isBullet());
            assertFalse(text.isBulletAutoNumber());
            text.setBullet(true);
            assertTrue(text.isBullet());
            assertFalse(text.isBulletAutoNumber());
            assertEquals(0, text.getBulletAutoNumberStart());
            assertEquals(ListAutoNumber.ARABIC_PLAIN, text.getBulletAutoNumberScheme());

            text.setBullet(false);
            assertFalse(text.isBullet());
            text.setBullet(ListAutoNumber.CIRCLE_NUM_DB_PLAIN);
            assertTrue(text.isBullet());
            assertTrue(text.isBulletAutoNumber());
            assertEquals(0, text.getBulletAutoNumberStart());
            assertEquals(ListAutoNumber.CIRCLE_NUM_DB_PLAIN, text.getBulletAutoNumberScheme());
            text.setBullet(false);
            assertFalse(text.isBullet());
            assertFalse(text.isBulletAutoNumber());
            text.setBullet(ListAutoNumber.CIRCLE_NUM_WD_BLACK_PLAIN, 10);
            assertTrue(text.isBullet());
            assertTrue(text.isBulletAutoNumber());
            assertEquals(10, text.getBulletAutoNumberStart());
            assertEquals(ListAutoNumber.CIRCLE_NUM_WD_BLACK_PLAIN, text.getBulletAutoNumberScheme());


            assertNotNull(text.toString());

            XSSFTextParagraph internal = new XSSFTextParagraph(text.getXmlObject(), shape.getCTShape());
            assertNotNull(internal.getParentShape());
            assertSame(shape.getCTShape(), internal.getParentShape().getCTShape());
        }
    }

    @Test
    void testXSSFTextParagraph2() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFDrawing drawing = sheet.createDrawingPatriarch();

            XSSFTextBox shape = drawing.createTextbox(new XSSFClientAnchor(0, 0, 0, 0, 2, 2, 3, 4));
            XSSFTextRun run = shape.getTextParagraphs().get(0).getTextRuns().get(0);
            Color color = new Color(0, 255, 255);
            run.setFont("Arial");
            run.setFontColor(color);
            run.setText("Test String");

            List<XSSFTextParagraph> paras = shape.getTextParagraphs();
            assertEquals(1, paras.size());

            XSSFTextParagraph text = paras.get(0);
            assertEquals("Test String", text.getText());

            List<XSSFTextRun> runs = text.getTextRuns();
            assertEquals(1, runs.size());
            XSSFTextRun run2 = runs.get(0);
            assertEquals(run.getText(), run2.getText());
            assertEquals(run.getFontFamily(), run2.getFontFamily());
            assertEquals(run.getFontColor(), run2.getFontColor());
        }
    }

    @Test
    public void testBulletAutoNumberSchemeOutOfBounds() throws IOException{
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFDrawing drawing = sheet.createDrawingPatriarch();
            XSSFTextBox shape = drawing.createTextbox(new XSSFClientAnchor(0, 0, 0, 0, 0, 0, 1, 1));

            // Ensure the paragraph is created correctly
            XSSFTextParagraph para = shape.addNewTextParagraph();

            // 1. Obtain or create the underlying XML structure
            CTTextParagraph ctPara = para.getXmlObject();
            CTTextParagraphProperties pr = ctPara.isSetPPr() ? ctPara.getPPr() : ctPara.addNewPPr();

            // 2. Force a level to avoid ParagraphPropertyFetcher errors
            pr.setLvl(0);

            // 3. Set an out-of-range autonumber type (e.g. 24)
            CTTextAutonumberBullet bullet = pr.isSetBuAutoNum() ? pr.getBuAutoNum() : pr.addNewBuAutoNum();
            bullet.setType(STTextAutonumberScheme.Enum.forInt(24));

            // 4. Execute the test
            // If you haven't applied the fix, this line will throw AIOOBE
            // If the fix is applied, this should return ARABIC_PLAIN
            ListAutoNumber result = para.getBulletAutoNumberScheme();

            assertNotNull(result, "Result should not be null");
            assertEquals(ListAutoNumber.ARABIC_PLAIN, result, "Should fallback to ARABIC_PLAIN for unknown index");
        }
    }
}
