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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTAuthor;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTComment;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentReply;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.STCommentStatus;
import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.xslf.usermodel.XSLFModernComment.AnchorType;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.Units;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraph;

public class TestXSLFModernComments {
    private static final String ALICE = "{11111111-AAAA-4BBB-8CCC-000000000001}";
    private static final String BOB = "{11111111-AAAA-4BBB-8CCC-000000000002}";
    private static final String NS_COMMAND = "http://schemas.microsoft.com/office/powerpoint/2013/main/command";

    /**
     * @return a presentation with two slides: the first has an open thread with two replies,
     *         a resolved thread with one reply and a comment without replies, the second has none
     */
    public static XMLSlideShow createPresentation() {
        XMLSlideShow ppt = new XMLSlideShow();
        XSLFSlide slide = ppt.createSlide();
        ppt.createSlide();

        XSLFAuthors authors = (XSLFAuthors) ppt.createRelationship(XSLFRelation.AUTHORS, XSLFFactory.getInstance());
        addAuthor(authors, ALICE, "Alice Author", "AA");
        addAuthor(authors, BOB, "Bob Builder", null);

        XSLFModernComments part = (XSLFModernComments)
                slide.createRelationship(XSLFRelation.MODERN_COMMENTS, XSLFFactory.getInstance(), 1);
        Calendar date = LocaleUtil.getLocaleCalendar(LocaleUtil.TIMEZONE_UTC);
        date.clear();
        date.set(2026, Calendar.DECEMBER, 21, 9, 30, 0);

        CTComment open = addComment(part, slide, "{22222222-AAAA-4BBB-8CCC-000000000001}", ALICE, date);
        open.addNewPos().setX(Units.toEMU(100));
        open.getPos().setY(Units.toEMU(50));
        addReply(open, "{22222222-AAAA-4BBB-8CCC-000000000002}", BOB, date, "First reply");
        addReply(open, "{22222222-AAAA-4BBB-8CCC-000000000003}", ALICE, date, "Second reply, line one", "Second reply, line two");
        setText(open.addNewTxBody(), "Open thread: a question");

        CTComment resolved = addComment(part, slide, "{22222222-AAAA-4BBB-8CCC-000000000004}", BOB, date);
        resolved.setStatus(STCommentStatus.RESOLVED);
        addReply(resolved, "{22222222-AAAA-4BBB-8CCC-000000000005}", ALICE, date, "Fixed");
        setText(resolved.addNewTxBody(), "Resolved thread: please fix");

        CTComment plain = addComment(part, slide, "{22222222-AAAA-4BBB-8CCC-000000000006}",
                "{33333333-AAAA-4BBB-8CCC-000000000009}", date);
        setText(plain.addNewTxBody(), "Plain comment, no reply");
        return ppt;
    }

