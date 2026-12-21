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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.TimeZone;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.word.x2012.wordml.CTCommentEx;
import com.microsoft.schemas.office.word.x2016.wordml.cid.CTCommentId;
import com.microsoft.schemas.office.word.x2018.wordml.cex.CTCommentExtensible;
import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIDataSamples;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;

/**
 * The parts that add to the comments of a document: commentsExtended.xml, commentsIds.xml
 * and commentsExtensible.xml
 */
class TestXWPFCommentExtensionParts {
    private static final QName PARA_ID = new QName("http://schemas.microsoft.com/office/word/2010/wordml", "paraId");

    @Test
    void readDocumentWrittenByWord() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("testComment.docx")) {
            assertNotNull(doc.getDocCommentsExtended());
            assertNotNull(doc.getDocCommentsIds());
            assertNotNull(doc.getDocCommentsExtensible());

            XWPFComment comment = doc.getComments()[0];
            // the comment has two paragraphs, the id is that of the last one
            assertEquals(2, comment.getParagraphs().size());
            assertEquals("7AD47A87", comment.getParaId());
            assertSame(comment, doc.getDocComments().getCommentByParaId("7ad47a87"));
            assertNull(doc.getDocComments().getCommentByParaId("61B76416"));

            assertFalse(comment.isResolved());
            assertNull(comment.getParentComment());
            assertEquals(Collections.emptyList(), comment.getReplies());
            assertEquals("2450BF26", comment.getDurableId());
            assertEquals(utc(2021, Calendar.MAY, 20, 2, 57), comment.getDateUtc().getTimeInMillis());
            // the date of the comment itself is the local time of the author
            assertEquals(utc(2021, Calendar.MAY, 20, 10, 57), comment.getDate().getTimeInMillis());
        }
    }

    @Test
    void documentWrittenByWordIsKeptOnSave() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("testComment.docx");
             XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
            XWPFComment comment = docIn.getComments()[0];
            assertEquals("7AD47A87", comment.getParaId());
            assertFalse(comment.isResolved());
            assertEquals("2450BF26", comment.getDurableId());
            assertEquals(utc(2021, Calendar.MAY, 20, 2, 57), comment.getDateUtc().getTimeInMillis());

            CTCommentEx commentEx = docIn.getDocCommentsExtended().getCtCommentsEx().getCommentExArray(0);
            assertTrue(commentEx.isSetDone());
            assertFalse(commentEx.isSetParaIdParent());
        }
    }

    @Test
    void repliesAndResolvedComments() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFComments comments = doc.createComments();
            addComment(comments, 0, "0000000A");
            addComment(comments, 1, "0000000B");
            addComment(comments, 2, "0000000C");
            addComment(comments, 3, "0000000D");
            // a comment without a paragraph id has no entry in the other parts
            comments.createComment(BigInteger.valueOf(4)).createParagraph().createRun().setText("comment 4");

            XWPFCommentsExtended extended = (XWPFCommentsExtended)
                    doc.createRelationship(XWPFRelation.COMMENTS_EXTENDED, XWPFFactory.getInstance());
            addCommentEx(extended, "0000000A", null, true);
            // the case of the hexadecimal numbers does not matter
            addCommentEx(extended, "0000000b", "0000000a", true);
            addCommentEx(extended, "0000000C", "0000000A", true);
            addCommentEx(extended, "0000000D", null, false);

            XWPFCommentsIds ids = (XWPFCommentsIds)
                    doc.createRelationship(XWPFRelation.COMMENTS_IDS, XWPFFactory.getInstance());
            XWPFCommentsExtensible extensible = (XWPFCommentsExtensible)
                    doc.createRelationship(XWPFRelation.COMMENTS_EXTENSIBLE, XWPFFactory.getInstance());
            Calendar date = LocaleUtil.getLocaleCalendar(TimeZone.getTimeZone("UTC"));
            date.setTimeInMillis(utc(2026, Calendar.DECEMBER, 21, 9, 30));
            for (int i = 0; i < 4; i++) {
                CTCommentId commentId = ids.getCtCommentsIds().addNewCommentId();
                commentId.setParaId(new byte[]{0, 0, 0, (byte) (0xA + i)});
                commentId.setDurableId(new byte[]{0x1F, 0, 0, (byte) i});
                CTCommentExtensible entry = extensible.getCtCommentsExtensible().addNewCommentExtensible();
                entry.setDurableId(new byte[]{0x1F, 0, 0, (byte) i});
                if (i != 3) {
                    entry.setDateUtc(date);
                }
            }

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                XWPFComment[] read = docIn.getComments();
                assertEquals(5, read.length);

                assertNull(read[0].getParentComment());
                assertEquals(Arrays.asList(read[1], read[2]), read[0].getReplies());
                assertSame(read[0], read[1].getParentComment());
                assertSame(read[0], read[2].getParentComment());
                assertEquals(Collections.emptyList(), read[1].getReplies());
                assertNull(read[3].getParentComment());
                assertEquals(Collections.emptyList(), read[3].getReplies());
                assertNull(read[4].getParentComment());
                assertEquals(Collections.emptyList(), read[4].getReplies());

                assertTrue(read[0].isResolved());
                assertTrue(read[1].isResolved());
                assertTrue(read[2].isResolved());
                assertFalse(read[3].isResolved());
                assertFalse(read[4].isResolved());

                assertEquals("1F000000", read[0].getDurableId());
                assertEquals("1F000002", read[2].getDurableId());
                assertNull(read[4].getDurableId());
                assertEquals(date.getTimeInMillis(), read[2].getDateUtc().getTimeInMillis());
                assertNull(read[3].getDateUtc());
                assertNull(read[4].getDateUtc());

                assertNotNull(docIn.getDocCommentsExtended().getCommentEx("0000000b"));
                assertNull(docIn.getDocCommentsExtended().getCommentEx("0000000E"));
                assertNull(docIn.getDocCommentsExtended().getCommentEx(null));
                assertNotNull(docIn.getDocCommentsIds().getCommentId("0000000d"));
                assertNotNull(docIn.getDocCommentsExtensible().getCommentExtensible("1f000003"));
            }
        }
    }

    @Test
    void paragraphIdsFollowChangesToTheComments() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("testComment.docx")) {
            XWPFComments comments = doc.getDocComments();
            XWPFComment comment = comments.getComment(0);
            assertSame(comment, comments.getCommentByParaId("7AD47A87"));
            assertEquals("2450BF26", comment.getDurableId());

            // the last paragraph is the one that counts
            XWPFParagraph added = comment.createParagraph();
            assertNull(comment.getParaId());
            assertNull(comments.getCommentByParaId("7AD47A87"));
            assertNull(comment.getDurableId());
            assertNull(comment.getDateUtc());

            comment.removeParagraph(added);
            assertSame(comment, comments.getCommentByParaId("7AD47A87"));

            // a change made in the XML is seen as well
            setParaId(comment.getParagraphs().get(1), "0000000A");
            assertNull(comments.getCommentByParaId("7AD47A87"));
            assertSame(comment, comments.getCommentByParaId("0000000A"));

            XWPFComment other = addComment(comments, 7, "0000000B");
            assertSame(other, comments.getCommentByParaId("0000000B"));
            comments.removeComment(1);
            assertNull(comments.getCommentByParaId("0000000B"));
            assertSame(comment, comments.getCommentByParaId("0000000A"));
        }
    }

    @Test
    void entriesFollowChangesMadeThroughTheBean() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("testComment.docx")) {
            XWPFComment comment = doc.getComments()[0];
            assertFalse(comment.isResolved());
            doc.getDocCommentsExtended().getCtCommentsEx().getCommentExArray(0).setDone(true);
            assertTrue(comment.isResolved());

            doc.getDocCommentsExtended().getCtCommentsEx().removeCommentEx(0);
            assertFalse(comment.isResolved());
            doc.getDocCommentsIds().getCtCommentsIds().removeCommentId(0);
            assertNull(comment.getDurableId());
            assertNull(comment.getDateUtc());
        }
    }

    @Test
    void documentWithoutTheParts() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("comment.docx")) {
            assertNull(doc.getDocCommentsExtended());
            assertNull(doc.getDocCommentsIds());
            assertNull(doc.getDocCommentsExtensible());

            XWPFComment comment = doc.getComments()[0];
            assertNull(comment.getParentComment());
            assertEquals(Collections.emptyList(), comment.getReplies());
            assertFalse(comment.isResolved());
            assertNull(comment.getDurableId());
            assertNull(comment.getDateUtc());
        }
    }

    @Test
    void partsThatCannotBeParsedAreLeftAlone() throws Exception {
        byte[] broken = "<w15:commentsEx".getBytes(StandardCharsets.UTF_8);
        String[] names = {"/word/commentsExtended.xml", "/word/commentsIds.xml", "/word/commentsExtensible.xml"};

        UnsynchronizedByteArrayOutputStream bytes = UnsynchronizedByteArrayOutputStream.builder().get();
        try (InputStream is = POIDataSamples.getDocumentInstance().openResourceAsStream("testComment.docx");
             OPCPackage pkg = OPCPackage.open(is)) {
            for (String name : names) {
                PackagePart part = pkg.getPart(PackagingURIHelper.createPartName(name));
                try (OutputStream out = part.getOutputStream()) {
                    out.write(broken);
                }
            }
            pkg.save(bytes);
        }

        try (XWPFDocument doc = new XWPFDocument(bytes.toInputStream())) {
            assertNull(doc.getDocCommentsExtended().getCtCommentsEx());
            assertNull(doc.getDocCommentsIds().getCtCommentsIds());
            assertNull(doc.getDocCommentsExtensible().getCtCommentsExtensible());

            XWPFComment comment = doc.getComments()[0];
            assertEquals("7AD47A87", comment.getParaId());
            assertFalse(comment.isResolved());
            assertNull(comment.getParentComment());
            assertEquals(Collections.emptyList(), comment.getReplies());
            assertNull(comment.getDurableId());
            assertNull(comment.getDateUtc());

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                for (String name : names) {
                    PackagePart part = docIn.getPackage().getPart(PackagingURIHelper.createPartName(name));
                    try (InputStream is = part.getInputStream()) {
                        assertArrayEquals(broken, IOUtils.toByteArray(is), name);
                    }
                }
            }
        }
    }

    private static XWPFComment addComment(XWPFComments comments, int id, String paraId) {
        XWPFComment comment = comments.createComment(BigInteger.valueOf(id));
        XWPFParagraph paragraph = comment.createParagraph();
        paragraph.createRun().setText("comment " + id);
        setParaId(paragraph, paraId);
        return comment;
    }

    private static void setParaId(XWPFParagraph paragraph, String paraId) {
        try (XmlCursor cursor = paragraph.getCTP().newCursor()) {
            cursor.setAttributeText(PARA_ID, paraId);
        }
    }

    private static void addCommentEx(XWPFCommentsExtended extended, String paraId, String parent, boolean done) {
        CTCommentEx commentEx = extended.getCtCommentsEx().addNewCommentEx();
        commentEx.xsetParaId(hex(paraId));
        if (parent != null) {
            commentEx.xsetParaIdParent(hex(parent));
        }
        commentEx.setDone(done ? "1" : "0");
    }

    private static org.openxmlformats.schemas.wordprocessingml.x2006.main.STLongHexNumber hex(String value) {
        org.openxmlformats.schemas.wordprocessingml.x2006.main.STLongHexNumber number =
                org.openxmlformats.schemas.wordprocessingml.x2006.main.STLongHexNumber.Factory.newInstance();
        number.setStringValue(value);
        return number;
    }

    private static long utc(int year, int month, int day, int hour, int minute) {
        Calendar calendar = LocaleUtil.getLocaleCalendar(TimeZone.getTimeZone("UTC"));
        calendar.clear();
        calendar.set(year, month, day, hour, minute, 0);
        return calendar.getTimeInMillis();
    }
}
