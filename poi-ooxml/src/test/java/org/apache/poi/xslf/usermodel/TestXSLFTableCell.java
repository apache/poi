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
package org.apache.poi.xslf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

import org.apache.poi.sl.draw.DrawPaint;
import org.apache.poi.sl.usermodel.PaintStyle;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableProperties;

class TestXSLFTableCell
{

    @Test
    void testCorrectlyReadsTextRunStylingForCellsWithNoTheme() throws IOException {
        XMLSlideShow  ppt = XSLFTestDataSamples.openSampleDocument("table-with-no-theme.pptx");

        XSLFSlide slide = ppt.getSlides().get(0);
        List<XSLFShape> shapes = slide.getShapes();
        assertEquals(1, shapes.size());
        assertInstanceOf(XSLFTable.class, shapes.get(0));
        XSLFTable tbl = (XSLFTable)shapes.get(0);
        assertEquals(1, tbl.getNumberOfColumns());
        assertEquals(2, tbl.getNumberOfRows());

        List<XSLFTableRow> rows = tbl.getRows();
        assertEquals(2, rows.size());

        // First row has 1 col and 1 runs
        XSLFTableRow row0 = rows.get(0);
        List<XSLFTableCell> cells0 = row0.getCells();
        assertEquals(1, cells0.size());

        List<XSLFTextParagraph> paras0 =  cells0.get(0).getTextParagraphs();
        assertEquals(1, paras0.size());

        List<XSLFTextRun> runs0 =  paras0.get(0).getTextRuns();
        assertEquals(1, runs0.size());

        // IMPORTANT -> this should not be a normal text run (was a bug previously)
        XSLFTextRun run00 = runs0.get(0);
        assertEquals("XSLFCellTextRun", run00.getClass().getSimpleName());
        assertFalse(run00.isBold());
        assertFalse(run00.isItalic());
        assertNotNull(run00.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run00.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run00.getFontColor()).getSolidColor().getColor());

        // Second row has 1 col and 3 runs
        XSLFTableRow row1 = rows.get(1);
        List<XSLFTableCell> cells1 = row1.getCells();
        assertEquals(1, cells1.size());

        List<XSLFTextParagraph> paras1 = cells1.get(0).getTextParagraphs();
        assertEquals(1, paras1.size());

        List<XSLFTextRun> runs1 =  paras1.get(0).getTextRuns();
        assertEquals(3, runs1.size());

        // IMPORTANT -> this should not be a normal text run (was a bug previously)
        XSLFTextRun run10 = runs1.get(0);
        assertEquals("XSLFCellTextRun", run10.getClass().getSimpleName());
        assertTrue(run10.isBold());
        assertFalse(run10.isItalic());
        assertNotNull(run10.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run10.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run10.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run11 = runs1.get(1);
        assertEquals("XSLFCellTextRun", run11.getClass().getSimpleName());
        assertFalse(run11.isBold());
        assertFalse(run11.isItalic());
        assertNotNull(run11.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run11.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run11.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run12 = runs1.get(2);
        assertEquals("XSLFCellTextRun", run12.getClass().getSimpleName());
        assertFalse(run12.isBold());
        assertTrue(run12.isItalic());
        assertNotNull(run12.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run12.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run12.getFontColor()).getSolidColor().getColor());

        ppt.close();
    }

