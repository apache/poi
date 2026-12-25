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

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.hssf.usermodel.HSSFHyperlink;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ooxml.ReferenceRelationship;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipCollection;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.AreaReference;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.XSSFITestDataProvider;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTHyperlink;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

public final class TestXSSFHyperlink extends BaseTestHyperlink {
    public TestXSSFHyperlink() {
        super(XSSFITestDataProvider.instance);
    }

    @Test
    void testLoadExisting() throws IOException {
        try (XSSFWorkbook workbook = XSSFTestDataSamples.openSampleWorkbook("WithMoreVariousData.xlsx")) {
            assertEquals(3, workbook.getNumberOfSheets());

            XSSFSheet sheet = workbook.getSheetAt(0);

            // Check the hyperlinks
            assertEquals(4, sheet.getNumHyperlinks());
            doTestHyperlinkContents(sheet);
        }
    }


    @Test
    public void readSharedHyperlink() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("sharedhyperlink.xlsx")) {
            XSSFSheet sheet = wb.getSheetAt(0);

            XSSFHyperlink hyperlink3 = sheet.getHyperlink(new CellAddress("A3"));
            XSSFHyperlink hyperlink4 = sheet.getHyperlink(new CellAddress("A4"));
            XSSFHyperlink hyperlink5 = sheet.getHyperlink(new CellAddress("A5"));
            assertNotNull(hyperlink3, "hyperlink found?");
            assertEquals(hyperlink3, hyperlink4);
            assertEquals(hyperlink3, hyperlink5);

            assertEquals("A3:A5", hyperlink3.getCellRef());
            assertEquals(0, hyperlink3.getFirstColumn());
            assertEquals(0, hyperlink3.getLastColumn());
            assertEquals(2, hyperlink3.getFirstRow());
            assertEquals(4, hyperlink3.getLastRow());
        }
    }

    @Test
    void testCreate() throws Exception {
        XSSFWorkbook workbook = new XSSFWorkbook();
        XSSFSheet sheet = workbook.createSheet();
        XSSFRow row = sheet.createRow(0);
        XSSFCreationHelper createHelper = workbook.getCreationHelper();

        String[] urls = {
                "http://apache.org",
                "www.apache.org",
                "/temp",
                "c:/temp",
                "http://apache.org/default.php?s=isTramsformed&submit=Search&la=*&li=*"};
        for(int i = 0; i < urls.length; i++){
            String s = urls[i];
            XSSFHyperlink link = createHelper.createHyperlink(HyperlinkType.URL);
            link.setAddress(s);

            XSSFCell cell = row.createCell(i);
            cell.setHyperlink(link);
        }
        workbook = XSSFTestDataSamples.writeOutAndReadBack(workbook);
        sheet = workbook.getSheetAt(0);
        PackageRelationshipCollection rels = sheet.getPackagePart().getRelationships();
        assertEquals(urls.length, rels.size());
        for(int i = 0; i < rels.size(); i++){
            PackageRelationship rel = rels.getRelationship(i);
            // there should be a relationship for each URL
            assertNotNull(rel);
            assertEquals(urls[i], rel.getTargetURI().toString());
        }

        // Bugzilla 53041: Hyperlink relations are duplicated when saving XSSF file
        workbook = XSSFTestDataSamples.writeOutAndReadBack(workbook);
        sheet = workbook.getSheetAt(0);
        rels = sheet.getPackagePart().getRelationships();
        assertEquals(urls.length, rels.size());
        for(int i = 0; i < rels.size(); i++){
            PackageRelationship rel = rels.getRelationship(i);
            // there should be a relationship for each URL
            assertNotNull(rel);
            assertEquals(urls[i], rel.getTargetURI().toString());
        }
    }

    @Test
    void testInvalidURLs() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFCreationHelper createHelper = workbook.getCreationHelper();

            String[] invalidURLs = {
                "http:\\apache.org",
                "www.apache .org",
                "c:\\temp",
                "\\poi"};
            for (String s : invalidURLs) {
                assertThrows(IllegalArgumentException.class,
                    () -> createHelper.createHyperlink(HyperlinkType.URL).setAddress(s));
            }
        }
    }

    @Test
    void testLoadSave() throws IOException {
        try (XSSFWorkbook workbook = XSSFTestDataSamples.openSampleWorkbook("WithMoreVariousData.xlsx")) {
            CreationHelper createHelper = workbook.getCreationHelper();
            assertEquals(3, workbook.getNumberOfSheets());
            XSSFSheet sheet = workbook.getSheetAt(0);

            // Check hyperlinks
            assertEquals(4, sheet.getNumHyperlinks());
            doTestHyperlinkContents(sheet);


            // Write out, and check

            // Load up again, check all links still there
            XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(workbook);
            assertEquals(3, wb2.getNumberOfSheets());
            assertNotNull(wb2.getSheetAt(0));
            assertNotNull(wb2.getSheetAt(1));
            assertNotNull(wb2.getSheetAt(2));

            sheet = wb2.getSheetAt(0);


            // Check hyperlinks again
            assertEquals(4, sheet.getNumHyperlinks());
            doTestHyperlinkContents(sheet);


            // Add one more, and re-check
            Row r17 = sheet.createRow(17);
            Cell r17c = r17.createCell(2);

            Hyperlink hyperlink = createHelper.createHyperlink(HyperlinkType.URL);
            hyperlink.setAddress("http://poi.apache.org/spreadsheet/");
            hyperlink.setLabel("POI SS Link");
            r17c.setHyperlink(hyperlink);

            assertEquals(5, sheet.getNumHyperlinks());
            doTestHyperlinkContents(sheet);

            assertEquals(HyperlinkType.URL,
                    sheet.getRow(17).getCell(2).getHyperlink().getType());
            assertEquals("POI SS Link",
                    sheet.getRow(17).getCell(2).getHyperlink().getLabel());
            assertEquals("http://poi.apache.org/spreadsheet/",
                    sheet.getRow(17).getCell(2).getHyperlink().getAddress());


            // Save and re-load once more

            XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2);
            assertEquals(3, wb3.getNumberOfSheets());
            assertNotNull(wb3.getSheetAt(0));
            assertNotNull(wb3.getSheetAt(1));
            assertNotNull(wb3.getSheetAt(2));

            sheet = wb3.getSheetAt(0);

            assertEquals(5, sheet.getNumHyperlinks());
            doTestHyperlinkContents(sheet);

            assertEquals(HyperlinkType.URL,
                    sheet.getRow(17).getCell(2).getHyperlink().getType());
            assertEquals("POI SS Link",
                    sheet.getRow(17).getCell(2).getHyperlink().getLabel());
            assertEquals("http://poi.apache.org/spreadsheet/",
                    sheet.getRow(17).getCell(2).getHyperlink().getAddress());
        }
    }

    @Test
    void testCopyHSSFHyperlink() throws IOException {
        try (HSSFWorkbook hssfworkbook = new HSSFWorkbook()) {
            HSSFHyperlink hlink = hssfworkbook.getCreationHelper().createHyperlink(HyperlinkType.URL);
            hlink.setAddress("http://poi.apache.org/");
            hlink.setFirstColumn(3);
            hlink.setFirstRow(2);
            hlink.setLastColumn(3);
            hlink.setLastRow(2);
            hlink.setLabel("label");
            XSSFHyperlink xlink = new XSSFHyperlink(hlink);

            assertEquals("http://poi.apache.org/", xlink.getAddress());
            assertEquals(new CellReference(2, 3), new CellReference(xlink.getCellRef()));
            // Are HSSFHyperlink.label and XSSFHyperlink.tooltip the same? If so, perhaps one of these needs renamed for a consistent Hyperlink interface
            // assertEquals("label", xlink.getTooltip());
        }
    }

    @Test
    void setHyperlinkOnCellFromHSSF() throws Exception {
        try (XSSFWorkbook xssfWorkbook = new XSSFWorkbook()) {
            XSSFSheet xssfSheet = xssfWorkbook.createSheet();
            XSSFRow xssfRow = xssfSheet.createRow(0);
            XSSFCell xssfCell = xssfRow.createCell(0);
            xssfCell.setCellValue("link");
            HSSFHyperlink hssfHyperlink = new HSSFHyperlink(HyperlinkType.URL) {

            };
            hssfHyperlink.setLabel("label");
            hssfHyperlink.setAddress("https://example.com/index.html#label");
            hssfHyperlink.setFirstColumn(2);
            hssfHyperlink.setLastColumn(3);
            hssfHyperlink.setFirstRow(4);
            hssfHyperlink.setLastRow(5);
            xssfCell.setHyperlink(hssfHyperlink);
            XSSFHyperlink xssfHyperlink = xssfCell.getHyperlink();
            assertEquals(hssfHyperlink.getType(), xssfHyperlink.getType());
            assertEquals(hssfHyperlink.getAddress(), xssfHyperlink.getAddress());
            assertEquals(hssfHyperlink.getLabel(), xssfHyperlink.getLabel());
            assertEquals("A1", xssfHyperlink.getCellRef());
        }
    }

    @Test
    void setHyperlinkOnSheetFromHSSF() throws Exception {
        try (XSSFWorkbook xssfWorkbook = new XSSFWorkbook()) {
            XSSFSheet xssfSheet = xssfWorkbook.createSheet();
            XSSFRow xssfRow = xssfSheet.createRow(0);
            XSSFCell xssfCell = xssfRow.createCell(0);
            xssfCell.setCellValue("link");
            HSSFHyperlink hssfHyperlink = new HSSFHyperlink(HyperlinkType.URL) {

            };
            hssfHyperlink.setLabel("label");
            hssfHyperlink.setAddress("https://example.com/index.html#label");
            hssfHyperlink.setFirstColumn(2);
            hssfHyperlink.setLastColumn(3);
            hssfHyperlink.setFirstRow(4);
            hssfHyperlink.setLastRow(5);
            XSSFHyperlink xssfHyperlink = new XSSFHyperlink(hssfHyperlink);
            xssfSheet.addHyperlink(xssfHyperlink);
            assertEquals(hssfHyperlink.getType(), xssfHyperlink.getType());
            assertEquals(hssfHyperlink.getAddress(), xssfHyperlink.getAddress());
            assertEquals(hssfHyperlink.getLabel(), xssfHyperlink.getLabel());
            assertEquals(hssfHyperlink.getFirstColumn(), xssfHyperlink.getFirstColumn());
            assertEquals(hssfHyperlink.getLastColumn(), xssfHyperlink.getLastColumn());
            assertEquals(hssfHyperlink.getFirstRow(), xssfHyperlink.getFirstRow());
            assertEquals(hssfHyperlink.getLastRow(), xssfHyperlink.getLastRow());
        }
    }

    /**
     * Only for WithMoreVariousData.xlsx !
     */
    private static void doTestHyperlinkContents(XSSFSheet sheet) {
        assertNotNull(sheet.getRow(3).getCell(2).getHyperlink());
        assertNotNull(sheet.getRow(14).getCell(2).getHyperlink());
        assertNotNull(sheet.getRow(15).getCell(2).getHyperlink());
        assertNotNull(sheet.getRow(16).getCell(2).getHyperlink());

        // First is a link to poi
        assertEquals(HyperlinkType.URL,
                sheet.getRow(3).getCell(2).getHyperlink().getType());
        assertNull(sheet.getRow(3).getCell(2).getHyperlink().getLabel());
        assertEquals("http://poi.apache.org/",
                sheet.getRow(3).getCell(2).getHyperlink().getAddress());

        // Next is an internal doc link
        assertEquals(HyperlinkType.DOCUMENT,
                sheet.getRow(14).getCell(2).getHyperlink().getType());
        assertEquals("Internal hyperlink to A2",
                sheet.getRow(14).getCell(2).getHyperlink().getLabel());
        assertEquals("Sheet1!A2",
                sheet.getRow(14).getCell(2).getHyperlink().getAddress());

        // Next is a file
        assertEquals(HyperlinkType.FILE,
                sheet.getRow(15).getCell(2).getHyperlink().getType());
        assertNull(sheet.getRow(15).getCell(2).getHyperlink().getLabel());
        assertEquals("WithVariousData.xlsx",
                sheet.getRow(15).getCell(2).getHyperlink().getAddress());

        // Last is a mailto
        assertEquals(HyperlinkType.EMAIL,
                sheet.getRow(16).getCell(2).getHyperlink().getType());
        assertNull(sheet.getRow(16).getCell(2).getHyperlink().getLabel());
        assertEquals("mailto:dev@poi.apache.org?subject=XSSF%20Hyperlinks",
                sheet.getRow(16).getCell(2).getHyperlink().getAddress());
    }

    @Test
    void test52716() throws IOException {
        try (XSSFWorkbook wb1 = XSSFTestDataSamples.openSampleWorkbook("52716.xlsx")) {
            XSSFSheet sh1 = wb1.getSheetAt(0);

            XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb1);
            XSSFSheet sh2 = wb2.getSheetAt(0);

            assertEquals(sh1.getNumberOfComments(), sh2.getNumberOfComments());
            XSSFHyperlink l1 = sh1.getHyperlink(0, 1);
            assertEquals(HyperlinkType.DOCUMENT, l1.getType());
            assertEquals("B1", l1.getCellRef());
            assertEquals("Sort on Titel", l1.getTooltip());

            XSSFHyperlink l2 = sh2.getHyperlink(0, 1);
            assertEquals(l1.getTooltip(), l2.getTooltip());
            assertEquals(HyperlinkType.DOCUMENT, l2.getType());
            assertEquals("B1", l2.getCellRef());
        }
    }

    @Test
    void test53734() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("53734.xlsx")) {
            Hyperlink link = wb.getSheetAt(0).getRow(0).getCell(0).getHyperlink();
            assertEquals("javascript:///", link.getAddress());

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                link = wb2.getSheetAt(0).getRow(0).getCell(0).getHyperlink();
                assertEquals("javascript:///", link.getAddress());
            }
        }
    }

    @Test
    void test53282() throws IOException {
        try (XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("53282.xlsx")) {
            Hyperlink link = wb.getSheetAt(0).getRow(0).getCell(14).getHyperlink();
            assertEquals("mailto:nobody@nowhere.uk%C2%A0", link.getAddress());

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                link = wb2.getSheetAt(0).getRow(0).getCell(14).getHyperlink();
                assertEquals("mailto:nobody@nowhere.uk%C2%A0", link.getAddress());
            }
        }
    }

    @Override
    public XSSFHyperlink copyHyperlink(Hyperlink link) {
        return new XSSFHyperlink(link);
    }

    /* bug 59775: XSSFHyperlink has wrong type if it contains a location (CTHyperlink#getLocation)
     * URLs with a hash mark (#) are still URL hyperlinks, not document links
     */
    @Test
    void testURLsWithHashMark() throws IOException {
        XSSFWorkbook wb = XSSFTestDataSamples.openSampleWorkbook("59775.xlsx");
        XSSFSheet sh = wb.getSheetAt(0);
        CellAddress A2 = new CellAddress("A2");
        CellAddress A3 = new CellAddress("A3");
        CellAddress A4 = new CellAddress("A4");
        CellAddress A7 = new CellAddress("A7");

        XSSFHyperlink link = sh.getHyperlink(A2);
        assertEquals("A2", link.getCellRef(), "address");
        assertEquals(HyperlinkType.URL, link.getType(), "link type");
        assertEquals("http://twitter.com/#!/apacheorg", link.getAddress(), "link target");

        link = sh.getHyperlink(A3);
        assertEquals("A3", link.getCellRef(), "address");
        assertEquals(HyperlinkType.URL, link.getType(), "link type");
        assertEquals("http://www.bailii.org/databases.html#ie", link.getAddress(), "link target");

        link = sh.getHyperlink(A4);
        assertEquals("A4", link.getCellRef(), "address");
        assertEquals(HyperlinkType.URL, link.getType(), "link type");
        assertEquals("https://en.wikipedia.org/wiki/Apache_POI#See_also", link.getAddress(), "link target");

        link = sh.getHyperlink(A7);
        assertEquals("A7", link.getCellRef(), "address");
        assertEquals(HyperlinkType.DOCUMENT, link.getType(), "link type");
        assertEquals("Sheet1", link.getAddress(), "link target");

        wb.close();
    }

    @Test
    void testCellStyle() throws IOException {
        XSSFWorkbook wb = new XSSFWorkbook();

        CreationHelper createHelper = wb.getCreationHelper();
        XSSFCellStyle hlinkStyle = wb.createCellStyle();
        Font hlinkFont = wb.createFont();

        Sheet sheet = wb.createSheet("test");

        Row rowDet = sheet.createRow(0);

        Cell cellDet = rowDet.createCell(7);
        cellDet.setCellValue("http://www.google.at");
        //set up style to be able to create hyperlinks
            hlinkFont.setColor(IndexedColors.BLUE.getIndex());
            hlinkStyle.setFont(hlinkFont);
        Hyperlink link = createHelper.createHyperlink(HyperlinkType.URL);
            link.setAddress("http://www.example.com");
            cellDet.setHyperlink(link);
            cellDet.setCellStyle(hlinkStyle);

        //set up style to be able to create hyperlinks
        hlinkFont.setColor(IndexedColors.BLUE.getIndex());
        hlinkStyle.setFont(hlinkFont);
        link = createHelper.createHyperlink(HyperlinkType.URL);

        //string for hyperlink
        cellDet = rowDet.createCell(13);
        cellDet.setCellValue("http://www.other.com");
        link.setAddress("http://www.gmx.at");
        cellDet.setHyperlink(link);
        cellDet.setCellStyle(hlinkStyle);

        XSSFWorkbook wbBack = XSSFTestDataSamples.writeOutAndReadBack(wb);

        assertNotNull(wbBack.getSheetAt(0).getRow(0).getCell(7).getHyperlink());
        assertNotNull(wbBack.getSheetAt(0).getRow(0).getCell(13).getHyperlink());

        wb.close();
        wbBack.close();
    }

    @Test
    void testChangeReference() {
        XSSFHyperlink hyperlink = new XSSFHyperlink(HyperlinkType.URL);
        hyperlink.setCellReference("B2");
        assertEquals(1, hyperlink.getFirstRow());
        assertEquals(1, hyperlink.getLastRow());
        assertEquals(1, hyperlink.getFirstColumn());
        assertEquals(1, hyperlink.getLastColumn());
        hyperlink.setFirstRow(0);
        assertEquals("B1:B2", hyperlink.getCellRef());
        assertEquals(0, hyperlink.getFirstRow());
        assertEquals(1, hyperlink.getLastRow());
        assertEquals(1, hyperlink.getFirstColumn());
        assertEquals(1, hyperlink.getLastColumn());
        hyperlink.setLastRow(2);
        assertEquals("B1:B3", hyperlink.getCellRef());
        assertEquals(0, hyperlink.getFirstRow());
        assertEquals(2, hyperlink.getLastRow());
        assertEquals(1, hyperlink.getFirstColumn());
        assertEquals(1, hyperlink.getLastColumn());
        hyperlink.setFirstColumn(0);
        assertEquals("A1:B3", hyperlink.getCellRef());
        assertEquals(0, hyperlink.getFirstRow());
        assertEquals(2, hyperlink.getLastRow());
        assertEquals(0, hyperlink.getFirstColumn());
        assertEquals(1, hyperlink.getLastColumn());
        hyperlink.setLastColumn(2);
        assertEquals("A1:C3", hyperlink.getCellRef());
        assertEquals(0, hyperlink.getFirstRow());
        assertEquals(2, hyperlink.getLastRow());
        assertEquals(0, hyperlink.getFirstColumn());
        assertEquals(2, hyperlink.getLastColumn());
        hyperlink.setFirstColumn(2);
        hyperlink.setFirstRow(2);
        assertEquals("C3", hyperlink.getCellRef());
        assertEquals(2, hyperlink.getFirstRow());
        assertEquals(2, hyperlink.getLastRow());
        assertEquals(2, hyperlink.getFirstColumn());
        assertEquals(2, hyperlink.getLastColumn());
    }

    @Test
    void testChangeRowsAndColumns() {
        XSSFHyperlink hyperlink = new XSSFHyperlink(HyperlinkType.URL);
        hyperlink.setCellReference("B2");
        hyperlink.setLastRow(0);
        assertEquals("B1", hyperlink.getCellRef());
        assertEquals(0, hyperlink.getFirstRow());
        assertEquals(0, hyperlink.getLastRow());
        assertEquals(1, hyperlink.getFirstColumn());
        assertEquals(1, hyperlink.getLastColumn());
        hyperlink.setLastColumn(0);
        assertEquals("A1", hyperlink.getCellRef());
        assertEquals(0, hyperlink.getFirstRow());
        assertEquals(0, hyperlink.getLastRow());
        assertEquals(0, hyperlink.getFirstColumn());
        assertEquals(0, hyperlink.getLastColumn());
        hyperlink.setFirstRow(1);
        assertEquals("A2", hyperlink.getCellRef());
        assertEquals(1, hyperlink.getFirstRow());
        assertEquals(1, hyperlink.getLastRow());
        assertEquals(0, hyperlink.getFirstColumn());
        assertEquals(0, hyperlink.getLastColumn());
        hyperlink.setFirstColumn(1);
        assertEquals("B2", hyperlink.getCellRef());
        assertEquals(1, hyperlink.getFirstRow());
        assertEquals(1, hyperlink.getLastRow());
        assertEquals(1, hyperlink.getFirstColumn());
        assertEquals(1, hyperlink.getLastColumn());
        hyperlink.setLastRow(2);
        assertEquals("B2:B3", hyperlink.getCellRef());
        assertEquals(1, hyperlink.getFirstRow());
        assertEquals(2, hyperlink.getLastRow());
        assertEquals(1, hyperlink.getFirstColumn());
        assertEquals(1, hyperlink.getLastColumn());
        hyperlink.setLastColumn(2);
        assertEquals("B2:C3", hyperlink.getCellRef());
        assertEquals(1, hyperlink.getFirstRow());
        assertEquals(2, hyperlink.getLastRow());
        assertEquals(1, hyperlink.getFirstColumn());
        assertEquals(2, hyperlink.getLastColumn());
    }

    @Test
    void testRemoveSharedHyperlinkFromOneCell() throws IOException {
        testRemoveSharedHyperlinkFromOneCell("A1:E5", new CellAddress("C3"));
        testRemoveSharedHyperlinkFromOneCell("A1:E5", new CellAddress("A1"));
        testRemoveSharedHyperlinkFromOneCell("A1:E5", new CellAddress("E5"));
        testRemoveSharedHyperlinkFromOneCell("A1:E5", new CellAddress("E1"));
        testRemoveSharedHyperlinkFromOneCell("A1:E5", new CellAddress("A5"));
        // a cell whose row and column differ, so that mixing them up puts a piece in the wrong place
        testRemoveSharedHyperlinkFromOneCell("A1:E5", new CellAddress("D2"));
        testRemoveSharedHyperlinkFromOneCell("A1:E5", new CellAddress("B4"));
        testRemoveSharedHyperlinkFromOneCell("D3:D5", new CellAddress("D3"));
        testRemoveSharedHyperlinkFromOneCell("D3:D5", new CellAddress("D4"));
        testRemoveSharedHyperlinkFromOneCell("D3:D5", new CellAddress("D5"));
    }

    @Test
    void testRemoveSharedHyperlinkFromOneCellWithCellRefs() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink hyperlink = new XSSFHyperlink(HyperlinkType.URL);
            hyperlink.setAddress("https://poi.apache.org");
            hyperlink.setLocation("poi-location");
            hyperlink.setLabel("poi-label");
            hyperlink.setCellReference("A1:E5");
            sheet.addHyperlink(hyperlink);
            CellAddress cellAddress = new CellAddress("C3");
            sheet.removeHyperlink(cellAddress.getRow(), cellAddress.getColumn());
            assertNull(sheet.getHyperlink(cellAddress), "cell " + cellAddress.formatAsString() + "should no longer has a hyperlink");
            ArrayList<String> newRefs = new ArrayList<>();
            for (XSSFHyperlink testHyperlink : sheet.getHyperlinkList()) {
                newRefs.add(testHyperlink.getCellRef());
            }
            assertEquals(4, newRefs.size());
            HashSet<String> set = new HashSet<>(newRefs);
            assertTrue(set.contains("A1:B5"), "contains A1:B5");
            assertTrue(set.contains("D1:E5"), "contains D1:E5");
            assertTrue(set.contains("C1:C2"), "contains C1:C2");
            assertTrue(set.contains("C4:C5"), "contains C4:C5");
        }
    }

    private void testRemoveSharedHyperlinkFromOneCell(String area, CellAddress cellAddress) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink hyperlink = new XSSFHyperlink(HyperlinkType.URL);
            hyperlink.setAddress("https://poi.apache.org");
            hyperlink.setLocation("poi-location");
            hyperlink.setLabel("poi-label");
            hyperlink.setCellReference(area);
            sheet.addHyperlink(hyperlink);
            AreaReference areaRef = new AreaReference(hyperlink.getCellRef(), SpreadsheetVersion.EXCEL2007);
            for (CellReference cellRef : areaRef.getAllReferencedCells()) {
                XSSFHyperlink testHyperlink = sheet.getHyperlink(cellRef.getRow(), cellRef.getCol());
                assertEquals(hyperlink, testHyperlink, "cell " + cellRef.formatAsString() + "has hyperlink?");
            }
            sheet.removeHyperlink(cellAddress.getRow(), cellAddress.getColumn());
            assertNull(sheet.getHyperlink(cellAddress), "cell " + cellAddress.formatAsString() + "should no longer has a hyperlink");
            for (CellReference cellRef : areaRef.getAllReferencedCells()) {
                if (cellRef.formatAsString().equals(cellAddress.formatAsString())) {
                    //ignore
                } else {
                    XSSFHyperlink testHyperlink = sheet.getHyperlink(cellRef.getRow(), cellRef.getCol());
                    assertEquals(hyperlink.getAddress(), testHyperlink.getAddress(), "cell " + cellRef.formatAsString() + "has hyperlink with right address?");
                    assertEquals(hyperlink.getLocation(), testHyperlink.getLocation(), "cell " + cellRef.formatAsString() + "has hyperlink with right location?");
                    assertEquals(hyperlink.getLabel(), testHyperlink.getLabel(), "cell " + cellRef.formatAsString() + "has hyperlink with right label?");
                }
            }
        }
    }

    @Test
    void testChangeOrRemoveLoadedHyperlink() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink changed = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            changed.setAddress("https://example.com/old");
            changed.setLocation("section");
            sheet.createRow(0).createCell(0).setHyperlink(changed);
            XSSFHyperlink removed = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            removed.setAddress("https://example.com/removed");
            sheet.createRow(1).createCell(0).setHyperlink(removed);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet sheet2 = wb2.getSheetAt(0);
                assertEquals("https://example.com/old#section", sheet2.getHyperlink(0, 0).getAddress());
                sheet2.getHyperlink(0, 0).setAddress("https://example.org/new");
                sheet2.getRow(1).getCell(0).removeHyperlink();

                // the old targets are gone from the package and from the reference relationships,
                // which cloneSheet and getReferenceRelationship(id) read
                assertEquals(1, hyperlinkTargets(sheet2).size());
                assertTrue(hyperlinkTargets(sheet2).contains("https://example.org/new"));
                for (ReferenceRelationship ref : sheet2.getReferenceRelationships()) {
                    assertNotEquals("https://example.com/old", ref.getUri().toString());
                    assertNotEquals("https://example.com/removed", ref.getUri().toString());
                }

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    XSSFSheet sheet3 = wb3.getSheetAt(0);
                    assertEquals("https://example.org/new", sheet3.getHyperlink(0, 0).getAddress());
                    assertNull(sheet3.getHyperlink(1, 0));
                    assertEquals(1, hyperlinkTargets(sheet3).size());
                    assertTrue(hyperlinkTargets(sheet3).contains("https://example.org/new"));
                }
            }
        }
    }

    @Test
    void testRemoveLoadedHyperlinkSharingItsRelationship() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/shared");
            sheet.createRow(0).createCell(0).setHyperlink(link);
            sheet.createRow(1).createCell(0);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                // a second <hyperlink> with the same r:id, which a file can have
                XSSFSheet sheet2 = wb2.getSheetAt(0);
                XSSFHyperlink first = sheet2.getHyperlink(0, 0);
                CTHyperlink second = CTHyperlink.Factory.newInstance();
                second.setRef("A2");
                second.setId(first.getCTHyperlink().getId());
                sheet2.addHyperlink(new XSSFHyperlink(second, first.getExternalRelationship()));

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    XSSFSheet sheet3 = wb3.getSheetAt(0);
                    assertEquals("https://example.com/shared", sheet3.getHyperlink(1, 0).getAddress());
                    sheet3.removeHyperlink(sheet3.getHyperlink(0, 0));

                    // the relationship is still used by A2, so it is kept
                    assertEquals(1, hyperlinkTargets(sheet3).size());
                    try (XSSFWorkbook wb4 = XSSFTestDataSamples.writeOutAndReadBack(wb3)) {
                        XSSFSheet sheet4 = wb4.getSheetAt(0);
                        assertNull(sheet4.getHyperlink(0, 0));
                        assertEquals("https://example.com/shared", sheet4.getHyperlink(1, 0).getAddress());
                    }
                }
            }
        }
    }

    @Test
    void testAddRemovedLoadedHyperlinkAgain() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/page");
            link.setLocation("section");
            sheet.createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                // move the hyperlink from A1 to A2 by removing and adding the same object
                XSSFSheet sheet2 = wb2.getSheetAt(0);
                XSSFHyperlink loaded = sheet2.getHyperlink(0, 0);
                sheet2.getRow(0).getCell(0).removeHyperlink();
                sheet2.createRow(1).createCell(0).setHyperlink(loaded);

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    XSSFSheet sheet3 = wb3.getSheetAt(0);
                    assertNull(sheet3.getHyperlink(0, 0));
                    assertEquals("https://example.com/page#section", sheet3.getHyperlink(1, 0).getAddress());
                    assertEquals(1, hyperlinkTargets(sheet3).size());
                }
            }
        }
    }

    @Test
    void testAddRemovedLoadedHyperlinkAgainAfterItsRelationIdWasReused() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/first");
            sheet.createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet sheet2 = wb2.getSheetAt(0);
                XSSFHyperlink loaded = sheet2.getHyperlink(0, 0);
                String loadedRelId = loaded.getCTHyperlink().getId();
                sheet2.getRow(0).getCell(0).removeHyperlink();

                // a new hyperlink comes first in the list, and is given the id the removed relationship had
                XSSFHyperlink other = wb2.getCreationHelper().createHyperlink(HyperlinkType.URL);
                other.setAddress("https://example.org/second");
                sheet2.createRow(1).createCell(0).setHyperlink(other);
                sheet2.createRow(2).createCell(0).setHyperlink(loaded);

                XSSFSheet clone = wb2.cloneSheet(0);
                assertEquals(loadedRelId, other.getCTHyperlink().getId(),
                    "the test needs the new hyperlink to reuse the relationship id");
                assertEquals("https://example.org/second", clone.getHyperlink(1, 0).getAddress());
                assertEquals("https://example.com/first", clone.getHyperlink(2, 0).getAddress());

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    for (int i = 0; i < 2; i++) {
                        XSSFSheet sheet3 = wb3.getSheetAt(i);
                        assertEquals("https://example.org/second", sheet3.getHyperlink(1, 0).getAddress(), "sheet " + i);
                        assertEquals("https://example.com/first", sheet3.getHyperlink(2, 0).getAddress(), "sheet " + i);
                        assertEquals(2, hyperlinkTargets(sheet3).size(), "sheet " + i);
                    }
                }
            }
        }
    }

    @Test
    void testAddLoadedHyperlinkToAnotherSheetWithoutRemovingIt() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("first");
            wb.createSheet("second");
            // the hyperlink to share gets the second relationship id, which the other sheet doesn't have
            XSSFHyperlink before = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            before.setAddress("https://example.com/before");
            sheet.createRow(0).createCell(0).setHyperlink(before);
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/shared");
            link.setLocation("section");
            sheet.createRow(1).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet first = wb2.getSheet("first");
                XSSFSheet second = wb2.getSheet("second");
                XSSFHyperlink loaded = first.getHyperlink(1, 0);
                second.addHyperlink(loaded);

                // the hyperlink is on the second sheet now, and the first sheet has a copy of it
                assertSame(loaded, second.getHyperlink(1, 0));
                XSSFHyperlink kept = first.getHyperlink(1, 0);
                assertNotSame(loaded, kept);
                assertEquals("https://example.com/shared#section", kept.getAddress());
                assertEquals(2, first.getNumHyperlinks());

                // cloning the second sheet gives the hyperlink a relationship there
                XSSFSheet clone = wb2.cloneSheet(wb2.getSheetIndex(second));
                assertEquals("https://example.com/shared#section", clone.getHyperlink(1, 0).getAddress());

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    XSSFSheet first3 = wb3.getSheet("first");
                    assertEquals("https://example.com/before", first3.getHyperlink(0, 0).getAddress());
                    assertEquals("https://example.com/shared#section", first3.getHyperlink(1, 0).getAddress());
                    assertEquals(2, hyperlinkTargets(first3).size());
                    for (int i = 1; i < 3; i++) {
                        XSSFSheet sheet3 = wb3.getSheetAt(i);
                        assertEquals("https://example.com/shared#section", sheet3.getHyperlink(1, 0).getAddress(), "sheet " + i);
                        assertEquals(List.of("https://example.com/shared"), hyperlinkTargets(sheet3), "sheet " + i);
                    }
                }

                // changing the address of the hyperlink doesn't change the copy on the first sheet
                loaded.setAddress("https://example.org/changed");
                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    assertEquals("https://example.com/shared#section", wb3.getSheet("first").getHyperlink(1, 0).getAddress());
                    assertEquals("https://example.org/changed", wb3.getSheet("second").getHyperlink(1, 0).getAddress());
                }
            }
        }
    }

    @Test
    void testMoveLoadedHyperlinkToAnotherSheet() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("first");
            wb.createSheet("second");
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/moved");
            link.setLocation("section");
            sheet.createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet first = wb2.getSheet("first");
                XSSFSheet second = wb2.getSheet("second");
                XSSFHyperlink loaded = first.getHyperlink(0, 0);
                first.getRow(0).getCell(0).removeHyperlink();
                second.createRow(2).createCell(1).setHyperlink(loaded);

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    assertNull(wb3.getSheet("first").getHyperlink(0, 0));
                    assertTrue(hyperlinkTargets(wb3.getSheet("first")).isEmpty());
                    // the second sheet has a relationship of its own for the moved hyperlink
                    XSSFSheet second3 = wb3.getSheet("second");
                    assertEquals("https://example.com/moved#section", second3.getHyperlink(2, 1).getAddress());
                    assertEquals(List.of("https://example.com/moved"), hyperlinkTargets(second3));
                }
            }
        }
    }

    @Test
    void testSetAddressOfRemovedHyperlink() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/old");
            sheet.createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet sheet2 = wb2.getSheetAt(0);
                XSSFHyperlink loaded = sheet2.getHyperlink(0, 0);
                sheet2.removeHyperlink(loaded);
                loaded.setAddress("https://example.org/new");

                // the removed hyperlink doesn't add a relationship to the sheet it was removed from
                assertTrue(hyperlinkTargets(sheet2).isEmpty());

                // and gets one for its new address once it is added again
                sheet2.getRow(0).getCell(0).setHyperlink(loaded);
                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    XSSFSheet sheet3 = wb3.getSheetAt(0);
                    assertEquals("https://example.org/new", sheet3.getHyperlink(0, 0).getAddress());
                    assertEquals(List.of("https://example.org/new"), hyperlinkTargets(sheet3));
                }
            }
        }
    }

    @Test
    void testCloneSheetWithNewHyperlink() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("src");
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/new");
            sheet.createRow(0).createCell(0).setHyperlink(link);
            XSSFHyperlink internal = wb.getCreationHelper().createHyperlink(HyperlinkType.DOCUMENT);
            internal.setAddress("'src'!B2");
            sheet.createRow(1).createCell(0).setHyperlink(internal);

            // the hyperlink has no relationship yet, it is only added when the sheet is written
            XSSFSheet clone = wb.cloneSheet(0, "clone");

            assertEquals("https://example.com/new", clone.getHyperlink(0, 0).getAddress());
            assertEquals("'src'!B2", clone.getHyperlink(1, 0).getAddress());
            assertEquals(List.of("https://example.com/new"), hyperlinkTargets(clone));
            assertEquals(List.of("https://example.com/new"), hyperlinkTargets(sheet));

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                for (String name : new String[]{"src", "clone"}) {
                    XSSFSheet read = wb2.getSheet(name);
                    assertEquals("https://example.com/new", read.getHyperlink(0, 0).getAddress(), name);
                    assertEquals("'src'!B2", read.getHyperlink(1, 0).getAddress(), name);
                    assertEquals(List.of("https://example.com/new"), hyperlinkTargets(read), name);
                }
            }
        }
    }

    @Test
    void testCloneSheetWithLoadedHyperlinkAddedAgain() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("src");
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/again");
            sheet.createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                // removing the loaded hyperlink removes its relationship, adding it again
                // only creates a new one when the sheet is written
                XSSFSheet src = wb2.getSheet("src");
                XSSFHyperlink loaded = src.getHyperlink(0, 0);
                src.getRow(0).getCell(0).removeHyperlink();
                src.createRow(1).createCell(0).setHyperlink(loaded);

                XSSFSheet clone = wb2.cloneSheet(0, "clone");
                assertEquals("https://example.com/again", clone.getHyperlink(1, 0).getAddress());

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    for (String name : new String[]{"src", "clone"}) {
                        XSSFSheet read = wb3.getSheet(name);
                        assertNull(read.getHyperlink(0, 0), name);
                        assertEquals("https://example.com/again", read.getHyperlink(1, 0).getAddress(), name);
                        assertEquals(List.of("https://example.com/again"), hyperlinkTargets(read), name);
                    }
                }
            }
        }
    }

    @Test
    void testCloneSheetWithLoadedHyperlinkMovedFromAnotherSheet() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet other = wb.createSheet("other");
            wb.createSheet("src");
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/moved");
            other.createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                // the relationship of the moved hyperlink still belongs to the other sheet
                XSSFSheet other2 = wb2.getSheet("other");
                XSSFHyperlink loaded = other2.getHyperlink(0, 0);
                other2.getRow(0).getCell(0).removeHyperlink();
                wb2.getSheet("src").createRow(2).createCell(1).setHyperlink(loaded);

                XSSFSheet clone = wb2.cloneSheet(1, "clone");
                assertEquals("https://example.com/moved", clone.getHyperlink(2, 1).getAddress());

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    assertTrue(hyperlinkTargets(wb3.getSheet("other")).isEmpty(),
                        "the moved hyperlink must no longer have a relationship on the other sheet");
                    for (String name : new String[]{"src", "clone"}) {
                        XSSFSheet read = wb3.getSheet(name);
                        assertEquals("https://example.com/moved", read.getHyperlink(2, 1).getAddress(), name);
                        assertEquals(List.of("https://example.com/moved"), hyperlinkTargets(read), name);
                    }
                }
            }
        }
    }

    @Test
    void testCloneSheetWithLoadedHyperlinkKeepsWorkbookRelationships() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("src");
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/cloned");
            sheet.createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                String linkRelId = wb2.getSheetAt(0).getHyperlink(0, 0).getCTHyperlink().getId();
                // the premise of the test: both parts number their relationships from rId1, so the
                // sheet's hyperlink relationship has the id of one of the workbook's. This fails
                // rather than passing vacuously if that ever changes.
                assertNotNull(wb2.getPackagePart().getRelationship(linkRelId));
                Map<String, String> typesBefore = relationshipTypes(wb2);

                wb2.cloneSheet(0, "clone");

                // the hyperlink relationships of the source sheet don't replace any of the workbook's,
                // cloning only adds the relationship of the new sheet
                Map<String, String> typesAfter = relationshipTypes(wb2);
                for (Map.Entry<String, String> before : typesBefore.entrySet()) {
                    assertEquals(before.getValue(), typesAfter.get(before.getKey()), before.getKey());
                }
                assertEquals(typesBefore.size() + 1, typesAfter.size());
                assertEquals(List.of("https://example.com/cloned"), hyperlinkTargets(wb2.getSheet("clone")));

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    assertEquals("src", wb3.getSheetName(0));
                    assertEquals("clone", wb3.getSheetName(1));
                    assertEquals("https://example.com/cloned", wb3.getSheet("src").getHyperlink(0, 0).getAddress());
                    assertEquals("https://example.com/cloned", wb3.getSheet("clone").getHyperlink(0, 0).getAddress());
                }
            }
        }
    }

    private static Map<String, String> relationshipTypes(XSSFWorkbook wb) throws InvalidFormatException {
        Map<String, String> types = new TreeMap<>();
        for (PackageRelationship rel : wb.getPackagePart().getRelationships()) {
            types.put(rel.getId(), rel.getRelationshipType());
        }
        return types;
    }

    @Test
    void testCloneSheetAfterSetAddress() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/old");
            wb.createSheet().createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                wb2.getSheetAt(0).getHyperlink(0, 0).setAddress("https://example.org/new");

                XSSFSheet cloned = wb2.cloneSheet(0);
                assertEquals("https://example.org/new", cloned.getHyperlink(0, 0).getAddress());
                assertEquals("https://example.org/new", wb2.getSheetAt(0).getHyperlink(0, 0).getAddress());

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    assertEquals("https://example.org/new", wb3.getSheetAt(0).getHyperlink(0, 0).getAddress());
                    assertEquals("https://example.org/new", wb3.getSheetAt(1).getHyperlink(0, 0).getAddress());
                }
            }
        }
    }

    @Test
    void testWriteTwiceKeepsOneHyperlinkRelation() throws IOException, InvalidFormatException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/one");
            XSSFSheet sheet = wb.createSheet();
            sheet.createRow(0).createCell(0).setHyperlink(link);

            try (UnsynchronizedByteArrayOutputStream out = UnsynchronizedByteArrayOutputStream.builder().get()) {
                wb.write(out);
            }
            String relId = sheet.getHyperlinkList().get(0).getCTHyperlink().getId();
            assertEquals(1, hyperlinkTargets(sheet).size());

            // writing again must reuse the relationship instead of adding another one
            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                assertEquals(relId, sheet.getHyperlinkList().get(0).getCTHyperlink().getId());
                assertEquals(1, hyperlinkTargets(sheet).size());
                assertEquals(1, hyperlinkTargets(wb2.getSheetAt(0)).size());
                assertEquals("https://example.com/one", wb2.getSheetAt(0).getHyperlink(0, 0).getAddress());
            }
        }
    }

    /** The digits are the rows whose hyperlink is removed, + adds a hyperlink in row 9 afterwards. */
    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "3", "02", "012", "0123", "0+", "13+", "0123+"})
    void testWriteTwiceAfterRemovingLoadedHyperlinks(String changes) throws IOException {
        try (XSSFWorkbook wb = createWithHyperlinks(4);
             XSSFWorkbook loaded = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
            XSSFSheet sheet = loaded.getSheetAt(0);
            for (int row = 0; row < 4; row++) {
                if (changes.contains(String.valueOf(row))) {
                    sheet.removeHyperlink(row, 0);
                }
            }
            if (changes.contains("+")) {
                addHyperlink(sheet, 9);
            }
            List<String> expected = describeHyperlinks(sheet);

            for (int i = 0; i < 3; i++) {
                assertWritten(expected, loaded);
                assertEquals(expected, describeHyperlinks(sheet), "hyperlinks still usable after writing");
            }

            // the hyperlinks can still be changed
            for (XSSFHyperlink link : sheet.getHyperlinkList()) {
                link.setCellReference("C" + (link.getFirstRow() + 1));
                link.setLabel("changed");
            }
            List<String> changed = describeHyperlinks(sheet);
            assertEquals(expected.size(), changed.stream().filter(s -> s.matches("C.*changed")).count());
            assertWritten(changed, loaded);
        }
    }

    @Test
    void testBeanStaysConnectedAfterRemovingAnotherHyperlinkAndWriting() throws IOException {
        try (XSSFWorkbook wb = createWithHyperlinks(3);
             XSSFWorkbook loaded = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
            XSSFSheet sheet = loaded.getSheetAt(0);
            CTHyperlink bean = sheet.getHyperlink(2, 0).getCTHyperlink();
            sheet.removeHyperlink(0, 0);
            XSSFTestDataSamples.writeOutAndReadBack(loaded).close();

            bean.setDisplay("changed");
            assertEquals("changed", sheet.getHyperlink(2, 0).getLabel());
            assertWritten(describeHyperlinks(sheet), loaded);
        }
    }

    @Test
    void testWriteTwiceAfterMovingLoadedHyperlinkOrCloningSheet() throws IOException {
        try (XSSFWorkbook wb = createWithHyperlinks(4);
             XSSFWorkbook loaded = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
            XSSFSheet sheet = loaded.getSheetAt(0);
            // leaves a copy in the place of the moved hyperlink
            loaded.createSheet().addHyperlink(sheet.getHyperlink(1, 0));
            sheet.removeHyperlink(0, 0);
            List<String> expected = describeHyperlinks(sheet);

            // cloning writes the sheet too
            assertEquals(expected, describeHyperlinks(loaded.cloneSheet(0)));
            for (int i = 0; i < 2; i++) {
                assertEquals(expected, describeHyperlinks(sheet));
                assertWritten(expected, loaded);
            }
        }
    }

    @Test
    void testWriteTwiceAfterRemovingLoadedHyperlinksWithOtherXmlBetweenThem() throws IOException {
        try (XSSFWorkbook wb = createWithHyperlinks(6);
             XSSFWorkbook loaded = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
            XSSFSheet sheet = loaded.getSheetAt(0);
            // a comment and text before each hyperlink and after the last one, as a file can have them
            try (XmlCursor cursor = sheet.getCTWorksheet().getHyperlinks().newCursor()) {
                cursor.toFirstChild();
                do {
                    cursor.insertComment("comment");
                    cursor.insertChars("\n  ");
                } while (cursor.toNextSibling());
                cursor.toParent();
                cursor.toEndToken();
                cursor.insertComment("last");
                cursor.insertChars("\n");
            }
            CTHyperlink kept = sheet.getHyperlink(5, 0).getCTHyperlink();

            for (int row : new int[]{0, 1, 3, 4}) {
                sheet.removeHyperlink(row, 0);
            }
            addHyperlink(sheet, 9);
            List<String> expected = describeHyperlinks(sheet);
            assertEquals(3, expected.size());

            for (int i = 0; i < 3; i++) {
                assertWritten(expected, loaded);
                assertEquals(expected, describeHyperlinks(sheet));
                assertEquals(3, sheet.getCTWorksheet().getHyperlinks().sizeOfHyperlinkArray());
            }
            kept.setDisplay("changed");
            assertEquals("changed", sheet.getHyperlink(5, 0).getLabel());

            for (int row : new int[]{2, 5, 9}) {
                sheet.removeHyperlink(row, 0);
            }
            assertWritten(new ArrayList<>(), loaded);
            assertWritten(new ArrayList<>(), loaded);
        }
    }

    private static XSSFWorkbook createWithHyperlinks(int count) {
        XSSFWorkbook wb = new XSSFWorkbook();
        XSSFSheet sheet = wb.createSheet();
        for (int row = 0; row < count; row++) {
            addHyperlink(sheet, row);
        }
        return wb;
    }

    private static void addHyperlink(XSSFSheet sheet, int row) {
        XSSFHyperlink link = sheet.getWorkbook().getCreationHelper().createHyperlink(HyperlinkType.URL);
        link.setAddress("https://example.com/" + row);
        link.setLabel("label " + row);
        sheet.createRow(row).createCell(0).setHyperlink(link);
    }

    private static List<String> describeHyperlinks(XSSFSheet sheet) {
        List<String> links = new ArrayList<>();
        for (XSSFHyperlink link : sheet.getHyperlinkList()) {
            links.add(link.getCellRef() + " " + link.getAddress() + " " + link.getLabel());
        }
        return links;
    }

    private static void assertWritten(List<String> expected, XSSFWorkbook wb) throws IOException {
        try (XSSFWorkbook readBack = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
            assertEquals(expected, describeHyperlinks(readBack.getSheetAt(0)));
        }
    }

    @Test
    void testSetLocationBeforeSetAddress() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFHyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
            link.setAddress("https://example.com/old");
            link.setLocation("section");
            wb.createSheet().createRow(0).createCell(0).setHyperlink(link);

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                // a location set by the caller survives a new address, on a loaded link as well as
                // on one that was just created
                XSSFHyperlink loaded = wb2.getSheetAt(0).getHyperlink(0, 0);
                loaded.setLocation("Top");
                loaded.setAddress("https://example.org/new");

                XSSFHyperlink created = wb2.getCreationHelper().createHyperlink(HyperlinkType.URL);
                created.setLocation("Top");
                created.setAddress("https://example.org/new");
                wb2.getSheetAt(0).createRow(1).createCell(0).setHyperlink(created);

                try (XSSFWorkbook wb3 = XSSFTestDataSamples.writeOutAndReadBack(wb2)) {
                    XSSFSheet sheet3 = wb3.getSheetAt(0);
                    assertEquals("https://example.org/new#Top", sheet3.getHyperlink(0, 0).getAddress());
                    assertEquals("https://example.org/new#Top", sheet3.getHyperlink(1, 0).getAddress());
                }
            }
        }
    }

    private static List<String> hyperlinkTargets(XSSFSheet sheet) throws InvalidFormatException {
        List<String> targets = new ArrayList<>();
        PackageRelationshipCollection rels = sheet.getPackagePart()
            .getRelationshipsByType(XSSFRelation.SHEET_HYPERLINKS.getRelation());
        for (PackageRelationship rel : rels) {
            targets.add(rel.getTargetURI().toString());
        }
        return targets;
    }

}
