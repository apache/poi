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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.util.List;

import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.sl.usermodel.PictureData.PictureType;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openxmlformats.schemas.drawingml.x2006.main.CTHyperlink;

class TestXSLFHyperlink {

    @Test
    void testRead() throws IOException{
        XMLSlideShow  ppt = XSLFTestDataSamples.openSampleDocument("shapes.pptx");

        XSLFSlide slide = ppt.getSlides().get(4);
        List<XSLFShape> shapes = slide.getShapes();
        XSLFTable tbl = (XSLFTable)shapes.get(0);
        XSLFTableCell cell1 = tbl.getRows().get(1).getCells().get(0);
        assertEquals("Web Page", cell1.getText());
        XSLFHyperlink link1 = cell1.getTextParagraphs().get(0).getTextRuns().get(0).getHyperlink();
        assertNotNull(link1);
        assertEquals("http://poi.apache.org/", link1.getAddress());

        XSLFTableCell cell2 = tbl.getRows().get(2).getCells().get(0);
        assertEquals("Place in this document", cell2.getText());
        XSLFHyperlink link2 = cell2.getTextParagraphs().get(0).getTextRuns().get(0).getHyperlink();
        assertNotNull(link2);
        assertEquals("/ppt/slides/slide2.xml", link2.getAddress());

        XSLFTableCell cell3 = tbl.getRows().get(3).getCells().get(0);
        assertEquals("Email", cell3.getText());
        XSLFHyperlink link3 = cell3.getTextParagraphs().get(0).getTextRuns().get(0).getHyperlink();
        assertNotNull(link3);
        assertEquals("mailto:dev@poi.apache.org?subject=Hi%20There", link3.getAddress());

        ppt.close();
    }

    @Test
    void testCreate() throws IOException, InvalidFormatException  {
        XMLSlideShow ppt = new XMLSlideShow();
        XSLFSlide slide1 = ppt.createSlide();
        XSLFSlide slide2 = ppt.createSlide();

        int numRel = slide1.getPackagePart().getRelationships().size();
        assertEquals(1, numRel);
        XSLFTextBox sh1 = slide1.createTextBox();
        XSLFTextRun r1 = sh1.addNewTextParagraph().addNewTextRun();
        r1.setText("Web Page");
        XSLFHyperlink link1 = r1.createHyperlink();
        link1.setAddress("http://poi.apache.org/");
        assertEquals("http://poi.apache.org/", link1.getAddress());
        assertEquals(numRel + 1, slide1.getPackagePart().getRelationships().size());

        String id1 = link1.getXmlObject().getId();
        assertNotNull(id1);
        PackageRelationship rel1 = slide1.getPackagePart().getRelationship(id1);
        assertNotNull(rel1);
        assertEquals(id1, rel1.getId());
        assertEquals(TargetMode.EXTERNAL, rel1.getTargetMode());
        assertEquals(XSLFRelation.HYPERLINK.getRelation(), rel1.getRelationshipType());

        XSLFTextBox sh2 = slide1.createTextBox();
        XSLFTextRun r2 = sh2.addNewTextParagraph().addNewTextRun();
        r2.setText("Place in this document");
        XSLFHyperlink link2 = r2.createHyperlink();
        link2.linkToSlide(slide2);
        assertEquals("/ppt/slides/slide2.xml", link2.getAddress());
        assertEquals(numRel + 2, slide1.getPackagePart().getRelationships().size());

        String id2 = link2.getXmlObject().getId();
        assertNotNull(id2);
        PackageRelationship rel2 = slide1.getPackagePart().getRelationship(id2);
        assertNotNull(rel2);
        assertEquals(id2, rel2.getId());
        assertEquals(TargetMode.INTERNAL, rel2.getTargetMode());
        assertEquals(XSLFRelation.SLIDE.getRelation(), rel2.getRelationshipType());

        ppt.close();
    }