    @Test
    void testCorrectlyReadsTextRunStylingForCellsWithTheme() throws IOException {
        XMLSlideShow  ppt = XSLFTestDataSamples.openSampleDocument("table-with-theme.pptx");

        XSLFSlide slide = ppt.getSlides().get(0);
        List<XSLFShape> shapes = slide.getShapes();
        assertEquals(1, shapes.size());
        assertInstanceOf(XSLFTable.class, shapes.get(0));
        XSLFTable tbl = (XSLFTable)shapes.get(0);
        assertEquals(1, tbl.getNumberOfColumns());
        assertEquals(2, tbl.getNumberOfRows());

        List<XSLFTableRow> rows = tbl.getRows();
        assertEquals(2, rows.size());

        // First row has 1 col and 3 runs
        XSLFTableRow row0 = rows.get(0);
        List<XSLFTableCell> cells0 = row0.getCells();
        assertEquals(1, cells0.size());

        List<XSLFTextParagraph> paras0 =  cells0.get(0).getTextParagraphs();
        assertEquals(1, paras0.size());

        List<XSLFTextRun> runs0 =  paras0.get(0).getTextRuns();
        assertEquals(3, runs0.size());

        // IMPORTANT -> this should not be a normal text run (was a bug previously)
        XSLFTextRun run00 = runs0.get(0);
        assertEquals("XSLFCellTextRun", run00.getClass().getSimpleName());
        assertTrue(run00.isBold());
        assertFalse(run00.isItalic());
        assertNotNull(run00.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run00.getFontColor());
        assertEquals(Color.white, ((PaintStyle.SolidPaint)run00.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run01 = runs0.get(1);
        assertEquals("XSLFCellTextRun", run01.getClass().getSimpleName());
        assertTrue(run01.isBold());
        assertFalse(run01.isItalic());
        assertNotNull(run01.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run01.getFontColor());
        assertEquals(Color.white, ((PaintStyle.SolidPaint)run01.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run02 = runs0.get(2);
        assertEquals("XSLFCellTextRun", run02.getClass().getSimpleName());
        assertFalse(run02.isBold());
        assertFalse(run02.isItalic());
        assertNotNull(run02.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run02.getFontColor());
        assertEquals(Color.red, ((PaintStyle.SolidPaint)run02.getFontColor()).getSolidColor().getColor());

        // Second row has 1 col and 7 runs
        XSLFTableRow row1 = rows.get(1);
        List<XSLFTableCell> cells1 = row1.getCells();
        assertEquals(1, cells1.size());

        List<XSLFTextParagraph> paras1 = cells1.get(0).getTextParagraphs();
        assertEquals(1, paras1.size());

        List<XSLFTextRun> runs1 =  paras1.get(0).getTextRuns();
        assertEquals(7, runs1.size());

        // IMPORTANT -> this should not be a normal text run (was a bug previously)
        XSLFTextRun run10 = runs1.get(0);
        assertEquals("XSLFCellTextRun", run10.getClass().getSimpleName());
        assertTrue(run10.isBold());
        assertFalse(run10.isItalic());
        assertNotNull(run10.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run10.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run10.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run11 = runs1.get(1);
        assertEquals("XSLFCellTextRun", run11.getClass().getSimpleName());
        assertFalse(run11.isBold());
        assertFalse(run11.isItalic());
        assertNotNull(run11.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run11.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run11.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run12 = runs1.get(2);
        assertEquals("XSLFCellTextRun", run12.getClass().getSimpleName());
        assertFalse(run12.isBold());
        assertTrue(run12.isItalic());
        assertNotNull(run12.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run12.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run12.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run13 = runs1.get(3);
        assertEquals("XSLFCellTextRun", run13.getClass().getSimpleName());
        assertFalse(run13.isBold());
        assertFalse(run13.isItalic());
        assertNotNull(run13.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run13.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run13.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run14 = runs1.get(4);
        assertEquals("XSLFCellTextRun", run14.getClass().getSimpleName());
        assertFalse(run14.isBold());
        assertFalse(run14.isItalic());
        assertNotNull(run14.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run14.getFontColor());
        assertEquals(Color.yellow, ((PaintStyle.SolidPaint)run14.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run15 = runs1.get(5);
        assertEquals("XSLFCellTextRun", run15.getClass().getSimpleName());
        assertFalse(run15.isBold());
        assertFalse(run15.isItalic());
        assertNotNull(run15.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run15.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run15.getFontColor()).getSolidColor().getColor());

        XSLFTextRun run16 = runs1.get(6);
        assertEquals("XSLFCellTextRun", run16.getClass().getSimpleName());
        assertFalse(run16.isBold());
        assertFalse(run16.isItalic());
        assertNotNull(run16.getFontColor());
        assertInstanceOf(PaintStyle.SolidPaint.class, run16.getFontColor());
        assertEquals(Color.black, ((PaintStyle.SolidPaint)run16.getFontColor()).getSolidColor().getColor());

        ppt.close();
    }

    @Test
    void testBug68703() throws IOException {
        try(XMLSlideShow pptx = XSLFTestDataSamples.openSampleDocument("bug68703.pptx")) {
            XSLFSlide firstSlide = pptx.getSlides().get(0);
            XSLFTable table = (XSLFTable) firstSlide.getShapes().get(0);
            XSLFTableCell cell = table.getCell(0, 0);
            List<XSLFTextParagraph> cellParagraphs = cell.getTextParagraphs();
            List<XSLFTextRun> cellTextRuns = cellParagraphs.get(0).getTextRuns();
            PaintStyle fontColor = cellTextRuns.get(0).getFontColor();
            assertNotNull(fontColor);
            assertInstanceOf(PaintStyle.SolidPaint.class, fontColor);
            assertEquals(Color.black, ((PaintStyle.SolidPaint) fontColor).getSolidColor().getColor());
        }
    }

    /**
     * The fills and the text of the cells of tables that have the styles of PowerPoint, as
     * PowerPoint shows them: "B" is bold text, then the colour of the text and that of the cell.
     */
    @Test
    void tableStyleParts() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug64693.pptx")) {
            // Light Style 1: the bands of rows go through the first and the last column, and
            // the cells of the other rows have the bands of columns
            String bandH = "1D1D1A on 1D1D1A/51";
            String noFill = "1D1D1A on none";
            assertTable(ppt, "{9D7B26C5-4107-4FEC-AEDC-1716B250A1EF}", true, true, true, new String[][]{
                {"B " + noFill, "B " + noFill, "B " + noFill, "B " + noFill, "B " + noFill},
                {"B " + bandH, bandH, bandH, bandH, "B " + bandH},
                {"B " + noFill, bandH, noFill, bandH, "B " + noFill},
                {"B " + bandH, bandH, bandH, bandH, "B " + bandH},
                {"B " + noFill, "B " + noFill, "B " + noFill, "B " + noFill, "B " + noFill},
            });

            // Medium Style 3 - Accent 4: a row counts more than a column, a corner has its own
            // text, and a part that has no colour for its text leaves that of the whole table
            String head = "B 666666 on FCC800/255";
            String last = "B 1D1D1A on 666666/255";
            String band = "1D1D1A on E7E7E7/255";
            String whole = "1D1D1A on 666666/255";
            assertTable(ppt, "{EB9631B5-78F2-41C9-869B-9F39066F8104}", true, true, true, new String[][]{
                {head, head, head, head, head},
                {head, band, band, band, head},
                {head, band, whole, band, head},
                {head, band, band, band, head},
                {last, last, last, last, last},
            });

            // the same without the first and the last row and without the bands of rows
            assertTable(ppt, "{EB9631B5-78F2-41C9-869B-9F39066F8104}", false, false, true, new String[][]{
                {head, band, whole, band, head},
                {head, band, whole, band, head},
                {head, band, whole, band, head},
                {head, band, whole, band, head},
                {head, band, whole, band, head},
            });

            // and with the bands of rows alone: the first band is the first row
            assertTable(ppt, "{EB9631B5-78F2-41C9-869B-9F39066F8104}", false, true, false, new String[][]{
                {band, band, band, band, band},
                {whole, whole, whole, whole, whole},
                {band, band, band, band, band},
                {whole, whole, whole, whole, whole},
                {band, band, band, band, band},
            });

            // text that says itself what it is does not ask the style of the table
            XSLFTable table = createTable(ppt, "{EB9631B5-78F2-41C9-869B-9F39066F8104}", true, true, true);
            XSLFTextRun run = table.getCell(0, 0).getTextParagraphs().get(0).getTextRuns().get(0);
            run.setBold(false);
            run.setFontColor(Color.BLUE);
            assertEquals("0000FF on FCC800/255", describe(table.getCell(0, 0)));
        }
    }

    private static XSLFTable createTable(XMLSlideShow ppt, String styleId, boolean rows, boolean bandRows,
            boolean columns) {
        XSLFTable table = ppt.createSlide().createTable(5, 5);
        CTTableProperties pr = table.getCTTable().getTblPr();
        pr.setTableStyleId(styleId);
        pr.setFirstRow(rows);
        pr.setLastRow(rows);
        pr.setBandRow(bandRows);
        pr.setFirstCol(columns);
        pr.setLastCol(columns);
        pr.setBandCol(columns);
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 5; c++) {
                table.getCell(r, c).setText("r" + r + "c" + c);
            }
        }
        return table;
    }

    private static void assertTable(XMLSlideShow ppt, String styleId, boolean rows, boolean bandRows,
            boolean columns, String[][] expected) {
        XSLFTable table = createTable(ppt, styleId, rows, bandRows, columns);
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 5; c++) {
                assertEquals(expected[r][c], describe(table.getCell(r, c)), "row " + r + ", column " + c);
            }
        }
    }

    private static String describe(XSLFTableCell cell) {
        XSLFTextRun run = cell.getTextParagraphs().get(0).getTextRuns().get(0);
        assertFalse(run.isItalic());
        Color text = ((PaintStyle.SolidPaint) run.getFontColor()).getSolidColor().getColor();
        String fill = "none";
        if (cell.getFillStyle().getPaint() instanceof PaintStyle.SolidPaint paint) {
            Color color = DrawPaint.applyColorTransform(paint.getSolidColor());
            fill = String.format(Locale.ROOT, "%06X/%d", color.getRGB() & 0xFFFFFF, color.getAlpha());
        }
        return (run.isBold() ? "B " : "") + String.format(Locale.ROOT, "%06X", text.getRGB() & 0xFFFFFF)
            + " on " + fill;
    }

}
