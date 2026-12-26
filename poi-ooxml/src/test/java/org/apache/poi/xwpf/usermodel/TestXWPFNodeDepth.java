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

import static org.apache.poi.POITestCase.assertContains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIException;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tables in table cells, nested to different depths, in each of the parts of a document that
 * has body elements
 */
class TestXWPFNodeDepth {
    private static final String NS = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"";

    private static final String DOCUMENT = "word/document.xml";
    private static final String HEADER = "word/header1.xml";
    private static final String FOOTER = "word/footer1.xml";
    private static final String FOOTNOTES = "word/footnotes.xml";
    private static final String ENDNOTES = "word/endnotes.xml";
    private static final String COMMENTS = "word/comments.xml";

    /** a table in a cell of a table and so on: three elements for each */
    private static String nestedTables(int tables) {
        StringBuilder xml = new StringBuilder();
        for (int i = 0; i < tables; i++) {
            xml.append("<w:tbl><w:tr><w:tc>");
        }
        xml.append("<w:p><w:r><w:t>innermost</w:t></w:r></w:p>");
        for (int i = 0; i < tables; i++) {
            xml.append("</w:tc></w:tr></w:tbl>");
        }
        return xml.toString();
    }

    private static String partXml(String part, String content) {
        switch (part) {
            case DOCUMENT:
                return "<w:document " + NS + "><w:body>" + content + "</w:body></w:document>";
            case HEADER:
                return "<w:hdr " + NS + ">" + content + "</w:hdr>";
            case FOOTER:
                return "<w:ftr " + NS + ">" + content + "</w:ftr>";
            case FOOTNOTES:
                return "<w:footnotes " + NS + "><w:footnote w:id=\"7\">" + content + "</w:footnote></w:footnotes>";
            case ENDNOTES:
                return "<w:endnotes " + NS + "><w:endnote w:id=\"7\">" + content + "</w:endnote></w:endnotes>";
            case COMMENTS:
                return "<w:comments " + NS + "><w:comment w:id=\"7\">" + content + "</w:comment></w:comments>";
            default:
                throw new IllegalArgumentException(part);
        }
    }

    /** a document with each of the parts, of which one has the given content */
    private static byte[] documentWithPart(String part, String content) throws IOException {
        UnsynchronizedByteArrayOutputStream original = UnsynchronizedByteArrayOutputStream.builder().get();
        try (XWPFDocument doc = new XWPFDocument()) {
            doc.createParagraph().createRun().setText("body");
            doc.createHeader(HeaderFooterType.DEFAULT).createParagraph().createRun().setText("header");
            doc.createFooter(HeaderFooterType.DEFAULT).createParagraph().createRun().setText("footer");
            doc.createFootnote().createParagraph().createRun().setText("footnote");
            doc.createEndnote().createParagraph().createRun().setText("endnote");
            doc.createComments().createComment(BigInteger.ONE).createParagraph().createRun().setText("comment");
            doc.write(original);
        }

        boolean found = false;
        UnsynchronizedByteArrayOutputStream changed = UnsynchronizedByteArrayOutputStream.builder().get();
        try (ZipInputStream in = new ZipInputStream(original.toInputStream());
             ZipOutputStream out = new ZipOutputStream(changed)) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                out.putNextEntry(new ZipEntry(entry.getName()));
                if (entry.getName().equals(part)) {
                    found = true;
                    out.write(partXml(part, content).getBytes(StandardCharsets.UTF_8));
                } else {
                    in.transferTo(out);
                }
                out.closeEntry();
            }
        }
        assertEquals(true, found, part);
        return changed.toByteArray();
    }

    private static List<XWPFTable> tablesOfPart(XWPFDocument doc, String part) {
        switch (part) {
            case DOCUMENT:
                return doc.getTables();
            case HEADER:
                return doc.getHeaderList().get(0).getTables();
            case FOOTER:
                return doc.getFooterList().get(0).getTables();
            case FOOTNOTES:
                return doc.getFootnoteByID(7).getTables();
            case ENDNOTES:
                return doc.getEndnoteByID(7).getTables();
            case COMMENTS:
                return doc.getDocComments().getComment(0).getTables();
            default:
                throw new IllegalArgumentException(part);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {DOCUMENT, HEADER, FOOTER, FOOTNOTES, ENDNOTES, COMMENTS})
    void nestedTablesWithinSupportedDepth(String part) throws IOException {
        // 300 elements, and the ones around and in them
        byte[] file = documentWithPart(part, nestedTables(100));
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(file))) {
            List<XWPFTable> tables = tablesOfPart(doc, part);
            for (int i = 1; i < 100; i++) {
                assertEquals(1, tables.size(), "level " + i);
                tables = tables.get(0).getRow(0).getCell(0).getTables();
            }
            assertEquals("innermost", tables.get(0).getRow(0).getCell(0).getText());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {DOCUMENT, HEADER, FOOTER, FOOTNOTES, ENDNOTES, COMMENTS})
    void nestedTablesBeyondSupportedDepth(String part) throws IOException {
        // 400 tables is just over the maximum of 1000, 2000 far over it
        for (int tables : new int[]{400, 2000}) {
            byte[] file = documentWithPart(part, nestedTables(tables));
            Exception e = assertThrows(Exception.class,
                    () -> new XWPFDocument(new ByteArrayInputStream(file)).close(), tables + " tables");
            // the footer gives any exception from reading it as a POIXMLException
            Throwable ioException = FOOTER.equals(part) ? assertInstanceOf(POIXMLException.class, e).getCause() : e;
            assertInstanceOf(IOException.class, ioException, tables + " tables");
            assertInstanceOf(POIException.class, ioException.getCause(), tables + " tables");
            assertContains(ioException.getMessage(), "Node depth exceeds maximum supported depth of 1000");
        }
    }
}
