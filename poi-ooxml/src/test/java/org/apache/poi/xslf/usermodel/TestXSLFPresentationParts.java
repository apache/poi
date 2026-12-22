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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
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
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.apache.poi.xslf.usermodel.XSLFPresentationProperties.ShowType;
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOfficeArtExtension;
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
            // changing the presentation keeps the sections
            ppt.createSlide();
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                checkSections65551(pptIn);
                assertNull(pptIn.getSlides().get(1).getSection());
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

            // a slide that is removed is no longer in its section, though the section still lists its id
            XSLFSlide second = ppt.getSlides().get(1);
            ppt.removeSlide(0);
            assertEquals(27, sections.get(0).getSlides().size());
            assertSame(second, sections.get(0).getSlides().get(0));
            assertEquals(28, sections.get(0).getCTSection().getSldIdLst().sizeOfSldIdArray());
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
            }
        }
    }
}
