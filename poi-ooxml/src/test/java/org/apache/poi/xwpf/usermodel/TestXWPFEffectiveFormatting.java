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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.apache.poi.xwpf.usermodel.XWPFRun.FontCharRange;
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyles;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTheme;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.StylesDocument;

/**
 * The formatting that applies to runs and paragraphs, with what styles and the document
 * defaults give them
 */
class TestXWPFEffectiveFormatting {
    private static final String NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    /**
     * @return a document with the given content of {@code w:styles}
     */
    private static XWPFDocument withStyles(String styles) throws Exception {
        XWPFDocument doc = new XWPFDocument();
        CTStyles ct = StylesDocument.Factory.parse(
                "<w:styles xmlns:w=\"" + NS + "\">" + styles + "</w:styles>").getStyles();
        doc.createStyles().setStyles(ct);
        return doc;
    }

    private static String style(String type, String id, String basedOn, String pPr, String rPr) {
        return "<w:style w:type=\"" + type + "\" w:styleId=\"" + id + "\"><w:name w:val=\"" + id + "\"/>"
                + (basedOn == null ? "" : "<w:basedOn w:val=\"" + basedOn + "\"/>")
                + (pPr == null ? "" : "<w:pPr>" + pPr + "</w:pPr>")
                + (rPr == null ? "" : "<w:rPr>" + rPr + "</w:rPr>") + "</w:style>";
    }

    /**
     * @return the names of the child elements of properties, with their attributes
     */
    private static List<String> children(org.apache.xmlbeans.XmlObject properties) {
        List<String> names = new ArrayList<>();
        try (XmlCursor cursor = properties.newCursor()) {
            for (boolean more = cursor.toFirstChild(); more; more = cursor.toNextSibling()) {
                StringBuilder child = new StringBuilder(cursor.getName().getLocalPart());
                cursor.push();
                for (boolean attr = cursor.toFirstAttribute(); attr; attr = cursor.toNextAttribute()) {
                    child.append(' ').append(cursor.getName().getLocalPart()).append('=').append(cursor.getTextValue());
                }
                cursor.pop();
                names.add(child.toString());
            }
        }
        return names;
    }