    @Test
    void bug47291() throws IOException {
        Rectangle2D anchor = new Rectangle2D.Double(100,100,100,100);
        XMLSlideShow ppt1 = new XMLSlideShow();
        XSLFSlide slide1 = ppt1.createSlide();
        XSLFTextBox tb1 = slide1.createTextBox();
        tb1.setAnchor(anchor);
        XSLFTextRun r1 = tb1.setText("page1");
        XSLFHyperlink hl1 = r1.createHyperlink();
        hl1.linkToEmail("dev@poi.apache.org");
        XSLFTextBox tb2 = ppt1.createSlide().createTextBox();
        tb2.setAnchor(anchor);
        XSLFTextRun r2 = tb2.setText("page2");
        XSLFHyperlink hl2 = r2.createHyperlink();
        hl2.linkToLastSlide();
        XSLFSlide sl3 = ppt1.createSlide();
        XSLFTextBox tb3 = sl3.createTextBox();
        tb3.setAnchor(anchor);
        tb3.setText("text1 ");
        tb3.appendText("lin\u000bk", false);
        tb3.appendText(" text2", false);
        List<XSLFTextRun> tb3runs = tb3.getTextParagraphs().get(0).getTextRuns();
        tb3runs.get(1).createHyperlink().linkToSlide(slide1); // "lin"
        tb3runs.get(3).createHyperlink().linkToSlide(slide1); // "k"
        XSLFTextBox tb4 = ppt1.createSlide().createTextBox();
        tb4.setAnchor(anchor);
        XSLFTextRun r4 = tb4.setText("page4");
        XSLFHyperlink hl4 = r4.createHyperlink();
        hl4.linkToUrl("http://poi.apache.org");
        XSLFTextBox tb5 = ppt1.createSlide().createTextBox();
        tb5.setAnchor(anchor);
        tb5.setText("page5");
        XSLFHyperlink hl5 = tb5.createHyperlink();
        hl5.linkToFirstSlide();

        XMLSlideShow ppt2 = XSLFTestDataSamples.writeOutAndReadBack(ppt1);
        ppt1.close();

        List<XSLFSlide> slides = ppt2.getSlides();
        tb1 = (XSLFTextBox)slides.get(0).getShapes().get(0);
        hl1 = tb1.getTextParagraphs().get(0).getTextRuns().get(0).getHyperlink();
        assertNotNull(hl1);
        assertEquals("dev@poi.apache.org", hl1.getLabel());
        assertEquals(HyperlinkType.EMAIL, hl1.getType());

        tb2 = (XSLFTextBox)slides.get(1).getShapes().get(0);
        hl2 = tb2.getTextParagraphs().get(0).getTextRuns().get(0).getHyperlink();
        assertNotNull(hl2);
        assertEquals("lastslide", hl2.getXmlObject().getAction().split("=")[1]);
        assertEquals(HyperlinkType.DOCUMENT, hl2.getType());

        tb3 = (XSLFTextBox)slides.get(2).getShapes().get(0);
        XSLFHyperlink hl3 = tb3.getTextParagraphs().get(0).getTextRuns().get(1).getHyperlink();
        assertNotNull(hl3);
        hl3 = tb3.getTextParagraphs().get(0).getTextRuns().get(3).getHyperlink();
        assertNotNull(hl3);
        assertEquals("/ppt/slides/slide1.xml", hl3.getAddress());
        assertEquals(HyperlinkType.DOCUMENT, hl3.getType());

        tb4 = (XSLFTextBox)slides.get(3).getShapes().get(0);
        hl4 = tb4.getTextParagraphs().get(0).getTextRuns().get(0).getHyperlink();
        assertNotNull(hl4);
        assertEquals("http://poi.apache.org", hl4.getLabel());
        assertEquals(HyperlinkType.URL, hl4.getType());

        tb5 = (XSLFTextBox)slides.get(4).getShapes().get(0);
        hl5 = tb5.getHyperlink();
        assertNotNull(hl5);
        assertEquals("firstslide", hl5.getXmlObject().getAction().split("=")[1]);
        assertEquals(HyperlinkType.DOCUMENT, hl5.getType());

        ppt2.close();
    }

    @Test
    void testImportContentKeepsShapeHyperlinks() throws IOException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            XSLFSlide slide2 = src.createSlide();

