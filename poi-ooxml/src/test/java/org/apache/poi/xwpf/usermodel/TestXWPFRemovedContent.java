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
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.common.usermodel.PictureType;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFtnEdn;

/**
 * Removing content with {@code removeUnusedParts} must release what only that content referred to: footnotes,
 * endnotes, comments and the pictures and hyperlink targets related to the part. Otherwise they are written out
 * with the document although the content is gone. Without the flag, removing content changes nothing else.
 */
class TestXWPFRemovedContent {

    @Test
    void removedParagraphReleasesFootnote() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("footnotes.docx")) {
            assertEquals(3, doc.getFootnotes().size());
            assertNotNull(doc.getFootnoteByID(1));

            XWPFParagraph p = paragraphWith(doc.getParagraphs(), "footnoteReference");
            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(p), true));

            assertNull(doc.getFootnoteByID(1));
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                // only the separators remain
                assertEquals(2, back.getFootnotes().size());
                assertNull(back.getFootnoteByID(1));
                assertNotNull(back.getFootnoteByID(-1));
                assertNotNull(back.getFootnoteByID(0));
            }
        }
    }

    @Test
    void removedParagraphKeepsFootnoteByDefault() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("footnotes.docx")) {
            XWPFParagraph p = paragraphWith(doc.getParagraphs(), "footnoteReference");
            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(p)));

            // the paragraph may be put back, e.g. to move it
            assertNotNull(doc.getFootnoteByID(1));
            assertEquals(3, doc.getFootnotes().size());
        }
    }

    @Test
    void removedParagraphReleasesEndnote() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("endnotes.docx")) {
            assertEquals(3, doc.getEndnotes().size());
            assertEquals(1, countNormalNotes(doc.getEndnotes()));

            XWPFParagraph p = paragraphWith(doc.getParagraphs(), "endnoteReference");
            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(p), true));

            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertEquals(2, back.getEndnotes().size());
                assertEquals(0, countNormalNotes(back.getEndnotes()));
            }
        }
    }

    @Test
    void sharedFootnoteIsKeptUntilItsLastReferenceIsRemoved() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            doc.createFootnotes();
            XWPFFootnote footnote = doc.createFootnote();
            footnote.createParagraph().createRun().setText("shared");
            int id = footnote.getId().intValue();
            XWPFParagraph first = doc.createParagraph();
            first.addFootnoteReference(footnote);
            XWPFParagraph second = doc.createParagraph();
            second.addFootnoteReference(footnote);

            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(first), true));
            assertNotNull(doc.getFootnoteByID(id), "still referenced by the second paragraph");

            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(second), true));
            assertNull(doc.getFootnoteByID(id));
            assertEquals(0, countNormalNotes(doc.getFootnotes()));
        }
    }

    @Test
    void removedBodyElementsReleaseFootnotesAtOnce() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            doc.createFootnotes();
            XWPFFootnote shared = doc.createFootnote();
            XWPFFootnote own = doc.createFootnote();
            XWPFFootnote kept = doc.createFootnote();
            int sharedId = shared.getId().intValue();
            int ownId = own.getId().intValue();
            int keptId = kept.getId().intValue();
            XWPFParagraph first = doc.createParagraph();
            first.addFootnoteReference(shared);
            first.addFootnoteReference(own);
            XWPFParagraph second = doc.createParagraph();
            second.addFootnoteReference(shared);
            XWPFParagraph third = doc.createParagraph();
            third.addFootnoteReference(kept);
            third.addFootnoteReference(shared);

            List<IBodyElement> toRemove = new ArrayList<>();
            toRemove.add(first);
            toRemove.add(second);
            assertEquals(2, doc.removeBodyElements(toRemove, true));

            assertNull(doc.getFootnoteByID(ownId));
            assertNotNull(doc.getFootnoteByID(sharedId), "still referenced by the third paragraph");
            assertNotNull(doc.getFootnoteByID(keptId));
            assertEquals(2, countNormalNotes(doc.getFootnotes()));
        }
    }

    @Test
    void removedParagraphReleasesCommentAndItsPictures() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("testComment.docx")) {
            assertEquals(1, doc.getComments().length);
            assertEquals(1, doc.getDocComments().getAllPictures().size());

            XWPFParagraph p = paragraphWith(doc.getParagraphs(), "commentReference");
            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(p), true));

            assertEquals(0, doc.getComments().length);
            assertEquals(0, doc.getDocComments().getAllPictures().size());
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertEquals(0, back.getComments().length);
                assertFalse(hasPart(back.getPackage(), "/word/media/image1.png"));
            }
        }
    }

    @Test
    void removedCommentReleasesItsPictures() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("testComment.docx")) {
            XWPFComments comments = doc.getDocComments();
            assertEquals(1, comments.getAllPictures().size());

            assertTrue(comments.removeComment(0, true));

            assertEquals(0, comments.getAllPictures().size());
            assertEquals(0, doc.getAllPackagePictures().size());
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertFalse(hasPart(back.getPackage(), "/word/media/image1.png"));
            }
        }
    }

    @Test
    void removedRunAndParagraphReleasePictures() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("VariousPictures.docx")) {
            assertEquals(5, doc.getAllPictures().size());
            // one paragraph holds all five pictures, one per run
            XWPFParagraph p = paragraphWith(doc.getParagraphs(), "r:embed");
            XWPFRun run = p.getRuns().stream().filter(r -> !r.getEmbeddedPictures().isEmpty()).findFirst().orElseThrow();
            String relId = run.getEmbeddedPictures().get(0).getCTPicture().getBlipFill().getBlip().getEmbed();
            String partName = doc.getPictureDataByID(relId).getPackagePart().getPartName().getName();

            assertTrue(p.removeRun(p.getRuns().indexOf(run), true));

            assertEquals(4, doc.getAllPictures().size());
            assertEquals(4, doc.getAllPackagePictures().size());
            assertNull(doc.getPictureDataByID(relId));

            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(p), true));

            assertEquals(0, doc.getAllPictures().size());
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertEquals(0, back.getAllPictures().size());
                assertFalse(hasPart(back.getPackage(), partName));
                assertEquals(6, back.getParagraphs().size());
            }
        }
    }

    @Test
    void removedRunKeepsPictureByDefault() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("VariousPictures.docx")) {
            XWPFParagraph p = paragraphWith(doc.getParagraphs(), "r:embed");
            XWPFRun run = p.getRuns().stream().filter(r -> !r.getEmbeddedPictures().isEmpty()).findFirst().orElseThrow();

            assertTrue(p.removeRun(p.getRuns().indexOf(run)));

            assertEquals(5, doc.getAllPictures().size());
        }
    }

    @Test
    void sharedPictureIsKeptUntilItsLastReferenceIsRemoved() throws Exception {
        byte[] image = XWPFTestDataSamples.getImage("abstract1.jpg");
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph first = doc.createParagraph();
            first.createRun().addPicture(new ByteArrayInputStream(image), PictureType.JPEG, "abstract1.jpg", 100, 100);
            XWPFParagraph second = doc.createParagraph();
            second.createRun().addPicture(new ByteArrayInputStream(image), PictureType.JPEG, "abstract1.jpg", 100, 100);
            assertEquals(1, doc.getAllPackagePictures().size(), "the same picture data is stored once");

            assertTrue(first.removeRun(0, true));
            assertEquals(1, doc.getAllPictures().size(), "still used by the second paragraph");

            assertTrue(second.removeRun(0, true));
            assertEquals(0, doc.getAllPictures().size());
            assertEquals(0, doc.getAllPackagePictures().size());

            // the removed part must not be reused for the same picture data
            doc.createParagraph().createRun().addPicture(new ByteArrayInputStream(image), PictureType.JPEG, "abstract1.jpg", 100, 100);
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertEquals(1, back.getAllPictures().size());
                assertArrayEquals(image, back.getAllPictures().get(0).getData());
            }
        }
    }

    @Test
    void removedHyperlinkRunReleasesRelationship() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFHyperlinkRun link = p.createHyperlinkRun("https://example.com/report?token=secret");
            link.setText("report");
            p.createRun().setText("kept");
            String relId = link.getHyperlinkId();
            assertNotNull(doc.getHyperlinkByID(relId));

            assertTrue(p.removeRun(0, true));

            assertNull(doc.getHyperlinkByID(relId));
            assertEquals(0, doc.getHyperlinks().length);
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertEquals(0, back.getHyperlinks().length);
                assertEquals("kept", back.getParagraphs().get(0).getText());
            }
        }
    }

    @Test
    void removedTableRowReleasesFootnote() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("table_footnotes.docx")) {
            assertNotNull(doc.getFootnoteByID(1));
            XWPFTable table = doc.getTables().get(0);
            List<XWPFTableRow> rows = table.getRows();
            int pos = 0;
            while (!rows.get(pos).getCtRow().xmlText().contains("footnoteReference")) {
                pos++;
            }

            assertTrue(table.removeRow(pos, true));

            assertNull(doc.getFootnoteByID(1));
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertNull(back.getFootnoteByID(1));
                assertEquals(2, back.getFootnotes().size(), "the separators remain");
            }
        }
    }

    @Test
    void removedTableCellReleasesFootnote() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("table_footnotes.docx")) {
            XWPFTableRow row = null;
            int pos = -1;
            for (XWPFTableRow r : doc.getTables().get(0).getRows()) {
                List<XWPFTableCell> cells = r.getTableCells();
                for (int i = 0; i < cells.size(); i++) {
                    if (cells.get(i).getCTTc().xmlText().contains("footnoteReference")) {
                        row = r;
                        pos = i;
                    }
                }
            }
            assertNotNull(row);

            row.removeCell(pos, true);

            assertNull(doc.getFootnoteByID(1));
            assertEquals(2, doc.getFootnotes().size(), "the separators remain");
        }
    }

    @Test
    void removedCellParagraphReleasesFootnote() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("table_footnotes.docx")) {
            XWPFTableCell cell = null;
            for (XWPFTableRow row : doc.getTables().get(0).getRows()) {
                for (XWPFTableCell c : row.getTableCells()) {
                    if (c.getCTTc().xmlText().contains("footnoteReference")) {
                        cell = c;
                    }
                }
            }
            assertNotNull(cell);
            XWPFParagraph p = paragraphWith(cell.getParagraphs(), "footnoteReference");

            cell.removeParagraph(cell.getParagraphs().indexOf(p), true);

            assertNull(doc.getFootnoteByID(1));
            assertEquals(2, doc.getFootnotes().size(), "the separators remain");
        }
    }

    @Test
    void removedRowOfTableWithoutBodyIsRemoved() {
        // a table that doesn't belong to a body has nothing to release, and must still remove the row
        CTTbl ctTbl = CTTbl.Factory.newInstance();
        ctTbl.addNewTr().addNewTc();
        ctTbl.addNewTr().addNewTc();
        XWPFTable table = new XWPFTable(ctTbl, null);
        assertEquals(2, table.getRows().size());

        assertTrue(table.removeRow(0, true));

        assertEquals(1, table.getRows().size());
        assertEquals(1, ctTbl.sizeOfTrArray());

        table.getRow(0).removeCell(0, true);
        assertEquals(0, ctTbl.getTrArray(0).sizeOfTcArray());
    }

    @Test
    void removedHeaderParagraphReleasesPicture() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("headerPic.docx")) {
            XWPFHeader header = doc.getHeaderList().get(0);
            assertEquals(1, header.getAllPictures().size());
            assertEquals(1, doc.getAllPackagePictures().size());

            header.removeParagraph(paragraphWith(header.getParagraphs(), "r:embed"), true);

            assertEquals(0, header.getAllPictures().size());
            assertEquals(0, doc.getAllPackagePictures().size());
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertEquals(0, back.getHeaderList().get(0).getAllPictures().size());
                assertFalse(hasPart(back.getPackage(), "/word/media/image1.jpeg"));
            }
        }
    }

    @Test
    void clearedHeaderReleasesPicture() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("headerPic.docx")) {
            XWPFHeader header = doc.getHeaderList().get(0);
            assertEquals(1, header.getAllPictures().size());

            header.clearHeaderFooter(true);

            assertEquals(0, header.getAllPictures().size());
            assertEquals(0, doc.getAllPackagePictures().size());
        }
    }

    @Test
    void separatorIsKeptWhenAReferenceToItIsRemoved() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("footnotes.docx")) {
            assertNotNull(doc.getFootnoteByID(0));
            assertNotNull(doc.getFootnoteByID(-1));
            // Word doesn't refer to the separators from the text, but a file can
            XWPFParagraph p = doc.createParagraph();
            p.getCTP().addNewR().addNewFootnoteReference().setId(BigInteger.ZERO);
            p.getCTP().addNewR().addNewFootnoteReference().setId(BigInteger.valueOf(-1));

            assertTrue(doc.removeBodyElement(doc.getPosOfParagraph(p), true));

            assertNotNull(doc.getFootnoteByID(0));
            assertNotNull(doc.getFootnoteByID(-1));
            assertEquals(3, doc.getFootnotes().size());
        }
    }

    @Test
    void removedFootnotesAreReleasedTogether() throws Exception {
        byte[] image = XWPFTestDataSamples.getImage("abstract1.jpg");
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFComments comments = doc.createComments();
            // a comment only the first footnote refers to, with a picture, and one the kept footnote refers to too
            XWPFComment own = comments.createComment(BigInteger.valueOf(3));
            own.createParagraph().createRun().addPicture(new ByteArrayInputStream(image), PictureType.JPEG, "abstract1.jpg", 100, 100);
            XWPFComment shared = comments.createComment(BigInteger.valueOf(4));
            shared.createParagraph().createRun().setText("shared");

            doc.createFootnotes();
            List<IBodyElement> toRemove = new ArrayList<>();
            List<Integer> removedIds = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                XWPFFootnote footnote = doc.createFootnote();
                XWPFParagraph fp = footnote.createParagraph();
                // the links of the footnotes are relations of the footnotes part
                fp.createHyperlinkRun("https://example.com/" + i).setText("link");
                if (i == 0) {
                    fp.getCTP().addNewR().addNewCommentReference().setId(BigInteger.valueOf(3));
                    fp.getCTP().addNewR().addNewCommentReference().setId(BigInteger.valueOf(4));
                }
                XWPFParagraph p = doc.createParagraph();
                p.addFootnoteReference(footnote);
                toRemove.add(p);
                removedIds.add(footnote.getId().intValue());
            }
            XWPFFootnote kept = doc.createFootnote();
            XWPFParagraph keptParagraph = kept.createParagraph();
            XWPFHyperlinkRun keptLink = keptParagraph.createHyperlinkRun("https://example.com/kept");
            keptLink.setText("link");
            keptParagraph.getCTP().addNewR().addNewCommentReference().setId(BigInteger.valueOf(4));
            int keptId = kept.getId().intValue();
            doc.createParagraph().addFootnoteReference(kept);
            PackagePart footnotesPart = kept.getPart().getPackagePart();
            assertEquals(4, footnotesPart.getRelationshipsByType(PackageRelationshipTypes.HYPERLINK_PART).size());

            assertEquals(3, doc.removeBodyElements(toRemove, true));

            for (int id : removedIds) {
                assertNull(doc.getFootnoteByID(id));
            }
            assertNotNull(doc.getFootnoteByID(keptId));
            assertEquals(1, footnotesPart.getRelationshipsByType(PackageRelationshipTypes.HYPERLINK_PART).size());
            assertNotNull(footnotesPart.getRelationship(keptLink.getHyperlinkId()));
            assertEquals(1, doc.getComments().length);
            assertEquals("4", doc.getComments()[0].getId());
            assertEquals(0, comments.getAllPictures().size());
            assertEquals(0, doc.getAllPackagePictures().size());
            try (XWPFDocument back = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                assertEquals(1, countNormalNotes(back.getFootnotes()));
                assertEquals(1, back.getComments().length);
                assertFalse(hasPart(back.getPackage(), "/word/media/image1.jpeg"));
            }
        }
    }

    @Test
    void manyFootnotesWithLinksAreReleasedInOnePass() throws Exception {
        // each footnote has a relation of its own. Released one by one, every one of them went through
        // the footnotes part again: 2000 took 46 seconds, and four times as long for twice as many.
        int count = 2000;
        try (XWPFDocument doc = new XWPFDocument()) {
            doc.createFootnotes();
            List<IBodyElement> toRemove = new ArrayList<>();
            PackagePart footnotesPart = null;
            for (int i = 0; i < count; i++) {
                XWPFFootnote footnote = doc.createFootnote();
                footnote.createParagraph().createHyperlinkRun("https://example.com/" + i).setText("link");
                XWPFParagraph p = doc.createParagraph();
                p.addFootnoteReference(footnote);
                toRemove.add(p);
                footnotesPart = footnote.getPart().getPackagePart();
            }
            doc.createParagraph().createRun().setText("kept");
            assertNotNull(footnotesPart);

            assertTimeoutPreemptively(Duration.ofSeconds(20), () -> assertEquals(count, doc.removeBodyElements(toRemove, true)));

            assertEquals(0, countNormalNotes(doc.getFootnotes()));
            assertEquals(0, footnotesPart.getRelationshipsByType(PackageRelationshipTypes.HYPERLINK_PART).size());
            assertEquals(1, doc.getParagraphs().size());
        }
    }

    private static XWPFParagraph paragraphWith(List<XWPFParagraph> paragraphs, String xml) {
        for (XWPFParagraph p : paragraphs) {
            if (p.getCTP().xmlText().contains(xml)) {
                return p;
            }
        }
        throw new AssertionError("no paragraph contains " + xml);
    }

    private static int countNormalNotes(List<? extends XWPFAbstractFootnoteEndnote> notes) {
        int count = 0;
        for (XWPFAbstractFootnoteEndnote note : notes) {
            STFtnEdn.Enum type = note.getCTFtnEdn().getType();
            if (type == null || type == STFtnEdn.NORMAL) {
                count++;
            }
        }
        return count;
    }

    private static boolean hasPart(OPCPackage pkg, String partName) throws IOException {
        try {
            return pkg.containPart(PackagingURIHelper.createPartName(partName));
        } catch (InvalidFormatException e) {
            throw new IOException(e);
        }
    }
}
