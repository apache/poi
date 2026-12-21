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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

import com.microsoft.schemas.office.word.x2015.wordml.symex.CTSymEx;
import com.microsoft.schemas.office.word.x2018.wordml.cex.CTCommentExtensible;
import com.microsoft.schemas.office.word.x2026.wordml.cei.CTCommentEntityInfo;
import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.xwpf.XWPFTestDataSamples;
import org.apache.xmlbeans.XmlException;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBody;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTComment;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTP;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRunTrackChange;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSdtBlock;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSdtPr;

/**
 * Tests for what Word writes in the namespaces w16se (symex), w16sdtdh (sdtdatahash),
 * w16du (word16du), w16sdtfl (sdtformatlock) and cei of [MS-DOCX].
 */
class TestXWPFWordExtensions {
    private static final String NS = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
            + " xmlns:w16se=\"" + XWPFWordExtensions.NS_SYMEX + "\""
            + " xmlns:w16sdtdh=\"" + XWPFWordExtensions.NS_SDT_DATA_HASH + "\""
            + " xmlns:w16du=\"" + XWPFWordExtensions.NS_WORD16DU + "\""
            + " xmlns:w16sdtfl=\"" + XWPFWordExtensions.NS_SDT_FORMAT_LOCK + "\""
            + " xmlns:w16cex=\"http://schemas.microsoft.com/office/word/2018/wordml/cex\""
            + " xmlns:w16=\"http://schemas.microsoft.com/office/word/2018/wordml\""
            + " xmlns:cei=\"" + XWPFWordExtensions.NS_CEI + "\"";

