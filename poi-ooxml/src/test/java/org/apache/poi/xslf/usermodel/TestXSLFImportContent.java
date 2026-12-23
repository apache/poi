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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What {@link XSLFSlide#importContent(XSLFSheet)} copies of a slide, apart from its shapes
 */
public class TestXSLFImportContent {
    private static final Pattern REL_IDS = Pattern.compile(" r:(\\w+)=\"([^\"]*)\"");
    private static final Pattern ELEMENT = Pattern.compile("<([\\w:]+)( [^<>]*)?>");

    /**
     * The relationships that the xml of a sheet refers to, and that are not there or are to
     * something of another kind than the element is for
     */
    static List<String> badRelationships(XSLFSheet sheet) throws InvalidFormatException {
        List<String> bad = new ArrayList<>();
        PackagePart part = sheet.getPackagePart();
        Matcher element = ELEMENT.matcher(sheet.getXmlObject().xmlText());
        while (element.find()) {
            if (element.group(2) == null) {
                continue;
            }
            Matcher m = REL_IDS.matcher(element.group(2));
            while (m.find()) {
                String name = element.group(1).replaceFirst("^\\w+:", "");
                String attribute = m.group(1);
                String id = m.group(2);
                if (id.isEmpty()) {
                    continue;
                }
                PackageRelationship rel = part.getRelationship(id);
                String type = rel == null ? "none" : rel.getRelationshipType().replaceFirst(".*/", "");
                String expected = expectedType(name, attribute);
                boolean ok = rel != null && (expected == null || expected.contains("|" + type + "|"));
                if (ok && rel.getTargetMode() != TargetMode.EXTERNAL && !part.getPackage().containPart(
                        PackagingURIHelper.createPartName(rel.getTargetURI()))) {
                    ok = false;
                    type = "missing part";
                }
                if (!ok) {
                    bad.add(name + " r:" + attribute + " -> " + type);
                }
            }
        }
        return bad;
    }

    private static String expectedType(String element, String attribute) {
        return switch (element) {
            case "blip", "svgBlip" -> "|image|";
            case "imgLayer" -> "|hdphoto|image|";
            case "hlinkClick", "hlinkHover", "hlinkMouseOver" -> "|hyperlink|slide|";
            case "chart" -> "|chart|chartEx|";
            case "oleObj" -> "|oleObject|package|";
            case "videoFile" -> "|video|";
            case "audioFile" -> "|audio|";
            case "media" -> "|media|";
            case "relIds" -> switch (attribute) {
                case "dm" -> "|diagramData|";
                case "lo" -> "|diagramLayout|";
                case "qs" -> "|diagramQuickStyle|";
                default -> "|diagramColors|";
            };
            default -> null;
        };
    }

    /**
     * Slides with diagrams, video, audio, OLE objects, links in tables and linked pictures:
     * what a copy refers to is there, in another presentation and in the same one
     */
    @ParameterizedTest
    @ValueSource(strings = {"60810.pptx", "customGeo.pptx", "EmbeddedVideo.pptx", "EmbeddedAudio.pptx",
        "bug54570.pptx", "shapes.pptx", "56812.pptx", "2411-Performance_Up.pptx", "bug62513.pptx"})
    void copiesReferToWhatIsThere(String file) throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument(file); XMLSlideShow dst = new XMLSlideShow()) {
            int slides = src.getSlides().size();
            for (XSLFSlide slide : new ArrayList<>(src.getSlides())) {
                assertEquals(Collections.emptyList(), badRelationships(slide), "source");
                assertEquals(Collections.emptyList(), badRelationships(dst.createSlide().importContent(slide)));
                assertEquals(Collections.emptyList(), badRelationships(src.createSlide().importContent(slide)));
            }
            for (XMLSlideShow ppt : new XMLSlideShow[]{dst, src}) {
                try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                    assertEquals(ppt == dst ? slides : 2 * slides, back.getSlides().size());
                    for (XSLFSlide slide : back.getSlides()) {
                        assertEquals(Collections.emptyList(), badRelationships(slide));
                        assertNotNull(slide.getShapes());
                    }
                }
            }
        }
    }

    @Test
    void diagramsHaveTheirOwnParts() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("60810.pptx"); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide withDiagram = src.getSlides().get(7);
            // twice: the parts of the second copy have the names of those of the first
            dst.createSlide().importContent(withDiagram);
            dst.createSlide().importContent(withDiagram);
            src.createSlide().importContent(withDiagram);
            for (XMLSlideShow ppt : new XMLSlideShow[]{dst, src}) {
                try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                    List<XSLFSlide> slides = back.getSlides();
                    List<String> dataParts = new ArrayList<>();
                    for (XSLFSlide slide : ppt == dst ? slides : Arrays.asList(slides.get(7), slides.get(slides.size() - 1))) {
                        PackagePart part = slide.getPackagePart();
                        PackageRelationship data = part.getRelationshipsByType(
                                "http://schemas.openxmlformats.org/officeDocument/2006/relationships/diagramData").getRelationship(0);
                        assertNotNull(data);
                        PackagePart dataPart = part.getRelatedPart(data);
                        assertFalse(dataParts.contains(dataPart.getPartName().getName()));
                        dataParts.add(dataPart.getPartName().getName());
                        // the data says which relationship of the slide is to the drawing
                        String xml;
                        try (InputStream is = dataPart.getInputStream()) {
                            xml = new String(IOUtils.toByteArray(is), java.nio.charset.StandardCharsets.UTF_8);
                        }
                        Matcher m = Pattern.compile("dataModelExt[^>]* relId=\"([^\"]+)\"").matcher(xml);
                        assertTrue(m.find(), xml.length() + " chars");
                        assertTrue(xml.indexOf("<?xml", 1) < 0, "written once");
                        PackageRelationship drawing = part.getRelationship(m.group(1));
                        assertNotNull(drawing, m.group(1));
                        assertTrue(drawing.getRelationshipType().endsWith("/diagramDrawing"), drawing.getRelationshipType());
                        assertTrue(back.getPackage().containPart(part.getRelatedPart(drawing).getPartName()));
                        // and the diagram is read
                        assertTrue(slide.getShapes().stream().anyMatch(sh -> sh instanceof XSLFDiagram));
                    }
                    assertEquals(2, dataParts.size());
                }
            }
        }
    }

    @Test
    void videoIsCopied() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("EmbeddedVideo.pptx"); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide = src.getSlides().get(0);
            dst.createSlide().importContent(slide);
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                XSLFSlide copy = back.getSlides().get(0);
                XSLFPictureShape video = (XSLFPictureShape) copy.getShapes().stream()
                        .filter(sh -> sh instanceof XSLFPictureShape).findFirst().orElseThrow();
                assertTrue(video.isVideoFile());
                PackagePart part = copy.getPackagePart();
                PackagePart media = null;
                int relationships = 0;
                for (PackageRelationship rel : part.getRelationships()) {
                    if (rel.getRelationshipType().endsWith("/video") || rel.getRelationshipType().endsWith("/media")) {
                        relationships++;
                        // one part for both
                        assertTrue(media == null || media == part.getRelatedPart(rel));
                        media = part.getRelatedPart(rel);
                    }
                }
                assertEquals(2, relationships);
                PackagePart srcMedia = slide.getPackagePart().getRelatedPart(slide.getPackagePart()
                        .getRelationshipsByType("http://schemas.microsoft.com/office/2007/relationships/media").getRelationship(0));
                try (InputStream a = srcMedia.getInputStream(); InputStream b = media.getInputStream()) {
                    assertArrayEquals(IOUtils.toByteArray(a), IOUtils.toByteArray(b));
                }
            }
        }
    }

    @Test
    void hiddenSlideTransitionAndAnimations() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("2411-Performance_Up.pptx");
             XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide hidden = src.getSlides().get(12);
            assertFalse(hidden.getXmlObject().getShow());
            XSLFSlide animated = null;
            for (XSLFSlide slide : src.getSlides()) {
                String xml = slide.getXmlObject().xmlText();
                if (xml.contains("<p:animEffect") || xml.contains("<p:anim ")) {
                    animated = slide;
                    break;
                }
            }
            assertNotNull(animated);
            XSLFSlide copy = dst.createSlide().importContent(hidden);
            assertFalse(copy.getXmlObject().getShow());
            assertTrue(copy.getXmlObject().isSetTransition());
            // a slide that is not hidden over one that is
            copy.importContent(animated);
            assertTrue(copy.getXmlObject().getShow());

            dst.createSlide().importContent(hidden);
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                XSLFSlide first = back.getSlides().get(0);
                assertTrue(first.getXmlObject().getShow());
                assertEquals(animated.getXmlObject().getTiming().xmlText().replaceAll(" xmlns:\\w+=\"[^\"]*\"", ""),
                        first.getXmlObject().getTiming().xmlText().replaceAll(" xmlns:\\w+=\"[^\"]*\"", ""));
                // the animations are of shapes that are there
                Matcher m = Pattern.compile("spid=\"(\\d+)\"").matcher(first.getXmlObject().getTiming().xmlText());
                assertTrue(m.find());
                assertTrue(first.getXmlObject().getCSld().xmlText().contains(" id=\"" + m.group(1) + "\""));
                assertFalse(back.getSlides().get(1).getXmlObject().getShow());
            }
        }
    }

    @Test
    void transitionInAlternateContent() throws Exception {
        String transition = "<mc:AlternateContent xmlns:mc=\"http://schemas.openxmlformats.org/markup-compatibility/2006\""
            + " xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\">"
            + "<mc:Choice Requires=\"p14\"><p:transition spd=\"slow\" p14:dur=\"2000\""
            + " xmlns:p14=\"http://schemas.microsoft.com/office/powerpoint/2010/main\"><p14:prism/></p:transition></mc:Choice>"
            + "<mc:Fallback><p:transition spd=\"slow\"><p:fade/></p:transition></mc:Fallback></mc:AlternateContent>";
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide = src.createSlide();
            try (org.apache.xmlbeans.XmlCursor cur = slide.getXmlObject().newCursor();
                 org.apache.xmlbeans.XmlCursor from = org.apache.xmlbeans.XmlObject.Factory.parse(transition).newCursor()) {
                cur.toEndToken();
                from.toFirstChild();
                from.copyXml(cur);
                // as PowerPoint, the prefix is declared on the slide
                cur.toParent();
                cur.toNextToken();
                cur.insertNamespace("p14", "http://schemas.microsoft.com/office/powerpoint/2010/main");
            }
            try (XMLSlideShow srcBack = XSLFTestDataSamples.writeOutAndReadBack(src)) {
                XSLFSlide copy = dst.createSlide().importContent(srcBack.getSlides().get(0));
                // again, which replaces the transition
                copy.importContent(srcBack.getSlides().get(0));
                try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                    PackagePart part = back.getSlides().get(0).getPackagePart();
                    String xml;
                    try (InputStream is = part.getInputStream()) {
                        xml = new String(IOUtils.toByteArray(is), java.nio.charset.StandardCharsets.UTF_8);
                    }
                    assertEquals(2, xml.split("<mc:AlternateContent", -1).length, xml);
                    assertTrue(xml.contains("Requires=\"p14\""), xml);
                    // the prefix that is required is declared before it is
                    int declared = xml.indexOf("xmlns:p14=");
                    assertTrue(declared > 0 && declared < xml.indexOf("Requires=\"p14\""), xml);
                    assertTrue(xml.indexOf("</p:clrMapOvr>") < xml.indexOf("<mc:AlternateContent")
                            || xml.indexOf("<p:clrMapOvr") < xml.indexOf("<mc:AlternateContent"), xml);
                }
            }
        }
    }

    @Test
    void commentsAndReplies() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("sections-replies-saved-by-powerpoint.pptx");
             XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide = src.getSlides().get(1);
            List<XSLFComment> comments = slide.getComments();
            assertTrue(comments.stream().anyMatch(XSLFComment::isReply));
            dst.createSlide().importContent(src.getSlides().get(0));
            XSLFSlide second = dst.createSlide();
            second.createComment("Someone", "A comment that the copied slide does not have");
            second.importContent(slide);
            // again: the comments are replaced, not added to
            second.importContent(slide);
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(src.getSlides().get(0).getComments().size(), back.getSlides().get(0).getComments().size());
                List<XSLFComment> copies = back.getSlides().get(1).getComments();
                assertEquals(comments.size(), copies.size());
                for (int i = 0; i < comments.size(); i++) {
                    XSLFComment comment = comments.get(i);
                    XSLFComment copy = copies.get(i);
                    assertEquals(comment.getText(), copy.getText());
                    assertEquals(comment.getAuthor(), copy.getAuthor());
                    assertEquals(comment.getDate(), copy.getDate());
                    assertEquals(comment.getCTComment().xgetDt().getStringValue(), copy.getCTComment().xgetDt().getStringValue());
                    assertEquals(comment.getTimeZoneBias(), copy.getTimeZoneBias());
                    assertEquals(comment.getOffset(), copy.getOffset());
                    assertEquals(comment.isReply(), copy.isReply());
                    assertEquals(comment.getReplies().size(), copy.getReplies().size());
                    if (comment.isReply()) {
                        assertEquals(comment.getParent().getText(), copy.getParent().getText());
                    }
                }
            }
        }
    }

    @Test
    void modernComments() throws Exception {
        try (XMLSlideShow src = TestXSLFModernComments.createPresentation(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide = src.getSlides().get(0);
            // a link in the text of a comment is a relationship of the comments part
            XSLFModernComments srcPart = slide.getModernCommentsParts().get(0);
            String linkId = srcPart.getPackagePart().addExternalRelationship(
                    "https://poi.apache.org/", PackageRelationshipTypes.HYPERLINK_PART).getId();
            srcPart.getCTCommentList().getCmArray(0).getTxBody().getPArray(0).getRArray(0)
                    .addNewRPr().addNewHlinkClick().setId(linkId);

            try (XMLSlideShow saved = XSLFTestDataSamples.writeOutAndReadBack(src)) {
                slide = saved.getSlides().get(0);
                List<XSLFModernComment> comments = slide.getModernComments();
                assertEquals(3, comments.size());

                dst.createSlide();
                XSLFSlide copy = dst.createSlide();
                copy.createModernComment("Someone", "A comment that the copied slide does not have");
                copy.importContent(slide);
                // again: the comments are replaced, not added to
                copy.importContent(slide);
                // and a copy in the presentation of the slide
                XSLFSlide same = saved.createSlide().importContent(slide);
                assertEquals(3, same.getModernComments().size());
                assertEquals(2, saved.getAuthors().getCTAuthorList().sizeOfAuthorArray());

                try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst);
                     XMLSlideShow savedBack = XSLFTestDataSamples.writeOutAndReadBack(saved)) {
                    for (XSLFSlide copied : Arrays.asList(back.getSlides().get(1), savedBack.getSlides().get(2))) {
                        assertEquals(1, copied.getModernCommentsParts().size());
                        List<XSLFModernComment> copies = copied.getModernComments();
                        assertEquals(comments.size(), copies.size());
                        for (int i = 0; i < comments.size(); i++) {
                            XSLFModernComment comment = comments.get(i);
                            XSLFModernComment copyOf = copies.get(i);
                            assertModernCommentCopy(comment, copyOf);
                            assertEquals(comment.getOffset(), copyOf.getOffset());
                            assertEquals(comment.getReplies().size(), copyOf.getReplies().size());
                            for (int j = 0; j < comment.getReplies().size(); j++) {
                                assertModernCommentCopy(comment.getReplies().get(j), copyOf.getReplies().get(j));
                            }
                            // the comment is on the slide it was copied to
                            String xml = copyOf.getCTComment().xmlText();
                            long slideId = copied.getSlideShow().getSlideId(copied);
                            assertTrue(xml.contains("sldMk cId=\"0\" sldId=\"" + slideId + "\""), xml);
                        }
                        // the link of the first comment
                        PackagePart part = copied.getModernCommentsParts().get(0).getPackagePart();
                        String id = copies.get(0).getCTComment().getTxBody().getPArray(0).getRArray(0)
                                .getRPr().getHlinkClick().getId();
                        assertEquals("https://poi.apache.org/", part.getRelationship(id).getTargetURI().toString());
                        assertEquals(1, part.getRelationships().size());
                    }
                    // the authors that the slide has comments of are copied, as they are
                    assertEquals("AA", back.getAuthors().getAuthorByName("Alice Author").getInitials());
                    assertEquals(saved.getAuthors().getAuthorByName("Bob Builder").getId(),
                            back.getAuthors().getAuthorByName("Bob Builder").getId());
                    // the author of the comment that was replaced stays
                    assertEquals(3, back.getAuthors().getCTAuthorList().sizeOfAuthorArray());
                    assertTrue(back.getSlides().get(0).getModernComments().isEmpty());
                }
            }
        }
    }

    private static void assertModernCommentCopy(XSLFModernComment comment, XSLFModernComment copy) {
        assertEquals(comment.getText(), copy.getText());
        assertEquals(comment.getAuthorId(), copy.getAuthorId());
        assertEquals(comment.getAuthor(), copy.getAuthor());
        assertEquals(comment.getCreated(), copy.getCreated());
        assertEquals(comment.isResolved(), copy.isResolved());
        assertNotEquals(comment.getId(), copy.getId());
    }

    /**
     * A field, such as the number of the slide, and a line break are copied as what they are,
     * in their place among the runs of text
     */
    @Test
    void fieldsAndLineBreaks() throws Exception {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide slide = src.createSlide();
            XSLFTextParagraph paragraph = slide.createTextBox().addNewTextParagraph();
            paragraph.addNewTextRun().setText("Slide ");
            org.openxmlformats.schemas.drawingml.x2006.main.CTTextField field = paragraph.getXmlObject().addNewFld();
            field.setId("{0BCF4CF0-FC16-4396-9963-C847D5FF9E1F}");
            field.setType("slidenum");
            field.addNewRPr().setLang("en-US");
            field.setT("1");
            paragraph.addLineBreak();
            paragraph.addNewTextRun().setText("after the break");
            // read again, so that the paragraph has the field among its runs
            try (XMLSlideShow saved = XSLFTestDataSamples.writeOutAndReadBack(src)) {
                XSLFSlide copy = dst.createSlide().importContent(saved.getSlides().get(0));
                try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                    for (XSLFSlide read : Arrays.asList(copy, back.getSlides().get(0))) {
                        List<XSLFTextParagraph> paragraphs = ((XSLFTextShape) read.getShapes().get(0)).getTextParagraphs();
                        XSLFTextParagraph p = paragraphs.get(paragraphs.size() - 1);
                        String xml = p.getXmlObject().xmlText();
                        assertEquals("Slide 1\nafter the break", p.getText());
                        assertEquals(1, p.getXmlObject().sizeOfFldArray(), xml);
                        assertEquals(1, p.getXmlObject().sizeOfBrArray(), xml);
                        assertEquals(2, p.getXmlObject().sizeOfRArray(), xml);
                        assertEquals("slidenum", p.getXmlObject().getFldArray(0).getType());
                        // in the order they were in
                        assertTrue(xml.matches("(?s).*<a:r>.*<a:fld .*<a:br>.*<a:r>.*"), xml);
                        assertFalse(xml.contains("<a:r "), xml);
                    }
                }
            }
        }
    }

    private static final Pattern SLIDE_LINK = Pattern.compile("<a:hlink(?:Click|Hover|MouseOver) [^>]*r:id=\"([^\"]+)\"");

    /**
     * The slides that the links of a slide are to, as their place in the presentation
     */
    private static List<Integer> linkedSlides(XSLFSlide slide) throws InvalidFormatException {
        List<Integer> linked = new ArrayList<>();
        PackagePart part = slide.getPackagePart();
        Matcher link = SLIDE_LINK.matcher(slide.getXmlObject().xmlText());
        while (link.find()) {
            PackageRelationship rel = part.getRelationship(link.group(1));
            assertNotNull(rel, link.group());
            if (XSLFRelation.SLIDE.getRelation().equals(rel.getRelationshipType())) {
                PackagePart target = part.getRelatedPart(rel);
                int index = -1;
                List<XSLFSlide> slides = slide.getSlideShow().getSlides();
                for (int i = 0; i < slides.size(); i++) {
                    if (slides.get(i).getPackagePart() == target) {
                        index = i;
                    }
                }
                assertTrue(index >= 0, "a link to a slide that is not of the presentation");
                linked.add(index);
            }
        }
        return linked;
    }

    /**
     * A link to a slide becomes a link to the copy of that slide, in whichever order the
     * slides are copied
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void linksToSlides(boolean inOrder) throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("keyframes.pptx"); XMLSlideShow dst = new XMLSlideShow()) {
            int count = src.getSlides().size();
            // a slide that is not copied, so that the names of the parts differ
            dst.createSlide();
            List<XSLFSlide> copies = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                copies.add(dst.createSlide());
            }
            int links = 0;
            for (int i = 0; i < count; i++) {
                int index = inOrder ? i : count - 1 - i;
                copies.get(index).importContent(src.getSlides().get(index));
            }
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                for (XMLSlideShow ppt : Arrays.asList(dst, back)) {
                    for (int i = 0; i < count; i++) {
                        List<Integer> expected = new ArrayList<>();
                        for (int linked : linkedSlides(src.getSlides().get(i))) {
                            expected.add(linked + 1);
                        }
                        links += expected.size();
                        XSLFSlide copy = ppt.getSlides().get(i + 1);
                        assertEquals(expected, linkedSlides(copy), "slide " + i);
                        assertEquals(Collections.emptyList(), badRelationships(copy));
                    }
                }
            }
            assertTrue(links > 10, "links: " + links);
        }
    }

    /**
     * A link to a slide that is not copied yet becomes a link to the copy when the slide is
     * copied, and is dropped if it is not copied by the time that the presentation is written
     */
    @Test
    void linksToSlidesThatAreNotCopied() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("keyframes.pptx"); XMLSlideShow dst = new XMLSlideShow()) {
            // a slide with links to another slide
            XSLFSlide slide = null;
            for (XSLFSlide each : src.getSlides()) {
                List<Integer> linked = linkedSlides(each);
                if (!linked.isEmpty() && !linked.contains(src.getSlides().indexOf(each))) {
                    slide = each;
                    break;
                }
            }
            assertNotNull(slide);
            List<Integer> linked = linkedSlides(slide);
            int links = linked.size();
            assertEquals(1, linked.stream().distinct().count());

            // slides with the part names of those of the other presentation are not its slides
            for (int i = 0; i < src.getSlides().size(); i++) {
                dst.createSlide();
            }
            XSLFSlide first = dst.createSlide().importContent(slide);
            int firstIndex = dst.getSlides().indexOf(first);
            assertEquals(Collections.nCopies(links, firstIndex), linkedSlides(first));

            // the slide it links to is copied
            XSLFSlide target = dst.createSlide().importContent(src.getSlides().get(linked.get(0)));
            int targetIndex = dst.getSlides().indexOf(target);
            assertEquals(Collections.nCopies(links, targetIndex), linkedSlides(first));
            assertEquals(Collections.emptyList(), badRelationships(first));
            // and a copy that is made after
            XSLFSlide second = dst.createSlide().importContent(slide);
            assertEquals(Collections.nCopies(links, targetIndex), linkedSlides(second));

            // the slide of the copy is replaced by another: the links of later copies are not to it
            target.importContent(src.getSlides().get(0));
            dst.removeSlide(targetIndex);
            XSLFSlide third = dst.createSlide().importContent(slide);

            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(Collections.emptyList(), linkedSlides(back.getSlides().get(dst.getSlides().indexOf(third))));
                for (XSLFSlide read : back.getSlides()) {
                    assertEquals(Collections.emptyList(), badRelationships(read));
                    assertFalse(read.getXmlObject().xmlText().contains("hlinksldjump"), read.getSlideName());
                }
            }
        }
    }

    @Test
    void tagsOfSlide() throws Exception {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlide tagged = src.createSlide();
            tagged.createTags().setTag("NAME", "value of the slide");
            XSLFSlide plain = src.createSlide();

            XSLFSlide copy = dst.createSlide();
            copy.createTags().setTag("OLD", "of the slide before");
            int parts = dst.getPackage().getParts().size();
            copy.importContent(tagged);
            assertEquals(Collections.singletonMap("NAME", "value of the slide"), copy.createTags().getTags());
            // the tags that the slide had are gone with their part
            assertEquals(parts, dst.getPackage().getParts().size());
            assertEquals(1, copy.getTagsParts().size());

            XSLFSlide untagged = dst.createSlide();
            untagged.createTags().setTag("OLD", "of the slide before");
            untagged.importContent(plain);
            assertTrue(untagged.getTagsParts().isEmpty());
            assertFalse(untagged.getXmlObject().getCSld().isSetCustDataLst());

            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(Collections.singletonMap("NAME", "value of the slide"),
                        back.getSlides().get(0).getTagsParts().get(0).getTags());
                assertTrue(back.getSlides().get(1).getTagsParts().isEmpty());
            }
        }
    }

    @Test
    void activeXControls() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("keyframes.pptx"); XMLSlideShow dst = new XMLSlideShow()) {
            List<XSLFSlide> withControls = new ArrayList<>();
            for (XSLFSlide slide : src.getSlides()) {
                if (slide.getXmlObject().getCSld().isSetControls()) {
                    withControls.add(slide);
                    dst.createSlide().importContent(slide);
                }
            }
            assertEquals(2, withControls.size());
            // the controls of a slide are replaced by those of the slide that is copied
            XSLFSlide without = dst.createSlide().importContent(withControls.get(0));
            without.importContent(withControls.get(1));
            assertEquals(1, without.getXmlObject().getCSld().getControls().sizeOfControlArray());
            without.importContent(src.getSlides().get(0));
            assertFalse(without.getXmlObject().getCSld().isSetControls());

            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                for (int i = 0; i < withControls.size(); i++) {
                    XSLFSlide slide = withControls.get(i);
                    XSLFSlide copy = back.getSlides().get(i);
                    assertEquals(slide.getXmlObject().getCSld().getControls().sizeOfControlArray(),
                            copy.getXmlObject().getCSld().getControls().sizeOfControlArray());
                    org.openxmlformats.schemas.presentationml.x2006.main.CTControl control =
                            slide.getXmlObject().getCSld().getControls().getControlArray(0);
                    org.openxmlformats.schemas.presentationml.x2006.main.CTControl controlCopy =
                            copy.getXmlObject().getCSld().getControls().getControlArray(0);
                    assertEquals(control.getName(), controlCopy.getName());
                    assertEquals(control.getSpid(), controlCopy.getSpid());

                    // the part of the control, with its data
                    PackagePart part = slide.getPackagePart().getRelatedPart(slide.getPackagePart().getRelationship(control.getId()));
                    PackagePart partCopy = copy.getPackagePart().getRelatedPart(copy.getPackagePart().getRelationship(controlCopy.getId()));
                    assertEquals(part.getContentType(), partCopy.getContentType());
                    try (InputStream is = part.getInputStream(); InputStream isCopy = partCopy.getInputStream()) {
                        assertArrayEquals(IOUtils.toByteArray(is), IOUtils.toByteArray(isCopy));
                    }
                    assertEquals(part.getRelationships().size(), partCopy.getRelationships().size());
                    for (PackageRelationship rel : partCopy.getRelationships()) {
                        assertNotNull(partCopy.getRelatedPart(rel));
                    }
                    // the VML drawing with the shape of the control
                    String vml = XSLFRelation.VML_DRAWING.getRelation();
                    assertEquals(slide.getPackagePart().getRelationshipsByType(vml).size(),
                            copy.getPackagePart().getRelationshipsByType(vml).size());
                    assertTrue(copy.getPackagePart().getRelationshipsByType(vml).size() > 0);
                    assertEquals(Collections.emptyList(), badRelationships(copy));
                }
            }
        }
    }

    /**
     * The file is cut short, so that the slides of this presentation refer to pictures that it
     * does not have
     */
    @Test
    void missingPictures() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("Divino_Revelado.pptx"); XMLSlideShow dst = new XMLSlideShow()) {
            for (XSLFSlide slide : src.getSlides()) {
                XSLFSlide copy = dst.createSlide().importContent(slide);
                assertEquals(slide.getShapes().size(), copy.getShapes().size());
                assertEquals(Collections.emptyList(), badRelationships(copy));
            }
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(src.getSlides().size(), back.getSlides().size());
            }
        }
    }
}
