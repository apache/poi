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

package org.apache.poi.xwpf.model;

import java.io.IOException;
import java.math.BigInteger;
import java.util.List;

import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFComment;
import org.apache.poi.xwpf.usermodel.XWPFComments;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFHyperlinkRun;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTP;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Tests for the various XWPF decorators
 */
class TestXWPFDecorators {
    private XWPFDocument simple;
    private XWPFDocument hyperlink;
    private XWPFDocument comments;

    @BeforeEach
    void setUp() throws IOException {
        simple = XWPFTestDataSamples.openSampleDocument("SampleDoc.docx");
        hyperlink = XWPFTestDataSamples.openSampleDocument("TestDocument.docx");
        comments = XWPFTestDataSamples.openSampleDocument("WordWithAttachments.docx");
    }

    @AfterEach
    void tearDown() throws IOException {
        simple.close();
        hyperlink.close();
        comments.close();
    }

    @Test
    void testHyperlink() {
        XWPFParagraph ps;
        XWPFParagraph ph;
        assertEquals(7, simple.getParagraphs().size());
        assertEquals(5, hyperlink.getParagraphs().size());

        // Simple text
        ps = simple.getParagraphs().get(0);
        assertEquals("I am a test document", ps.getParagraphText());
        assertEquals(1, ps.getRuns().size());

        ph = hyperlink.getParagraphs().get(4);
        assertEquals("We have a hyperlink here, and another.", ph.getParagraphText());
        assertEquals(3, ph.getRuns().size());


        // The proper way to do hyperlinks(!)
        assertFalse(ps.getRuns().get(0) instanceof XWPFHyperlinkRun);
        assertFalse(ph.getRuns().get(0) instanceof XWPFHyperlinkRun);
        assertInstanceOf(XWPFHyperlinkRun.class, ph.getRuns().get(1));
        assertFalse(ph.getRuns().get(2) instanceof XWPFHyperlinkRun);

        XWPFHyperlinkRun link = (XWPFHyperlinkRun) ph.getRuns().get(1);
        assertEquals("http://poi.apache.org/", link.getHyperlink(hyperlink).getURL());
    }

    @Test
    void testComments() {
        int numComments = 0;
        for (XWPFParagraph p : comments.getParagraphs()) {
            XWPFCommentsDecorator d = new XWPFCommentsDecorator(p, null);
            if (d.getCommentText().length() > 0) {
                numComments++;
                assertEquals("\tComment by", d.getCommentText().substring(0, 11));
            }
        }
        assertEquals(3, numComments);
    }

    @Test
    void testRepliesAndResolvedComments() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFComments docComments = doc.createComments();
            XWPFComment question = comment(docComments.createComment(BigInteger.ZERO), "Alice", "a question");
            XWPFComment answer = comment(question.createReply(BigInteger.ONE), "Bob", "an answer");
            XWPFComment fix = comment(docComments.createComment(BigInteger.valueOf(2)), "Carol", "please fix");
            XWPFComment fixed = comment(fix.createReply(BigInteger.valueOf(3)), "Bob", "fixed");
            fixed.setResolved(true);
            comment(docComments.createComment(BigInteger.valueOf(4)), "Carol", "a note");

            anchored(doc, "First.", 0, 1);
            anchored(doc, "Second.", 2, 3);
            anchored(doc, "Third.", 4);
            assertEquals(question, answer.getParentComment());

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                List<XWPFParagraph> paragraphs = docIn.getParagraphs();
                assertEquals("\tComment by Alice: a question\tReply by Bob: an answer",
                        new XWPFCommentsDecorator(paragraphs.get(0), null).getCommentText());
                assertEquals("\tComment by Carol (resolved): please fix\tReply by Bob (resolved): fixed",
                        new XWPFCommentsDecorator(paragraphs.get(1), null).getCommentText());
                assertEquals("\tComment by Carol: a note",
                        new XWPFCommentsDecorator(paragraphs.get(2), null).getCommentText());

                // a reply is resolved with the comment it replies to
                docIn.getDocCommentsExtended().getCtCommentsEx().getCommentExArray(3).setDone(false);
                assertEquals("\tComment by Carol (resolved): please fix\tReply by Bob (resolved): fixed",
                        new XWPFCommentsDecorator(paragraphs.get(1), null).getCommentText());

                try (XWPFWordExtractor extractor = new XWPFWordExtractor(docIn)) {
                    assertEquals("First.\tComment by Alice: a question\tReply by Bob: an answer\n\n"
                            + "Second.\tComment by Carol (resolved): please fix\tReply by Bob (resolved): fixed\n\n"
                            + "Third.\tComment by Carol: a note\n\n", extractor.getText());
                }
            }
        }
    }

    @Test
    void testCommentsWithoutCommentsExtendedPart() {
        // comments.docx has no part that says what is a reply or resolved
        for (XWPFParagraph p : comments.getParagraphs()) {
            String text = new XWPFCommentsDecorator(p, null).getCommentText();
            assertFalse(text.contains("Reply by"), text);
            assertFalse(text.contains("(resolved)"), text);
        }
    }

    private static XWPFComment comment(XWPFComment comment, String author, String text) {
        comment.setAuthor(author);
        XWPFParagraph paragraph = comment.getParagraphs().isEmpty()
                ? comment.createParagraph() : comment.getParagraphArray(0);
        paragraph.createRun().setText(text);
        return comment;
    }

    private static void anchored(XWPFDocument doc, String text, int... ids) {
        CTP ctp = doc.createParagraph().getCTP();
        for (int id : ids) {
            ctp.addNewCommentRangeStart().setId(BigInteger.valueOf(id));
        }
        ctp.addNewR().addNewT().setStringValue(text);
        for (int id : ids) {
            ctp.addNewCommentRangeEnd().setId(BigInteger.valueOf(id));
            ctp.addNewR().addNewCommentReference().setId(BigInteger.valueOf(id));
        }
    }
}
