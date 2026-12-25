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

import java.io.IOException;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFtnEdn;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFtnEdn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestXWPFFootnotes {
    @Test
    void testCreateFootnotes() throws IOException{
        try (XWPFDocument docOut = new XWPFDocument()) {

            XWPFAbstractFootnotesEndnotes footnotes = docOut.createFootnotes();

            assertNotNull(footnotes);

            XWPFAbstractFootnotesEndnotes secondFootnotes = docOut.createFootnotes();

            assertSame(footnotes, secondFootnotes);
        }
    }

    @Test
    void testAddFootnotesToDocument() throws IOException {
        try (XWPFDocument docOut = new XWPFDocument()) {

            // NOTE: XWPFDocument.createFootnote() delegates directly
            //       to XWPFFootnotes.createFootnote() so this tests
            //       both creation of new XWPFFootnotes in document
            //       and XWPFFootnotes.createFootnote();
            XWPFFootnote footnote = docOut.createFootnote();
            BigInteger noteId = footnote.getId();

            XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(docOut);

            XWPFFootnote note = docIn.getFootnoteByID(noteId.intValue());
            assertNotNull(note);
            assertEquals(STFtnEdn.NORMAL, note.getCTFtnEdn().getType());
        }
    }

    /**
     * Bug 55066 - avoid double loading the footnotes
     */
    @Test
    void testLoadFootnotesOnce() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("Bug54849.docx")) {
            List<XWPFFootnote> footnotes = doc.getFootnotes();
            int hits = 0;
            for (XWPFFootnote fn : footnotes) {
                for (IBodyElement e : fn.getBodyElements()) {
                    if (e instanceof XWPFParagraph) {
                        String txt = ((XWPFParagraph) e).getText();
                        if (txt.contains("Footnote_sdt")) {
                            hits++;
                        }
                    }
                }
            }
            assertEquals(1, hits, "Load footnotes once");
        }
    }

    private static void addReference(XWPFParagraph paragraph, BigInteger id, boolean footnote) {
        if (footnote) {
            paragraph.createRun().getCTR().addNewFootnoteReference().setId(id);
        } else {
            paragraph.createRun().getCTR().addNewEndnoteReference().setId(id);
        }
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + part.length())) {
            count++;
        }
        return count;
    }

    @Test
    @Timeout(60)
    void testNotesThatReferToOtherNotes() throws IOException {
        // each note refers twice to the one before it, and the first one to itself and to the last
        int count = 40;
        try (XWPFDocument docOut = new XWPFDocument()) {
            BigInteger[] ids = new BigInteger[count];
            XWPFParagraph[] paragraphs = new XWPFParagraph[count];
            for (int i = 0; i < count; i++) {
                XWPFFootnote note = docOut.createFootnote();
                ids[i] = note.getId();
                paragraphs[i] = note.createParagraph();
                paragraphs[i].createRun().setText("<note" + i + ">");
            }
            for (int i = 0; i < count; i++) {
                addReference(paragraphs[i], ids[i == 0 ? 0 : i - 1], true);
                addReference(paragraphs[i], ids[i == 0 ? count - 1 : i - 1], true);
            }
            addReference(docOut.createParagraph(), ids[count - 1], true);

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(docOut)) {
                // the note that is referred to, with its own text
                String bodyText = docIn.getParagraphs().get(0).getText();
                assertEquals(1, count(bodyText, "<note39>"), bodyText);
                assertEquals(0, count(bodyText, "<note38>"), bodyText);
                assertEquals(bodyText, "[footnoteRef:" + ids[39] + "]" + docIn.getParagraphs().get(0).getFootnoteText());

                for (int i = 0; i < count; i++) {
                    XWPFFootnote note = docIn.getFootnoteByID(ids[i].intValue());
                    String text = note.getParagraphs().get(note.getParagraphs().size() - 1).getText();
                    String message = i + ": " + text;
                    if (i == 0) {
                        // itself, once more for the reference to itself, and the last one
                        assertEquals(2, count(text, "<note0>"), message);
                        assertEquals(1, count(text, "<note39>"), message);
                        assertEquals(0, count(text, "<note38>"), message);
                    } else {
                        assertEquals(1, count(text, "<note" + i + ">"), message);
                        assertEquals(2, count(text, "<note" + (i - 1) + ">"), message);
                        if (i > 1) {
                            assertEquals(0, count(text, "<note" + (i - 2) + ">"), message);
                        }
                    }
                    assertTrue(text.length() < 300, message);
                }

                // a note that is read after the one that refers to it is found as well
                String first = docIn.getFootnoteByID(ids[0].intValue()).getParagraphs().get(0).getFootnoteText();
                assertFalse(first.contains("not found"), first);
            }
        }
    }

    @Test
    @Timeout(60)
    void testManyReferencesToLongNotes() throws IOException {
        // text that doesn't compress to almost nothing
        StringBuilder longText = new StringBuilder();
        Random random = new Random(42);
        for (int i = 0; i < 200_000; i++) {
            longText.append((char) ('a' + random.nextInt(26)));
        }
        try (XWPFDocument docOut = new XWPFDocument()) {
            XWPFFootnote footnote = docOut.createFootnote();
            footnote.createParagraph().createRun().setText(longText.toString());
            XWPFEndnote endnote = docOut.createEndnote();
            endnote.createParagraph().createRun().setText("END" + longText);
            for (int i = 0; i < 4000; i++) {
                XWPFParagraph paragraph = docOut.createParagraph();
                paragraph.createRun().setText(longText.substring(i * 40, i * 40 + 40));
                addReference(paragraph, footnote.getId(), true);
                addReference(paragraph, endnote.getId(), false);
            }

            // the text of the notes for all of the references would be 1.6 billion characters
            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(docOut)) {
                assertEquals(4000, docIn.getParagraphs().size());
                for (int i : new int[]{0, 1999, 3999}) {
                    String text = docIn.getParagraphs().get(i).getFootnoteText();
                    assertEquals(1, count(text, longText.substring(0, 1000)) - count(text, "END" + longText.substring(0, 1000)));
                    assertEquals(1, count(text, "END" + longText.substring(0, 1000)));
                    assertTrue(text.length() > 400_000 && text.length() < 400_100, "length " + text.length());
                    assertTrue(docIn.getParagraphs().get(i).getText().endsWith(text));
                }

                // the text is that of the notes when it is asked for
                XWPFFootnote readFootnote = docIn.getFootnoteByID(footnote.getId().intValue());
                List<XWPFRun> runs = readFootnote.getParagraphs().get(readFootnote.getParagraphs().size() - 1).getRuns();
                runs.get(runs.size() - 1).setText("changed", 0);
                String text = docIn.getParagraphs().get(5).getFootnoteText();
                assertEquals(1, count(text, "changed"));
                assertTrue(text.length() < 200_100, "length " + text.length());
            }
        }
    }

    @Test
    @Timeout(120)
    void testManyNotesAndReferences() throws IOException {
        int count = 20_000;
        try (XWPFDocument docOut = new XWPFDocument()) {
            XWPFFootnotes footnotes = docOut.createFootnotes();
            BigInteger[] ids = new BigInteger[count];
            for (int i = 0; i < count; i++) {
                // with an id of its own: createFootnote() looks at every note for the next id
                ids[i] = BigInteger.valueOf(10L + i);
                CTFtnEdn note = CTFtnEdn.Factory.newInstance();
                note.setId(ids[i]);
                note.addNewP().addNewR().addNewT().setStringValue("<f" + i + ">");
                footnotes.addFootnote(note);
                XWPFParagraph paragraph = docOut.createParagraph();
                addReference(paragraph, ids[i], true);
                // and one to a note that doesn't exist, for some
                if (i % 100 == 0) {
                    addReference(paragraph, BigInteger.valueOf(1_000_000L + i), true);
                }
            }

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(docOut)) {
                List<XWPFParagraph> paragraphs = docIn.getParagraphs();
                assertEquals(count, paragraphs.size());
                for (int i = 0; i < count; i++) {
                    String text = paragraphs.get(i).getFootnoteText();
                    assertEquals(1, count(text, "<f" + i + ">"), text);
                    assertEquals(i % 100 == 0, text.contains("not found"), text);
                }
            }
        }
    }

    @Test
    void testGetFootnoteByIdAfterChanges() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFFootnote first = doc.createFootnote();
            XWPFFootnote second = doc.createFootnote();
            int firstId = first.getId().intValue();
            int secondId = second.getId().intValue();
            assertSame(first, doc.getFootnoteByID(firstId));
            assertSame(second, doc.getFootnoteByID(secondId));
            assertNull(doc.getFootnoteByID(500));

            // a note added after a lookup
            XWPFFootnote third = doc.createFootnote();
            assertSame(third, doc.getFootnoteByID(third.getId().intValue()));

            // an id set after a lookup
            second.getCTFtnEdn().setId(BigInteger.valueOf(500));
            assertSame(second, doc.getFootnoteByID(500));
            assertNull(doc.getFootnoteByID(secondId));

            // the first of two notes with the same id
            third.getCTFtnEdn().setId(BigInteger.valueOf(500));
            assertSame(second, doc.getFootnoteByID(500));

            // a removed note
            assertTrue(doc.removeFootnote(doc.getFootnotes().indexOf(second)));
            assertSame(third, doc.getFootnoteByID(500));
            assertTrue(doc.removeFootnote(doc.getFootnotes().indexOf(third)));
            assertNull(doc.getFootnoteByID(500));
            assertSame(first, doc.getFootnoteByID(firstId));

            // endnotes are apart from footnotes
            XWPFEndnote endnote = doc.createEndnote();
            assertSame(endnote, doc.getEndnoteByID(endnote.getId().intValue()));
            assertNull(doc.getEndnoteByID(500));
        }
    }

    /** the lowest id that isn't in use, from the given one */
    private static BigInteger lowestFreeId(XWPFDocument doc, int from) {
        Set<BigInteger> ids = new HashSet<>();
        for (XWPFFootnote note : doc.getFootnotes()) {
            ids.add(note.getId());
        }
        for (XWPFEndnote note : doc.getEndnotes()) {
            ids.add(note.getId());
        }
        long id = from;
        while (ids.contains(BigInteger.valueOf(id))) {
            id++;
        }
        return BigInteger.valueOf(id);
    }

    private static int noteCount(XWPFDocument doc) {
        return doc.getFootnotes().size() + doc.getEndnotes().size();
    }

    /** creates a note and checks its id: the lowest that isn't in use, from the number of notes with it */
    private static BigInteger createNote(XWPFDocument doc, boolean footnote) {
        BigInteger expected = lowestFreeId(doc, noteCount(doc) + 1);
        BigInteger id = footnote ? doc.createFootnote().getId() : doc.createEndnote().getId();
        assertEquals(expected, id);
        return id;
    }

    private static void addFootnoteWithId(XWPFDocument doc, long id) {
        CTFtnEdn note = CTFtnEdn.Factory.newInstance();
        note.setId(BigInteger.valueOf(id));
        doc.createFootnotes().addFootnote(note);
    }

    @Test
    void testIdsOfCreatedNotes() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            assertEquals(BigInteger.ONE, createNote(doc, true));
            assertEquals(BigInteger.valueOf(2), createNote(doc, true));
            assertEquals(BigInteger.valueOf(3), createNote(doc, false));
            assertEquals(BigInteger.valueOf(4), createNote(doc, true));

            // ids that are in use ahead of the number of notes, with gaps between them
            addFootnoteWithId(doc, 7);
            addFootnoteWithId(doc, 8);
            addFootnoteWithId(doc, 11);
            assertEquals(BigInteger.valueOf(9), createNote(doc, false));
            assertEquals(BigInteger.valueOf(10), createNote(doc, false));
            assertEquals(BigInteger.valueOf(12), createNote(doc, true));
            assertEquals(BigInteger.valueOf(13), createNote(doc, false));

            // fewer notes
            assertTrue(doc.removeFootnote(doc.getFootnotes().size() - 1));
            assertTrue(doc.removeEndnote(0));
            assertTrue(doc.removeFootnote(0));
            for (int i = 0; i < 6; i++) {
                createNote(doc, i % 2 == 0);
            }

            // a note with the id that would be next, added between notes that are created
            addFootnoteWithId(doc, lowestFreeId(doc, noteCount(doc) + 2).longValue());
            for (int i = 0; i < 6; i++) {
                createNote(doc, i % 3 == 0);
            }

            Set<BigInteger> ids = new HashSet<>();
            for (XWPFFootnote footnote : doc.getFootnotes()) {
                assertTrue(ids.add(footnote.getId()), "footnote " + footnote.getId());
            }
            for (XWPFEndnote endnote : doc.getEndnotes()) {
                assertTrue(ids.add(endnote.getId()), "endnote " + endnote.getId());
            }
        }
    }

    @Test
    void testNextIdWithoutCreatingNotes() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            FootnoteEndnoteIdManager idManager = doc.createFootnotes().getIdManager();
            assertEquals(BigInteger.ONE, createNote(doc, true));
            assertEquals(BigInteger.valueOf(2), createNote(doc, true));

            // asked for and not used
            assertEquals(BigInteger.valueOf(3), idManager.nextId());
            assertEquals(BigInteger.valueOf(3), idManager.nextId());

            // a note added with the id that was returned
            addFootnoteWithId(doc, 3);
            assertEquals(BigInteger.valueOf(4), idManager.nextId());

            // a note added with another id than the one that was returned
            addFootnoteWithId(doc, 5);
            assertEquals(BigInteger.valueOf(4), idManager.nextId());
            addFootnoteWithId(doc, 4);
            assertEquals(BigInteger.valueOf(6), idManager.nextId());

            // a note added with the id that would be next, after a note that was created
            assertEquals(BigInteger.valueOf(6), createNote(doc, false));
            addFootnoteWithId(doc, 7);
            assertEquals(lowestFreeId(doc, noteCount(doc)), idManager.nextId());
            assertEquals(BigInteger.valueOf(8), idManager.nextId());
            assertEquals(BigInteger.valueOf(8), createNote(doc, true));
        }
    }

    @Test
    @Timeout(60)
    void testCreateManyNotes() throws IOException {
        int count = 30_000;
        try (XWPFDocument doc = new XWPFDocument()) {
            for (int i = 0; i < count; i++) {
                BigInteger id = i % 3 == 0 ? doc.createEndnote().getId() : doc.createFootnote().getId();
                assertEquals(BigInteger.valueOf(i + 1), id);
            }
            assertEquals(count, doc.getFootnotes().size() + doc.getEndnotes().size());
            assertEquals(BigInteger.valueOf(count + 1), createNote(doc, true));
        }
    }
}
