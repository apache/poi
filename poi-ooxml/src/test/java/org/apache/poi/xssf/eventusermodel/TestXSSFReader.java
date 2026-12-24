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

package org.apache.poi.xssf.eventusermodel;

import static org.apache.poi.POITestCase.assertContains;
import static org.apache.poi.POITestCase.assertNotContains;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIDataSamples;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.poifs.crypt.CryptoFunctions;
import org.apache.poi.poifs.crypt.HashAlgorithm;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.apache.poi.xssf.model.*;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.apache.poi.xssf.usermodel.XSSFShape;
import org.apache.poi.xssf.usermodel.XSSFSimpleShape;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;

/**
 * Tests for {@link XSSFReader}
 */
public final class TestXSSFReader {

    private static final POIDataSamples _ssTests = POIDataSamples.getSpreadSheetInstance();

    @Test
    void testGetBits() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("SampleSS.xlsx"))) {

            XSSFReader r = new XSSFReader(pkg);

            assertNotNull(r.getWorkbookData());
            assertNotNull(r.getSharedStringsData());
            assertNotNull(r.getStylesData());
            assertNotNull(r.getStylesTable());

            SharedStrings sst1 = r.getSharedStringsTable();
            assertNotNull(sst1);
            assertInstanceOf(SharedStringsTable.class, sst1, "instanceof SharedStringsTable");

            assertFalse(r.useReadOnlySharedStringsTable(), "useReadOnlySharedStringsTable defaults to false");
            r.setUseReadOnlySharedStringsTable(true);
            assertTrue(r.useReadOnlySharedStringsTable(), "useReadOnlySharedStringsTable changed to true");
            SharedStrings sst2 = r.getSharedStringsTable();
            assertNotNull(sst2);
            assertInstanceOf(ReadOnlySharedStringsTable.class, sst2, "instanceof ReadOnlySharedStringsTable");
        }
    }

    @Test
    void testStyles() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("SampleSS.xlsx"))) {

            XSSFReader r = new XSSFReader(pkg);

            assertEquals(3, r.getStylesTable().getFonts().size());
            assertEquals(0, r.getStylesTable().getNumDataFormats());

            // The Styles Table should have the themes associated with it too
            assertNotNull(r.getStylesTable().getTheme());

            // Check we get valid data for the two
            assertNotNull(r.getStylesData());
            assertNotNull(r.getThemesData());
        }
    }

    @Test
    void testStrings() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("SampleSS.xlsx"))) {

            XSSFReader r = new XSSFReader(pkg);

            assertEquals(11, r.getSharedStringsTable().getCount());
            assertEquals("Test spreadsheet", r.getSharedStringsTable().getItemAt(0).toString());
        }
    }

    @Test
    void testSheets() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("SampleSS.xlsx"))) {

            XSSFReader r = new XSSFReader(pkg);
            byte[] data = new byte[4096];

            // By r:id
            assertNotNull(r.getSheet("rId2"));
            int read = IOUtils.readFully(r.getSheet("rId2"), data);
            assertEquals(974, read);

            // All
            Iterator<InputStream> it = r.getSheetsData();

            int count = 0;
            while (it.hasNext()) {
                count++;
                InputStream inp = it.next();
                assertNotNull(inp);
                read = IOUtils.readFully(inp, data);
                inp.close();

                assertTrue(read > 400);
                assertTrue(read < 1500);
            }
            assertEquals(3, count);
        }
    }

    /**
     * Check that the sheet iterator returns sheets in the logical order
     * (as they are defined in the workbook.xml)
     */
    @Test
    void testOrderOfSheets() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("reordered_sheets.xlsx"))) {

            XSSFReader r = new XSSFReader(pkg);

            String[] sheetNames = {"Sheet4", "Sheet2", "Sheet3", "Sheet1"};
            XSSFReader.SheetIterator it = r.getSheetIterator();

            int count = 0;
            while (it.hasNext()) {
                InputStream inp = it.next();
                assertNotNull(inp);
                inp.close();

                assertEquals(sheetNames[count], it.getSheetName());
                count++;
            }
            assertEquals(4, count);
        }
    }

    @Test
    void testComments() throws Exception {
      try (OPCPackage pkg =  XSSFTestDataSamples.openSamplePackage("comments.xlsx")) {
          XSSFReader r = new XSSFReader(pkg);
          XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();

          int count = 0;
          while (it.hasNext()) {
              count++;
              InputStream inp = it.next();
              inp.close();

              if (count == 1) {
                  assertNotNull(it.getSheetComments());
                  Comments ct = it.getSheetComments();
                  assertEquals(1, ct.getNumberOfAuthors());
                  assertEquals(3, ct.getNumberOfComments());
              } else {
                  assertNull(it.getSheetComments());
              }
          }
          assertEquals(3, count);
      }
    }

   /**
    * Iterating over a workbook with chart sheets in it, using the
    *  XSSFReader method
    */
   @Test
   void test50119() throws Exception {
      try (OPCPackage pkg =  XSSFTestDataSamples.openSamplePackage("WithChartSheet.xlsx")) {
          XSSFReader r = new XSSFReader(pkg);
          assertEquals("bxdf4aa1n9VLkn/4++RNhoygSelxWDM2Can1m9TLlTw=", hash(r));
      }
   }

    /**
     * Test text extraction from text box using getShapes()
     */
    @Test
    void testShapes() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("WithTextBox.xlsx")) {
            XSSFReader r = new XSSFReader(pkg);
            XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();

            String text = getShapesString(it);
            assertContains(text, "Line 1");
            assertContains(text, "Line 2");
            assertContains(text, "Line 3");
        }
    }

    private String getShapesString(XSSFReader.SheetIterator it) {
        StringBuilder sb = new StringBuilder();
        while (it.hasNext()) {
            assertNotNull(it.next());
            List<XSSFShape> shapes = it.getShapes();
            if (shapes != null) {
                for (XSSFShape shape : shapes) {
                    if (shape instanceof XSSFSimpleShape) {
                        String t = ((XSSFSimpleShape) shape).getText();
                        sb.append(t).append('\n');
                    }
                }
            }
        }
        return sb.toString();
    }

    @Test
    void testBug57914() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("57914.xlsx")) {
            // for now expect this to fail, when we fix 57699, this one should fail so we know we should adjust
            // this test as well
            POIXMLException e = assertThrows(POIXMLException.class, () -> {
                final XSSFReader r = new XSSFReader(pkg);

                XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();

                String text = getShapesString(it);
                assertContains(text, "Line 1");
                assertContains(text, "Line 2");
                assertContains(text, "Line 3");
            });
            assertContains(e.getMessage(), "57699");
        }
    }

    /**
     * NPE from XSSFReader$SheetIterator.<init> on XLSX files generated by
     * the openpyxl library
     */
    @Test
    void test58747() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("58747.xlsx")) {
            ReadOnlySharedStringsTable strings = new ReadOnlySharedStringsTable(pkg);
            assertNotNull(strings);
            XSSFReader reader = new XSSFReader(pkg);
            StylesTable styles = reader.getStylesTable();
            assertNotNull(styles);

            XSSFReader.SheetIterator iter = (XSSFReader.SheetIterator) reader.getSheetsData();
            assertTrue(iter.hasNext());
            assertNotNull(iter.next());

            assertFalse(iter.hasNext());
            assertEquals("Orders", iter.getSheetName());
        }
    }

    /**
     * NPE when sheet has no relationship id in the workbook
     * 60825
     */
    @Test
    void testSheetWithNoRelationshipId() throws Exception {
        try (OPCPackage pkg =  XSSFTestDataSamples.openSamplePackage("60825.xlsx")) {
            ReadOnlySharedStringsTable strings = new ReadOnlySharedStringsTable(pkg);
            assertNotNull(strings);
            XSSFReader reader = new XSSFReader(pkg);
            StylesTable styles = reader.getStylesTable();
            assertNotNull(styles);

            XSSFReader.SheetIterator iter = (XSSFReader.SheetIterator) reader.getSheetsData();
            assertNotNull(iter.next());
            assertFalse(iter.hasNext());
        }
    }

    /**
     * bug 61304: Call to XSSFReader.getSheetsData() returns duplicate sheets.
     *
     * The problem seems to be caused only by those xlsx files which have a specific
     * order of the attributes inside the &lt;sheet&gt; tag of workbook.xml
     *
     * Example (which causes the problems):
     * &lt;sheet name="Sheet6" r:id="rId6" sheetId="4"/&gt;
     *
     * While this one works correctly:
     * &lt;sheet name="Sheet6" sheetId="4" r:id="rId6"/&gt;
     */
    @Test
    void test61034() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("61034.xlsx")) {
            XSSFReader reader = new XSSFReader(pkg);
            XSSFReader.SheetIterator iter = (XSSFReader.SheetIterator) reader.getSheetsData();
            Set<String> seen = new HashSet<>();
            while (iter.hasNext()) {
                InputStream stream = iter.next();
                String sheetName = iter.getSheetName();
                assertNotContains(seen, sheetName);
                seen.add(sheetName);
                stream.close();
            }
        }
    }

    @Disabled("until we fix issue https://bz.apache.org/bugzilla/show_bug.cgi?id=61701")
    @Test
    void test61701() throws Exception {
        try(Workbook workbook = XSSFTestDataSamples.openSampleWorkbook("simple-table-named-range.xlsx")) {
            Name name = workbook.getName("total");
            System.out.println("workbook.getName(\"total\").getSheetName() returned: " + name.getSheetName());
        }
    }

    @Test
    void test64420() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("64420.xlsm"))) {
            XSSFReader reader = new XSSFReader(pkg);
            assertEquals("U/j5UN7LN8wH6Gw/gsn6pCMASz+Nb1euCsFtC8tAPm0=", hash(reader));
        }
    }

    @Test
    void test66612() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("xlmmacro.xlsm"))) {
            XSSFReader reader = new XSSFReader(pkg);
            assertEquals("OCHSA0XBnVkZrG5OECromBJH43QoLIEZLit3eDix+rs=", hash(reader));
        }
    }

    @Test
    void testStrictOoxmlNotAllowed() {
        assertThrows(POIXMLException.class, () -> {
            try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("sample.strict.xlsx"))) {
                XSSFReader reader = new XSSFReader(pkg);
                assertNotNull(reader);
            }
        });
        assertThrows(POIXMLException.class, () -> {
            try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("sample.strict.xlsx"))) {
                XSSFReader reader = new XSSFReader(pkg, false);
                assertNotNull(reader);
            }
        });
    }

    @Test
    void testStrictOoxmlAllowed() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("sample.strict.xlsx"))) {
            XSSFReader reader = new XSSFReader(pkg, true);
            assertNotNull(reader.pkg);
        }
    }

    @Test
    void testStrictOoxmlSheetIterator() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("sample.strict.xlsx"))) {
            XSSFReader reader = new XSSFReader(pkg, true);
            XSSFReader.SheetIterator it = reader.getSheetIterator();
            String[] sheetNames = {"Sheet1", "rich test", "Sheet3"};
            int count = 0;
            while (it.hasNext()) {
                try (InputStream is = it.next()) {
                    assertNotNull(is);
                }
                assertEquals(sheetNames[count], it.getSheetName());
                count++;
            }
            assertEquals(3, count);
        }
    }

    @Test
    void testSheetRefsRandomAccess() throws Exception {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream("reordered_sheets.xlsx"))) {
            XSSFReader r = new XSSFReader(pkg);
            XSSFReader.SheetIterator it = r.getSheetIterator();
            List<XSSFReader.XSSFSheetRef> refs = it.getSheetRefs();
            assertEquals(4, refs.size());
            assertEquals("Sheet4", refs.get(0).getName());
            assertEquals("Sheet1", refs.get(3).getName());

            // random access does not depend on, or move, the iterator position
            PackagePart last = it.getSheetPart(refs.get(3));
            assertNotNull(last);
            assertEquals(r.getSheetPart(refs.get(3).getId()), last);
            assertTrue(it.hasNext());
            it.next().close();
            assertEquals("Sheet4", it.getSheetName());
            assertEquals(4, it.getSheetRefs().size());
        }
    }

    @Test
    void testGetSheetCommentsPart() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("comments.xlsx")) {
            XSSFReader r = new XSSFReader(pkg);
            List<XSSFReader.XSSFSheetRef> refs = r.getSheetIterator().getSheetRefs();
            PackagePart sheet1 = r.getSheetPart(refs.get(0).getId());
            PackagePart commentsPart = XSSFReader.getSheetCommentsPart(sheet1, false);
            assertNotNull(commentsPart);
            assertEquals(3, new CommentsTable(commentsPart).getNumberOfComments());
            assertNull(XSSFReader.getSheetCommentsPart(r.getSheetPart(refs.get(1).getId()), true));

            // switch the relationship to the strict OOXML type
            PackageRelationship rel = sheet1.getRelationshipsByType(
                    XSSFRelation.SHEET_COMMENTS.getRelation()).getRelationship(0);
            sheet1.removeRelationship(rel.getId());
            sheet1.addRelationship(rel.getTargetURI(), rel.getTargetMode(),
                    XSSFRelation.SHEET_COMMENTS.getStrictRelation());
            assertNull(XSSFReader.getSheetCommentsPart(sheet1, false));
            assertEquals(commentsPart, XSSFReader.getSheetCommentsPart(sheet1, true));
        }
    }

    @Test
    void testGetSheetDrawingParts() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("WithTextBox.xlsx")) {
            XSSFReader r = new XSSFReader(pkg);
            PackagePart sheet = r.getSheetPart(r.getSheetIterator().getSheetRefs().get(0).getId());
            List<PackagePart> drawings = XSSFReader.getSheetDrawingParts(sheet, false);
            assertEquals(1, drawings.size());

            // switch the relationship to the strict OOXML type
            PackageRelationship rel = sheet.getRelationshipsByType(
                    XSSFRelation.DRAWINGS.getRelation()).getRelationship(0);
            sheet.removeRelationship(rel.getId());
            sheet.addRelationship(rel.getTargetURI(), rel.getTargetMode(),
                    XSSFRelation.DRAWINGS.getStrictRelation());
            assertTrue(XSSFReader.getSheetDrawingParts(sheet, false).isEmpty());
            assertEquals(drawings, XSSFReader.getSheetDrawingParts(sheet, true));
        }
    }

    @Test
    void testDrawingTargetedByDuplicateRelationships() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("WithTextBox.xlsx")) {
            XSSFReader r = new XSSFReader(pkg);
            XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();
            it.next().close();
            PackagePart sheet = it.getSheetPart();
            List<PackagePart> drawings = XSSFReader.getSheetDrawingParts(sheet, false);
            assertEquals(1, drawings.size());
            int shapes = it.getShapes().size();

            // every extra relationship to the same drawing used to parse it once more
            PackageRelationship rel = sheet.getRelationshipsByType(
                    XSSFRelation.DRAWINGS.getRelation()).getRelationship(0);
            for (int i = 0; i < 100; i++) {
                sheet.addRelationship(rel.getTargetURI(), rel.getTargetMode(), rel.getRelationshipType());
            }
            assertEquals(drawings, XSSFReader.getSheetDrawingParts(sheet, false));
            assertEquals(shapes, it.getShapes().size());
        }
    }

    @Test
    void testDrawingRelationshipsWithUnusableTargets() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("WithTextBox.xlsx")) {
            XSSFReader r = new XSSFReader(pkg);
            XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();
            it.next().close();
            PackagePart sheet = it.getSheetPart();
            List<PackagePart> drawings = XSSFReader.getSheetDrawingParts(sheet, false);
            assertEquals(1, drawings.size());
            int shapes = it.getShapes().size();
            assertTrue(shapes > 0);

            // an external target or one that isn't a part name can't be a drawing,
            // either of them used to abort the lookup and hide the valid drawing
            String type = XSSFRelation.DRAWINGS.getRelation();
            sheet.addExternalRelationship("http://example.com/drawing1.xml", type);
            sheet.addRelationship(new URI("/xl/drawings/"), TargetMode.INTERNAL, type);
            sheet.addRelationship(new URI("../drawings/drawing1.xml/./"), TargetMode.INTERNAL, type);
            assertEquals(4, sheet.getRelationshipsByType(type).size());

            assertEquals(drawings, XSSFReader.getSheetDrawingParts(sheet, false));
            assertEquals(shapes, it.getShapes().size());
        }
    }

    @Test
    void testDrawingRelationshipWithAbsoluteInternalTarget() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("WithTextBox.xlsx")) {
            XSSFReader r = new XSSFReader(pkg);
            XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();
            it.next().close();
            PackagePart sheet = it.getSheetPart();
            List<PackagePart> drawings = XSSFReader.getSheetDrawingParts(sheet, false);
            assertEquals(1, drawings.size());
            int shapes = it.getShapes().size();
            assertTrue(shapes > 0);

            // an absolute URI that is not marked as external can't be resolved to a part name,
            // which used to fail with an IllegalArgumentException
            String type = XSSFRelation.DRAWINGS.getRelation();
            sheet.addRelationship(new URI("http://example.com/drawing1.xml"), TargetMode.INTERNAL, type);
            sheet.addRelationship(new URI("mailto:drawing@example.com"), TargetMode.INTERNAL, type);
            assertEquals(3, sheet.getRelationshipsByType(type).size());

            assertEquals(drawings, XSSFReader.getSheetDrawingParts(sheet, false));
            assertEquals(shapes, it.getShapes().size());
        }
    }

    @Test
    void testUnparseableDrawingDoesNotHideOtherDrawings() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("WithTextBox.xlsx")) {
            XSSFReader r = new XSSFReader(pkg);
            XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();
            it.next().close();
            PackagePart sheet = it.getSheetPart();

            // a second drawing of the sheet, which is not well-formed
            PackagePartName brokenName = PackagingURIHelper.createPartName("/xl/drawings/drawing99.xml");
            PackagePart broken = pkg.createPart(brokenName, XSSFRelation.DRAWINGS.getContentType());
            try (OutputStream os = broken.getOutputStream()) {
                os.write("<xdr:wsDr".getBytes(StandardCharsets.UTF_8));
            }
            sheet.addRelationship(brokenName, TargetMode.INTERNAL, XSSFRelation.DRAWINGS.getRelation());
            assertEquals(2, XSSFReader.getSheetDrawingParts(sheet, false).size());

            // the shapes of the valid drawing used to be lost, as null was returned
            List<XSSFShape> shapes = it.getShapes();
            assertNotNull(shapes);
            assertFalse(shapes.isEmpty());
            // and again, with the failure remembered
            List<XSSFShape> shapes2 = it.getShapes();
            assertNotNull(shapes2);
            assertEquals(shapes.size(), shapes2.size());
            assertSame(shapes.get(0), shapes2.get(0));
        }
    }

    @Test
    void testSheetsSharingOneDrawing() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("WithTextBox.xlsx")) {
            // several <sheet> entries can point at the same worksheet part,
            // each of them used to parse the drawing of that sheet again
            PackagePart workbook = pkg.getPart(PackagingURIHelper.createPartName("/xl/workbook.xml"));
            String xml;
            try (InputStream is = workbook.getInputStream()) {
                xml = new String(IOUtils.toByteArray(is), StandardCharsets.UTF_8);
            }
            assertContains(xml, "</sheets>");
            xml = xml.replace("</sheets>",
                    "<sheet name=\"Copy1\" sheetId=\"4\" r:id=\"rId1\"/>"
                    + "<sheet name=\"Copy2\" sheetId=\"5\" r:id=\"rId1\"/></sheets>");
            try (OutputStream os = workbook.getOutputStream()) {
                os.write(xml.getBytes(StandardCharsets.UTF_8));
            }

            XSSFReader r = new XSSFReader(pkg);
            XSSFReader.SheetIterator it = (XSSFReader.SheetIterator) r.getSheetsData();
            assertEquals(5, it.getSheetRefs().size());

            List<XSSFShape> sheet1Shapes = null;
            PackagePart sheet1Part = null;
            while (it.hasNext()) {
                it.next().close();
                List<XSSFShape> shapes = it.getShapes();
                assertNotNull(shapes);
                switch (it.getSheetName()) {
                    case "Sheet1":
                        assertFalse(shapes.isEmpty());
                        // a second call for the same sheet doesn't parse the drawing again either
                        assertSame(shapes.get(0), it.getShapes().get(0));
                        sheet1Shapes = shapes;
                        sheet1Part = it.getSheetPart();
                        break;
                    case "Copy1":
                    case "Copy2":
                        assertSame(sheet1Part, it.getSheetPart());
                        assertEquals(sheet1Shapes.size(), shapes.size());
                        assertSame(sheet1Shapes.get(0), shapes.get(0));
                        break;
                    default:
                        assertTrue(shapes.isEmpty(), it.getSheetName());
                }
            }
            assertNotNull(sheet1Shapes);
        }
    }

    @Test
    void testStrictRelation() {
        assertEquals("http://purl.oclc.org/ooxml/officeDocument/relationships/worksheet",
                XSSFRelation.WORKSHEET.getStrictRelation());
        assertEquals("http://purl.oclc.org/ooxml/officeDocument/relationships/styles",
                XSSFRelation.STYLES.getStrictRelation());
        assertNull(XSSFRelation.MACRO_SHEET_XML.getStrictRelation());
    }

    @Test
    void testBug65676() throws Exception {
        try (UnsynchronizedByteArrayOutputStream output = UnsynchronizedByteArrayOutputStream.builder().get()) {
            try(Workbook wb = new SXSSFWorkbook()) {
                Row r = wb.createSheet("Sheet").createRow(0);
                r.createCell(0).setCellValue(1.2); /* A1: Number 1.2 */
                r.createCell(1).setCellValue("ABC"); /* B1: Inline string "ABC" */
                wb.write(output);
            }
            /* Minimal stream reader processor */
            XSSFSheetXMLHandler.SheetContentsHandler reader = new XSSFSheetXMLHandler.SheetContentsHandler() {
                @Override public void startRow(int rowNum) {}
                @Override public void endRow(int rowNum) {}
                @Override public void cell(String cellReference,
                                           String formattedValue, Comment comment) {
                    if (cellReference.equals("A1")) {
                        assertEquals("1.2", formattedValue);
                    } else if (cellReference.equals("B1")) {
                        assertEquals("ABC", formattedValue);
                    } else {
                        fail("Unexpected cell " + cellReference);
                    }
                }
            };

            /* Stream reading workbook from byte array */
            try (OPCPackage xlsxPackage = OPCPackage.open(output.toInputStream())) {
                XSSFReader xssfReader = new XSSFReader(xlsxPackage);
                try (InputStream stream = xssfReader.getSheetsData().next()) {
                    XMLReader sheetParser = XMLHelper.newXMLReader();
                    sheetParser.setContentHandler(new XSSFSheetXMLHandler(
                            xssfReader.getStylesTable(),
                            null,
                            new ReadOnlySharedStringsTable(xlsxPackage),
                            reader,
                            new DataFormatter(),
                            false
                    ));
                    sheetParser.parse(new InputSource(stream));
                }
            }
        }

    }

    private static String hash(XSSFReader reader) throws IOException {
        Iterable<InputStream> iter = () -> {
            try {
                return reader.getSheetsData();
            } catch (IOException | InvalidFormatException e) {
                throw new RuntimeException(e);
            }
        };

        MessageDigest md = CryptoFunctions.getMessageDigest(HashAlgorithm.sha256);
        for (InputStream is : iter) {
            md.update(IOUtils.toByteArray(is));
        }

        return Base64.getEncoder().encodeToString(md.digest());
    }

    @Test
    void testDate1904WithoutWorkbookPart() throws IOException, OpenXML4JException {
        // the package has no workbook part
        try (OPCPackage pkg = OPCPackage.open(
                XSSFTestDataSamples.getSampleFile("deep-data.xlsx"), PackageAccess.READ)) {
            IOException e = assertThrows(IOException.class, () -> new XSSFReader(pkg).isDate1904());
            assertContains(e.getMessage(), "missing package part for workbook");
            e = assertThrows(IOException.class, () -> new XSSFBReader(pkg).isDate1904());
            assertContains(e.getMessage(), "missing package part for workbook");
        }
    }

    @Test
    public void testMissingLiteFile() throws IOException, OpenXML4JException {
        try (OPCPackage pkg = OPCPackage.open(_ssTests.openResourceAsStream(
                "clusterfuzz-testcase-minimized-XLSX2CSVFuzzer-6594557414080512.xlsx"))) {
            XSSFReader xssfReader = new XSSFReader(pkg);
            assertThrows(IOException.class,
                    xssfReader::getStylesTable,
                    "The file is broken, but triggers loading of some additional resources which would "
                            + "be missing in the ooxml-lite package otherwise.");
        }
    }
}