    /**
     * A document of Word: the headings and the body text have what their styles, the document
     * defaults and the theme give them, and nothing of their own
     */
    @Test
    void documentOfWord() throws Exception {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("heading123.docx")) {
            XWPFParagraph heading = doc.getParagraphs().get(0);
            assertEquals("Heading1", heading.getStyleID());
            XWPFRun run = heading.getRuns().get(0);
            // the run says nothing itself
            assertNull(run.getFontFamily());
            assertNull(run.getFontSizeAsDouble());
            assertFalse(run.isBold());
            assertNull(run.getColor());

            assertEquals("Calibri", run.getEffectiveFontFamily());
            assertEquals("Calibri", run.getEffectiveFontFamily(FontCharRange.hAnsi));
            assertEquals(16.0, run.getEffectiveFontSizeAsDouble());
            assertTrue(run.isEffectiveBold());
            assertFalse(run.isEffectiveItalic());
            assertFalse(run.isEffectiveStrikeThrough());
            assertEquals(UnderlinePatterns.NONE, run.getEffectiveUnderline());
            assertEquals("345A8A", run.getEffectiveColor());
            assertEquals(480, heading.getEffectiveSpacingBefore());
            assertEquals(-1, heading.getSpacingBefore());
            CTPPr pPr = heading.getEffectiveParagraphProperties();
            assertTrue(pPr.isSetKeepNext());
            assertEquals(0, pPr.getOutlineLvl().getVal().intValue());
            assertEquals("Heading1", pPr.getPStyle().getVal());

            // the theme has no East Asian font of its own, but one for each script
            assertNull(run.getEffectiveFontFamily(FontCharRange.eastAsia));
            doc.getSettings().getCTSettings().getThemeFontLang().setEastAsia("ja-JP");
            assertEquals(doc.getTheme().getMajorFontForScript("Jpan"), run.getEffectiveFontFamily(FontCharRange.eastAsia));
            doc.getSettings().getCTSettings().getThemeFontLang().setEastAsia("zh-TW");
            assertEquals(doc.getTheme().getMajorFontForScript("Hant"), run.getEffectiveFontFamily(FontCharRange.eastAsia));
            assertEquals("Cambria", doc.getTheme().getFont(STTheme.MINOR_ASCII, null));
            assertNull(doc.getTheme().getFont(STTheme.MINOR_BIDI, doc.getSettings()));
            assertNull(doc.getTheme().getFont(null, doc.getSettings()));

            // body text: the default paragraph style, which has nothing, and the document defaults
            XWPFParagraph body = doc.getParagraphs().get(1);
            assertNull(body.getStyleID());
            XWPFRun text = body.getRuns().get(0);
            assertEquals("Cambria", text.getEffectiveFontFamily());
            assertEquals(12.0, text.getEffectiveFontSizeAsDouble());
            assertFalse(text.isEffectiveBold());
            assertNull(text.getEffectiveColor());
            assertEquals("en-US", text.getEffectiveRunProperties().getLangArray(0).getVal());
            assertEquals(-1, body.getEffectiveSpacingBefore());
            assertEquals(ParagraphAlignment.LEFT, body.getEffectiveAlignment());

            // of the style itself
            XWPFStyle style = doc.getStyles().getStyle("Heading1");
            CTRPr ofStyle = style.getEffectiveRunProperties();
            assertEquals(32, ((Number) ofStyle.getSzArray(0).getVal()).intValue());
            assertEquals("en-US", ofStyle.getLangArray(0).getVal());
            assertEquals(STTheme.MAJOR_H_ANSI, ofStyle.getRFontsArray(0).getAsciiTheme());
            assertEquals("480", style.getEffectiveParagraphProperties().getSpacing().xgetBefore().getStringValue());

            // nothing of this changed the document
            assertFalse(run.getCTR().isSetRPr());
            assertEquals(1, children(heading.getCTP().getPPr()).size());
        }
    }

    @Test
    void documentWithoutStyles() throws Exception {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph paragraph = doc.createParagraph();
            XWPFRun run = paragraph.createRun();
            assertNull(run.getEffectiveFontFamily());
            assertEquals(10.0, run.getEffectiveFontSizeAsDouble());
            assertFalse(run.isEffectiveBold());
            assertEquals(List.of(), children(run.getEffectiveRunProperties()));
            assertEquals(List.of(), children(paragraph.getEffectiveParagraphProperties()));
            assertEquals(-1, paragraph.getEffectiveIndentationLeft());

            run.setBold(true);
            run.setFontSize(14.5);
            run.setFontFamily("Arial");
            paragraph.setAlignment(ParagraphAlignment.CENTER);
            assertTrue(run.isEffectiveBold());
            assertEquals(14.5, run.getEffectiveFontSizeAsDouble());
            assertEquals("Arial", run.getEffectiveFontFamily());
            assertEquals(ParagraphAlignment.CENTER, paragraph.getEffectiveAlignment());
            // a style of a document that has no styles
            run.setStyle("Missing");
            paragraph.setStyle("Missing");
            assertEquals("Arial", run.getEffectiveFontFamily());
            assertEquals(ParagraphAlignment.CENTER, paragraph.getEffectiveAlignment());
        }
    }

    /**
     * A style has what the style it is based on has, a paragraph without a style has the
     * default paragraph style, and what is nearer to the run counts
     */
    @Test
    void stylesBasedOnStyles() throws Exception {
        String styles = "<w:docDefaults><w:rPrDefault><w:rPr>"
                + "<w:rFonts w:asciiTheme=\"minorHAnsi\" w:hAnsi=\"Default\" w:eastAsia=\"DefaultEA\"/><w:sz w:val=\"22\"/>"
                + "<w:lang w:val=\"en-GB\" w:eastAsia=\"ja-JP\"/>"
                + "</w:rPr></w:rPrDefault></w:docDefaults>"
                + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/>"
                + "<w:rPr><w:color w:val=\"111111\"/></w:rPr></w:style>"
                + style("paragraph", "Base", "Normal", null,
                        "<w:rFonts w:ascii=\"BaseFont\" w:cs=\"BaseCs\"/><w:sz w:val=\"30\"/><w:u w:val=\"single\"/>")
                + style("paragraph", "Derived", "Base", null,
                        "<w:rFonts w:eastAsia=\"DerivedEA\"/><w:color w:val=\"222222\"/><w:lang w:val=\"fr-FR\"/>")
                + style("character", "Emphasis", null, null, "<w:sz w:val=\"40\"/><w:u w:val=\"double\"/>")
                // styles that are based on each other
                + style("paragraph", "LoopA", "LoopB", null, "<w:sz w:val=\"50\"/>")
                + style("paragraph", "LoopB", "LoopA", null, "<w:color w:val=\"333333\"/>")
                + style("paragraph", "Self", "Self", null, "<w:sz w:val=\"60\"/>");
        try (XWPFDocument doc = withStyles(styles)) {
            XWPFParagraph plain = doc.createParagraph();
            XWPFRun run = plain.createRun();
            assertEquals(11.0, run.getEffectiveFontSizeAsDouble());
            assertEquals("111111", run.getEffectiveColor());
            assertEquals("Default", run.getEffectiveFontFamily(FontCharRange.hAnsi));
            // a font of the theme, of a document without a theme
            assertNull(run.getEffectiveFontFamily());
            assertEquals(STTheme.MINOR_H_ANSI, run.getEffectiveRunProperties().getRFontsArray(0).getAsciiTheme());

            XWPFParagraph derived = doc.createParagraph();
            derived.setStyle("Derived");
            run = derived.createRun();
            // each font of its own: of the style, of the style it is based on, of the defaults
            assertEquals("BaseFont", run.getEffectiveFontFamily());
            assertEquals("Default", run.getEffectiveFontFamily(FontCharRange.hAnsi));
            assertEquals("DerivedEA", run.getEffectiveFontFamily(FontCharRange.eastAsia));
            assertEquals("BaseCs", run.getEffectiveFontFamily(FontCharRange.cs));
            // the font that is named takes the place of the font of the theme
            assertFalse(run.getEffectiveRunProperties().getRFontsArray(0).isSetAsciiTheme());
            assertEquals(15.0, run.getEffectiveFontSizeAsDouble());
            assertEquals("222222", run.getEffectiveColor());
            assertEquals(UnderlinePatterns.SINGLE, run.getEffectiveUnderline());
            CTRPr rPr = run.getEffectiveRunProperties();
            assertEquals("fr-FR", rPr.getLangArray(0).getVal());
            assertEquals("ja-JP", rPr.getLangArray(0).getEastAsia());
            assertEquals(1, rPr.sizeOfLangArray());
            assertEquals(1, rPr.sizeOfRFontsArray());
            assertEquals(1, rPr.sizeOfSzArray());

            // the character style over the paragraph style, the run over both
            run.setStyle("Emphasis");
            assertEquals(20.0, run.getEffectiveFontSizeAsDouble());
            assertEquals(UnderlinePatterns.DOUBLE, run.getEffectiveUnderline());
            assertEquals("222222", run.getEffectiveColor());
            assertEquals("Emphasis", run.getEffectiveRunProperties().getRStyleArray(0).getVal());
            run.setFontSize(8);
            run.setFontFamily("Direct", FontCharRange.ascii);
            run.setUnderline(UnderlinePatterns.NONE);
            assertEquals(8.0, run.getEffectiveFontSizeAsDouble());
            assertEquals("Direct", run.getEffectiveFontFamily());
            assertEquals("DerivedEA", run.getEffectiveFontFamily(FontCharRange.eastAsia));
            assertEquals(UnderlinePatterns.NONE, run.getEffectiveUnderline());

            // a style that is not there is as none: the default paragraph style
            XWPFParagraph missing = doc.createParagraph();
            missing.setStyle("Missing");
            assertEquals("111111", missing.createRun().getEffectiveColor());

            // styles that go round end
            XWPFParagraph loop = doc.createParagraph();
            loop.setStyle("LoopA");
            run = loop.createRun();
            assertEquals(25.0, run.getEffectiveFontSizeAsDouble());
            assertEquals("333333", run.getEffectiveColor());
            loop.setStyle("Self");
            assertEquals(30.0, run.getEffectiveFontSizeAsDouble());
            assertEquals(60, ((Number) doc.getStyles().getStyle("Self").getEffectiveRunProperties()
                    .getSzArray(0).getVal()).intValue());
        }
    }

    /**
     * Bold and the like are not replaced from the style of the paragraph to the style of the
     * characters, but combined
     */
    @Test
    void toggles() throws Exception {
        String styles = "<w:docDefaults><w:rPrDefault><w:rPr><w:caps/><w:vanish w:val=\"0\"/></w:rPr></w:rPrDefault></w:docDefaults>"
                + style("paragraph", "BoldBase", null, null, "<w:b/><w:i/><w:strike/>")
                + style("paragraph", "BoldPara", "BoldBase", null, "<w:i w:val=\"0\"/><w:caps/><w:smallCaps/>")
                + style("character", "BoldChar", null, null, "<w:b/><w:i/><w:caps/><w:smallCaps w:val=\"false\"/><w:vanish/>")
                + style("table", "BoldTable", null, null, "<w:b/><w:strike/>");
        try (XWPFDocument doc = withStyles(styles)) {
            XWPFParagraph paragraph = doc.createParagraph();
            paragraph.setStyle("BoldPara");
            XWPFRun run = paragraph.createRun();
            // of a style and the style it is based on, the nearer one counts
            assertTrue(run.isEffectiveBold());
            assertFalse(run.isEffectiveItalic());
            assertTrue(run.isEffectiveStrikeThrough());
            CTRPr rPr = run.getEffectiveRunProperties();
            assertEquals(1, rPr.sizeOfBArray());
            assertEquals(0, rPr.sizeOfIArray());
            // on in the document defaults: on, whatever the styles
            assertEquals(1, rPr.sizeOfCapsArray());
            assertEquals(1, rPr.sizeOfSmallCapsArray());
            assertEquals(0, rPr.sizeOfVanishArray());

            // on in the paragraph style and in the character style: off
            run.setStyle("BoldChar");
            assertFalse(run.isEffectiveBold());
            // off in the paragraph style, on in the character style: on
            assertTrue(run.isEffectiveItalic());
            rPr = run.getEffectiveRunProperties();
            assertEquals(1, rPr.sizeOfCapsArray());
            // on in the paragraph style, off in the character style: on
            assertEquals(1, rPr.sizeOfSmallCapsArray());
            assertEquals(1, rPr.sizeOfVanishArray());

            // what the run says is as it says
            run.setBold(true);
            run.setItalic(false);
            run.setCapitalized(false);
            assertTrue(run.isEffectiveBold());
            assertFalse(run.isEffectiveItalic());
            XWPFRun other = paragraph.createRun();
            other.setBold(false);
            assertFalse(other.isEffectiveBold());

            // a table style is a level too: with the paragraph style, off, and with the
            // character style as well, on again
            XWPFTable table = doc.createTable(1, 1);
            table.setStyleID("BoldTable");
            XWPFParagraph inCell = table.getRow(0).getCell(0).getParagraphs().get(0);
            XWPFRun cellRun = inCell.createRun();
            assertTrue(cellRun.isEffectiveBold());
            assertTrue(cellRun.isEffectiveStrikeThrough());
            inCell.setStyle("BoldPara");
            assertFalse(cellRun.isEffectiveBold());
            assertFalse(cellRun.isEffectiveStrikeThrough());
            cellRun.setStyle("BoldChar");
            assertTrue(cellRun.isEffectiveBold());
        }
    }

    @Test
    void tableStyles() throws Exception {
        String styles = "<w:docDefaults><w:rPrDefault><w:rPr><w:sz w:val=\"20\"/></w:rPr></w:rPrDefault>"
                + "<w:pPrDefault><w:pPr><w:spacing w:after=\"200\" w:line=\"276\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault></w:docDefaults>"
                + "<w:style w:type=\"table\" w:default=\"1\" w:styleId=\"TableNormal\"><w:name w:val=\"Normal Table\"/>"
                + "<w:pPr><w:jc w:val=\"right\"/></w:pPr><w:rPr><w:color w:val=\"AAAAAA\"/></w:rPr></w:style>"
                + style("table", "Grid", "TableNormal", "<w:spacing w:after=\"0\"/>", "<w:sz w:val=\"18\"/>")
                + style("paragraph", "Para", null, "<w:jc w:val=\"center\"/>", "<w:color w:val=\"BBBBBB\"/>");
        try (XWPFDocument doc = withStyles(styles)) {
            XWPFParagraph outside = doc.createParagraph();
            XWPFRun run = outside.createRun();
            assertEquals(10.0, run.getEffectiveFontSizeAsDouble());
            assertNull(run.getEffectiveColor());
            assertEquals(200, outside.getEffectiveSpacingAfter());
            assertEquals(ParagraphAlignment.LEFT, outside.getEffectiveAlignment());

            // a table without a style has the default table style
            XWPFTable table = doc.createTable(1, 1);
            assertNull(table.getStyleID());
            XWPFParagraph inCell = table.getRow(0).getCell(0).getParagraphs().get(0);
            run = inCell.createRun();
            assertEquals("AAAAAA", run.getEffectiveColor());
            assertEquals(10.0, run.getEffectiveFontSizeAsDouble());
            assertEquals(ParagraphAlignment.RIGHT, inCell.getEffectiveAlignment());
            assertEquals(200, inCell.getEffectiveSpacingAfter());

            table.setStyleID("Grid");
            assertEquals("AAAAAA", run.getEffectiveColor());
            assertEquals(9.0, run.getEffectiveFontSizeAsDouble());
            assertEquals(0, inCell.getEffectiveSpacingAfter());
            // the other attributes of the spacing are those of the defaults
            assertEquals(1.15, inCell.getEffectiveSpacingBetween(), 0.001);

            // the paragraph style over the table style
            inCell.setStyle("Para");
            assertEquals("BBBBBB", run.getEffectiveColor());
            assertEquals(9.0, run.getEffectiveFontSizeAsDouble());
            assertEquals(ParagraphAlignment.CENTER, inCell.getEffectiveAlignment());
        }
    }

    @Test
    void paragraphProperties() throws Exception {
        String styles = "<w:docDefaults><w:pPrDefault><w:pPr><w:spacing w:after=\"160\" w:line=\"259\" w:lineRule=\"auto\"/>"
                + "</w:pPr></w:pPrDefault></w:docDefaults>"
                + style("paragraph", "Base", null,
                        "<w:keepNext/><w:pBdr><w:top w:val=\"single\" w:sz=\"4\"/><w:bottom w:val=\"single\" w:sz=\"4\"/></w:pBdr>"
                        + "<w:tabs><w:tab w:val=\"left\" w:pos=\"1000\"/><w:tab w:val=\"left\" w:pos=\"2000\"/></w:tabs>"
                        + "<w:spacing w:before=\"100\"/><w:ind w:left=\"720\" w:firstLine=\"360\"/><w:jc w:val=\"both\"/>"
                        + "<w:numPr><w:ilvl w:val=\"0\"/><w:numId w:val=\"7\"/></w:numPr>"
                        + "<w:rPr><w:b/></w:rPr>", null)
                + style("paragraph", "List", "Base",
                        "<w:pBdr><w:top w:val=\"double\" w:sz=\"8\"/></w:pBdr>"
                        + "<w:tabs><w:tab w:val=\"clear\" w:pos=\"1000\"/><w:tab w:val=\"right\" w:pos=\"2000\"/><w:tab w:val=\"center\" w:pos=\"3000\"/></w:tabs>"
                        + "<w:ind w:hanging=\"240\"/>", null);
        try (XWPFDocument doc = withStyles(styles)) {
            XWPFParagraph paragraph = doc.createParagraph();
            paragraph.setStyle("List");
            assertEquals(ParagraphAlignment.BOTH, paragraph.getEffectiveAlignment());
            assertEquals(100, paragraph.getEffectiveSpacingBefore());
            assertEquals(160, paragraph.getEffectiveSpacingAfter());
            assertEquals(720, paragraph.getEffectiveIndentationLeft());
            // a hanging indentation takes the place of one of the first line
            assertEquals(240, paragraph.getEffectiveIndentationHanging());
            assertEquals(-1, paragraph.getEffectiveIndentationFirstLine());
            assertEquals(-1, paragraph.getEffectiveIndentationRight());

            CTPPr pPr = paragraph.getEffectiveParagraphProperties();
            assertTrue(pPr.isSetKeepNext());
            // the borders, each of its own
            assertEquals(List.of("top val=double sz=8", "bottom val=single sz=4"), children(pPr.getPBdr()));
            // the tab stops: one cleared, one replaced, one added
            assertEquals(List.of("tab val=right pos=2000", "tab val=center pos=3000"), children(pPr.getTabs()));
            assertEquals(7, pPr.getNumPr().getNumId().getVal().intValue());
            // the run properties of the paragraph mark are not those of the paragraph
            assertFalse(pPr.isSetRPr());

            // what the paragraph says itself
            paragraph.setSpacingAfter(40);
            paragraph.setIndentationFirstLine(120);
            paragraph.setAlignment(ParagraphAlignment.LEFT);
            paragraph.getCTP().getPPr().addNewNumPr().addNewIlvl().setVal(java.math.BigInteger.valueOf(2));
            paragraph.getCTP().getPPr().addNewSectPr();
            assertEquals(40, paragraph.getEffectiveSpacingAfter());
            assertEquals(100, paragraph.getEffectiveSpacingBefore());
            assertEquals(120, paragraph.getEffectiveIndentationFirstLine());
            assertEquals(-1, paragraph.getEffectiveIndentationHanging());
            assertEquals(ParagraphAlignment.LEFT, paragraph.getEffectiveAlignment());
            pPr = paragraph.getEffectiveParagraphProperties();
            assertEquals(2, pPr.getNumPr().getIlvl().getVal().intValue());
            assertEquals(7, pPr.getNumPr().getNumId().getVal().intValue());
            assertFalse(pPr.isSetSectPr());
            assertEquals("List", pPr.getPStyle().getVal());

            // of the style itself
            CTPPr ofStyle = doc.getStyles().getStyle("List").getEffectiveParagraphProperties();
            assertEquals("160", ofStyle.getSpacing().xgetAfter().getStringValue());
            assertEquals("240", ofStyle.getInd().xgetHanging().getStringValue());
            assertFalse(ofStyle.isSetPStyle());
        }
    }
}
