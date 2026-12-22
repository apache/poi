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
package org.apache.poi.ooxml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.poi.common.usermodel.ThreadedComment;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.apache.poi.xslf.usermodel.TestXSLFModernComments;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.apache.poi.xwpf.usermodel.XWPFComment;
import org.apache.poi.xwpf.usermodel.XWPFComments;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

/**
 * The comments of the three formats that can be replied to, read through what they have in
 * common
 */
class TestThreadedComment {

    /**
     * Writes the threads of a document the same way, whatever the format: the comments that are
     * not replies, each with its replies
     */
    private static List<String> threads(Iterable<? extends ThreadedComment> comments) {
        List<String> threads = new ArrayList<>();
        for (ThreadedComment comment : comments) {
            if (comment.isReply()) {
                assertNotNull(comment.getParent(), "a reply in these documents has its parent");
                continue;
            }
            assertNull(comment.getParent());
            StringBuilder thread = new StringBuilder();
            thread.append(comment.getAuthor()).append(": ").append(comment.getText().trim());
            if (comment.isResolved()) {
                thread.append(" (resolved)");
            }
            for (ThreadedComment reply : comment.getReplies()) {
                assertTrue(reply.isReply());
                assertSame(comment, reply.getParent());
                assertNotNull(reply.getId());
                assertEquals(comment.isResolved(), reply.isResolved());
                thread.append(" > ").append(reply.getAuthor()).append(": ").append(reply.getText().trim());
            }
            threads.add(thread.toString());
        }
        return threads;
    }

    @Test
    void wordComments() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFComments comments = doc.createComments();
            XWPFComment question = comments.createComment(BigInteger.ZERO);
            question.setAuthor("Alice");
            question.createParagraph().createRun().setText("A question");
            XWPFComment answer = question.createReply(BigInteger.ONE);
            answer.setAuthor("Bob");
            answer.createParagraph().createRun().setText("An answer");
            XWPFComment done = comments.createComment(BigInteger.valueOf(2));
            done.setAuthor("Bob");
            done.createParagraph().createRun().setText("Done");
            done.setResolved(true);

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                XWPFComment[] read = docIn.getComments();
                assertEquals(Arrays.asList("Alice: A question > Bob: An answer", "Bob: Done (resolved)"),
                        threads(Arrays.asList(read)));
                // the methods of the interface are those XWPFComment already had under other names
                assertFalse(read[0].isReply());
                assertTrue(read[1].isReply());
                assertSame(read[1].getParentComment(), read[1].getParent());
                assertSame(read[0], read[1].getParent());
            }
        }
    }

    @Test
    void excelThreadedComments() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("64759.xlsx")) {
            assertEquals(Arrays.asList("Pankaj Chaudhary: testing"),
                    threads(wb.getSheetAt(0).getThreadedComments().getComments()));
        }
    }

    @Test
    void powerPointModernComments() throws IOException {
        try (XMLSlideShow ppt = TestXSLFModernComments.createPresentation();
             XMLSlideShow pptIn = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
            assertEquals(Arrays.asList(
                    "Alice Author: Open thread: a question > Bob Builder: First reply"
                            + " > Alice Author: Second reply, line one\nSecond reply, line two",
                    "Bob Builder: Resolved thread: please fix (resolved) > Alice Author: Fixed",
                    "null: Plain comment, no reply"),
                    threads(pptIn.getSlides().get(0).getModernComments()));
        }
    }
}