    @Test
    void readModernComments() throws IOException {
        try (XMLSlideShow ppt = createPresentation();
             XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
            assertNotNull(pptIn.getAuthors());
            XSLFSlide slide = pptIn.getSlides().get(0);
            assertEquals(1, slide.getModernCommentsParts().size());
            // the comments of the older kind are another list
            assertEquals(Collections.emptyList(), slide.getComments());

            List<XSLFModernComment> comments = slide.getModernComments();
            assertEquals(3, comments.size());

            XSLFModernComment open = comments.get(0);
            assertEquals("{22222222-AAAA-4BBB-8CCC-000000000001}", open.getId());
            assertEquals(ALICE, open.getAuthorId());
            assertEquals("Alice Author", open.getAuthor());
            assertEquals("AA", open.getAuthorInitials());
            assertEquals("Open thread: a question", open.getText());
            assertEquals(STCommentStatus.ACTIVE, open.getStatus());
            assertFalse(open.isResolved());
            assertFalse(open.isReply());
            assertNull(open.getParent());
            assertNotNull(open.getCTComment());
            assertNull(open.getCTCommentReply());
            assertEquals(new Point2D.Double(100, 50), open.getOffset());
            assertEquals(LocalDateTime.of(2026, 12, 21, 9, 30), open.getLocalDateTime());
            assertEquals(Instant.parse("2026-12-21T09:30:00Z"), open.getCreated());

            List<XSLFModernComment> replies = open.getReplies();
            assertEquals(2, replies.size());
            XSLFModernComment reply = replies.get(0);
            assertTrue(reply.isReply());
            assertSame(open, reply.getParent());
            assertEquals("First reply", reply.getText());
            assertEquals("Bob Builder", reply.getAuthor());
            assertNull(reply.getAuthorInitials());
            assertEquals("{22222222-AAAA-4BBB-8CCC-000000000002}", reply.getId());
            assertFalse(reply.isResolved());
            assertEquals(Collections.emptyList(), reply.getReplies());
            assertNull(reply.getCTComment());
            assertNotNull(reply.getCTCommentReply());
            assertNotNull(reply.getLocalDateTime());
            // a reply is where its thread is
            assertEquals(new Point2D.Double(100, 50), reply.getOffset());
            assertEquals("Second reply, line one\nSecond reply, line two", replies.get(1).getText());

            XSLFModernComment resolved = comments.get(1);
            assertEquals(STCommentStatus.RESOLVED, resolved.getStatus());
            assertTrue(resolved.isResolved());
            assertNull(resolved.getOffset());
            assertEquals("Bob Builder", resolved.getAuthor());
            XSLFModernComment fixed = resolved.getReplies().get(0);
            assertEquals("Fixed", fixed.getText());
            // the reply has no status of its own, and is resolved with its thread
            assertEquals(STCommentStatus.ACTIVE, fixed.getStatus());
            assertTrue(fixed.isResolved());

            XSLFModernComment plain = comments.get(2);
            assertEquals("Plain comment, no reply", plain.getText());
            assertEquals(Collections.emptyList(), plain.getReplies());
            // an author the presentation does not list
            assertNull(plain.getCTAuthor());
            assertNull(plain.getAuthor());
            assertNull(plain.getAuthorInitials());
            assertEquals("{33333333-AAAA-4BBB-8CCC-000000000009}", plain.getAuthorId());

            assertEquals(Collections.emptyList(), pptIn.getSlides().get(1).getModernComments());
            assertEquals(Collections.emptyList(), pptIn.getSlides().get(1).getModernCommentsParts());

            // the place of the comment, which is in a namespace POI has no schema of, is kept
            try (XmlCursor cursor = open.getCTComment().newCursor()) {
                assertTrue(cursor.toFirstChild());
                assertEquals(new QName(NS_COMMAND, "sldMkLst"), cursor.getName());
                assertTrue(cursor.toChild(new QName(NS_COMMAND, "sldMk")));
                assertEquals("256", cursor.getAttributeText(new QName("sldId")));
            }
        }
    }

    @Test
    void textWithLineBreaksAndFields() throws IOException {
        try (XMLSlideShow ppt = createPresentation()) {
            CTComment comment = ppt.getSlides().get(0).getModernCommentsParts().get(0).getCTCommentList().getCmArray(2);
            CTTextParagraph paragraph = comment.getTxBody().getPArray(0);
            paragraph.addNewBr();
            paragraph.addNewR().setT("after a break ");
            paragraph.addNewFld().setT("a field");
            comment.getTxBody().addNewP();
            comment.getTxBody().addNewP().addNewR().setT("after an empty paragraph");

            assertEquals("Plain comment, no reply\nafter a break a field\n\nafter an empty paragraph",
                    ppt.getSlides().get(0).getModernComments().get(2).getText());

            comment.unsetTxBody();
            assertEquals("", ppt.getSlides().get(0).getModernComments().get(2).getText());
        }
    }