            XSLFAutoShape urlShape = slide1.createAutoShape();
            urlShape.createHyperlink().linkToUrl("https://poi.apache.org/");
            XSLFAutoShape slideShape = slide1.createAutoShape();
            slideShape.createHyperlink().linkToSlide(slide2);
            XSLFAutoShape nextShape = slide1.createAutoShape();
            nextShape.createHyperlink().linkToNextSlide();
            XSLFPictureShape picture = slide1.createPicture(src.addPicture(new byte[]{1, 2, 3}, PictureType.PNG));
            picture.createHyperlink().linkToEmail("dev@poi.apache.org");

            // the slide link is to the copy of the second slide, which has another part name than the slide
            dst.createSlide();
            XSLFSlide target = dst.createSlide();
            dst.createSlide().importContent(slide2);
            target.importContent(slide1);
            assertShapeHyperlinks(target.getShapes(), "/ppt/slides/slide3.xml");

            try (XMLSlideShow read = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertShapeHyperlinks(read.getSlides().get(1).getShapes(), "/ppt/slides/slide3.xml");
            }
        }
    }

    private static void assertShapeHyperlinks(List<XSLFShape> shapes, String slidePartName) {
        XSLFHyperlink url = ((XSLFAutoShape) shapes.get(0)).getHyperlink();
        assertEquals(HyperlinkType.URL, url.getType());
        assertEquals("https://poi.apache.org/", url.getAddress());

        XSLFHyperlink toSlide = ((XSLFAutoShape) shapes.get(1)).getHyperlink();
        assertEquals(HyperlinkType.DOCUMENT, toSlide.getType());
        assertEquals(slidePartName, toSlide.getAddress());

        XSLFHyperlink next = ((XSLFAutoShape) shapes.get(2)).getHyperlink();
        assertEquals(HyperlinkType.DOCUMENT, next.getType());
        assertEquals("ppaction://hlinkshowjump?jump=nextslide", next.getXmlObject().getAction());

        XSLFPictureShape pictureCopy = (XSLFPictureShape) shapes.get(3);
        XSLFHyperlink email = pictureCopy.getHyperlink();
        assertEquals(HyperlinkType.EMAIL, email.getType());
        assertEquals("mailto:dev@poi.apache.org", email.getAddress());
        assertArrayEquals(new byte[]{1, 2, 3}, pictureCopy.getPictureData().getData());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ppaction://media", "ppaction://macro?name=Module1.Show Total", "ppaction://noaction", ""})
    void testImportContentKeepsShapeActionsWithoutRelation(String action) throws IOException, InvalidFormatException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            XSLFAutoShape shape = slide1.createAutoShape();
            CTHyperlink link = shape.getCNvPr().addNewHlinkClick();
            link.setId("");
            if (!action.isEmpty()) {
                link.setAction(action);
            }

            XSLFSlide copy = dst.createSlide().importContent(slide1);
            assertActionWithoutRelation(copy, action);
            try (XMLSlideShow read = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertActionWithoutRelation(read.getSlides().get(0), action);
            }
        }
    }

    private static void assertActionWithoutRelation(XSLFSlide slide, String action) throws InvalidFormatException {
        CTHyperlink link = ((XSLFAutoShape) slide.getShapes().get(0)).getHyperlink().getXmlObject();
        assertEquals("", link.getId());
        if (action.isEmpty()) {
            assertFalse(link.isSetAction(), "an empty action should not be written to the copy");
        } else {
            assertEquals(action, link.getAction());
        }
        assertEquals(0, slide.getPackagePart().getRelationshipsByType(XSLFRelation.HYPERLINK.getRelation()).size());
    }

    @Test
    void testImportContentKeepsFileLinkAction() throws IOException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            XSLFAutoShape shape = slide1.createAutoShape();
            PackageRelationship rel = slide1.getPackagePart().addExternalRelationship(
                "file:///C:/docs/report.docx", XSLFRelation.HYPERLINK.getRelation());
            CTHyperlink link = shape.getCNvPr().addNewHlinkClick();
            link.setId(rel.getId());
            link.setAction("ppaction://hlinkfile");

            dst.createSlide().importContent(slide1);
            try (XMLSlideShow read = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                XSLFHyperlink copy = ((XSLFAutoShape) read.getSlides().get(0).getShapes().get(0)).getHyperlink();
                assertEquals("ppaction://hlinkfile", copy.getXmlObject().getAction());
                assertEquals("file:///C:/docs/report.docx", copy.getAddress());
            }
        }
    }

    @Test
    void testImportContentWithDanglingShapeHyperlink() throws IOException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            XSLFAutoShape shape = slide1.createAutoShape();
            CTHyperlink link = shape.getCNvPr().addNewHlinkClick();
            link.setId("rId99");
            link.setAction("ppaction://hlinksldjump");

            XSLFSlide copy = dst.createSlide().importContent(slide1);
            CTHyperlink copied = ((XSLFAutoShape) copy.getShapes().get(0)).getHyperlink().getXmlObject();
            // no slide jump without a target is left behind
            assertEquals("", copied.getId());
            assertFalse(copied.isSetAction(), "a slide jump whose target is missing should lose its action");
        }
    }

    @Test
    void testImportContentKeepsHoverAndContainerHyperlinks() throws IOException, InvalidFormatException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            // take some relation ids, so the ids of the links are not the ones a new slide would give them
            slide1.createPicture(src.addPicture(new byte[]{1, 2, 3}, PictureType.PNG));

            XSLFAutoShape hoverShape = slide1.createAutoShape();
            hoverShape.getCNvPr().addNewHlinkHover().setId(addLinkRelation(slide1, "https://poi.apache.org/hover"));

            XSLFGroupShape group = slide1.createGroup();
            group.getCNvPr().addNewHlinkClick().setId(addLinkRelation(slide1, "https://poi.apache.org/group"));
            group.createAutoShape().createHyperlink().linkToUrl("https://poi.apache.org/child");

            XSLFTable table = slide1.createTable();
            table.getCNvPr().addNewHlinkClick().setId(addLinkRelation(slide1, "https://poi.apache.org/table"));

            XSLFTextBox textBox = slide1.createTextBox();
            XSLFTextRun run = textBox.addNewTextParagraph().addNewTextRun();
            run.setText("hover");
            run.getRPr(true).addNewHlinkMouseOver().setId(addLinkRelation(slide1, "https://poi.apache.org/run"));

            XSLFSlide copy = dst.createSlide().importContent(slide1);
            assertHoverAndContainerHyperlinks(copy);
            try (XMLSlideShow read = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertHoverAndContainerHyperlinks(read.getSlides().get(0));
            }
        }
    }

    private static String addLinkRelation(XSLFSlide slide, String url) {
        return slide.getPackagePart().addExternalRelationship(url, XSLFRelation.HYPERLINK.getRelation()).getId();
    }

    private static String address(CTHyperlink link, XSLFSlide slide) {
        assertNotNull(link, "the link should be copied");
        return new XSLFHyperlink(link, slide).getAddress();
    }

    private static void assertHoverAndContainerHyperlinks(XSLFSlide slide) throws InvalidFormatException {
        List<XSLFShape> shapes = slide.getShapes();
        assertEquals("https://poi.apache.org/hover", address(shapes.get(1).getCNvPr().getHlinkHover(), slide));

        XSLFGroupShape group = (XSLFGroupShape) shapes.get(2);
        assertEquals("https://poi.apache.org/group", address(group.getCNvPr().getHlinkClick(), slide));
        assertEquals("https://poi.apache.org/child",
            ((XSLFAutoShape) group.getShapes().get(0)).getHyperlink().getAddress());

        assertEquals("https://poi.apache.org/table", address(shapes.get(3).getCNvPr().getHlinkClick(), slide));

        // a new text box starts with an empty paragraph, the linked run is in the one added after it
        XSLFTextRun run = ((XSLFTextBox) shapes.get(4)).getTextParagraphs().get(1).getTextRuns().get(0);
        assertEquals("https://poi.apache.org/run", address(run.getRPr(false).getHlinkMouseOver(), slide));

        // a link per shape and nothing left over from the ids of the source slide
        assertEquals(5, slide.getPackagePart().getRelationshipsByType(XSLFRelation.HYPERLINK.getRelation()).size());
    }

    @Test
    void testCopyGroupWithHyperlinksIntoEmptyGroup() throws IOException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            XSLFGroupShape group = slide1.createGroup();
            group.getCNvPr().addNewHlinkClick().setId(addLinkRelation(slide1, "https://poi.apache.org/group"));
            group.createAutoShape().createHyperlink().linkToUrl("https://poi.apache.org/child");

            // the shapes of the copy are created from scratch, so they have no link yet
            XSLFSlide target = dst.createSlide();
            XSLFGroupShape copy = target.createGroup();
            copy.copy(group);

            assertEquals("https://poi.apache.org/group", address(copy.getCNvPr().getHlinkClick(), target));
            assertEquals("https://poi.apache.org/child",
                ((XSLFAutoShape) copy.getShapes().get(0)).getHyperlink().getAddress());
        }
    }

    @Test
    void testImportContentDropsLinkToSlideMissingFromTarget() throws IOException, InvalidFormatException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            XSLFSlide slide2 = src.createSlide();
            slide1.createAutoShape().createHyperlink().linkToSlide(slide2);
            XSLFTextRun run = slide1.createTextBox().addNewTextParagraph().addNewTextRun();
            run.setText("slide 2");
            run.createHyperlink().linkToSlide(slide2);
            slide1.createAutoShape().createHyperlink().linkToUrl("https://poi.apache.org/");

            // the target deck never gets the second slide: one of its own with the same part name is not it
            dst.createSlide().importContent(slide1);
            dst.createSlide();
            try (XMLSlideShow read = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                XSLFSlide copy = read.getSlides().get(0);
                assertEquals(0, copy.getPackagePart().getRelationshipsByType(XSLFRelation.SLIDE.getRelation()).size());

                CTHyperlink shapeLink = ((XSLFAutoShape) copy.getShapes().get(0)).getHyperlink().getXmlObject();
                assertEquals("", shapeLink.getId());
                assertFalse(shapeLink.isSetAction(), "a jump to a slide which is not in the deck should lose its action");

                XSLFTextBox textBox = (XSLFTextBox) copy.getShapes().get(1);
                CTHyperlink runLink = textBox.getTextParagraphs().get(1).getTextRuns().get(0).getHyperlink().getXmlObject();
                assertEquals("", runLink.getId());
                assertFalse(runLink.isSetAction(), "a jump to a slide which is not in the deck should lose its action");

                assertEquals("https://poi.apache.org/", ((XSLFAutoShape) copy.getShapes().get(2)).getHyperlink().getAddress());
            }

            // the source deck still has the slide and its links
            try (XMLSlideShow read = XSLFTestDataSamples.writeOutAndReadBack(src)) {
                assertEquals(2, read.getSlides().size());
                XSLFHyperlink link = ((XSLFAutoShape) read.getSlides().get(0).getShapes().get(0)).getHyperlink();
                assertEquals("/ppt/slides/slide2.xml", link.getAddress());
            }
        }
    }

    @Test
    void testImportContentKeepsLinkToSlideImportedLater() throws IOException {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide1 = src.createSlide();
            XSLFSlide slide2 = src.createSlide();
            slide1.createAutoShape().createHyperlink().linkToSlide(slide2);

            // the linked slide is not in the target deck when the link is copied, only when the deck is written
            dst.createSlide().importContent(slide1);
            dst.createSlide().importContent(slide2);
            try (XMLSlideShow read = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                XSLFHyperlink link = ((XSLFAutoShape) read.getSlides().get(0).getShapes().get(0)).getHyperlink();
                assertEquals(HyperlinkType.DOCUMENT, link.getType());
                assertEquals("/ppt/slides/slide2.xml", link.getAddress());
            }
        }
    }
}
