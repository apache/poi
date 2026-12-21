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

package org.apache.poi.xssf.usermodel;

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
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTPerson;
import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTThreadedComment;
import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTThreadedComments;
import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIDataSamples;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.junit.jupiter.api.Test;

class TestXSSFThreadedComments {
    private static final String ID = "{9FE0EFFC-F649-7D41-B909-522703F4B7ED}";
    private static final String PERSON_ID = "{7305E7A7-E410-8C4C-A5C1-67489F9B7D76}";
    private static final String REPLY_ID = "{11111111-2222-3333-4444-555555555555}";
    private static final String OTHER_PERSON_ID = "{AAAAAAAA-BBBB-CCCC-DDDD-EEEEEEEEEEEE}";

    @Test
    void readWorkbookWrittenByExcel() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("64759.xlsx")) {
            XSSFSheet sheet = wb.getSheetAt(0);
            XSSFThreadedComments threaded = sheet.getThreadedComments();
            assertNotNull(threaded);
            assertSame(sheet, threaded.getSheet());
            assertNotNull(wb.getPersons());

            List<XSSFThreadedComment> comments = threaded.getComments();
            assertEquals(1, comments.size());
            XSSFThreadedComment comment = comments.get(0);
            assertSame(threaded, comment.getThreadedComments());
            assertEquals(ID, comment.getId());
            assertEquals(new CellAddress("C2"), comment.getAddress());
            assertEquals("testing\n", comment.getText());
            assertEquals(PERSON_ID, comment.getPersonId());
            assertEquals("Pankaj Chaudhary", comment.getAuthor());
            assertEquals("AD", comment.getPerson().getProviderId());

            Calendar date = comment.getDate();
            assertEquals(2020, date.get(Calendar.YEAR));
            assertEquals(Calendar.SEPTEMBER, date.get(Calendar.MONTH));
            assertEquals(21, date.get(Calendar.DAY_OF_MONTH));
            assertEquals(17, date.get(Calendar.HOUR_OF_DAY));
            assertEquals(32, date.get(Calendar.MINUTE));

            assertFalse(comment.isReply());
            assertNull(comment.getParentId());
            assertNull(comment.getParent());
            assertEquals(Collections.emptyList(), comment.getReplies());
            assertFalse(comment.isResolved());

            assertSame(comment, threaded.getComment(new CellAddress("C2")));
            assertSame(comment, threaded.getCommentById(ID.toLowerCase(java.util.Locale.ROOT)));
            assertNull(threaded.getCommentById(REPLY_ID));
            assertNull(threaded.getCommentById(null));

            // the comment that stands for the thread in older applications is still there
            XSSFComment legacy = sheet.getCellComment(new CellAddress("C2"));
            assertTrue(legacy.getString().getString().startsWith("[Threaded comment]"));
            // a comment of the older kind has no thread
            assertNotNull(sheet.getCellComment(new CellAddress("B3")));
            assertNull(threaded.getComment(new CellAddress("B3")));
        }
    }

    @Test
    void readThreadedCommentsOfSeveralSheets() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("right-to-left.xlsx")) {
            XSSFThreadedComment first = wb.getSheetAt(0).getThreadedComments().getComment(new CellAddress("A3"));
            XSSFThreadedComment second = wb.getSheetAt(1).getThreadedComments().getComment(new CellAddress("A3"));
            assertEquals("test comment", first.getText());
            assertEquals("\u062A\u0639\u0644\u064A\u0642 \u0627\u0644\u0627\u062E\u062A\u0628\u0627\u0631", second.getText());
            assertEquals("PJ Fanning", first.getAuthor());
            assertEquals("PJ Fanning", second.getAuthor());
            assertNull(wb.getSheetAt(0).getThreadedComments().getCommentById(second.getId()));
        }
    }

    @Test
    void readWorkbookNotWrittenByExcel() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("LIBRE_OFFICE-128382-0.xlsx")) {
            XSSFThreadedComment comment = wb.getSheetAt(0).getThreadedComments().getComment(new CellAddress("B25"));
            assertNotNull(comment);
            // done="0", no date, and a person without a user id
            assertFalse(comment.isResolved());
            assertNull(comment.getDate());
            assertEquals("ONLYOFFICE Desktop Editors", comment.getAuthor());
            assertFalse(comment.getPerson().isSetUserId());
            assertTrue(comment.getText().startsWith("This workbook contains examples"));
        }
    }

    @Test
    void repliesAndResolvedThreads() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("64759.xlsx")) {
            XSSFThreadedComments threaded = wb.getSheetAt(0).getThreadedComments();
            CTThreadedComments ct = threaded.getCTThreadedComments();
            CTThreadedComment reply = ct.addNewThreadedComment();
            reply.setId(REPLY_ID);
            // the case of the letters of an id does not matter
            reply.setParentId(ID.toLowerCase(java.util.Locale.ROOT));
            reply.setPersonId(OTHER_PERSON_ID);
            reply.setText("a reply");
            CTThreadedComment other = ct.addNewThreadedComment();
            other.setId("{22222222-2222-3333-4444-555555555555}");
            other.setRef("D7");
            other.setPersonId(PERSON_ID);
            other.setText("another thread");
            ct.getThreadedCommentArray(0).setDone(true);

            CTPerson person = wb.getPersons().getCTPersonList().addNewPerson();
            person.setId(OTHER_PERSON_ID);
            person.setDisplayName("Someone Else");

            // the changes made through the beans are seen
            assertEquals(3, threaded.getComments().size());
            assertEquals("Someone Else", threaded.getCommentById(REPLY_ID).getAuthor());

            try (XSSFWorkbook wbIn = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFThreadedComments read = wbIn.getSheetAt(0).getThreadedComments();
                List<XSSFThreadedComment> comments = read.getComments();
                assertEquals(3, comments.size());
                XSSFThreadedComment first = comments.get(0);
                XSSFThreadedComment readReply = comments.get(1);
                XSSFThreadedComment readOther = comments.get(2);

                assertEquals("testing\n", first.getText());
                assertEquals(Collections.singletonList(readReply), first.getReplies());
                assertTrue(first.isResolved());

                assertTrue(readReply.isReply());
                assertSame(first, readReply.getParent());
                assertEquals("a reply", readReply.getText());
                assertEquals("Someone Else", readReply.getAuthor());
                // a reply is at the cell of its thread, and resolved with it
                assertEquals(new CellAddress("C2"), readReply.getAddress());
                assertTrue(readReply.isResolved());
                assertEquals(Collections.emptyList(), readReply.getReplies());

                assertFalse(readOther.isResolved());
                assertEquals("Pankaj Chaudhary", readOther.getAuthor());
                assertSame(first, read.getComment(new CellAddress("C2")));
                assertSame(readOther, read.getComment(new CellAddress("D7")));
                assertEquals(Arrays.asList(first, readReply, readOther), read.getComments());
            }
        }
    }

    @Test
    void commentThatRepliesToItselfOrToNothing() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("64759.xlsx")) {
            XSSFThreadedComments threaded = wb.getSheetAt(0).getThreadedComments();
            CTThreadedComments ct = threaded.getCTThreadedComments();
            ct.getThreadedCommentArray(0).setParentId(ID);
            CTThreadedComment lost = ct.addNewThreadedComment();
            lost.setId(REPLY_ID);
            lost.setParentId("{33333333-2222-3333-4444-555555555555}");
            lost.setPersonId("{44444444-2222-3333-4444-555555555555}");

            XSSFThreadedComment first = threaded.getComments().get(0);
            assertTrue(first.isReply());
            assertNull(first.getParent());
            assertEquals(Collections.emptyList(), first.getReplies());
            assertFalse(first.isResolved());

            XSSFThreadedComment second = threaded.getComments().get(1);
            assertNull(second.getParent());
            assertNull(second.getAddress());
            assertNull(second.getAuthor());
            assertNull(second.getText());
        }
    }

    @Test
    void workbookWithoutThreadedComments() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            assertNull(sheet.getThreadedComments());
            assertNull(wb.getPersons());
        }
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("WithVariousData.xlsx")) {
            assertNull(wb.getSheetAt(0).getThreadedComments());
            assertNull(wb.getPersons());
        }
    }

    @Test
    void partsMadeForNewWorkbook() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFThreadedComments threaded = (XSSFThreadedComments)
                    sheet.createRelationship(XSSFRelation.THREADED_COMMENTS, wb.getXssfFactory(), 1);
            XSSFPersons persons = (XSSFPersons) wb.createRelationship(XSSFRelation.PERSONS, wb.getXssfFactory());
            CTPerson person = persons.getCTPersonList().addNewPerson();
            person.setId(PERSON_ID);
            person.setDisplayName("A Person");
            CTThreadedComment comment = threaded.getCTThreadedComments().addNewThreadedComment();
            comment.setId(ID);
            comment.setRef("A1");
            comment.setPersonId(PERSON_ID);
            comment.setText("made with POI");

            try (XSSFWorkbook wbIn = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFThreadedComment read = wbIn.getSheetAt(0).getThreadedComments().getComment(new CellAddress("A1"));
                assertEquals("made with POI", read.getText());
                assertEquals("A Person", read.getAuthor());
                assertSame(wbIn.getPersons().getPerson(PERSON_ID), read.getPerson());
            }
        }
    }

    @Test
    void partsThatCannotBeParsedAreLeftAlone() throws Exception {
        byte[] broken = "<ThreadedComments".getBytes(StandardCharsets.UTF_8);
        String[] names = {"/xl/threadedComments/threadedComment1.xml", "/xl/persons/person.xml"};

        UnsynchronizedByteArrayOutputStream bytes = UnsynchronizedByteArrayOutputStream.builder().get();
        try (InputStream is = POIDataSamples.getSpreadSheetInstance().openResourceAsStream("64759.xlsx");
             OPCPackage pkg = OPCPackage.open(is)) {
            for (String name : names) {
                PackagePart part = pkg.getPart(PackagingURIHelper.createPartName(name));
                try (OutputStream out = part.getOutputStream()) {
                    out.write(broken);
                }
            }
            pkg.save(bytes);
        }

        try (XSSFWorkbook wb = new XSSFWorkbook(bytes.toInputStream())) {
            XSSFThreadedComments threaded = wb.getSheetAt(0).getThreadedComments();
            assertNull(threaded.getCTThreadedComments());
            assertEquals(Collections.emptyList(), threaded.getComments());
            assertNull(threaded.getComment(new CellAddress("C2")));
            assertNull(threaded.getCommentById(ID));
            assertNull(wb.getPersons().getCTPersonList());
            assertNull(wb.getPersons().getPerson(PERSON_ID));
            assertNotNull(wb.getSheetAt(0).getCellComment(new CellAddress("C2")));

            try (XSSFWorkbook wbIn = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                for (String name : names) {
                    PackagePart part = wbIn.getPackage().getPart(PackagingURIHelper.createPartName(name));
                    try (InputStream is = part.getInputStream()) {
                        assertArrayEquals(broken, IOUtils.toByteArray(is), name);
                    }
                }
            }
        }
    }
}
