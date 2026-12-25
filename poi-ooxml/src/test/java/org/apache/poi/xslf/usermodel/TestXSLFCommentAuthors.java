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

import static org.apache.poi.xslf.XSLFTestDataSamples.writeOutAndReadBack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import org.apache.poi.sl.extractor.SlideShowExtractor;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.presentationml.x2006.main.CTComment;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthor;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentAuthorList;
import org.openxmlformats.schemas.presentationml.x2006.main.CTCommentList;

class TestXSLFCommentAuthors {

    private static String name(XSLFCommentAuthors authors, long id) {
        CTCommentAuthor author = authors.getAuthorById(id);
        return author == null ? null : author.getName();
    }

    private static CTCommentAuthor addAuthor(CTCommentAuthorList list, long id, String name) {
        CTCommentAuthor author = list.addNewCmAuthor();
        author.setId(id);
        author.setName(name);
        author.setInitials("I");
        author.setLastIdx(1);
        author.setClrIdx(0);
        return author;
    }

    @Test
    void testGetAuthorByIdAfterChanges() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            slide.createComment("First Author", "one");
            slide.createComment("Second Author", "two");
            XSLFCommentAuthors authors = ppt.getCommentAuthors();
            assertEquals("First Author", name(authors, 0));
            assertEquals("Second Author", name(authors, 1));
            assertNull(authors.getAuthorById(2));
            assertNull(authors.getAuthorById(-1));

            // an author added after a lookup, by a comment and to the list of authors itself
            slide.createComment("Third Author", "three");
            assertEquals("Third Author", name(authors, 2));
            CTCommentAuthorList list = authors.getCTCommentAuthorsList();
            addAuthor(list, 40, "Fourth Author");
            assertEquals("Fourth Author", name(authors, 40));

            // an id set after a lookup
            list.getCmAuthorArray(1).setId(50);
            assertEquals("Second Author", name(authors, 50));
            assertNull(authors.getAuthorById(1));

            // the first of two authors with an id
            addAuthor(list, 50, "Fifth Author");
            assertEquals("Second Author", name(authors, 50));

            // an author taken out of the list
            list.removeCmAuthor(1);
            assertEquals("Fifth Author", name(authors, 50));
            list.removeCmAuthor(list.sizeOfCmAuthorArray() - 1);
            assertNull(authors.getAuthorById(50));
            assertEquals("First Author", name(authors, 0));
            assertEquals("Third Author", name(authors, 2));
            assertEquals("Fourth Author", name(authors, 40));

            List<XSLFComment> comments = slide.getComments();
            assertEquals("First Author", comments.get(0).getAuthor());
            assertEquals("Third Author", comments.get(2).getAuthor());
        }
    }

    @Test
    void testManyAuthorsAndComments() throws IOException {
        int count = 30_000;
        try (XMLSlideShow ppt1 = new XMLSlideShow()) {
            XSLFSlide slide = ppt1.createSlide();
            slide.createComment("Author 0", "comment 0");
            CTCommentAuthorList authorList = ppt1.getCommentAuthors().getCTCommentAuthorsList();
            CTCommentList commentList = slide.getCommentsPart().getCTCommentsList();
            for (int i = 1; i < count; i++) {
                addAuthor(authorList, i, "Author " + i);
                // of the authors from the last to the first
                CTComment comment = commentList.addNewCm();
                comment.setAuthorId(count - i);
                comment.setIdx(1);
                comment.addNewPos().setX(10);
                comment.getPos().setY(10);
                comment.setText("comment " + i);
            }

            assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
                try (XMLSlideShow ppt2 = writeOutAndReadBack(ppt1)) {
                    List<XSLFComment> comments = ppt2.getSlides().get(0).getComments();
                    assertEquals(count, comments.size());
                    for (int i = 1; i < count; i++) {
                        assertEquals("Author " + (count - i), comments.get(i).getAuthor());
                    }
                    try (SlideShowExtractor<XSLFShape, XSLFTextParagraph> extractor = new SlideShowExtractor<>(ppt2)) {
                        extractor.setCloseFilesystem(false);
                        extractor.setCommentsByDefault(true);
                        String text = extractor.getText();
                        assertTrue(text.contains("Author 1 - comment " + (count - 1)), "last comment");
                        assertTrue(text.contains("Author " + (count - 1) + " - comment 1"), "first comment");
                    }
                }
            });
        }
    }
}
