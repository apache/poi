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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.xml.namespace.QName;

import org.apache.poi.POIDataSamples;
import org.apache.poi.common.usermodel.ThreadedComment;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.apache.poi.xslf.usermodel.XSLFPresentationProperties.ShowType;
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOfficeArtExtension;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthor;
import org.openxmlformats.schemas.presentationml.x2006.main.CTModifyVerifier;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShape;
import org.openxmlformats.schemas.presentationml.x2006.main.STViewType;

/**
 * Sections, replies to comments of the older kind, decorative shapes and the presentation
 * parts that XSLF had no class for
 */
class TestXSLFPresentationParts {
    private static final String NS_DECORATIVE = "http://schemas.microsoft.com/office/drawing/2017/decorative";

    private static List<String> names(List<XSLFSection> sections) {
        List<String> names = new ArrayList<>();
        for (XSLFSection section : sections) {
            names.add(section.getName());
        }
        return names;
    }

    @Test
    void sections() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug65551.pptx")) {
            checkSections65551(ppt);
            // changing the presentation keeps the sections, and a new slide is in the last of them
            ppt.createSlide();
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals("Appendix", pptIn.getSlides().get(1).getSection().getName());
                pptIn.removeSlide(1);
                checkSections65551(pptIn);
            }
        }
    }

    private static void checkSections65551(XMLSlideShow ppt) {
        List<XSLFSection> sections = ppt.getSections();
        assertEquals(Arrays.asList("Home", "Executive Summary", "360\u00ba value", "Value proposition",
                "Dimension 1 - Consolidate AM/AD", "Dimension 2 - Evolve Cloud", "Dimension 3 - Transform IT",
                "Dimension 4 - Capture New Revenue Streams", "Business Case", "Appendix"), names(sections));
        assertEquals("{6E434219-EE1B-4F89-B686-8AE3F004B9B6}", sections.get(0).getId());
        assertNotNull(sections.get(0).getCTSection());
        // the presentation was cut down to one slide, so all but one of the sections are empty
        XSLFSlide slide = ppt.getSlides().get(0);
        for (XSLFSection section : sections) {
            assertEquals("360\u00ba value".equals(section.getName())
                    ? Collections.singletonList(slide) : Collections.emptyList(), section.getSlides());
        }
        assertEquals("360\u00ba value", slide.getSection().getName());
    }

    @Test
    void sectionWithManySlides() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("60810.pptx")) {
            List<XSLFSection> sections = ppt.getSections();
            assertEquals(Collections.singletonList("Core layouts"), names(sections));
            assertEquals(28, ppt.getSlides().size());
            assertEquals(ppt.getSlides(), sections.get(0).getSlides());
            for (XSLFSlide slide : ppt.getSlides()) {
                assertEquals("Core layouts", slide.getSection().getName());
            }

            // a slide that is removed is no longer in its section
            XSLFSlide second = ppt.getSlides().get(1);
            ppt.removeSlide(0);
            assertEquals(27, sections.get(0).getSlides().size());
            assertSame(second, sections.get(0).getSlides().get(0));
            assertEquals(27, sections.get(0).getCTSection().getSldIdLst().sizeOfSldIdArray());
        }
    }

    @Test
    void nonAsciiSectionNames() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug64693.pptx")) {
            assertEquals(Arrays.asList("\u5c01\u9762\u9875_\u56fe\u7247\u7248", "\u76ee\u5f55\u9875",
                    "\u7ae0\u8282\u9875", "\u7ed3\u675f\u9875"), names(ppt.getSections()));
            assertEquals("\u7ae0\u8282\u9875", ppt.getSlides().get(0).getSection().getName());
        }
    }

    @Test
    void newPresentation() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFAutoShape shape = slide.createAutoShape();
            assertEquals(Collections.emptyList(), ppt.getSections());
            assertNull(slide.getSection());
            // a new presentation has these two parts, which say nothing of the slide show
            assertEquals(ShowType.PRESENTER, ppt.getPresentationProperties().getShowType());
            assertFalse(ppt.getPresentationProperties().isLoop());
            assertTrue(ppt.getViewProperties().isShowComments());
            assertNull(ppt.getHandoutMaster());
            assertEquals(Collections.emptyList(), ppt.getTagsParts());
            assertEquals(Collections.emptyList(), slide.getTagsParts());
            assertFalse(ppt.hasModifyVerifier());
            assertFalse(shape.isDecorative());
        }
    }

    @Test
    void presentationAndViewProperties() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug65551.pptx")) {
            checkProperties65551(ppt);
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                checkProperties65551(pptIn);
                // what the parts have of later versions of PowerPoint is kept
                assertTrue(pptIn.getPresentationProperties().getCTPresentationProperties().xmlText()
                        .contains("laserClr"));
            }
        }
    }

    private static void checkProperties65551(XMLSlideShow ppt) {
        XSLFPresentationProperties properties = ppt.getPresentationProperties();
        assertNotNull(properties.getCTPresentationProperties());
        assertEquals(ShowType.PRESENTER, properties.getShowType());
        assertTrue(properties.isShowNarration());
        assertFalse(properties.isLoop());
        assertTrue(properties.isShowAnimation());
        assertTrue(properties.isUseTimings());

        XSLFViewProperties view = ppt.getViewProperties();
        assertNotNull(view.getCTViewProperties());
        assertEquals(STViewType.SLD_MASTER_VIEW, view.getLastView());
        assertTrue(view.isShowComments());
    }

    @Test
    void showProperties() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug65551.pptx")) {
            XSLFPresentationProperties properties = ppt.getPresentationProperties();
            properties.getCTPresentationProperties().getShowPr().unsetPresent();
            properties.getCTPresentationProperties().getShowPr().addNewKiosk();
            properties.getCTPresentationProperties().getShowPr().setLoop(true);
            properties.getCTPresentationProperties().getShowPr().setUseTimings(false);
            ppt.getViewProperties().getCTViewProperties().setShowComments(false);
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(ShowType.KIOSK, pptIn.getPresentationProperties().getShowType());
                assertTrue(pptIn.getPresentationProperties().isLoop());
                assertFalse(pptIn.getPresentationProperties().isUseTimings());
                assertFalse(pptIn.getViewProperties().isShowComments());
            }
        }
        // a presentation properties part that says nothing of the slide show
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug64693.pptx")) {
            XSLFPresentationProperties properties = ppt.getPresentationProperties();
            assertEquals(ShowType.PRESENTER, properties.getShowType());
            assertFalse(properties.isShowNarration());
            assertTrue(properties.isShowAnimation());
            assertEquals(STViewType.SLD_VIEW, ppt.getViewProperties().getLastView());
        }
    }

    @Test
    void tags() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug65551.pptx")) {
            checkTags65551(ppt);
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                checkTags65551(pptIn);
            }
        }
    }

    private static void checkTags65551(XMLSlideShow ppt) {
        List<XSLFTags> ofPresentation = ppt.getTagsParts();
        assertEquals(1, ofPresentation.size());
        assertEquals(Collections.singletonMap("THINKCELLUNDODONOTDELETE", "0"), ofPresentation.get(0).getTags());
        assertEquals("0", ofPresentation.get(0).getTag("THINKCELLUNDODONOTDELETE"));
        assertNull(ofPresentation.get(0).getTag("OTHER"));
        assertNotNull(ofPresentation.get(0).getCTTagList());

        assertEquals(Collections.emptyList(), ppt.getSlides().get(0).getTagsParts());
        List<XSLFTags> ofMaster = ppt.getSlideMasters().get(0).getTagsParts();
        assertEquals(1, ofMaster.size());
        assertEquals("thinkcellActiveDocDoNotDelete", ofMaster.get(0).getTag("THINKCELLSHAPEDONOTDELETE"));
    }

    @Test
    void tagsOfSlides() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument(
                "aascu.org_workarea_downloadasset.aspx_id=5864.pptx")) {
            assertEquals(Collections.emptyList(), ppt.getTagsParts());
            int slidesWithTags = 0;
            for (XSLFSlide slide : ppt.getSlides()) {
                for (XSLFTags tags : slide.getTagsParts()) {
                    Map<String, String> map = tags.getTags();
                    assertEquals(Collections.singletonMap("NOPREFERENCE", "False"), map);
                    slidesWithTags++;
                }
            }
            assertEquals(2, slidesWithTags);
        }
    }

    @Test
    void handoutMaster() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("60810.pptx")) {
            XSLFHandoutMaster master = ppt.getHandoutMaster();
            assertNotNull(master);
            assertNotNull(master.getXmlObject().getClrMap());
            assertNull(master.getMasterSheet());
            assertNotNull(master.getTheme());
            int shapes = master.getShapes().size();
            assertTrue(shapes > 0);

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(shapes, pptIn.getHandoutMaster().getShapes().size());
                assertTrue(pptIn.getCTPresentation().isSetHandoutMasterIdLst());
                assertEquals("/ppt/handoutMasters/handoutMaster1.xml",
                        pptIn.getHandoutMaster().getPackagePart().getPartName().getName());
            }
        }
    }

    @Test
    void repliesToComments() throws Exception {
        String p15 = " xmlns:p15=\"http://schemas.microsoft.com/office/powerpoint/2012/main\"";
        String xml = "<p:cmLst xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\">"
                + "<p:cm authorId=\"0\" dt=\"2007-10-23T09:14:49.723\" idx=\"1\"><p:pos x=\"10\" y=\"10\"/><p:text>question</p:text>"
                + "<p:extLst><p:ext uri=\"{C676402C-5697-4E1C-873F-D02D1690AC5C}\">"
                + "<p15:threadingInfo" + p15 + " timeZoneBias=\"-60\"/></p:ext></p:extLst></p:cm>"
                // a reply of another author that has the same index as the comment it replies to
                + "<p:cm authorId=\"1\" dt=\"2007-10-23T09:20:00.000\" idx=\"1\"><p:pos x=\"10\" y=\"10\"/><p:text>first answer</p:text>"
                + "<p:extLst><p:ext uri=\"{C676402C-5697-4E1C-873F-D02D1690AC5C}\">"
                + "<p15:threadingInfo" + p15 + " timeZoneBias=\"300\"><p15:parentCm authorId=\"0\" idx=\"1\"/></p15:threadingInfo>"
                + "</p:ext></p:extLst></p:cm>"
                + "<p:cm authorId=\"0\" dt=\"2007-10-23T09:30:00.000\" idx=\"2\"><p:pos x=\"10\" y=\"10\"/><p:text>second answer</p:text>"
                + "<p:extLst><p:ext uri=\"{00000000-0000-0000-0000-000000000000}\"/><p:ext uri=\"{C676402C-5697-4E1C-873F-D02D1690AC5C}\">"
                + "<p15:threadingInfo" + p15 + "><p15:parentCm authorId=\"0\" idx=\"1\"/></p15:threadingInfo>"
                + "</p:ext></p:extLst></p:cm>"
                // as PowerPoint 2010 and earlier write a comment
                + "<p:cm authorId=\"0\" dt=\"2007-10-23T09:40:00.000\" idx=\"3\"><p:pos x=\"10\" y=\"10\"/><p:text>plain</p:text></p:cm>"
                // a reply to a comment that the slide does not have
                + "<p:cm authorId=\"0\" dt=\"2007-10-23T09:50:00.000\" idx=\"4\"><p:pos x=\"10\" y=\"10\"/><p:text>orphan</p:text>"
                + "<p:extLst><p:ext uri=\"{C676402C-5697-4E1C-873F-D02D1690AC5C}\">"
                + "<p15:threadingInfo" + p15 + "><p15:parentCm authorId=\"7\" idx=\"9\"/></p15:threadingInfo>"
                + "</p:ext></p:extLst></p:cm>"
                + "</p:cmLst>";

        OPCPackage pkg;
        try (InputStream is = POIDataSamples.getSlideShowInstance().openResourceAsStream("45545_Comment.pptx")) {
            pkg = OPCPackage.open(is);
        }
        PackagePart part = pkg.getPart(PackagingURIHelper.createPartName("/ppt/comments/comment1.xml"));
        try (OutputStream os = part.getOutputStream()) {
            os.write(xml.getBytes(StandardCharsets.UTF_8));
        }
        try (XMLSlideShow ppt = new XMLSlideShow(pkg)) {
            List<XSLFComment> comments = null;
            for (XSLFSlide slide : ppt.getSlides()) {
                if (slide.getComments().size() == 5) {
                    comments = slide.getComments();
                }
            }
            assertNotNull(comments);
            XSLFComment question = comments.get(0);
            assertEquals("question", question.getText());
            assertEquals(1, question.getIndex());
            assertFalse(question.isReply());
            assertNull(question.getParent());
            assertEquals(Integer.valueOf(-60), question.getTimeZoneBias());
            assertNotNull(question.getCTComment());

            List<XSLFComment> replies = question.getReplies();
            assertEquals(2, replies.size());
            assertEquals("first answer", replies.get(0).getText());
            assertEquals("second answer", replies.get(1).getText());
            for (XSLFComment reply : replies) {
                assertTrue(reply.isReply());
                assertEquals("question", reply.getParent().getText());
                assertSame(question.getCTComment(), reply.getParent().getCTComment());
                assertEquals(Collections.emptyList(), reply.getReplies());
            }
            assertEquals(Integer.valueOf(300), replies.get(0).getTimeZoneBias());
            assertNull(replies.get(1).getTimeZoneBias());

            XSLFComment plain = comments.get(3);
            assertFalse(plain.isReply());
            assertNull(plain.getParent());
            assertNull(plain.getTimeZoneBias());
            assertEquals(Collections.emptyList(), plain.getReplies());

            XSLFComment orphan = comments.get(4);
            assertTrue(orphan.isReply());
            assertNull(orphan.getParent());
        }
    }

    /**
     * A presentation that Apache POI built and PowerPoint for the web then changed and saved:
     * PowerPoint marked the third shape as decorative and added the last comment as a reply.
     * The sections and the other comments are as PowerPoint wrote them back.
     */
    @Test
    void presentationSavedByPowerPoint() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("sections-replies-saved-by-powerpoint.pptx")) {
            checkSavedByPowerPoint(ppt);
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                checkSavedByPowerPoint(pptIn);
            }
        }
    }

    private static void checkSavedByPowerPoint(XMLSlideShow ppt) {
        List<XSLFSlide> slides = ppt.getSlides();
        List<XSLFSection> sections = ppt.getSections();
        assertEquals(Arrays.asList("POI Intro", "POI Body"), names(sections));
        assertEquals(Collections.singletonList(slides.get(0)), sections.get(0).getSlides());
        assertEquals(Arrays.asList(slides.get(1), slides.get(2)), sections.get(1).getSlides());
        assertEquals("POI Body", slides.get(2).getSection().getName());

        // val="1" and val="0" as POI wrote them, then the shape PowerPoint marked
        List<XSLFShape> shapes = slides.get(0).getShapes();
        assertEquals(3, shapes.size());
        assertTrue(shapes.get(0).isDecorative());
        assertFalse(shapes.get(1).isDecorative());
        assertTrue(shapes.get(2).isDecorative());

        List<XSLFComment> comments = slides.get(1).getComments();
        assertEquals(5, comments.size());
        XSLFComment question = comments.get(0);
        assertFalse(question.isReply());
        assertEquals(2, question.getReplies().size());
        assertEquals("POI first answer", question.getReplies().get(0).getText());
        assertEquals("Bob Builder", question.getReplies().get(0).getAuthor());
        assertEquals("POI second answer", question.getReplies().get(1).getText());

        XSLFComment separate = comments.get(3);
        assertEquals("POI separate comment", separate.getText());
        assertFalse(separate.isReply());
        assertEquals(Integer.valueOf(0), separate.getTimeZoneBias());

        // the reply PowerPoint added: its author is new, so its index is 1, as that of two other comments
        XSLFComment added = comments.get(4);
        assertEquals("Reply added in PowerPoint", added.getText().trim());
        assertEquals(1, added.getIndex());
        assertTrue(added.isReply());
        assertSame(separate.getCTComment(), added.getParent().getCTComment());
        assertEquals(1, separate.getReplies().size());
        assertSame(added.getCTComment(), separate.getReplies().get(0).getCTComment());
        // PowerPoint for the web wrote the date in a time 8 hours behind UTC
        assertEquals(Integer.valueOf(480), added.getTimeZoneBias());
        assertEquals("2026-12-22T08:37:21.069", added.getCTComment().xgetDt().getStringValue());
    }

    @Test
    void commentsWithoutThreading() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("45545_Comment.pptx")) {
            int comments = 0;
            for (XSLFSlide slide : ppt.getSlides()) {
                for (XSLFComment comment : slide.getComments()) {
                    assertFalse(comment.isReply());
                    assertNull(comment.getParent());
                    assertEquals(Collections.emptyList(), comment.getReplies());
                    assertNull(comment.getTimeZoneBias());
                    comments++;
                }
            }
            assertEquals(2, comments);
        }
    }

    private static void setDecorative(XSLFShape shape, String val) {
        CTShape ctShape = (CTShape) shape.getXmlObject();
        CTOfficeArtExtension ext = ctShape.getNvSpPr().getCNvPr().addNewExtLst().addNewExt();
        ext.setUri("{C183D7F6-B498-43B3-948B-1728B52AA6E4}");
        try (XmlCursor cursor = ext.newCursor()) {
            cursor.toEndToken();
            cursor.beginElement(new QName(NS_DECORATIVE, "decorative", "adec"));
            if (val != null) {
                cursor.insertAttributeWithValue("val", val);
            }
        }
    }

    @Test
    void decorativeShapes() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            String[] vals = {"1", "0", "true", null};
            for (String val : vals) {
                XSLFAutoShape shape = slide.createAutoShape();
                shape.setAnchor(new Rectangle(10, 10, 100, 100));
                setDecorative(shape, val);
            }
            slide.createAutoShape();
            XSLFGroupShape group = slide.createGroup();

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFShape> shapes = pptIn.getSlides().get(0).getShapes();
                assertEquals(6, shapes.size());
                assertTrue(shapes.get(0).isDecorative());
                assertFalse(shapes.get(1).isDecorative());
                assertTrue(shapes.get(2).isDecorative());
                assertFalse(shapes.get(3).isDecorative());
                assertFalse(shapes.get(4).isDecorative());
                assertFalse(shapes.get(5).isDecorative());
            }
            assertNotNull(group);
        }
    }

    @Test
    void modifyVerifier() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            ppt.createSlide();
            assertFalse(ppt.hasModifyVerifier());
            CTModifyVerifier verifier = ppt.getCTPresentation().addNewModifyVerifier();
            verifier.setCryptAlgorithmSid(14);
            verifier.setSpinCount(100000);
            verifier.setSaltData(new byte[16]);
            verifier.setHashData(new byte[64]);
            assertTrue(ppt.hasModifyVerifier());
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertTrue(pptIn.hasModifyVerifier());
                assertEquals(100000, pptIn.getCTPresentation().getModifyVerifier().getSpinCount());

                assertTrue(pptIn.removeModifyVerifier());
                assertFalse(pptIn.removeModifyVerifier());
                try (XMLSlideShow pptOpen = XSLFTestDataSamples.writeOutAndReadBack(pptIn)) {
                    assertFalse(pptOpen.hasModifyVerifier());
                }
            }
        }
    }

    private static XMLSlideShow threeSlides() {
        XMLSlideShow ppt = new XMLSlideShow();
        for (int i = 1; i <= 3; i++) {
            XSLFTextBox box = ppt.createSlide().createTextBox();
            box.setAnchor(new Rectangle(40, 40, 500, 60));
            box.setText("Slide " + i);
        }
        return ppt;
    }

    @Test
    void createSections() throws IOException {
        try (XMLSlideShow ppt = threeSlides()) {
            // not the list of the presentation, whose order changes
            List<XSLFSlide> slides = new ArrayList<>(ppt.getSlides());
            XSLFSection intro = ppt.createSection("Intro");
            assertEquals(Collections.emptyList(), intro.getSlides());
            assertTrue(intro.getId().matches("\\{[0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}}"), intro.getId());
            intro.addSlide(slides.get(0));
            intro.addSlide(slides.get(1));
            XSLFSection body = ppt.createSection("Body");
            assertNotEquals(intro.getId(), body.getId());
            body.addSlide(slides.get(2));
            // a slide is in one section only
            body.addSlide(slides.get(1));
            body.setName("Main part");
            assertEquals(Collections.singletonList(slides.get(0)), intro.getSlides());
            assertEquals(Arrays.asList(slides.get(2), slides.get(1)), body.getSlides());

            // a new slide is the last of the presentation, and of the last section
            XSLFSlide fourth = ppt.createSlide();
            assertEquals("Main part", fourth.getSection().getName());

            try (XMLSlideShow other = new XMLSlideShow()) {
                XSLFSlide foreign = other.createSlide();
                assertThrows(IllegalArgumentException.class, () -> intro.addSlide(foreign));
            }

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFSlide> slidesIn = pptIn.getSlides();
                List<XSLFSection> sections = pptIn.getSections();
                assertEquals(Arrays.asList("Intro", "Main part"), names(sections));
                assertEquals(intro.getId(), sections.get(0).getId());
                assertEquals(Collections.singletonList(slidesIn.get(0)), sections.get(0).getSlides());
                // the slide that changed section was moved to the end of its new section
                assertEquals(Arrays.asList(slidesIn.get(1), slidesIn.get(2), slidesIn.get(3)), sections.get(1).getSlides());
                // the extension is the one PowerPoint writes
                String xml = pptIn.getCTPresentation().getExtLst().xmlText();
                assertTrue(xml.contains("uri=\"{521415D9-36F7-43E2-AB2F-B90AF26B5E84}\""), xml);
                assertEquals(1, pptIn.getCTPresentation().getExtLst().sizeOfExtArray());

                // the slides of a removed section go to the section before it, or after it for the first
                assertTrue(pptIn.removeSection(sections.get(0)));
                assertFalse(pptIn.removeSection(sections.get(0)));
                List<XSLFSection> left = pptIn.getSections();
                assertEquals(Collections.singletonList("Main part"), names(left));
                assertEquals(Arrays.asList(slidesIn.get(0), slidesIn.get(1), slidesIn.get(2), slidesIn.get(3)),
                        left.get(0).getSlides());

                XSLFSection end = pptIn.createSection("End");
                end.addSlide(slidesIn.get(3));
                assertTrue(pptIn.removeSection(end));
                assertEquals(4, pptIn.getSections().get(0).getSlides().size());
                assertSame(slidesIn.get(3), pptIn.getSections().get(0).getSlides().get(3));

                // without its only section, the presentation has no sections and no extension for them
                assertTrue(pptIn.removeSection(pptIn.getSections().get(0)));
                assertEquals(Collections.emptyList(), pptIn.getSections());
                assertEquals(0, pptIn.getCTPresentation().getExtLst().sizeOfExtArray());
                assertNull(slidesIn.get(0).getSection());
                try (XMLSlideShow pptNone = XSLFTestDataSamples.writeOutAndReadBack(pptIn)) {
                    assertEquals(Collections.emptyList(), pptNone.getSections());
                    assertEquals(4, pptNone.getSlides().size());
                }
            }
        }
    }

    @Test
    void sectionsOfPresentationSavedByPowerPoint() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("sections-replies-saved-by-powerpoint.pptx")) {
            XSLFSection end = ppt.createSection("End");
            end.addSlide(ppt.getSlides().get(2));
            XSLFSlide added = ppt.createSlide();
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFSlide> slides = pptIn.getSlides();
                List<XSLFSection> sections = pptIn.getSections();
                assertEquals(Arrays.asList("POI Intro", "POI Body", "End"), names(sections));
                assertEquals(Collections.singletonList(slides.get(1)), sections.get(1).getSlides());
                assertEquals(Arrays.asList(slides.get(2), slides.get(3)), sections.get(2).getSlides());
                // the guides PowerPoint has in the same extension list are kept
                assertTrue(pptIn.getCTPresentation().getExtLst().xmlText().contains("sldGuideLst"));
            }
            assertNotNull(added);
        }
    }

    @Test
    void markShapesAsDecorative() throws IOException {
        String uriOfPowerPoint;
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("sections-replies-saved-by-powerpoint.pptx")) {
            CTShape marked = (CTShape) ppt.getSlides().get(0).getShapes().get(2).getXmlObject();
            uriOfPowerPoint = marked.getNvSpPr().getCNvPr().getExtLst().getExtArray(0).getUri();
        }
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFAutoShape marked = slide.createAutoShape();
            marked.setDecorative(true);
            assertTrue(marked.isDecorative());
            // setting it again changes the element that is there
            marked.setDecorative(true);
            XSLFAutoShape unmarked = slide.createAutoShape();
            unmarked.setDecorative(true);
            unmarked.setDecorative(false);
            assertFalse(unmarked.isDecorative());
            XSLFAutoShape untouched = slide.createAutoShape();
            untouched.setDecorative(false);
            XSLFGroupShape group = slide.createGroup();
            group.setDecorative(true);

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFShape> shapes = pptIn.getSlides().get(0).getShapes();
                assertTrue(shapes.get(0).isDecorative());
                assertFalse(shapes.get(1).isDecorative());
                assertFalse(shapes.get(2).isDecorative());
                assertTrue(shapes.get(3).isDecorative());

                // as PowerPoint writes it
                CTOfficeArtExtension[] exts = ((CTShape) shapes.get(0).getXmlObject())
                        .getNvSpPr().getCNvPr().getExtLst().getExtArray();
                assertEquals(1, exts.length);
                assertEquals(uriOfPowerPoint, exts[0].getUri());
                String xml = exts[0].xmlText();
                assertTrue(xml.contains("decorative") && xml.contains("val=\"1\"")
                        && xml.contains("http://schemas.microsoft.com/office/drawing/2017/decorative"), xml);
                assertTrue(((CTShape) shapes.get(1).getXmlObject()).getNvSpPr().getCNvPr().getExtLst()
                        .getExtArray(0).xmlText().contains("val=\"0\""));
                // nothing is written for a shape that was never decorative
                assertFalse(((CTShape) shapes.get(2).getXmlObject()).getNvSpPr().getCNvPr().isSetExtLst());

                shapes.get(0).setDecorative(false);
                assertFalse(shapes.get(0).isDecorative());
            }
        }
    }

    @Test
    void createAndChangeTags() throws IOException {
        try (XMLSlideShow ppt = threeSlides()) {
            XSLFTags ofPresentation = ppt.createTags();
            assertSame(ofPresentation, ppt.createTags());
            ofPresentation.setTag("POI_FIRST", "1");
            ofPresentation.setTag("POI_SECOND", "two");
            ofPresentation.setTag("POI_FIRST", "one");
            assertThrows(IllegalArgumentException.class, () -> ofPresentation.setTag("POI_THIRD", null));

            XSLFSlide second = ppt.getSlides().get(1);
            XSLFTags ofSlide = second.createTags();
            assertSame(ofSlide, second.createTags());
            ofSlide.setTag("POI_SLIDE", "2");

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, pptIn.getTagsParts().size());
                XSLFTags read = pptIn.getTagsParts().get(0);
                assertEquals(Arrays.asList("POI_FIRST", "POI_SECOND"), new ArrayList<>(read.getTags().keySet()));
                assertEquals("one", read.getTag("POI_FIRST"));
                assertEquals("two", read.getTag("POI_SECOND"));
                // the presentation refers to its tags part, so creating finds it
                assertSame(read, pptIn.createTags());
                assertSame(read, pptIn.getRelationById(pptIn.getCTPresentation().getCustDataLst().getTags().getId()));

                assertEquals(Collections.emptyList(), pptIn.getSlides().get(0).getTagsParts());
                XSLFSlide secondIn = pptIn.getSlides().get(1);
                assertEquals(Collections.singletonMap("POI_SLIDE", "2"), secondIn.getTagsParts().get(0).getTags());
                assertSame(secondIn.getTagsParts().get(0), secondIn.createTags());
                assertNotEquals(read.getPackagePart().getPartName(),
                        secondIn.createTags().getPackagePart().getPartName());

                assertTrue(read.removeTag("POI_FIRST"));
                assertFalse(read.removeTag("POI_FIRST"));
                try (XMLSlideShow pptLess = XSLFTestDataSamples.writeOutAndReadBack(pptIn)) {
                    assertEquals(Collections.singletonMap("POI_SECOND", "two"), pptLess.getTagsParts().get(0).getTags());
                }
            }
        }
        // a presentation that has tags
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("bug65551.pptx")) {
            XSLFTags tags = ppt.createTags();
            assertSame(ppt.getTagsParts().get(0), tags);
            tags.setTag("POI", "added");
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, pptIn.getTagsParts().size());
                assertEquals("0", pptIn.getTagsParts().get(0).getTag("THINKCELLUNDODONOTDELETE"));
                assertEquals("added", pptIn.getTagsParts().get(0).getTag("POI"));
            }
        }
    }

    @Test
    void changeShowAndViewProperties() throws IOException {
        try (XMLSlideShow ppt = threeSlides()) {
            XSLFPresentationProperties properties = ppt.getPresentationProperties();
            properties.setShowType(ShowType.BROWSE);
            properties.setShowType(ShowType.KIOSK);
            properties.setLoop(true);
            properties.setShowNarration(true);
            properties.setShowAnimation(false);
            properties.setUseTimings(false);
            ppt.getViewProperties().setLastView(STViewType.SLD_SORTER_VIEW);
            ppt.getViewProperties().setShowComments(false);

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFPresentationProperties read = pptIn.getPresentationProperties();
                assertEquals(ShowType.KIOSK, read.getShowType());
                assertFalse(read.getCTPresentationProperties().getShowPr().isSetBrowse());
                assertTrue(read.isLoop());
                assertTrue(read.isShowNarration());
                assertFalse(read.isShowAnimation());
                assertFalse(read.isUseTimings());
                assertEquals(STViewType.SLD_SORTER_VIEW, pptIn.getViewProperties().getLastView());
                assertFalse(pptIn.getViewProperties().isShowComments());

                read.setShowType(ShowType.PRESENTER);
                assertEquals(ShowType.PRESENTER, read.getShowType());
                assertTrue(read.getCTPresentationProperties().getShowPr().isSetPresent());
                assertFalse(read.getCTPresentationProperties().getShowPr().isSetKiosk());
            }
        }
    }

    @Test
    void createCommentsAndReplies() throws IOException {
        try (XMLSlideShow ppt = threeSlides()) {
            XSLFSlide first = ppt.getSlides().get(0);
            assertNull(ppt.getCommentAuthors());
            XSLFComment question = first.createComment("Alice Author", "A question");
            question.setOffset(new Point2D.Double(100, 50));
            XSLFComment answer = question.createReply("Bob Builder", "An answer");
            // a reply to a reply is in the same thread
            XSLFComment more = answer.createReply("Alice Author", "More");
            XSLFComment other = ppt.getSlides().get(2).createComment("Bob Builder", "On the third slide");
            assertNotNull(ppt.getCommentAuthors());
            assertEquals(Arrays.asList("An answer", "More"), texts(question.getReplies()));
            assertSame(question.getCTComment(), more.getParent().getCTComment());
            assertFalse(other.isReply());

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFComment> comments = pptIn.getSlides().get(0).getComments();
                assertEquals(Arrays.asList("A question", "An answer", "More"), texts(comments));
                // reading the comments again finds their authors again
                comments = pptIn.getSlides().get(0).getComments();
                XSLFComment questionIn = comments.get(0);
                assertEquals("Alice Author", questionIn.getAuthor());
                assertEquals("AA", questionIn.getAuthorInitials());
                assertEquals(new Point2D.Double(100, 50), questionIn.getOffset());
                assertFalse(questionIn.isReply());
                assertEquals(Arrays.asList("An answer", "More"), texts(questionIn.getReplies()));
                assertEquals("Bob Builder", comments.get(1).getAuthor());
                assertEquals(new Point2D.Double(100, 50), comments.get(2).getOffset());

                // the index of a comment counts the comments of its author in the presentation
                assertEquals(1, questionIn.getIndex());
                assertEquals(1, comments.get(1).getIndex());
                assertEquals(2, comments.get(2).getIndex());
                XSLFComment otherIn = pptIn.getSlides().get(2).getComments().get(0);
                assertEquals(2, otherIn.getIndex());
                assertEquals(Collections.emptyList(), pptIn.getSlides().get(1).getComments());

                CTCommentAuthor[] authors = pptIn.getCommentAuthors().getCTCommentAuthorsList().getCmAuthorArray();
                assertEquals(2, authors.length);
                assertEquals(2, authors[0].getLastIdx());
                assertEquals(0, authors[0].getClrIdx());
                assertEquals("BB", authors[1].getInitials());
                assertEquals(2, authors[1].getLastIdx());
                assertEquals(1, authors[1].getClrIdx());

                // as PowerPoint, the date has no zone, and the bias says how far it is from UTC
                String dt = questionIn.getCTComment().xgetDt().getStringValue();
                assertTrue(dt.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?"), dt);
                assertNotNull(questionIn.getTimeZoneBias());
                assertNotNull(questionIn.getDate());
                assertTrue(pptIn.getPackage().containPart(PackagingURIHelper.createPartName("/ppt/comments/comment2.xml")));
            } catch (InvalidFormatException e) {
                throw new IOException(e);
            }
        }
    }

    @Test
    void changeAuthorOfComment() throws IOException {
        try (XMLSlideShow ppt = threeSlides()) {
            XSLFSlide slide = ppt.getSlides().get(0);
            XSLFComment first = slide.createComment("Alice Author", "First");
            XSLFComment reply = first.createReply("Alice Author", "Reply to first");
            XSLFComment second = slide.createComment("Bob Builder", "Second");
            XSLFComment replyToSecond = second.createReply("Alice Author", "Reply to second");
            assertEquals(1, first.getIndex());
            assertEquals(1, second.getIndex());

            // the same author: nothing changes
            first.setAuthor("Alice Author");
            assertEquals(1, first.getIndex());

            // with its old index, the comment would be taken for the other comment of Bob
            first.setAuthor("Bob Builder");
            assertEquals("Bob Builder", first.getAuthor());
            assertEquals(2, first.getIndex());
            assertEquals(Arrays.asList("Reply to first"), texts(first.getReplies()));
            assertEquals(Arrays.asList("Reply to second"), texts(second.getReplies()));
            assertSame(first.getCTComment(), reply.getParent().getCTComment());
            assertSame(second.getCTComment(), replyToSecond.getParent().getCTComment());

            // an author that is new to the presentation
            second.setAuthor("Carol Coder");
            assertEquals(1, second.getIndex());
            assertEquals(Arrays.asList("Reply to second"), texts(second.getReplies()));

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFComment> comments = pptIn.getSlides().get(0).getComments();
                assertEquals("Bob Builder", comments.get(0).getAuthor());
                assertEquals(Arrays.asList("Reply to first"), texts(comments.get(0).getReplies()));
                assertEquals("Carol Coder", comments.get(2).getAuthor());
                assertEquals("CC", comments.get(2).getAuthorInitials());
                assertEquals(Arrays.asList("Reply to second"), texts(comments.get(2).getReplies()));
                CTCommentAuthor[] authors = pptIn.getCommentAuthors().getCTCommentAuthorsList().getCmAuthorArray();
                assertEquals(3, authors.length);
                assertEquals(2, authors[1].getLastIdx());
                assertEquals(1, authors[2].getLastIdx());
            }
        }
    }

    @Test
    void removeComments() throws IOException {
        try (XMLSlideShow ppt = threeSlides()) {
            XSLFSlide slide = ppt.getSlides().get(0);
            XSLFComment first = slide.createComment("Alice Author", "First");
            first.createReply("Bob Builder", "Reply 1");
            XSLFComment reply2 = first.createReply("Alice Author", "Reply 2");
            XSLFComment second = slide.createComment("Bob Builder", "Second");
            second.createReply("Alice Author", "Reply to second");
            XSLFComment elsewhere = ppt.getSlides().get(1).createComment("Alice Author", "Elsewhere");

            assertFalse(slide.removeComment(elsewhere));
            assertFalse(slide.removeComment(null));
            assertFalse(ppt.getSlides().get(2).removeComment(first));

            // a reply goes alone
            assertTrue(slide.removeComment(reply2));
            assertFalse(slide.removeComment(reply2));
            assertEquals(Arrays.asList("First", "Reply 1", "Second", "Reply to second"), texts(slide.getComments()));
            // a comment goes with its replies, one read again as well as the one created
            assertTrue(slide.removeComment(slide.getComments().get(0)));
            assertEquals(Arrays.asList("Second", "Reply to second"), texts(slide.getComments()));

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFSlide slideIn = pptIn.getSlides().get(0);
                assertEquals(Arrays.asList("Second", "Reply to second"), texts(slideIn.getComments()));
                String partName = slideIn.getCommentsPart().getPackagePart().getPartName().getName();
                assertTrue(slideIn.removeComment(slideIn.getComments().get(0)));
                // the part goes with the last comment
                assertNull(slideIn.getCommentsPart());
                assertEquals(Collections.emptyList(), slideIn.getComments());
                // and a comment can be added again
                slideIn.createComment("Alice Author", "Again");
                assertTrue(pptIn.getSlides().get(1).removeComment(pptIn.getSlides().get(1).getComments().get(0)));
                try (XMLSlideShow pptIn2 = XSLFTestDataSamples.writeOutAndReadBack(pptIn)) {
                    assertEquals(Arrays.asList("Again"), texts(pptIn2.getSlides().get(0).getComments()));
                    assertNull(pptIn2.getSlides().get(1).getCommentsPart());
                    int parts = 0;
                    for (PackagePart part : pptIn2.getPackage().getParts()) {
                        if (part.getPartName().getName().startsWith("/ppt/comments/")) {
                            parts++;
                        }
                    }
                    assertEquals(1, parts, partName);
                }
            } catch (InvalidFormatException e) {
                throw new IOException(e);
            }
        }
    }

    @Test
    void commentsAsThreadedComments() throws IOException {
        try (XMLSlideShow ppt = threeSlides()) {
            XSLFSlide slide = ppt.getSlides().get(0);
            XSLFComment question = slide.createComment("Alice Author", "A question");
            question.createReply("Bob Builder", "An answer");

            List<ThreadedComment> threads = new ArrayList<>();
            for (XSLFComment comment : slide.getComments()) {
                if (!comment.isReply()) {
                    threads.add(comment.asThreadedComment());
                }
            }
            assertEquals(1, threads.size());
            ThreadedComment thread = threads.get(0);
            assertEquals("0:1", thread.getId());
            assertEquals("Alice Author", thread.getAuthor());
            assertEquals("A question", thread.getText());
            assertNotNull(thread.getLocalDateTime());
            assertFalse(thread.isReply());
            assertFalse(thread.isResolved());
            assertNull(thread.getParent());
            assertEquals(1, thread.getReplies().size());
            ThreadedComment answer = thread.getReplies().get(0);
            assertEquals("1:1", answer.getId());
            assertEquals("Bob Builder", answer.getAuthor());
            assertTrue(answer.isReply());
            assertEquals("0:1", answer.getParent().getId());

            // the view shows changes to the comment
            question.setText("Another question");
            assertEquals("Another question", thread.getText());
        }
    }

    private static List<String> texts(List<XSLFComment> comments) {
        List<String> texts = new ArrayList<>();
        for (XSLFComment comment : comments) {
            texts.add(comment.getText());
        }
        return texts;
    }

    /**
     * Changes to comments of the older kind were not saved, as their parts were never written
     */
    @Test
    void changeCommentsOfPresentationSavedByPowerPoint() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("sections-replies-saved-by-powerpoint.pptx")) {
            List<XSLFComment> comments = ppt.getSlides().get(1).getComments();
            comments.get(0).setText("POI question, changed");
            comments.get(3).createReply("Carol Critic", "Reply added by POI");
            comments.get(3).createReply("Alice Author", "And one by an author who is there");
            ppt.getSlides().get(2).createComment("Carol Critic", "A new thread");

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                List<XSLFComment> read = pptIn.getSlides().get(1).getComments();
                assertEquals(7, read.size());
                assertEquals("POI question, changed", read.get(0).getText());
                assertEquals(2, read.get(0).getReplies().size());

                // the reply PowerPoint added, then the two of POI, written the same way
                XSLFComment separate = read.get(3);
                List<XSLFComment> replies = separate.getReplies();
                assertEquals(3, replies.size());
                assertEquals("Reply added in PowerPoint", replies.get(0).getText().trim());
                assertEquals("Reply added by POI", replies.get(1).getText());
                assertEquals("Carol Critic", replies.get(1).getAuthor());
                assertEquals("CC", replies.get(1).getAuthorInitials());
                assertEquals(1, replies.get(1).getIndex());
                assertEquals("Alice Author", replies.get(2).getAuthor());
                // Alice had two comments
                assertEquals(3, replies.get(2).getIndex());
                String ofPowerPoint = replies.get(0).getCTComment().getExtLst().xmlText()
                        .replaceAll("timeZoneBias=\"-?\\d+\"", "timeZoneBias=\"\"");
                String ofPoi = replies.get(1).getCTComment().getExtLst().xmlText()
                        .replaceAll("timeZoneBias=\"-?\\d+\"", "timeZoneBias=\"\"");
                assertEquals(ofPowerPoint, ofPoi);

                CTCommentAuthor[] authors = pptIn.getCommentAuthors().getCTCommentAuthorsList().getCmAuthorArray();
                assertEquals(4, authors.length);
                assertEquals(3, authors[0].getLastIdx());
                assertEquals("Carol Critic", authors[3].getName());
                assertEquals(4, authors[3].getId());
                assertEquals(2, authors[3].getLastIdx());
                assertEquals(3, authors[3].getClrIdx());
                // what PowerPoint has about its own author is kept
                assertTrue(authors[2].xmlText().contains("presenceInfo"));

                XSLFComment thread = pptIn.getSlides().get(2).getComments().get(0);
                assertEquals("A new thread", thread.getText());
                assertEquals(2, thread.getIndex());
            }
        }
    }
}