    @Test
    void testDateUtcOfTrackedChanges() throws IOException, XmlException {
        try (XWPFDocument doc = new XWPFDocument()) {
            paragraph(doc, "<w:r><w:t>kept </w:t></w:r>"
                    + "<w:ins w:id=\"1\" w:author=\"Alice\" w:date=\"2026-12-21T10:30:00Z\""
                    + " w16du:dateUtc=\"2026-12-21T18:30:00Z\"><w:r><w:t>inserted</w:t></w:r></w:ins>"
                    + "<w:del w:id=\"2\" w:author=\"Alice\" w:date=\"2026-12-21T10:31:00Z\""
                    + " w16du:dateUtc=\"2026-12-21T18:31:15.250Z\"><w:r><w:delText>deleted</w:delText></w:r></w:del>"
                    + "<w:ins w:id=\"3\" w:author=\"Bob\" w:date=\"2026-12-21T10:32:00Z\"><w:r><w:t> old</w:t></w:r></w:ins>"
                    + "<w:ins w:id=\"5\" w:author=\"Bob\" w16du:dateUtc=\"2026-12-21T18:33:00\"><w:r><w:t> bare</w:t></w:r></w:ins>"
                    + "<w:ins w:id=\"6\" w:author=\"Bob\" w16du:dateUtc=\"2026-12-21T20:34:00+02:00\"><w:r><w:t> offset</w:t></w:r></w:ins>"
                    + "<w:ins w:id=\"4\" w:author=\"Bob\" w16du:dateUtc=\"yesterday\"><w:r><w:t> bad</w:t></w:r></w:ins>");

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                CTP p = docIn.getParagraphs().get(0).getCTP();
                assertUtc(2026, Calendar.DECEMBER, 21, 18, 30, 0, 0, XWPFWordExtensions.getDateUtc(p.getInsArray(0)));
                assertUtc(2026, Calendar.DECEMBER, 21, 18, 31, 15, 250, XWPFWordExtensions.getDateUtc(p.getDelArray(0)));
                // the local time is not changed by it
                assertEquals(10, p.getInsArray(0).getDate().get(Calendar.HOUR_OF_DAY));
                // a change of a Word before 2023 has none, and a value that is no time is as none
                assertNull(XWPFWordExtensions.getDateUtc(p.getInsArray(1)));
                assertNull(XWPFWordExtensions.getDateUtc(p.getInsArray(4)));
                // a time without a time zone is in UTC, and one with an offset is that moment
                assertUtc(2026, Calendar.DECEMBER, 21, 18, 33, 0, 0, XWPFWordExtensions.getDateUtc(p.getInsArray(2)));
                assertUtc(2026, Calendar.DECEMBER, 21, 18, 34, 0, 0, XWPFWordExtensions.getDateUtc(p.getInsArray(3)));
                assertNull(XWPFWordExtensions.getDateUtc(null));
                assertEquals("kept inserted old bare offset bad", docIn.getParagraphs().get(0).getText());

                // the attribute is written back
                String xml = documentXml(docIn);
                assertTrue(xml.contains("dateUtc=\"2026-12-21T18:30:00Z\""), xml);
                assertTrue(xml.contains("dateUtc=\"2026-12-21T18:31:15.250Z\""), xml);
                assertTrue(xml.contains("dateUtc=\"yesterday\""), xml);
                assertTrue(xml.contains(XWPFWordExtensions.NS_WORD16DU), xml);
            }
        }
    }

    @Test
    void testDateUtcOfComment() throws IOException {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFComments comments = doc.createComments();
            XWPFComment both = comments.createComment(BigInteger.ZERO);
            XWPFComment own = comments.createComment(BigInteger.ONE);
            XWPFComment none = comments.createComment(BigInteger.valueOf(2));
            Calendar date = LocaleUtil.getLocaleCalendar(TimeZone.getTimeZone("UTC"));
            date.clear();
            date.set(2026, Calendar.DECEMBER, 21, 18, 10, 0);
            both.setDateUtc(date.toInstant());
            setDateUtcAttribute(both.getCtComment(), "2026-12-21T07:00:00Z");
            setDateUtcAttribute(own.getCtComment(), "2026-12-21T19:45:00Z");

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                XWPFComments in = docIn.getDocComments();
                // the comments extensible part is asked first
                assertUtc(2026, Calendar.DECEMBER, 21, 18, 10, 0, 0, in.getComment(0).getDateUtc());
                assertUtc(2026, Calendar.DECEMBER, 21, 19, 45, 0, 0, in.getComment(1).getDateUtc());
                assertNull(in.getComment(2).getDateUtc());
                assertNull(docIn.getDocCommentsExtensible().getCommentExtensible(in.getComment(1).getDurableId()));
            }
            assertNotNull(none);
        }
    }

    @Test
    void testContentControlAttributes() throws IOException, XmlException {
        try (XWPFDocument doc = new XWPFDocument()) {
            CTBody body = doc.getDocument().getBody();
            sdt(body, "<w:alias w:val=\"bound\"/><w:lock w:val=\"sdtContentLocked\"/>"
                    + "<w:dataBinding w:xpath=\"/root[1]/a[1]\" w:storeItemID=\"{11111111-2222-3333-4444-555555555555}\""
                    + " w16sdtdh:storeItemChecksum=\"mXbGzA==\"/>", " w16sdtfl:formattingAllowed=\"1\"");
            sdt(body, "<w:alias w:val=\"locked\"/><w:lock w:val=\"contentLocked\"/>"
                    + "<w:dataBinding w:xpath=\"/root[1]/b[1]\" w:storeItemID=\"{11111111-2222-3333-4444-555555555555}\"/>",
                    " w16sdtfl:formattingAllowed=\"false\"");
            sdt(body, "<w:alias w:val=\"plain\"/>", "");
            sdt(body, "<w:alias w:val=\"odd\"/>", " w16sdtfl:formattingAllowed=\"maybe\"");
            paragraph(doc, "<w:sdt><w:sdtPr w16sdtfl:formattingAllowed=\"on\"><w:alias w:val=\"inline\"/>"
                    + "<w:dataBinding w:xpath=\"/root[1]/c[1]\" w:storeItemID=\"{11111111-2222-3333-4444-555555555555}\""
                    + " w16sdtdh:storeItemChecksum=\"AAAAAA==\"/></w:sdtPr>"
                    + "<w:sdtContent><w:r><w:t>inline text</w:t></w:r></w:sdtContent></w:sdt>");

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                List<IBodyElement> elements = docIn.getBodyElements();
                XWPFSDT bound = assertInstanceOf(XWPFSDT.class, elements.get(0));
                assertEquals("bound", bound.getTitle());
                assertEquals("mXbGzA==", bound.getStoreItemChecksum());
                assertEquals(Boolean.TRUE, bound.getFormattingAllowed());

                XWPFSDT locked = assertInstanceOf(XWPFSDT.class, elements.get(1));
                assertNull(locked.getStoreItemChecksum());
                assertEquals(Boolean.FALSE, locked.getFormattingAllowed());

                XWPFSDT plain = assertInstanceOf(XWPFSDT.class, elements.get(2));
                assertNull(plain.getStoreItemChecksum());
                assertNull(plain.getFormattingAllowed());

                assertNull(assertInstanceOf(XWPFSDT.class, elements.get(3)).getFormattingAllowed());

                XWPFParagraph paragraph = assertInstanceOf(XWPFParagraph.class, elements.get(4));
                XWPFSDT inline = assertInstanceOf(XWPFSDT.class, paragraph.getIRuns().get(0));
                assertEquals("inline", inline.getTitle());
                assertEquals("AAAAAA==", inline.getStoreItemChecksum());
                assertEquals(Boolean.TRUE, inline.getFormattingAllowed());

                CTSdtPr pr = docIn.getDocument().getBody().getSdtArray(0).getSdtPr();
                assertEquals("mXbGzA==", XWPFWordExtensions.getStoreItemChecksum(pr.getDataBinding()));
                assertEquals(Boolean.TRUE, XWPFWordExtensions.getFormattingAllowed(pr));
                assertNull(XWPFWordExtensions.getStoreItemChecksum(null));
                assertNull(XWPFWordExtensions.getFormattingAllowed(null));

                String xml = documentXml(docIn);
                assertTrue(xml.contains("storeItemChecksum=\"mXbGzA==\""), xml);
                assertTrue(xml.contains("formattingAllowed=\"false\""), xml);
            }
        }
    }

    @Test
    void testSymEx() throws IOException, XmlException {
        try (XWPFDocument doc = new XWPFDocument()) {
            paragraph(doc, "<w:r><w:t>a</w:t><w16se:symEx w16se:font=\"Segoe UI Emoji\" w16se:char=\"1F600\"/>"
                    + "<w:t>b</w:t><w16se:symEx w16se:font=\"Cambria Math\" w16se:char=\"0001D7D8\"/>"
                    + "<w16se:symEx w16se:font=\"Arial\" w16se:char=\"263A\"/></w:r>"
                    + "<w:r><w:t>none</w:t></w:r>"
                    + "<w:r><w16se:symEx w16se:font=\"Arial\"/><w16se:symEx w16se:char=\"110000\"/>"
                    + "<w16se:symEx w16se:char=\"xyz\"/><w16se:symEx w16se:char=\"-41\"/><w16se:symEx w16se:char=\"00000000\"/></w:r>");

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                List<XWPFRun> runs = docIn.getParagraphs().get(0).getRuns();
                List<CTSymEx> symbols = runs.get(0).getSymExList();
                assertEquals(3, symbols.size());
                assertEquals("Segoe UI Emoji", symbols.get(0).getFont());
                assertEquals(new String(Character.toChars(0x1F600)), XWPFWordExtensions.getCharacter(symbols.get(0)));
                assertEquals("Cambria Math", symbols.get(1).getFont());
                assertEquals(new String(Character.toChars(0x1D7D8)), XWPFWordExtensions.getCharacter(symbols.get(1)));
                assertEquals("\u263A", XWPFWordExtensions.getCharacter(symbols.get(2)));

                // as the characters of w:sym, they are not in the text of the run
                assertEquals("ab", runs.get(0).text());
                assertTrue(runs.get(1).getSymExList().isEmpty());

                // a symbol without a code, or with one that is no code point
                List<CTSymEx> odd = runs.get(2).getSymExList();
                assertEquals(5, odd.size());
                assertEquals("Arial", odd.get(0).getFont());
                for (CTSymEx symbol : odd) {
                    assertNull(XWPFWordExtensions.getCharacter(symbol));
                }
                assertNull(XWPFWordExtensions.getCharacter(null));
                assertTrue(XWPFWordExtensions.getSymExList(null).isEmpty());
                assertTrue(XWPFWordExtensions.getSymExList(CTR.Factory.newInstance()).isEmpty());

                String xml = documentXml(docIn);
                assertTrue(xml.contains("char=\"1F600\""), xml);
                assertTrue(xml.contains("font=\"Cambria Math\""), xml);
                assertEquals(8, xml.split(":symEx ", -1).length - 1, xml);
            }
        }
    }

    @Test
    void testCommentEntityInfo() throws Exception {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFComments comments = doc.createComments();
            Calendar date = LocaleUtil.getLocaleCalendar(TimeZone.getTimeZone("UTC"));
            for (int i = 0; i < 4; i++) {
                comments.createComment(BigInteger.valueOf(i)).setDateUtc(date.toInstant());
            }
            XWPFCommentsExtensible extensible = doc.getDocCommentsExtensible();
            entry(extensible, comments.getComment(0)).set(CTCommentExtensible.Factory.parse(
                    "<xml-fragment " + NS + " w16cex:durableId=\"" + comments.getComment(0).getDurableId() + "\">"
                    + "<w16cex:extLst><w16:ext w16:uri=\"{00000000-0000-0000-0000-000000000001}\"><other xmlns=\"urn:other\"/></w16:ext>"
                    + "<w16:ext w16:uri=\"{CE6994B0-6A32-4C9F-8C6B-6E91EDA988CE}\">"
                    + "<cei:commentEntityInfo cei:entityType=\"1\"/></w16:ext></w16cex:extLst></xml-fragment>"));
            entry(extensible, comments.getComment(1)).set(CTCommentExtensible.Factory.parse(
                    "<xml-fragment " + NS + " w16cex:durableId=\"" + comments.getComment(1).getDurableId() + "\">"
                    + "<w16cex:extLst><w16:ext><cei:commentEntityInfo/></w16:ext></w16cex:extLst></xml-fragment>"));
            entry(extensible, comments.getComment(2)).set(CTCommentExtensible.Factory.parse(
                    "<xml-fragment " + NS + " w16cex:durableId=\"" + comments.getComment(2).getDurableId() + "\">"
                    + "<w16cex:extLst><w16:ext><other xmlns=\"urn:other\"/></w16:ext></w16cex:extLst></xml-fragment>"));

            try (XWPFDocument docIn = XWPFTestDataSamples.writeOutAndReadBack(doc)) {
                XWPFComments in = docIn.getDocComments();
                CTCommentEntityInfo info = in.getComment(0).getCommentEntityInfo();
                assertNotNull(info);
                assertEquals(1L, info.getEntityType());
                assertEquals(Long.valueOf(1), in.getComment(0).getEntityType());

                // the default of the schema
                assertNotNull(in.getComment(1).getCommentEntityInfo());
                assertFalse(in.getComment(1).getCommentEntityInfo().isSetEntityType());
                assertEquals(Long.valueOf(0), in.getComment(1).getEntityType());

                // another extension, and no extension list
                assertNull(in.getComment(2).getCommentEntityInfo());
                assertNull(in.getComment(2).getEntityType());
                assertNull(in.getComment(3).getEntityType());
                assertNull(XWPFWordExtensions.getCommentEntityInfo(null));

                PackagePartName name = PackagingURIHelper.createPartName("/word/commentsExtensible.xml");
                String xml = partXml(docIn, name);
                assertTrue(xml.contains("entityType=\"1\""), xml);
                assertTrue(xml.contains("urn:other"), xml);
            }
        }
    }

    /**
     * A document that POI wrote with all of it, which Word for the web has changed and saved:
     * Word keeps the attributes and elements, here with other runs and ids than they were written with.
     */
    @Test
    void testDocumentSavedByWord() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("word-extensions-saved-by-word.docx")) {
            List<XWPFParagraph> paragraphs = doc.getParagraphs();
            CTP changes = paragraphs.get(0).getCTP();
            assertUtc(2026, Calendar.DECEMBER, 21, 18, 30, 0, 0, XWPFWordExtensions.getDateUtc(changes.getInsArray(0)));
            assertUtc(2026, Calendar.DECEMBER, 21, 18, 31, 0, 0, XWPFWordExtensions.getDateUtc(changes.getDelArray(0)));

            // Word has put the second symbol in a run of its own
            List<XWPFRun> runs = paragraphs.get(1).getRuns();
            assertEquals(3, runs.size());
            CTSymEx emoji = runs.get(0).getSymExList().get(0);
            assertEquals("Segoe UI Emoji", emoji.getFont());
            assertEquals(new String(Character.toChars(0x1F600)), XWPFWordExtensions.getCharacter(emoji));
            CTSymEx math = runs.get(1).getSymExList().get(0);
            assertEquals("Cambria Math", math.getFont());
            assertEquals(new String(Character.toChars(0x1D7D8)), XWPFWordExtensions.getCharacter(math));
            assertTrue(runs.get(2).getSymExList().isEmpty());
            assertEquals("Symbols: [] []", paragraphs.get(1).getText());

            XWPFSDT control = assertInstanceOf(XWPFSDT.class, doc.getBodyElements().get(2));
            assertEquals("Locked control", control.getTitle());
            assertEquals("mXbGzA==", control.getStoreItemChecksum());
            assertEquals(Boolean.TRUE, control.getFormattingAllowed());

            XWPFComment comment = doc.getComments()[0];
            assertEquals("Carol Commenter", comment.getAuthor());
            assertUtc(2026, Calendar.DECEMBER, 21, 18, 10, 0, 0, comment.getDateUtc());
            assertNotNull(comment.getCommentEntityInfo());
            assertEquals(Long.valueOf(0), comment.getEntityType());
            assertEquals("Commented text. Edited in Word.", paragraphs.get(2).getText());
        }
    }

    @Test
    void testDocumentWithoutExtensions() throws IOException {
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("comment.docx")) {
            for (XWPFComment comment : doc.getComments()) {
                assertNull(comment.getDateUtc());
                assertNull(comment.getCommentEntityInfo());
                assertNull(comment.getEntityType());
            }
            for (XWPFParagraph paragraph : doc.getParagraphs()) {
                for (XWPFRun run : paragraph.getRuns()) {
                    assertTrue(run.getSymExList().isEmpty());
                }
            }
        }
        try (XWPFDocument doc = XWPFTestDataSamples.openSampleDocument("Bug54849.docx")) {
            int controls = 0;
            for (IBodyElement element : doc.getBodyElements()) {
                if (element instanceof XWPFSDT sdt) {
                    controls++;
                    assertNull(sdt.getStoreItemChecksum());
                    assertNull(sdt.getFormattingAllowed());
                }
            }
            assertTrue(controls > 0);
        }
    }

    private static CTCommentExtensible entry(XWPFCommentsExtensible extensible, XWPFComment comment) {
        CTCommentExtensible entry = extensible.getCommentExtensible(comment.getDurableId());
        assertNotNull(entry);
        return entry;
    }

    private static void paragraph(XWPFDocument doc, String content) throws XmlException {
        doc.getDocument().getBody().addNewP().set(
                CTP.Factory.parse("<xml-fragment " + NS + ">" + content + "</xml-fragment>"));
        // the paragraphs of the document are read from the body when it is opened
    }

    private static void sdt(CTBody body, String properties, String attributes) throws XmlException {
        body.addNewSdt().set(CTSdtBlock.Factory.parse("<xml-fragment " + NS + "><w:sdtPr" + attributes + ">"
                + properties + "</w:sdtPr><w:sdtContent><w:p><w:r><w:t>text</w:t></w:r></w:p></w:sdtContent></xml-fragment>"));
    }

    private static void setDateUtcAttribute(CTComment comment, String value) {
        try (org.apache.xmlbeans.XmlCursor cursor = comment.newCursor()) {
            cursor.toNextToken();
            cursor.insertAttributeWithValue("dateUtc", XWPFWordExtensions.NS_WORD16DU, value);
        }
    }

    private static void assertUtc(int year, int month, int day, int hour, int minute, int second, int millis,
            Instant actual) {
        assertEquals(LocalDateTime.of(year, month + 1, day, hour, minute, second, millis * 1_000_000)
                .toInstant(ZoneOffset.UTC), actual);
    }

    private static String documentXml(XWPFDocument doc) throws IOException {
        return partXml(doc, doc.getPackagePart().getPartName());
    }

    private static String partXml(XWPFDocument doc, PackagePartName name) throws IOException {
        try (UnsynchronizedByteArrayOutputStream out = UnsynchronizedByteArrayOutputStream.builder().get()) {
            doc.write(out);
            try (XWPFDocument again = new XWPFDocument(out.toInputStream())) {
                PackagePart part = again.getPackage().getPart(name);
                assertNotNull(part);
                return new String(IOUtils.toByteArray(part.getInputStream()), StandardCharsets.UTF_8);
            }
        }
    }
}