    @Test
    void authorIdsAreComparedWithoutRegardToCase() throws IOException {
        try (XMLSlideShow ppt = createPresentation();
             XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
            XSLFAuthors authors = pptIn.getAuthors();
            assertEquals("Alice Author", authors.getAuthor(ALICE.toLowerCase(Locale.ROOT)).getName());
            assertNull(authors.getAuthor("{33333333-AAAA-4BBB-8CCC-000000000009}"));
            assertNull(authors.getAuthor(null));

            // a change made through the bean is seen
            authors.getCTAuthorList().getAuthorArray(0).setName("Alice Other");
            assertEquals("Alice Other", pptIn.getSlides().get(0).getModernComments().get(0).getAuthor());
        }
    }

    @Test
    void presentationWithoutModernComments() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("45545_Comment.pptx")) {
            assertNull(ppt.getAuthors());
            XSLFSlide slide = ppt.getSlides().get(0);
            // the comments of the older kind are read as before
            assertEquals(1, slide.getComments().size());
            assertEquals(Collections.emptyList(), slide.getModernComments());
            assertEquals(Collections.emptyList(), slide.getModernCommentsParts());
        }
    }

    @Test
    void partsThatCannotBeParsedAreLeftAlone() throws Exception {
        byte[] broken = "<p188:cmLst".getBytes(StandardCharsets.UTF_8);
        String[] names = {"/ppt/comments/modernComment_1.xml", "/ppt/authors.xml"};

        UnsynchronizedByteArrayOutputStream valid = UnsynchronizedByteArrayOutputStream.builder().get();
        try (XMLSlideShow ppt = createPresentation()) {
            ppt.write(valid);
        }
        UnsynchronizedByteArrayOutputStream bytes = UnsynchronizedByteArrayOutputStream.builder().get();
        try (InputStream is = valid.toInputStream(); OPCPackage pkg = OPCPackage.open(is)) {
            for (String name : names) {
                PackagePart part = pkg.getPart(PackagingURIHelper.createPartName(name));
                assertNotNull(part, name);
                try (OutputStream out = part.getOutputStream()) {
                    out.write(broken);
                }
            }
            pkg.save(bytes);
        }

        try (XMLSlideShow ppt = new XMLSlideShow(bytes.toInputStream())) {
            assertNull(ppt.getAuthors().getCTAuthorList());
            assertNull(ppt.getAuthors().getAuthor(ALICE));
            XSLFSlide slide = ppt.getSlides().get(0);
            assertEquals(1, slide.getModernCommentsParts().size());
            assertNull(slide.getModernCommentsParts().get(0).getCTCommentList());
            assertEquals(Collections.emptyList(), slide.getModernComments());

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                for (String name : names) {
                    PackagePart part = pptIn.getPackage().getPart(PackagingURIHelper.createPartName(name));
                    try (InputStream is = part.getInputStream()) {
                        assertArrayEquals(broken, IOUtils.toByteArray(is), name);
                    }
                }
            }
        }
    }

    @Test
    void createCommentsAndReplies() throws IOException {
        Instant date = Instant.parse("2026-12-23T10:15:30.123456Z");
        Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFSlide other = ppt.createSlide();
            assertNull(ppt.getAuthors());

            XSLFModernComment first = slide.createModernComment("Alice Author", "A question\nin two paragraphs");
            assertFalse(first.getCreated().isBefore(before));
            assertFalse(first.getCreated().isAfter(Instant.now()));
            // in UTC to the millisecond, as PowerPoint writes it
            assertTrue(first.getCTComment().xgetCreated().getStringValue()
                    .matches("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\\.\\d{3}"));
            assertNull(first.getOffset());
            first.setOffset(new Point2D.Double(100, 50));
            XSLFModernComment reply = first.createReply("Bob Builder", "An answer");
            // a reply to a reply is a reply to the comment that starts the thread
            XSLFModernComment second = reply.createReply("Alice Author", "Thanks");
            assertSame(first, second.getParent());
            second.setCreated(date);
            second.setResolved(true);

            XSLFModernComment plain = slide.createModernComment("Bob Builder", null);
            assertEquals("", plain.getText());
            plain.setText("Changed");
            plain.setAuthor("Carol");
            other.createModernComment("Alice Author", "On the other slide");

            // one part of comments for a slide, one author for a name
            assertEquals(1, slide.getModernCommentsParts().size());
            assertEquals(3, ppt.getAuthors().getCTAuthorList().sizeOfAuthorArray());
            CTAuthor alice = ppt.getAuthors().getAuthorByName("Alice Author");
            assertEquals("AA", alice.getInitials());
            assertEquals("Alice Author", alice.getUserId());
            assertEquals("None", alice.getProviderId());
            assertNull(ppt.getAuthors().getAuthorByName("Nobody"));

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFSlide slideIn = pptIn.getSlides().get(0);
                List<XSLFModernComment> comments = slideIn.getModernComments();
                assertEquals(2, comments.size());
                XSLFModernComment firstIn = comments.get(0);
                assertEquals("A question\nin two paragraphs", firstIn.getText());
                assertEquals("Alice Author", firstIn.getAuthor());
                assertEquals("AA", firstIn.getAuthorInitials());
                assertEquals(new Point2D.Double(100, 50), firstIn.getOffset());
                assertTrue(firstIn.isResolved());
                assertTrue(firstIn.getId().matches("\\{[0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}}"), firstIn.getId());
                assertEquals(2, firstIn.getReplies().size());
                assertEquals("An answer", firstIn.getReplies().get(0).getText());
                assertEquals("Bob Builder", firstIn.getReplies().get(0).getAuthor());
                assertEquals("Thanks", firstIn.getReplies().get(1).getText());
                assertEquals(date.truncatedTo(ChronoUnit.MILLIS), firstIn.getReplies().get(1).getCreated());
                assertEquals(first.getCreated(), firstIn.getCreated());
                // a time with an offset
                firstIn.getCTComment().xgetCreated().setStringValue("2026-12-23T12:15:30+02:00");
                assertEquals(Instant.parse("2026-12-23T10:15:30Z"), firstIn.getCreated());
                assertEquals("Changed", comments.get(1).getText());
                assertEquals("Carol", comments.get(1).getAuthor());
                assertFalse(comments.get(1).isResolved());
                assertEquals(1, pptIn.getSlides().get(1).getModernComments().size());

                // the comments say which slide they are on, and the slide which part has its comments
                String xml = firstIn.getCTComment().xmlText();
                assertTrue(xml.contains("sldMk cId=\"0\" sldId=\"256\""), xml);
                String rel = slideIn.getRelationId(slideIn.getModernCommentsParts().get(0));
                String slideXml = slideIn.getXmlObject().xmlText();
                assertTrue(slideXml.contains("commentRel r:id=\"" + rel + "\""), slideXml);

                firstIn.setResolved(false);
                assertFalse(firstIn.getReplies().get(0).isResolved());
                assertFalse(firstIn.getCTComment().isSetStatus());
                firstIn.setOffset(null);
                assertNull(firstIn.getOffset());
            }
        }
    }

    @Test
    void removeModernComments() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFSlide other = ppt.createSlide();
            XSLFModernComment first = slide.createModernComment("Alice Author", "First");
            XSLFModernComment reply = first.createReply("Bob Builder", "Reply");
            XSLFModernComment last = first.createReply("Bob Builder", "Last reply");
            XSLFModernComment second = slide.createModernComment("Alice Author", "Second");
            second.createReply("Bob Builder", "Goes with the comment");
            String partName = slide.getModernCommentsParts().get(0).getPackagePart().getPartName().getName();

            assertFalse(other.removeModernComment(first));
            assertFalse(slide.removeModernComment(null));
            assertFalse(second.removeReply(reply));
            assertTrue(slide.removeModernComment(reply));
            assertFalse(slide.removeModernComment(reply));
            assertEquals(Collections.singletonList("Last reply"),
                    first.getReplies().stream().map(XSLFModernComment::getText).toList());
            assertTrue(first.removeReply(last));
            assertFalse(first.getCTComment().isSetReplyLst());

            assertTrue(slide.removeModernComment(second));
            assertEquals(1, slide.getModernComments().size());
            assertEquals(1, slide.getModernCommentsParts().size());

            // the part goes with the last comment, and what the slide says of it
            assertTrue(slide.removeModernComment(slide.getModernComments().get(0)));
            assertTrue(slide.getModernCommentsParts().isEmpty());
            assertFalse(slide.getXmlObject().isSetExtLst());
            assertFalse(ppt.getPackage().containPart(PackagingURIHelper.createPartName(partName)));

            // and a comment can be added again
            slide.createModernComment("Alice Author", "Again");
            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals("Again", pptIn.getSlides().get(0).getModernComments().get(0).getText());
                assertEquals(2, pptIn.getAuthors().getCTAuthorList().sizeOfAuthorArray());
            }
        } catch (org.apache.poi.openxml4j.exceptions.InvalidFormatException e) {
            throw new IOException(e);
        }
    }

    /**
     * A slide that PowerPoint made has an id of its own, which a comment gives with the id the
     * presentation has for the slide
     */
    @Test
    void commentOnSlideWithCreationId() throws IOException {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("table_test.pptx")) {
            XSLFSlide slide = ppt.getSlides().get(0);
            String slideXml = slide.getXmlObject().xmlText();
            java.util.regex.Matcher id = java.util.regex.Pattern.compile("creationId val=\"(\\d+)\"").matcher(slideXml);
            assertTrue(id.find(), slideXml);
            XSLFModernComment comment = slide.createModernComment("Alice Author", "On a slide of PowerPoint");
            String xml = comment.getCTComment().xmlText();
            assertTrue(xml.contains("sldMk cId=\"" + id.group(1) + "\" sldId=\"" + ppt.getSlideId(slide) + "\""), xml);
        }
    }

    private static final String NS_DRAWING_COMMAND = "http://schemas.microsoft.com/office/drawing/2013/main/command";

    /**
     * @return the names of the elements of what a comment is on, with the id of those that
     *         refer to a shape
     */
    private static String anchor(XSLFModernComment comment) {
        StringBuilder anchor = new StringBuilder();
        try (XmlCursor cursor = comment.getCTComment().newCursor()) {
            assertTrue(cursor.toFirstChild());
            anchor.append(cursor.getName().getLocalPart()).append(':');
            for (boolean more = cursor.toFirstChild(); more; more = cursor.toNextSibling()) {
                String ns = cursor.getName().getNamespaceURI();
                boolean slide = cursor.getName().getLocalPart().matches("docMk|sldMk");
                assertEquals(slide ? NS_COMMAND : NS_DRAWING_COMMAND, ns);
                anchor.append(' ').append(cursor.getName().getLocalPart());
                String id = cursor.getAttributeText(new QName("id"));
                if (id != null) {
                    anchor.append('=').append(id);
                }
            }
        }
        return anchor.toString();
    }

    @Test
    void commentsOnShapesAndText() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFSlide other = ppt.createSlide();
            XSLFTextBox box = slide.createTextBox();
            box.setText("First paragraph");
            box.addNewTextParagraph().addNewTextRun().setText("Second ");
            box.getTextParagraphs().get(1).addLineBreak();
            box.getTextParagraphs().get(1).addNewTextRun().setText("line");
            XSLFAutoShape shape = slide.createAutoShape();
            XSLFPictureShape picture = slide.createPicture(ppt.addPicture(new byte[]{1, 2, 3}, PictureData.PictureType.PNG));
            XSLFTable table = slide.createTable(2, 2);
            XSLFConnectorShape connector = slide.createConnector();
            XSLFGroupShape group = slide.createGroup();
            XSLFGroupShape inner = group.createGroup();
            XSLFTextBox nested = inner.createTextBox();
            nested.setText("In a group");
            XSLFTextBox elsewhere = other.createTextBox();
            elsewhere.setText("On the other slide");

            XSLFModernComment onSlide = slide.createModernComment("Alice Author", "On the slide");
            assertEquals(AnchorType.SLIDE, onSlide.getAnchorType());
            assertNull(onSlide.getAnchorShapeId());
            assertNull(onSlide.getAnchorShape());
            assertEquals(-1, onSlide.getAnchorTextStart());
            assertEquals(-1, onSlide.getAnchorTextLength());
            assertNull(onSlide.getAnchorText());

            XSLFModernComment onShape = slide.createModernComment("Alice Author", "On the shape", shape);
            assertEquals(AnchorType.SHAPE, onShape.getAnchorType());
            assertEquals(shape.getShapeId(), onShape.getAnchorShapeId());
            assertSame(shape, onShape.getAnchorShape());
            assertEquals(-1, onShape.getAnchorTextStart());
            assertNull(onShape.getAnchorText());
            assertEquals("deMkLst: docMk sldMk spMk=" + shape.getShapeId(), anchor(onShape));
            String xml = onShape.getCTComment().xmlText();
            assertTrue(xml.contains("sldMk cId=\"0\" sldId=\"256\""), xml);
            // a reply is on what its comment is on
            XSLFModernComment reply = onShape.createReply("Bob Builder", "Yes");
            assertEquals(AnchorType.SHAPE, reply.getAnchorType());
            assertSame(shape, reply.getAnchorShape());

            // a text box as a shape, not its text
            assertEquals("deMkLst: docMk sldMk spMk=" + box.getShapeId(),
                    anchor(slide.createModernComment("Bob Builder", "On the box", box)));
            assertEquals("deMkLst: docMk sldMk picMk=" + picture.getShapeId(),
                    anchor(slide.createModernComment("Bob Builder", "On the picture", picture)));
            assertEquals("deMkLst: docMk sldMk graphicFrameMk=" + table.getShapeId(),
                    anchor(slide.createModernComment("Bob Builder", "On the table", table)));
            assertEquals("deMkLst: docMk sldMk cxnSpMk=" + connector.getShapeId(),
                    anchor(slide.createModernComment("Bob Builder", "On the connector", connector)));
            assertEquals("deMkLst: docMk sldMk grpSpMk=" + group.getShapeId(),
                    anchor(slide.createModernComment("Bob Builder", "On the group", group)));
            // a shape of a group, by its id alone: PowerPoint repairs a presentation that names the groups
            XSLFModernComment onNested = slide.createModernComment("Bob Builder", "In the group", nested);
            assertEquals("deMkLst: docMk sldMk spMk=" + nested.getShapeId(), anchor(onNested));
            assertSame(nested, onNested.getAnchorShape());

            // "paragraph", the end of the paragraph and "Second"
            XSLFModernComment onText = slide.createModernComment("Alice Author", "On the text", box, 6, 16);
            assertEquals(AnchorType.TEXT, onText.getAnchorType());
            assertSame(box, onText.getAnchorShape());
            assertEquals(6, onText.getAnchorTextStart());
            assertEquals(16, onText.getAnchorTextLength());
            assertEquals("paragraph\nSecond", onText.getAnchorText());
            assertEquals("txMkLst: docMk sldMk spMk=" + box.getShapeId() + " txMk", anchor(onText));
            xml = onText.getCTComment().xmlText();
            assertTrue(xml.contains("txMk cp=\"6\" len=\"16\""), xml);
            // the length and the hash of the text, with the end of each paragraph, as PowerPoint has them
            String plain = "First paragraph\rSecond \u000Bline\r";
            long hash = 0;
            for (char c : plain.toCharArray()) {
                hash = (hash * 33 + c) & 0xFFFFFFFFL;
            }
            assertTrue(xml.contains("context len=\"" + plain.length() + "\" hash=\"" + hash + "\""), xml);
            // a line break is a character, and the text can be all of it, or none
            String all = "First paragraph\nSecond \nline";
            assertEquals(all, slide.createModernComment("Alice Author", "All", box, 0, all.length()).getAnchorText());
            assertEquals("", slide.createModernComment("Alice Author", "A place", box, all.length(), 0).getAnchorText());
            assertEquals("group", slide.createModernComment("Alice Author", "Text in a group", nested, 5, 5).getAnchorText());

            int comments = slide.getModernComments().size();
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", elsewhere));
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", elsewhere, 0, 2));
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", table.getCell(0, 0)));
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", table.getCell(0, 0), 0, 0));
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", box, -1, 2));
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", box, 0, -1));
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", box, 0, all.length() + 1));
            assertThrows(IllegalArgumentException.class, () -> slide.createModernComment("A", "B", box, all.length() + 1, 0));
            assertThrows(NullPointerException.class, () -> slide.createModernComment("A", "B", (XSLFShape) null));
            // nothing is added for a comment that cannot be made, not an author either
            assertEquals(comments, slide.getModernComments().size());
            assertNull(ppt.getAuthors().getAuthorByName("A"));

            try (XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                XSLFSlide slideIn = pptIn.getSlides().get(0);
                List<XSLFModernComment> in = slideIn.getModernComments();
                assertEquals(comments, in.size());
                assertEquals(AnchorType.SLIDE, in.get(0).getAnchorType());
                assertEquals(AnchorType.SHAPE, in.get(1).getAnchorType());
                assertEquals(shape.getShapeId(), in.get(1).getAnchorShape().getShapeId());
                assertTrue(in.get(1).getAnchorShape() instanceof XSLFAutoShape);
                assertSame(in.get(1).getAnchorShape(), in.get(1).getReplies().get(0).getAnchorShape());
                assertTrue(in.get(3).getAnchorShape() instanceof XSLFPictureShape);
                assertTrue(in.get(4).getAnchorShape() instanceof XSLFTable);
                assertTrue(in.get(5).getAnchorShape() instanceof XSLFConnectorShape);
                assertTrue(in.get(6).getAnchorShape() instanceof XSLFGroupShape);
                assertEquals("In a group", ((XSLFTextShape) in.get(7).getAnchorShape()).getText());
                XSLFModernComment textIn = in.get(8);
                assertEquals(AnchorType.TEXT, textIn.getAnchorType());
                assertEquals("paragraph\nSecond", textIn.getAnchorText());

                // a shape that is no longer there, and text that is no longer that long
                XSLFTextShape boxIn = (XSLFTextShape) textIn.getAnchorShape();
                boxIn.setText("Short");
                assertNull(textIn.getAnchorText());
                assertEquals(6, textIn.getAnchorTextStart());
                slideIn.removeShape(boxIn);
                assertNull(textIn.getAnchorShape());
                assertEquals(box.getShapeId(), textIn.getAnchorShapeId());
                assertEquals(AnchorType.TEXT, textIn.getAnchorType());

                // the copies of the comments are on the copies of the shapes
                XSLFSlide copy = pptIn.createSlide().importContent(pptIn.getSlides().get(0));
                List<XSLFModernComment> copies = copy.getModernComments();
                assertEquals(comments, copies.size());
                assertSame(copy.getShapes().stream().filter(sh -> sh instanceof XSLFPictureShape).findFirst().orElse(null),
                        copies.get(3).getAnchorShape());
                assertEquals("group", copies.get(11).getAnchorText());
                assertTrue(copies.get(11).getCTComment().xmlText().contains("sldId=\"" + pptIn.getSlideId(copy) + "\""));
            }
        }
    }

    /**
     * What a comment is on that is not known, and a shape with the id that PowerPoint gave it
     * when it was made
     */
    @Test
    void unknownAnchorsAndCreationIds() throws IOException {
        try (XMLSlideShow ppt = createPresentation()) {
            XSLFSlide slide = ppt.getSlides().get(0);
            XSLFModernComment comment = slide.getModernComments().get(0);
            assertEquals(AnchorType.SLIDE, comment.getAnchorType());
            assertEquals(AnchorType.SLIDE, comment.getReplies().get(0).getAnchorType());
            try (XmlCursor cursor = comment.getCTComment().newCursor()) {
                cursor.toFirstChild();
                cursor.removeXml();
            }
            comment.getCTComment().addNewUnknownAnchor();
            assertEquals(AnchorType.UNKNOWN, comment.getAnchorType());
            assertNull(comment.getAnchorShapeId());
            assertNull(comment.getAnchorShape());
            assertEquals(-1, comment.getAnchorTextStart());
            assertNull(comment.getAnchorText());
        }
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            XSLFAutoShape shape = slide.createAutoShape();
            String creationId = "{44444444-AAAA-4BBB-8CCC-000000000001}";
            try (XmlCursor cursor = ((org.openxmlformats.schemas.presentationml.x2006.main.CTShape) shape.getXmlObject()).getNvSpPr().getCNvPr().addNewExtLst().addNewExt().newCursor()) {
                cursor.setAttributeText(new QName("uri"), "{FF2B5EF4-FFF2-40B4-BE49-F238E27FC236}");
                cursor.toEndToken();
                cursor.beginElement(new QName("http://schemas.microsoft.com/office/drawing/2014/main", "creationId", "a16"));
                cursor.insertAttributeWithValue("id", creationId);
            }
            XSLFModernComment onShape = slide.createModernComment("Alice Author", "On the shape", shape);
            String xml = onShape.getCTComment().xmlText();
            assertTrue(xml.contains("spMk id=\"" + shape.getShapeId() + "\" creationId=\"" + creationId + "\""), xml);
            assertSame(shape, onShape.getAnchorShape());
        }
    }

    private static void addAuthor(XSLFAuthors authors, String id, String name, String initials) {
        CTAuthor author = authors.getCTAuthorList().addNewAuthor();
        author.setId(id);
        author.setName(name);
        if (initials != null) {
            author.setInitials(initials);
        }
        author.setUserId(name);
        author.setProviderId("None");
    }

    private static CTComment addComment(XSLFModernComments part, XSLFSlide slide, String id, String authorId, Calendar date) {
        CTComment comment = part.getCTCommentList().addNewCm();
        comment.setId(id);
        comment.setAuthorId(authorId);
        comment.setCreated(date);
        // the place of the comment: the slide, as PowerPoint writes it
        try (XmlCursor cursor = comment.newCursor()) {
            cursor.toEndToken();
            cursor.beginElement(new QName(NS_COMMAND, "sldMkLst", "pc"));
            cursor.insertElement(new QName(NS_COMMAND, "docMk", "pc"));
            cursor.beginElement(new QName(NS_COMMAND, "sldMk", "pc"));
            cursor.insertAttributeWithValue("cId", "0");
            cursor.insertAttributeWithValue("sldId", Long.toString(slideId(slide)));
        }
        return comment;
    }

    private static long slideId(XSLFSlide slide) {
        XMLSlideShow ppt = slide.getSlideShow();
        return ppt.getCTPresentation().getSldIdLst().getSldIdArray(ppt.getSlides().indexOf(slide)).getId();
    }

    private static void addReply(CTComment comment, String id, String authorId, Calendar date, String... paragraphs) {
        CTCommentReply reply = (comment.isSetReplyLst() ? comment.getReplyLst() : comment.addNewReplyLst()).addNewReply();
        reply.setId(id);
        reply.setAuthorId(authorId);
        reply.setCreated(date);
        setText(reply.addNewTxBody(), paragraphs);
    }

    private static void setText(CTTextBody body, String... paragraphs) {
        body.addNewBodyPr();
        body.addNewLstStyle();
        for (String paragraph : paragraphs) {
            body.addNewP().addNewR().setT(paragraph);
        }
    }
}
