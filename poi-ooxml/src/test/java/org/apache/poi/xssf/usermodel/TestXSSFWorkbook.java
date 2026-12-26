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

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.io.output.NullOutputStream;
import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIDataSamples;
import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.ooxml.POIXMLProperties;
import org.apache.poi.ooxml.TrackingInputStream;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.ContentTypes;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipCollection;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.openxml4j.opc.ZipPackage;
import org.apache.poi.openxml4j.opc.internal.FileHelper;
import org.apache.poi.openxml4j.opc.internal.InvalidZipException;
import org.apache.poi.openxml4j.opc.internal.MemoryPackagePart;
import org.apache.poi.openxml4j.opc.internal.PackagePropertiesPart;
import org.apache.poi.openxml4j.util.ZipInputStreamZipEntrySource;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.formula.ptg.Ref3DPxg;
import org.apache.poi.ss.tests.usermodel.BaseTestXWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellReferenceType;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.RichTextString;
import org.apache.poi.ss.usermodel.Row.MissingCellPolicy;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.AreaReference;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.TempFile;
import org.apache.poi.xddf.usermodel.chart.XDDFBarChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFChartData;
import org.apache.poi.xssf.XSSFITestDataProvider;
import org.apache.poi.xssf.model.SharedStringsTable;
import org.apache.poi.xssf.model.StylesTable;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCalcPr;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTExternalLink;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTExternalReferences;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTExternalSheetData;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTPivotCache;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTSheet;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorkbookPr;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCalcMode;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

import static org.apache.poi.POITestCase.assertContains;
import static org.apache.poi.POITestCase.assertStartsWith;
import static org.apache.poi.hssf.HSSFTestDataSamples.openSampleFileStream;
import static org.apache.poi.xssf.XSSFTestDataSamples.getSampleFile;
import static org.apache.poi.xssf.XSSFTestDataSamples.openSampleWorkbook;
import static org.apache.poi.xssf.XSSFTestDataSamples.writeOut;
import static org.apache.poi.xssf.XSSFTestDataSamples.writeOutAndReadBack;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Isolated // run separately because some tests modify global settings that might affect other tests
public final class TestXSSFWorkbook extends BaseTestXWorkbook {

    public TestXSSFWorkbook() {
        super(XSSFITestDataProvider.instance);
    }

    @BeforeAll
    static void setUp() {
        LocaleUtil.setUserLocale(Locale.US);
    }

    @AfterAll
    static void tearDown() {
        LocaleUtil.setUserLocale(null);
    }

    /**
     * Tests that we can save, and then re-load a new document
     */
    @Test
    void saveLoadNew() throws IOException, InvalidFormatException {
        File file;
        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {

            //check that the default date system is set to 1900
            CTWorkbookPr pr = wb1.getCTWorkbook().getWorkbookPr();
            assertNotNull(pr);
            assertTrue(pr.isSetDate1904());
            assertFalse(pr.getDate1904(), "XSSF must use the 1900 date system");

            Sheet sheet1 = wb1.createSheet("sheet1");
            Sheet sheet2 = wb1.createSheet("sheet2");
            wb1.createSheet("sheet3");

            RichTextString rts = wb1.getCreationHelper().createRichTextString("hello world");

            sheet1.createRow(0).createCell((short) 0).setCellValue(1.2);
            sheet1.createRow(1).createCell((short) 0).setCellValue(rts);
            sheet2.createRow(0);

            assertEquals(0, wb1.getSheetAt(0).getFirstRowNum());
            assertEquals(1, wb1.getSheetAt(0).getLastRowNum());
            assertEquals(0, wb1.getSheetAt(1).getFirstRowNum());
            assertEquals(0, wb1.getSheetAt(1).getLastRowNum());
            assertEquals(-1, wb1.getSheetAt(2).getFirstRowNum());
            assertEquals(-1, wb1.getSheetAt(2).getLastRowNum());

            file = writeOut(wb1, "poi-.xlsx");
        }

        // Check the package contains what we'd expect it to
        try (OPCPackage pkg = OPCPackage.open(file.toString())) {
            PackagePart wbRelPart =
                    pkg.getPart(PackagingURIHelper.createPartName("/xl/_rels/workbook.xml.rels"));
            assertNotNull(wbRelPart);
            assertTrue(wbRelPart.isRelationshipPart());
            assertEquals(ContentTypes.RELATIONSHIPS_PART, wbRelPart.getContentType());

            PackagePart wbPart =
                    pkg.getPart(PackagingURIHelper.createPartName("/xl/workbook.xml"));
            // Links to the three sheets, shared strings and styles
            assertTrue(wbPart.hasRelationships());
            assertEquals(5, wbPart.getRelationships().size());

            // Load back the XSSFWorkbook
            try (XSSFWorkbook wb2 = new XSSFWorkbook(pkg)) {
                assertEquals(3, wb2.getNumberOfSheets());
                assertNotNull(wb2.getSheetAt(0));
                assertNotNull(wb2.getSheetAt(1));
                assertNotNull(wb2.getSheetAt(2));

                assertNotNull(wb2.getSharedStringSource());
                assertNotNull(wb2.getStylesSource());

                assertEquals(0, wb2.getSheetAt(0).getFirstRowNum());
                assertEquals(1, wb2.getSheetAt(0).getLastRowNum());
                assertEquals(0, wb2.getSheetAt(1).getFirstRowNum());
                assertEquals(0, wb2.getSheetAt(1).getLastRowNum());
                assertEquals(-1, wb2.getSheetAt(2).getFirstRowNum());
                assertEquals(-1, wb2.getSheetAt(2).getLastRowNum());

                Sheet sheet1 = wb2.getSheetAt(0);
                assertEquals(1.2, sheet1.getRow(0).getCell(0).getNumericCellValue(), 0.0001);
                assertEquals("hello world", sheet1.getRow(1).getCell(0).getRichStringCellValue().getString());
            }
        }
    }

    @Test
    void existing() throws Exception {
        try (XSSFWorkbook workbook = openSampleWorkbook("Formatting.xlsx");
             OPCPackage pkg = OPCPackage.open(openSampleFileStream("Formatting.xlsx"))) {
            assertNotNull(workbook.getSharedStringSource());
            assertNotNull(workbook.getStylesSource());

            // And check a few low level bits too
            PackagePart wbPart = pkg.getPart(PackagingURIHelper.createPartName("/xl/workbook.xml"));

            // Links to the three sheets, shared, styles and themes
            assertTrue(wbPart.hasRelationships());
            assertEquals(6, wbPart.getRelationships().size());
        }
    }

    @Test
    void existingWithZipEntryTempFiles() throws Exception {
        int defaultThreshold = ZipInputStreamZipEntrySource.getThresholdBytesForTempFiles();
        ZipInputStreamZipEntrySource.setThresholdBytesForTempFiles(100);
        try (XSSFWorkbook workbook = openSampleWorkbook("Formatting.xlsx");
             OPCPackage pkg = OPCPackage.open(openSampleFileStream("Formatting.xlsx"))) {
            assertNotNull(workbook.getSharedStringSource());
            assertNotNull(workbook.getStylesSource());

            // And check a few low level bits too
            PackagePart wbPart = pkg.getPart(PackagingURIHelper.createPartName("/xl/workbook.xml"));

            // Links to the three sheets, shared, styles and themes
            assertTrue(wbPart.hasRelationships());
            assertEquals(6, wbPart.getRelationships().size());
        } finally {
            ZipInputStreamZipEntrySource.setThresholdBytesForTempFiles(defaultThreshold);
        }
    }

    @Test
    void existingWithZipEntryEncryptedTempFiles() throws Exception {
        int defaultThreshold = ZipInputStreamZipEntrySource.getThresholdBytesForTempFiles();
        boolean defaultEncryptFlag = ZipInputStreamZipEntrySource.shouldEncryptTempFiles();
        ZipInputStreamZipEntrySource.setEncryptTempFiles(true);
        ZipInputStreamZipEntrySource.setThresholdBytesForTempFiles(100);
        try (XSSFWorkbook workbook = openSampleWorkbook("Formatting.xlsx");
             OPCPackage pkg = OPCPackage.open(openSampleFileStream("Formatting.xlsx"))) {
            assertNotNull(workbook.getSharedStringSource());
            assertNotNull(workbook.getStylesSource());

            // And check a few low level bits too
            PackagePart wbPart = pkg.getPart(PackagingURIHelper.createPartName("/xl/workbook.xml"));

            // Links to the three sheets, shared, styles and themes
            assertTrue(wbPart.hasRelationships());
            assertEquals(6, wbPart.getRelationships().size());
        } finally {
            ZipInputStreamZipEntrySource.setThresholdBytesForTempFiles(defaultThreshold);
            ZipInputStreamZipEntrySource.setEncryptTempFiles(defaultEncryptFlag);
        }
    }

    @Test
    void getCellStyleAt() throws IOException{
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            short i = 0;
            //get default style
            CellStyle cellStyleAt = workbook.getCellStyleAt(i);
            assertNotNull(cellStyleAt);

            //get custom style
            StylesTable styleSource = workbook.getStylesSource();
            XSSFCellStyle customStyle = new XSSFCellStyle(styleSource);
            XSSFFont font = new XSSFFont();
            font.setFontName("Verdana");
            customStyle.setFont(font);
            int x = styleSource.putStyle(customStyle);
            cellStyleAt = workbook.getCellStyleAt((short) x);
            assertNotNull(cellStyleAt);
        }
    }

    @Test
    void getFontAt() throws IOException{
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            StylesTable styleSource = workbook.getStylesSource();
            short i = 0;
            //get default font
            Font fontAt = workbook.getFontAt(i);
            assertNotNull(fontAt);

            //get customized font
            XSSFFont customFont = new XSSFFont();
            customFont.setItalic(true);
            int x = styleSource.putFont(customFont);
            fontAt = workbook.getFontAt((short) x);
            assertNotNull(fontAt);
        }
    }

    @Test
    void getNumCellStyles() throws IOException{
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            //get default cellStyles
            assertEquals(1, workbook.getNumCellStyles());
        }
    }

    @Test
    void loadSave() throws IOException {
        XSSFWorkbook workbook = openSampleWorkbook("Formatting.xlsx");
        assertEquals(3, workbook.getNumberOfSheets());
        assertEquals("dd/mm/yyyy", workbook.getSheetAt(0).getRow(1).getCell(0).getRichStringCellValue().getString());
        assertNotNull(workbook.getSharedStringSource());
        assertNotNull(workbook.getStylesSource());

        // Write out, and check
        // Load up again, check all still there
        XSSFWorkbook wb2 = writeOutAndReadBack(workbook);
        assertEquals(3, wb2.getNumberOfSheets());
        assertNotNull(wb2.getSheetAt(0));
        assertNotNull(wb2.getSheetAt(1));
        assertNotNull(wb2.getSheetAt(2));

        assertEquals("dd/mm/yyyy", wb2.getSheetAt(0).getRow(1).getCell(0).getRichStringCellValue().getString());
        assertEquals("yyyy/mm/dd", wb2.getSheetAt(0).getRow(2).getCell(0).getRichStringCellValue().getString());
        assertEquals("yyyy-mm-dd", wb2.getSheetAt(0).getRow(3).getCell(0).getRichStringCellValue().getString());
        assertEquals("yy/mm/dd", wb2.getSheetAt(0).getRow(4).getCell(0).getRichStringCellValue().getString());
        assertNotNull(wb2.getSharedStringSource());
        assertNotNull(wb2.getStylesSource());

        workbook.close();
        wb2.close();
    }

    @Test
    void styles() throws IOException {
        try (XSSFWorkbook wb1 = openSampleWorkbook("Formatting.xlsx")) {
            StylesTable ss = wb1.getStylesSource();
            assertNotNull(ss);
            StylesTable st = ss;

            // Has 8 number formats
            assertEquals(8, st.getNumDataFormats());
            // Has 2 fonts
            assertEquals(2, st.getFonts().size());
            // Has 2 fills
            assertEquals(2, st.getFills().size());
            // Has 1 border
            assertEquals(1, st.getBorders().size());

            // Add two more styles
            assertEquals(StylesTable.FIRST_CUSTOM_STYLE_ID + 8,
                    st.putNumberFormat("testFORMAT"));
            assertEquals(StylesTable.FIRST_CUSTOM_STYLE_ID + 8,
                    st.putNumberFormat("testFORMAT"));
            assertEquals(StylesTable.FIRST_CUSTOM_STYLE_ID + 9,
                    st.putNumberFormat("testFORMAT2"));
            assertEquals(10, st.getNumDataFormats());


            // Save, load back in again, and check
            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb1)) {
                ss = wb2.getStylesSource();
                assertNotNull(ss);

                assertEquals(10, st.getNumDataFormats());
                assertEquals(2, st.getFonts().size());
                assertEquals(2, st.getFills().size());
                assertEquals(1, st.getBorders().size());
            }
        }
    }

    @Test
    void incrementSheetId() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            int sheetId = (int) wb.createSheet().sheet.getSheetId();
            assertEquals(1, sheetId);
            sheetId = (int) wb.createSheet().sheet.getSheetId();
            assertEquals(2, sheetId);

            //test file with gaps in the sheetId sequence
            try (XSSFWorkbook wbBack = openSampleWorkbook("47089.xlsm")) {
                int lastSheetId = (int) wbBack.getSheetAt(wbBack.getNumberOfSheets() - 1).sheet.getSheetId();
                sheetId = (int) wbBack.createSheet().sheet.getSheetId();
                assertEquals(lastSheetId + 1, sheetId);
            }
        }
    }

    /**
     *  Test setting of core properties such as Title and Author
     */
    @Test
    void workbookProperties() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            POIXMLProperties props = workbook.getProperties();
            assertNotNull(props);
            //the Application property must be set for new workbooks, see Bugzilla #47559
            assertEquals("Apache POI", props.getExtendedProperties().getUnderlyingProperties().getApplication());

            PackagePropertiesPart opcProps = props.getCoreProperties().getUnderlyingProperties();
            assertNotNull(opcProps);

            opcProps.setTitleProperty("Testing Bugzilla #47460");
            assertEquals("Apache POI", opcProps.getCreatorProperty().orElse(""));
            opcProps.setCreatorProperty("poi-dev@poi.apache.org");

            try (XSSFWorkbook wbBack = writeOutAndReadBack(workbook)) {
                assertEquals("Apache POI", wbBack.getProperties().getExtendedProperties().getUnderlyingProperties().getApplication());
                opcProps = wbBack.getProperties().getCoreProperties().getUnderlyingProperties();
                assertEquals("Testing Bugzilla #47460", opcProps.getTitleProperty().orElse(""));
                assertEquals("poi-dev@poi.apache.org", opcProps.getCreatorProperty().orElse(""));
            }
        }
    }

    /**
     * Verify that the attached test data was not modified. If this test method
     * fails, the test data is not working properly.
     */
    @Test
    void bug47668() throws Exception {
        try (XSSFWorkbook workbook = openSampleWorkbook("47668.xlsx")) {
            List<XSSFPictureData> allPictures = workbook.getAllPictures();
            assertEquals(1, allPictures.size());

            PackagePartName imagePartName = PackagingURIHelper
                    .createPartName("/xl/media/image1.jpeg");
            PackagePart imagePart = workbook.getPackage().getPart(imagePartName);
            assertNotNull(imagePart);

            for (XSSFPictureData pictureData : allPictures) {
                PackagePart picturePart = pictureData.getPackagePart();
                assertSame(imagePart, picturePart);
            }

            XSSFSheet sheet0 = workbook.getSheetAt(0);
            XSSFDrawing drawing0 = sheet0.createDrawingPatriarch();
            XSSFPictureData pictureData0 = (XSSFPictureData) drawing0.getRelations().get(0);
            byte[] data0 = pictureData0.getData();
            CRC32 crc0 = new CRC32();
            crc0.update(data0);

            XSSFSheet sheet1 = workbook.getSheetAt(1);
            XSSFDrawing drawing1 = sheet1.createDrawingPatriarch();
            XSSFPictureData pictureData1 = (XSSFPictureData) drawing1.getRelations().get(0);
            byte[] data1 = pictureData1.getData();
            CRC32 crc1 = new CRC32();
            crc1.update(data1);

            assertEquals(crc0.getValue(), crc1.getValue());
        }
    }

    /**
     * When deleting a sheet make sure that we adjust sheet indices of named ranges
     */
    @SuppressWarnings("deprecation")
    @Test
    void bug47737() throws IOException {
        try (XSSFWorkbook wb = openSampleWorkbook("47737.xlsx")) {
            assertEquals(2, wb.getNumberOfNames());
            assertNotNull(wb.getCalculationChain());

            XSSFName nm0 = wb.getNameAt(0);
            assertTrue(nm0.getCTName().isSetLocalSheetId());
            assertEquals(0, nm0.getCTName().getLocalSheetId());

            XSSFName nm1 = wb.getNameAt(1);
            assertTrue(nm1.getCTName().isSetLocalSheetId());
            assertEquals(1, nm1.getCTName().getLocalSheetId());

            wb.removeSheetAt(0);
            assertEquals(1, wb.getNumberOfNames());
            XSSFName nm2 = wb.getNameAt(0);
            assertTrue(nm2.getCTName().isSetLocalSheetId());
            assertEquals(0, nm2.getCTName().getLocalSheetId());
            //calculation chain is removed as well
            assertNull(wb.getCalculationChain());
        }
    }

    /**
     * Problems with XSSFWorkbook.removeSheetAt when workbook contains charts
     */
    @Test
    void bug47813() throws IOException {
        try (XSSFWorkbook wb1 = openSampleWorkbook("47813.xlsx")) {
            assertEquals(3, wb1.getNumberOfSheets());
            assertNotNull(wb1.getCalculationChain());

            assertEquals("Numbers", wb1.getSheetName(0));
            //the second sheet is of type 'chartsheet'
            assertEquals("Chart", wb1.getSheetName(1));
            assertInstanceOf(XSSFChartSheet.class, wb1.getSheetAt(1));
            assertEquals("SomeJunk", wb1.getSheetName(2));

            wb1.removeSheetAt(2);
            assertEquals(2, wb1.getNumberOfSheets());
            assertNull(wb1.getCalculationChain());

            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb1)) {
                assertEquals(2, wb2.getNumberOfSheets());
                assertNull(wb2.getCalculationChain());

                assertEquals("Numbers", wb2.getSheetName(0));
                assertEquals("Chart", wb2.getSheetName(1));
            }
        }
    }

    /**
     * Problems with the count of the number of styles
     *  coming out wrong
     */
    @Test
    void bug49702() throws IOException {
        // First try with a new file
        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {

            // Should have one style
            assertEquals(1, wb1.getNumCellStyles());
            wb1.getCellStyleAt((short) 0);
            assertNull(wb1.getCellStyleAt((short) 1), "Shouldn't be able to get style at 0 that doesn't exist");

            // Add another one
            CellStyle cs = wb1.createCellStyle();
            cs.setDataFormat((short) 11);

            // Re-check
            assertEquals(2, wb1.getNumCellStyles());
            wb1.getCellStyleAt((short) 0);
            wb1.getCellStyleAt((short) 1);
            assertNull(wb1.getCellStyleAt((short) 2), "Shouldn't be able to get style at 2 that doesn't exist");

            // Save and reload
            try (XSSFWorkbook nwb = writeOutAndReadBack(wb1)) {
                assertEquals(2, nwb.getNumCellStyles());
                nwb.getCellStyleAt((short) 0);
                nwb.getCellStyleAt((short) 1);
                assertNull(nwb.getCellStyleAt((short) 2), "Shouldn't be able to get style at 2 that doesn't exist");

                // Now with an existing file
                try (XSSFWorkbook wb2 = openSampleWorkbook("sample.xlsx")) {
                    assertEquals(3, wb2.getNumCellStyles());
                    wb2.getCellStyleAt((short) 0);
                    wb2.getCellStyleAt((short) 1);
                    wb2.getCellStyleAt((short) 2);
                    assertNull(wb2.getCellStyleAt((short) 3), "Shouldn't be able to get style at 3 that doesn't exist");
                }
            }
        }
    }

    @Test
    void recalcId() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            assertFalse(wb.getForceFormulaRecalculation());
            CTWorkbook ctWorkbook = wb.getCTWorkbook();
            assertFalse(ctWorkbook.isSetCalcPr());

            wb.setForceFormulaRecalculation(true);

            CTCalcPr calcPr = ctWorkbook.getCalcPr();
            assertNotNull(calcPr);
            assertEquals(0, (int) calcPr.getCalcId());

            calcPr.setCalcId(100);
            assertTrue(wb.getForceFormulaRecalculation());

            wb.setForceFormulaRecalculation(false);
            assertFalse(wb.getForceFormulaRecalculation());

            // calcMode="manual" is unset when forceFormulaRecalculation=true
            calcPr.setCalcMode(STCalcMode.MANUAL);
            wb.setForceFormulaRecalculation(true);
            assertSame(STCalcMode.AUTO, calcPr.getCalcMode());
            assertTrue(wb.getForceFormulaRecalculation());

            wb.setForceFormulaRecalculation(false);
            assertFalse(wb.getForceFormulaRecalculation());

            wb.setForceFormulaRecalculation(true);
            assertTrue(wb.getForceFormulaRecalculation());
        }
    }

    @Test
    void columnWidthPOI52233() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet();
            XSSFRow row = sheet.createRow(0);
            XSSFCell cell = row.createCell(0);
            cell.setCellValue("hello world");

            sheet = workbook.createSheet();
            sheet.setColumnWidth(4, 5000);
            sheet.setColumnWidth(5, 5000);

            sheet.groupColumn((short) 4, (short) 5);

            accessWorkbook(workbook);
            workbook.write(NullOutputStream.INSTANCE);
            accessWorkbook(workbook);
        }
    }

    private void accessWorkbook(XSSFWorkbook workbook) {
        workbook.getSheetAt(1).setColumnGroupCollapsed(4, true);
        workbook.getSheetAt(1).setColumnGroupCollapsed(4, false);

        assertEquals("hello world", workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
        assertEquals(2048, workbook.getSheetAt(0).getColumnWidth(0)); // <-works
    }

    @Test
    void bug48495() throws IOException {
        try (Workbook wb = openSampleWorkbook("48495.xlsx")) {
            assertSheetOrder(wb, "Sheet1");

            Sheet sheet = wb.getSheetAt(0);
            sheet.shiftRows(2, sheet.getLastRowNum(), 1, true, false);
            Row newRow = sheet.getRow(2);
            if (newRow == null) {
                newRow = sheet.createRow(2);
            }
            newRow.createCell(0).setCellValue(" Another Header");
            wb.cloneSheet(0);

            assertSheetOrder(wb, "Sheet1", "Sheet1 (2)");

            try (Workbook read = writeOutAndReadBack(wb)) {
                assertNotNull(read);
                assertSheetOrder(read, "Sheet1", "Sheet1 (2)");
            }
        }
    }

    @Test
    void bug47090a() throws IOException {
        try (Workbook workbook = openSampleWorkbook("47090.xlsx")) {
            assertSheetOrder(workbook, "Sheet1", "Sheet2");
            workbook.removeSheetAt(0);
            assertSheetOrder(workbook, "Sheet2");
            workbook.createSheet();
            assertSheetOrder(workbook, "Sheet2", "Sheet1");
            try (Workbook read = writeOutAndReadBack(workbook)) {
                assertSheetOrder(read, "Sheet2", "Sheet1");
            }
        }
    }

    @Test
    void bug47090b() throws IOException {
        try (Workbook workbook = openSampleWorkbook("47090.xlsx")) {
            assertSheetOrder(workbook, "Sheet1", "Sheet2");
            workbook.removeSheetAt(1);
            assertSheetOrder(workbook, "Sheet1");
            workbook.createSheet();
            assertSheetOrder(workbook, "Sheet1", "Sheet0");        // Sheet0 because it uses "Sheet" + sheets.size() as starting point!
            try (Workbook read = writeOutAndReadBack(workbook)) {
                assertSheetOrder(read, "Sheet1", "Sheet0");
            }
        }
    }

    @Test
    void bug47090c() throws IOException {
        try (Workbook workbook = openSampleWorkbook("47090.xlsx")) {
            assertSheetOrder(workbook, "Sheet1", "Sheet2");
            workbook.removeSheetAt(0);
            assertSheetOrder(workbook, "Sheet2");
            workbook.cloneSheet(0);
            assertSheetOrder(workbook, "Sheet2", "Sheet2 (2)");
            try (Workbook read = writeOutAndReadBack(workbook)) {
                assertSheetOrder(read, "Sheet2", "Sheet2 (2)");
            }
        }
    }

    @Test
    void bug47090d() throws IOException {
        try (Workbook workbook = openSampleWorkbook("47090.xlsx")) {
            assertSheetOrder(workbook, "Sheet1", "Sheet2");
            workbook.createSheet();
            assertSheetOrder(workbook, "Sheet1", "Sheet2", "Sheet0");
            workbook.removeSheetAt(0);
            assertSheetOrder(workbook, "Sheet2", "Sheet0");
            workbook.createSheet();
            assertSheetOrder(workbook, "Sheet2", "Sheet0", "Sheet1");
            try (Workbook read = writeOutAndReadBack(workbook)) {
                assertSheetOrder(read, "Sheet2", "Sheet0", "Sheet1");
            }
        }
    }

    @Test
    void bug51158() throws IOException {
        // create a workbook
        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {
            XSSFSheet sheet = wb1.createSheet("Test Sheet");
            XSSFRow row = sheet.createRow(2);
            XSSFCell cell = row.createCell(3);
            cell.setCellValue("test1");

            //XSSFCreationHelper helper = workbook.getCreationHelper();
            //cell.setHyperlink(helper.createHyperlink(0));

            XSSFComment comment = sheet.createDrawingPatriarch().createCellComment(new XSSFClientAnchor());
            assertNotNull(comment);
            comment.setString("some comment");

//        CellStyle cs = workbook.createCellStyle();
//        cs.setShrinkToFit(false);
//        row.createCell(0).setCellStyle(cs);

            // write the first excel file
            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb1)) {
                assertNotNull(wb2);
                sheet = wb2.getSheetAt(0);
                row = sheet.getRow(2);
                assertEquals("test1", row.getCell(3).getStringCellValue());
                assertNull(row.getCell(4));

                // add a new cell to the sheet
                cell = row.createCell(4);
                cell.setCellValue("test2");

                // write the second excel file
                try (XSSFWorkbook wb3 = writeOutAndReadBack(wb2)) {
                    assertNotNull(wb3);
                    sheet = wb3.getSheetAt(0);
                    row = sheet.getRow(2);

                    assertEquals("test1", row.getCell(3).getStringCellValue());
                    assertEquals("test2", row.getCell(4).getStringCellValue());
                }
            }
        }
    }

    @Test
    void bug51158a() throws IOException {
        // create a workbook
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            workbook.createSheet("Test Sheet");

            XSSFSheet sheetBack = workbook.getSheetAt(0);

            // committing twice did add the XML twice without clearing the part in between
            sheetBack.commit();

            // ensure that a memory based package part does not have lingering data from previous commit() calls
            if (sheetBack.getPackagePart() instanceof MemoryPackagePart) {
                sheetBack.getPackagePart().clear();
            }

            sheetBack.commit();

            String str = new String(IOUtils.toByteArray(sheetBack.getPackagePart().getInputStream()), StandardCharsets.UTF_8);

            assertEquals(1, countMatches(str, "<worksheet"));
        }
    }

    @Test
    void bug60509() throws Exception {
        try (XSSFWorkbook wb = openSampleWorkbook("60509.xlsx")) {
            assertSheetOrder(wb, "Sheet1", "Sheet2", "Sheet3");
            int sheetIndex = wb.getSheetIndex("Sheet1");
            wb.setSheetName(sheetIndex, "Sheet1-Renamed");
            try (Workbook read = writeOutAndReadBack(wb)) {
                assertNotNull(read);
                assertSheetOrder(read, "Sheet1-Renamed", "Sheet2", "Sheet3");
                XSSFSheet sheet = (XSSFSheet) read.getSheet("Sheet1-Renamed");
                XDDFChartData.Series series = sheet.getDrawingPatriarch().getCharts().get(0).getChartSeries().get(0).getSeries(0);
                assertInstanceOf(XDDFBarChartData.Series.class, series, "should be a bar chart data series");
                String formula = series.getCategoryData().getFormula();
                assertStartsWith("should contain new sheet name", formula, "'Sheet1-Renamed'!");
            }
        }
    }

    @Test
    void bug66365() throws Exception {
        try (XSSFWorkbook wb = openSampleWorkbook("66365.xlsx")) {
            XSSFSheet sheet1 = wb.getSheetAt(0);
            assertEquals(sheet1.getRow(0).getCell(0).getStringCellValue(),
                  sheet1.getRow(0).getCell(1).getStringCellValue());
            assertEquals(sheet1.getRow(1).getCell(0).getStringCellValue(),
                  sheet1.getRow(1).getCell(1).getStringCellValue());
        }
    }

    private static final int INDEX_NOT_FOUND = -1;

    private static boolean isEmpty(CharSequence cs) {
        return cs == null || cs.length() == 0;
    }

    private static int countMatches(CharSequence str, CharSequence sub) {
        if (isEmpty(str) || isEmpty(sub)) {
            return 0;
        }
        int count = 0;
        int idx = 0;
        while ((idx = indexOf(str, sub, idx)) != INDEX_NOT_FOUND) {
            count++;
            idx += sub.length();
        }
        return count;
    }

    private static int indexOf(CharSequence cs, CharSequence searchChar, int start) {
        return cs.toString().indexOf(searchChar.toString(), start);
    }

    @Test
    void testAddPivotCache() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CTWorkbook ctWb = wb.getCTWorkbook();
            CTPivotCache pivotCache = wb.addPivotCache("0");
            //Ensures that pivotCaches is initiated
            assertTrue(ctWb.isSetPivotCaches());
            assertSame(pivotCache, ctWb.getPivotCaches().getPivotCacheArray(0));
            assertEquals("0", pivotCache.getId());
        }
    }

    private void setPivotData(XSSFWorkbook wb){
        XSSFSheet sheet = wb.createSheet();

        Row row1 = sheet.createRow(0);
        // Create a cell and put a value in it.
        Cell cell = row1.createCell(0);
        cell.setCellValue("Names");
        Cell cell2 = row1.createCell(1);
        cell2.setCellValue("#");
        Cell cell7 = row1.createCell(2);
        cell7.setCellValue("Data");

        Row row2 = sheet.createRow(1);
        Cell cell3 = row2.createCell(0);
        cell3.setCellValue("Jan");
        Cell cell4 = row2.createCell(1);
        cell4.setCellValue(10);
        Cell cell8 = row2.createCell(2);
        cell8.setCellValue("Apa");

        Row row3 = sheet.createRow(2);
        Cell cell5 = row3.createCell(0);
        cell5.setCellValue("Ben");
        Cell cell6 = row3.createCell(1);
        cell6.setCellValue(9);
        Cell cell9 = row3.createCell(2);
        cell9.setCellValue("Bepa");

        AreaReference source = wb.getCreationHelper().createAreaReference("A1:B2");
        sheet.createPivotTable(source, new CellReference("H5"));
    }

    @Test
    void testLoadWorkbookWithPivotTable() throws Exception {
        File file = TempFile.createTempFile("ooxml-pivottable", ".xlsx");

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            setPivotData(wb);

            FileOutputStream fileOut = new FileOutputStream(file);
            wb.write(fileOut);
            fileOut.close();
        }

        try (XSSFWorkbook wb2 = (XSSFWorkbook) WorkbookFactory.create(file)) {
            assertEquals(1, wb2.getPivotTables().size());
        }

        assertTrue(file.delete());
    }

    @Test
    void testAddPivotTableToWorkbookWithLoadedPivotTable() throws Exception {
        File file = TempFile.createTempFile("ooxml-pivottable", ".xlsx");

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            setPivotData(wb);

            try (FileOutputStream fileOut = new FileOutputStream(file)) {
                wb.write(fileOut);
            }
        }

        try (XSSFWorkbook wb2 = (XSSFWorkbook) WorkbookFactory.create(file)) {
            setPivotData(wb2);
            assertEquals(2, wb2.getPivotTables().size());
        }

        assertTrue(file.delete());
    }

    @Test
    void testSetFirstVisibleTab_57373() throws IOException {

        try (Workbook wb = new XSSFWorkbook()) {
            /*Sheet sheet1 =*/
            wb.createSheet();
            Sheet sheet2 = wb.createSheet();
            int idx2 = wb.getSheetIndex(sheet2);
            Sheet sheet3 = wb.createSheet();
            int idx3 = wb.getSheetIndex(sheet3);

            // add many sheets so "first visible" is relevant
            for (int i = 0; i < 30; i++) {
                wb.createSheet();
            }

            wb.setFirstVisibleTab(idx2);
            wb.setActiveSheet(idx3);

            //wb.write(new FileOutputStream(new File("C:\\temp\\test.xlsx")));

            assertEquals(idx2, wb.getFirstVisibleTab());
            assertEquals(idx3, wb.getActiveSheetIndex());

            try (Workbook wbBack = writeOutAndReadBack(wb)) {
                sheet2 = wbBack.getSheetAt(idx2);
                assertNotNull(sheet2);
                sheet3 = wbBack.getSheetAt(idx3);
                assertNotNull(sheet3);
                assertEquals(idx2, wb.getFirstVisibleTab());
                assertEquals(idx3, wb.getActiveSheetIndex());
            }
        }
    }

    /**
     * Tests that we can save a workbook with macros and reload it.
     */
    @Test
    void testSetVBAProject() throws Exception {
        File file;
        final byte[] allBytes = new byte[256];
        for (int i = 0; i < 256; i++) {
            allBytes[i] = (byte) (i - 128);
        }

        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {
            wb1.createSheet();
            wb1.setVBAProject(new ByteArrayInputStream(allBytes));
            file = writeOut(wb1, "ooi-.xlsm");
        }

        // Check the package contains what we'd expect it to
        try (OPCPackage pkg = OPCPackage.open(file.toString())) {
            PackagePart wbPart = pkg.getPart(PackagingURIHelper.createPartName("/xl/workbook.xml"));
            assertTrue(wbPart.hasRelationships());
            final PackageRelationshipCollection relationships = wbPart.getRelationships().getRelationships(XSSFRelation.VBA_MACROS.getRelation());
            assertEquals(1, relationships.size());
            PackageRelationship relationship = relationships.getRelationship(0);
            assertNotNull(relationship);
            assertEquals(XSSFRelation.VBA_MACROS.getDefaultFileName(), relationship.getTargetURI().toString());
            PackagePart vbaPart = pkg.getPart(PackagingURIHelper.createPartName(XSSFRelation.VBA_MACROS.getDefaultFileName()));
            assertNotNull(vbaPart);
            assertFalse(vbaPart.isRelationshipPart());
            assertEquals(XSSFRelation.VBA_MACROS.getContentType(), vbaPart.getContentType());
            final byte[] fromFile = IOUtils.toByteArray(vbaPart.getInputStream());
            assertArrayEquals(allBytes, fromFile);

            // Load back the XSSFWorkbook just to check nothing explodes
            try (XSSFWorkbook wb2 = new XSSFWorkbook(pkg)) {
                assertEquals(1, wb2.getNumberOfSheets());
                assertEquals(XSSFWorkbookType.XLSM, wb2.getWorkbookType());
            }
        }
    }

    @Test
    void testBug54399() throws IOException {
        try (XSSFWorkbook workbook = openSampleWorkbook("54399.xlsx")) {

            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                String name = "SheetRenamed" + (i + 1);
                workbook.setSheetName(i, name);
                assertEquals(name, workbook.getSheetName(i));
            }

        }
    }

    /**
     *  {@code Iterator<XSSFSheet> XSSFWorkbook.iterator} was committed in r700472 on 2008-09-30
     *  and has been replaced with {@code Iterator<Sheet> XSSFWorkbook.iterator}
     *
     *  In order to make code for looping over sheets in workbooks standard, regardless
     *  of the type of workbook (HSSFWorkbook, XSSFWorkbook, SXSSFWorkbook), the previously
     *  available {@code Iterator<XSSFSheet> iterator} and {@code Iterator<XSSFSheet> sheetIterator}
     *  have been replaced with {@code Iterator<Sheet>} {@link Sheet#iterator} and
     *  {@code Iterator<Sheet>} {@link Workbook#sheetIterator}. This makes iterating over sheets in a workbook
     *  similar to iterating over rows in a sheet and cells in a row.
     *
     *  Note: this breaks backwards compatibility! Existing codebases will need to
     *  upgrade their code with either of the following options presented in this test case.
     *
     */
    @SuppressWarnings("unchecked")
    @Test
    void bug58245_XSSFSheetIterator() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            wb.createSheet();

            // =====================================================================
            // Case 1: Existing code uses XSSFSheet for-each loop
            // =====================================================================

            // Option A:
            for (XSSFSheet sh : (Iterable<XSSFSheet>) (Iterable<? extends Sheet>) wb) {
                sh.createRow(0);
            }

            // Option B (preferred for new code):
            for (Sheet sh : wb) {
                sh.createRow(1);
            }

            // =====================================================================
            // Case 2: Existing code creates an iterator variable
            // =====================================================================

            // Option A:
            {
                Iterator<XSSFSheet> it = (Iterator<XSSFSheet>) (Iterator<? extends Sheet>) wb.iterator();
                XSSFSheet sh = it.next();
                sh.createRow(2);
            }

            // Option B (preferred for new code):
            {
                Iterator<Sheet> it = wb.iterator();
                Sheet sh = it.next();
                sh.createRow(3);
            }

            assertEquals(4, wb.getSheetAt(0).getPhysicalNumberOfRows());


        }
    }

    @Test
    void testBug56957CloseWorkbook() throws Exception {
        File file = TempFile.createTempFile("TestBug56957_", ".xlsx");
        final Date dateExp = LocaleUtil.getLocaleCalendar(2014, 10, 9).getTime();

        try {
            // as the file is written to, we make a copy before actually working on it
            FileHelper.copyFile(HSSFTestDataSamples.getSampleFile("56957.xlsx"), file);

            assertTrue(file.exists());

            // read-only mode works!
            try (Workbook workbook = XSSFWorkbookFactory.createWorkbook(OPCPackage.open(file, PackageAccess.READ))) {
                Date dateAct = workbook.getSheetAt(0).getRow(0).getCell(0, MissingCellPolicy.CREATE_NULL_AS_BLANK).getDateCellValue();
                assertEquals(dateExp, dateAct);
            }

            try (Workbook workbook = XSSFWorkbookFactory.createWorkbook(OPCPackage.open(file, PackageAccess.READ))) {
                Date dateAct = workbook.getSheetAt(0).getRow(0).getCell(0, MissingCellPolicy.CREATE_NULL_AS_BLANK).getDateCellValue();
                assertEquals(dateExp, dateAct);
            }

            // now check read/write mode
            try (Workbook workbook = XSSFWorkbookFactory.createWorkbook(OPCPackage.open(file, PackageAccess.READ_WRITE))) {
                Date dateAct = workbook.getSheetAt(0).getRow(0).getCell(0, MissingCellPolicy.CREATE_NULL_AS_BLANK).getDateCellValue();
                assertEquals(dateExp, dateAct);
            }

            try (Workbook workbook = XSSFWorkbookFactory.createWorkbook(OPCPackage.open(file, PackageAccess.READ_WRITE))) {
                Date dateAct = workbook.getSheetAt(0).getRow(0).getCell(0, MissingCellPolicy.CREATE_NULL_AS_BLANK).getDateCellValue();
                assertEquals(dateExp, dateAct);
            }
        } finally {
            assertTrue(file.exists());
            assertTrue(file.delete());
        }
    }

    @Test
    void closeDoesNotModifyWorkbook() throws IOException {
        final String filename = "SampleSS.xlsx";
        final File file = POIDataSamples.getSpreadSheetInstance().getFile(filename);
        Workbook wb;

        // Some tests commented out because close() modifies the file
        // See bug 58779

        // String
        //wb = new XSSFWorkbook(file.getPath());
        //assertCloseDoesNotModifyFile(filename, wb);

        // File
        //wb = new XSSFWorkbook(file);
        //assertCloseDoesNotModifyFile(filename, wb);

        // InputStream
        try (FileInputStream is = new FileInputStream(file)) {
            wb = new XSSFWorkbook(is);
            assertCloseDoesNotModifyFile(filename, wb);
        }

        // OPCPackage
        //wb = new XSSFWorkbook(OPCPackage.open(file));
        //assertCloseDoesNotModifyFile(filename, wb);
    }

    @Test
    void testCloseBeforeWrite() throws IOException {
        try (Workbook wb = new XSSFWorkbook()) {
            wb.createSheet("somesheet");

            // test what happens if we close the Workbook before we write it out
            wb.close();

            assertThrows(IOException.class, () -> {
                try {
                    writeOutAndReadBack(wb);
                } catch (RuntimeException e) {
                    throw e.getCause();
                }
            });
        }
    }

    /**
     * See bug #57840 test data tables
     */
    @Test
    void getTable() throws IOException {
        XSSFWorkbook wb = openSampleWorkbook("WithTable.xlsx");
        XSSFTable table1 = wb.getTable("Tabella1");
        assertNotNull(table1, "Tabella1 was not found in workbook");
        assertEquals("Tabella1", table1.getName(), "Table name");
        assertEquals("Foglio1", table1.getSheetName(), "Sheet name");

        // Table lookup should be case-insensitive
        assertSame(table1, wb.getTable("TABELLA1"), "Case insensitive table name lookup");

        // If workbook does not contain any data tables matching the provided name, getTable should return null
        assertNull(wb.getTable(null), "Null table name should not throw NPE");
        assertNull(wb.getTable("Foglio1"), "Should not be able to find non-existent table");

        // If a table is added after getTable is called it should still be reachable by XSSFWorkbook.getTable
        // This test makes sure that if any caching is done that getTable never uses a stale cache
        XSSFTable table2 = wb.getSheet("Foglio2").createTable(null);
        table2.setName("Table2");
        assertSame(table2, wb.getTable("Table2"), "Did not find Table2");

        // If table name is modified after getTable is called, the table can only be found by its new name
        // This test makes sure that if any caching is done that getTable never uses a stale cache
        table1.setName("Table1");
        assertSame(table1, wb.getTable("TABLE1"), "Did not find Tabella1 renamed to Table1");

        wb.close();
    }

    @SuppressWarnings("deprecation")
    @Test
    void testRemoveSheet() throws IOException {
        // Test removing a sheet maintains the named ranges correctly
        XSSFWorkbook wb = new XSSFWorkbook();
        wb.createSheet("Sheet1");
        wb.createSheet("Sheet2");

        XSSFName sheet1Name = wb.createName();
        sheet1Name.setNameName("name1");
        sheet1Name.setSheetIndex(0);
        sheet1Name.setRefersToFormula("Sheet1!$A$1");

        XSSFName sheet2Name = wb.createName();
        sheet2Name.setNameName("name1");
        sheet2Name.setSheetIndex(1);
        sheet2Name.setRefersToFormula("Sheet2!$A$1");

        assertTrue(wb.getAllNames().contains(sheet1Name));
        assertTrue(wb.getAllNames().contains(sheet2Name));

        assertEquals(2, wb.getNames("name1").size());
        assertEquals(sheet1Name, wb.getNames("name1").get(0));
        assertEquals(sheet2Name, wb.getNames("name1").get(1));

        // Remove sheet1, we should only have sheet2Name now
        wb.removeSheetAt(0);

        assertFalse(wb.getAllNames().contains(sheet1Name));
        assertTrue(wb.getAllNames().contains(sheet2Name));
        assertEquals(1, wb.getNames("name1").size());
        assertEquals(sheet2Name, wb.getNames("name1").get(0));

        // Check by index as well for sanity
        assertEquals(1, wb.getNumberOfNames());
        assertEquals(0, wb.getNameIndex("name1"));
        assertEquals(sheet2Name, wb.getNameAt(0));

        wb.close();
    }

    @Test
    void testRemoveUnusedSharedStrings() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet removed = wb.createSheet("Removed");
            removed.createRow(0).createCell(0).setCellValue("only on removed");
            removed.getRow(0).createCell(1).setCellValue("on both");

            XSSFSheet kept = wb.createSheet("Kept");
            XSSFRow row = kept.createRow(0);
            row.createCell(0).setCellValue("on both");
            XSSFRichTextString rich = new XSSFRichTextString("rich text");
            XSSFFont font = wb.createFont();
            font.setBold(true);
            rich.applyFont(0, 4, font);
            row.createCell(1).setCellValue(rich);
            row.createCell(2).setCellValue("on both");

            // changing a cell leaves its old string unused too
            XSSFCell changed = row.createCell(3);
            changed.setCellValue("old value");
            changed.setCellValue("new value");

            wb.removeSheetAt(0);
            assertEquals(2, wb.removeUnusedSharedStrings());

            SharedStringsTable sst = wb.getSharedStringSource();
            assertEquals(3, sst.getUniqueCount());
            assertEquals(4, sst.getCount());
            List<String> texts = sst.getSharedStringItems().stream().map(RichTextString::getString).toList();
            assertEquals(List.of("on both", "rich text", "new value"), texts);

            // a string added afterwards reuses the renumbered entry
            XSSFCell added = row.createCell(4);
            added.setCellValue("new value");
            assertEquals("2", added.getCTCell().getV());
            assertEquals(0, wb.removeUnusedSharedStrings());

            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                SharedStringsTable sst2 = wb2.getSharedStringSource();
                assertEquals(3, sst2.getUniqueCount());
                List<String> texts2 = sst2.getSharedStringItems().stream().map(RichTextString::getString).toList();
                assertThat(texts2, not(hasItem("only on removed")));
                assertThat(texts2, not(hasItem("old value")));

                XSSFRow row2 = wb2.getSheet("Kept").getRow(0);
                assertEquals("on both", row2.getCell(0).getStringCellValue());
                XSSFRichTextString rich2 = row2.getCell(1).getRichStringCellValue();
                assertEquals("rich text", rich2.getString());
                assertTrue(rich2.getFontAtIndex(0).getBold(), "formatting runs should be kept");
                assertEquals("on both", row2.getCell(2).getStringCellValue());
                assertEquals("new value", row2.getCell(3).getStringCellValue());
            }
        }
    }

    @Test
    void testRemoveUnusedSharedStringsKeepsCellValues() throws IOException {
        for (String file : new String[]{"sample.xlsx", "WithVariousData.xlsx", "Formatting.xlsx"}) {
            try (XSSFWorkbook wb = openSampleWorkbook(file)) {
                wb.removeSheetAt(0);
                List<String> expected = stringCellValues(wb);
                int before = wb.getSharedStringSource().getSharedStringItems().size();

                int removed = wb.removeUnusedSharedStrings();
                assertTrue(removed > 0, file + " should have strings only used by its first sheet");
                assertEquals(before - removed, wb.getSharedStringSource().getSharedStringItems().size(), file);
                assertEquals(expected, stringCellValues(wb), file);
                try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                    assertEquals(expected, stringCellValues(wb2), file);
                }
            }
        }
    }

    private static List<String> stringCellValues(XSSFWorkbook wb) {
        List<String> values = new ArrayList<>();
        for (Sheet sheet : wb) {
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        values.add(cell.getAddress() + "=" + ((XSSFCell) cell).getRichStringCellValue().getCTRst());
                    }
                }
            }
        }
        return values;
    }

    @Test
    void testRemoveUnusedSharedStringsRefusesRevisionLogs() throws IOException {
        try (XSSFWorkbook wb = openSampleWorkbook("workbookProtection_workbook_revision_protected.xlsx")) {
            IllegalStateException ex = assertThrows(IllegalStateException.class, wb::removeUnusedSharedStrings);
            assertEquals("The workbook has revision logs, which use the shared strings", ex.getMessage());
        }
    }

    @Test
    void testRemoveUnusedSharedStringsWithSXSSF() throws IOException {
        // streamed rows refer to the shared strings by index, so they can't be renumbered
        try (SXSSFWorkbook wb = new SXSSFWorkbook(null, 100, false, true)) {
            wb.createSheet().createRow(0).createCell(0).setCellValue("streamed");
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> wb.getXSSFWorkbook().removeUnusedSharedStrings());
            assertEquals("The shared strings are used by streamed rows, so they can't be renumbered", ex.getMessage());
        }
        // without a shared strings table, streamed rows use inline strings
        try (SXSSFWorkbook wb = new SXSSFWorkbook(null, 100, false, false)) {
            wb.createSheet().createRow(0).createCell(0).setCellValue("streamed");
            assertEquals(0, wb.getXSSFWorkbook().removeUnusedSharedStrings());
        }
    }

    @Test
    void testRemoveSheetRemovesDrawingParts() throws IOException {
        try (XSSFWorkbook wb = openSampleWorkbook("WithThreeCharts.xlsx")) {
            // Sheet2 has two charts, Sheet3 has one
            wb.removeSheetAt(1);
            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                assertEquals(1, wb2.getPackage().getPartsByName(Pattern.compile("/xl/charts/.*")).size());
                assertEquals(1, wb2.getSheet("Sheet3").getDrawingPatriarch().getCharts().size());
            }
        }

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            byte[] shared = {1, 2, 3};
            byte[] own = {4, 5, 6};
            int sharedIdx = wb.addPicture(shared, Workbook.PICTURE_TYPE_PNG);
            int ownIdx = wb.addPicture(own, Workbook.PICTURE_TYPE_PNG);
            XSSFDrawing dg1 = wb.createSheet("Sheet1").createDrawingPatriarch();
            dg1.createPicture(new XSSFClientAnchor(), sharedIdx);
            dg1.createPicture(new XSSFClientAnchor(), ownIdx);
            wb.createSheet("Sheet2").createDrawingPatriarch().createPicture(new XSSFClientAnchor(), sharedIdx);

            wb.removeSheetAt(0);
            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                // the picture used by the remaining sheet is kept, the other one is removed
                assertEquals(1, wb2.getPackage().getPartsByName(Pattern.compile("/xl/media/.*")).size());
                XSSFPicture pic = (XSSFPicture) wb2.getSheetAt(0).getDrawingPatriarch().getShapes().get(0);
                assertArrayEquals(shared, pic.getPictureData().getData());
            }
        }
    }

    @Test
    void testRemoveSheetWithManyPictures() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFDrawing removed = wb.createSheet("Removed").createDrawingPatriarch();
            XSSFDrawing kept = wb.createSheet("Kept").createDrawingPatriarch();
            int count = 200;
            for (int i = 0; i < count; i++) {
                int idx = wb.addPicture(new byte[]{1, 2, (byte) i}, Workbook.PICTURE_TYPE_PNG);
                removed.createPicture(new XSSFClientAnchor(), idx);
                // every fourth picture is also used by the remaining sheet
                if (i % 4 == 0) {
                    kept.createPicture(new XSSFClientAnchor(), idx);
                }
            }

            wb.removeSheetAt(0);
            assertEquals(count / 4, wb.getAllPictures().size());
            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                assertEquals(count / 4, wb2.getPackage().getPartsByName(Pattern.compile("/xl/media/.*")).size());
                List<XSSFShape> shapes = wb2.getSheetAt(0).getDrawingPatriarch().getShapes();
                assertEquals(count / 4, shapes.size());
                for (int i = 0; i < shapes.size(); i++) {
                    assertArrayEquals(new byte[]{1, 2, (byte) (4 * i)}, ((XSSFPicture) shapes.get(i)).getPictureData().getData());
                }
            }
        }
    }

    /**
     * A relationship that was already removed from the package part must not be counted as removed
     * again, or the picture is taken for unused while the other sheet still needs it
     */
    @Test
    void testRemoveSheetAfterPictureRelationshipWasRemoved() throws IOException {
        byte[] data = {1, 2, 3};
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            int idx = wb.addPicture(data, Workbook.PICTURE_TYPE_PNG);
            wb.createSheet("Kept").createDrawingPatriarch().createPicture(new XSSFClientAnchor(), idx);

            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                XSSFDrawing removed = wb2.createSheet("Removed").createDrawingPatriarch();
                // the relationships are counted when the first picture is checked
                int other = wb2.addPicture(new byte[]{4, 5, 6}, Workbook.PICTURE_TYPE_PNG);
                removed.createPicture(new XSSFClientAnchor(), other);
                removed.createPicture(new XSSFClientAnchor(), 0);
                String relId = removed.getRelationParts().get(1).getRelationship().getId();
                removed.getPackagePart().removeRelationship(relId);

                wb2.removeSheetAt(1);
                try (XSSFWorkbook wb3 = writeOutAndReadBack(wb2)) {
                    List<XSSFShape> shapes = wb3.getSheetAt(0).getDrawingPatriarch().getShapes();
                    assertEquals(1, shapes.size());
                    assertArrayEquals(data, ((XSSFPicture) shapes.get(0)).getPictureData().getData());
                }
            }
        }
    }

    @Test
    void testRemoveSheetUpdatesPictureList() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            byte[] removed = {1, 2, 3};
            byte[] kept = {4, 5, 6};
            int removedIdx = wb.addPicture(removed, Workbook.PICTURE_TYPE_PNG);
            int keptIdx = wb.addPicture(kept, Workbook.PICTURE_TYPE_PNG);
            wb.createSheet("Template").createDrawingPatriarch().createPicture(new XSSFClientAnchor(), removedIdx);
            XSSFDrawing other = wb.createSheet("Other").createDrawingPatriarch();
            other.createPicture(new XSSFClientAnchor(), keptIdx);

            wb.removeSheetAt(wb.getSheetIndex("Template"));
            // the picture only the removed sheet used is no longer listed
            assertEquals(1, wb.getAllPictures().size());
            assertArrayEquals(kept, wb.getAllPictures().get(0).getData());

            // the remaining part names don't follow the list any more, so a new picture needs a free one
            assertEquals(1, wb.addPicture(removed, Workbook.PICTURE_TYPE_PNG));
            for (int i = 0; i < wb.getAllPictures().size(); i++) {
                other.createPicture(new XSSFClientAnchor(), i);
            }

            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                assertEquals(2, wb2.getPackage().getPartsByName(Pattern.compile("/xl/media/.*")).size());
                List<XSSFShape> shapes = wb2.getSheetAt(0).getDrawingPatriarch().getShapes();
                assertEquals(3, shapes.size());
                assertArrayEquals(kept, ((XSSFPicture) shapes.get(0)).getPictureData().getData());
                assertArrayEquals(kept, ((XSSFPicture) shapes.get(1)).getPictureData().getData());
                assertArrayEquals(removed, ((XSSFPicture) shapes.get(2)).getPictureData().getData());
            }
        }
    }

    @Test
    void testRemoveSheetKeepsPartTargetedByRelativeHyperlink() throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            int idx = wb.addPicture(new byte[]{1, 2, 3}, Workbook.PICTURE_TYPE_PNG);
            PackagePartName image = wb.getAllPictures().get(idx).getPackagePart().getPartName();
            wb.createSheet("Sheet1").createDrawingPatriarch().createPicture(new XSSFClientAnchor(), idx);
            // internal hyperlinks keep their target as written, here relative to the sheet
            wb.createSheet("Sheet2").getPackagePart().addRelationship(
                    new URI("../media/image1.png"), TargetMode.INTERNAL, PackageRelationshipTypes.HYPERLINK_PART);

            wb.removeSheetAt(0);
            assertTrue(wb.getPackage().containPart(image));
        }
    }

    @Test
    void testRemoveSheetRemovesPivotCache() throws IOException {
        try (XSSFWorkbook wb = openSampleWorkbook("ExcelPivotTableSample.xlsx")) {
            // Tabelle2 has the pivot table with cache 0, Tabelle3 the one with cache 2
            wb.removeSheetAt(wb.getSheetIndex("Tabelle2"));
            assertEquals(1, wb.getPivotTables().size());
            assertEquals(2, wb.getPivotTables().get(0).getCTPivotTableDefinition().getCacheId());

            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                CTPivotCache[] caches = wb2.getCTWorkbook().getPivotCaches().getPivotCacheArray();
                assertEquals(1, caches.length);
                assertEquals(2, caches[0].getCacheId());
                assertEquals(0, wb2.getPackage().getPartsByName(Pattern.compile("/xl/pivotTables/pivotTable1.xml")).size());
                assertEquals(0, wb2.getPackage().getPartsByName(Pattern.compile("/xl/pivotCache/pivotCache.*1.xml")).size());
                assertEquals(2, wb2.getPackage().getPartsByName(Pattern.compile("/xl/pivotCache/pivotCache.*2.xml")).size());
                XSSFPivotTable pivotTable = wb2.getSheet("Tabelle3").getPivotTables().get(0);
                assertNotNull(pivotTable.getPivotCacheDefinition());

                // removing the last pivot table removes the pivotCaches element
                wb2.removeSheetAt(wb2.getSheetIndex("Tabelle3"));
                assertFalse(wb2.getCTWorkbook().isSetPivotCaches(), "pivotCaches should be removed");
                assertEquals(0, wb2.getPackage().getPartsByName(Pattern.compile("/xl/pivot\\w+/pivot\\w+\\.xml")).size());
            }
        }
    }

    @Test
    void testRemoveSheetRemovesCreatedPivotCache() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet data = wb.createSheet("Data");
            for (int r = 0; r < 3; r++) {
                XSSFRow row = data.createRow(r);
                row.createCell(0).setCellValue(r == 0 ? "Name" : "secret" + r);
                row.createCell(1).setCellValue(r == 0 ? "Value" : String.valueOf(r));
            }
            AreaReference source = new AreaReference("Data!A1:B3", SpreadsheetVersion.EXCEL2007);
            wb.createSheet("Pivot1").createPivotTable(source, new CellReference("A1"));
            wb.createSheet("Pivot2").createPivotTable(source, new CellReference("A1"));

            wb.removeSheetAt(wb.getSheetIndex("Pivot1"));
            assertEquals(1, wb.getPivotTables().size());
            assertEquals(1, wb.getCTWorkbook().getPivotCaches().sizeOfPivotCacheArray());
            assertEquals(3, wb.getCTWorkbook().getPivotCaches().getPivotCacheArray(0).getCacheId());
            assertEquals(0, wb.getPackage().getPartsByName(Pattern.compile("/xl/pivot\\w+/pivot\\w+1\\.xml")).size());

            // a new pivot table gets ids and part names which don't clash with the remaining one
            XSSFPivotTable created = wb.createSheet("Pivot3").createPivotTable(source, new CellReference("A1"));
            assertEquals(4, created.getCTPivotTableDefinition().getCacheId());

            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb)) {
                assertEquals(2, wb2.getPivotTables().size());
                assertEquals(2, wb2.getCTWorkbook().getPivotCaches().sizeOfPivotCacheArray());
                assertEquals(6, wb2.getPackage().getPartsByName(Pattern.compile("/xl/pivot\\w+/pivot\\w+\\.xml")).size());
                for (XSSFPivotTable pivotTable : wb2.getPivotTables()) {
                    assertNotNull(pivotTable.getPivotCacheDefinition());
                }
            }
        }
    }

    /**
     * See bug #61700
     */
    @Test
    void testWorkbookForceFormulaRecalculation() throws Exception {
        Workbook workbook = _testDataProvider.createWorkbook();
        workbook.createSheet().createRow(0).createCell(0).setCellFormula("B1+C1");
        workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();

        assertFalse(workbook.getForceFormulaRecalculation());
        workbook.setForceFormulaRecalculation(true);
        assertTrue(workbook.getForceFormulaRecalculation());

        Workbook wbBack = _testDataProvider.writeOutAndReadBack(workbook);
        assertTrue(wbBack.getForceFormulaRecalculation());
        wbBack.setForceFormulaRecalculation(false);
        assertFalse(wbBack.getForceFormulaRecalculation());

        Workbook wbBack2 = _testDataProvider.writeOutAndReadBack(wbBack);
        assertFalse(wbBack2.getForceFormulaRecalculation());

        workbook.close();
        wbBack.close();
        wbBack2.close();
    }

    @Test
    void testRightToLeft() throws IOException {
        try(XSSFWorkbook workbook = openSampleWorkbook("right-to-left.xlsx")) {
            Sheet sheet = workbook.getSheet("عربى");

            Cell A1 = sheet.getRow(0).getCell(0);
            Cell A2 = sheet.getRow(1).getCell(0);
            Cell A3 = sheet.getRow(2).getCell(0);
            Cell A4 = sheet.getRow(3).getCell(0);

            expectFormattedContent(A1, "نص");
            expectFormattedContent(A2, "123"); //this should really be ۱۲۳
            expectFormattedContent(A3, "text with comment");
            expectFormattedContent(A4, " עִבְרִית and اَلْعَرَبِيَّةُ");

            Comment a3Comment = sheet.getCellComment(new CellAddress("A3"));
            assertContains(a3Comment.getString().getString(), "تعليق الاختبا");
        }
    }

    @Test
    void test501RC1Failure() throws Exception {
        String filename = "0-www-crossref-org.lib.rivier.edu_education-files_suffix-generator.xlsm";
        try(XSSFWorkbook workbook = openSampleWorkbook(filename)) {
            assertTrue(workbook.isMacroEnabled());
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                XSSFSheet sheet = workbook.getSheetAt(i);
                for (Row row : sheet) {
                    for (Cell cell : row) {
                        assertNotNull(cell);
                    }
                }
            }
        }
    }

    @Test
    void testNewWorkbookWithTempFilePackageParts() throws Exception {
        try(UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            assertFalse(ZipPackage.useTempFilePackageParts(), "useTempFilePackageParts defaults to false?");
            assertFalse(ZipPackage.encryptTempFilePackageParts(), "encryptTempFilePackageParts defaults to false?");
            ZipPackage.setUseTempFilePackageParts(true);
            assertTrue(ZipPackage.useTempFilePackageParts(), "useTempFilePackageParts was modified?");
            assertFalse(ZipPackage.encryptTempFilePackageParts(), "encryptTempFilePackageParts was not modified?");
            try (XSSFWorkbook workbook = new XSSFWorkbook()) {
                XSSFSheet sheet = workbook.createSheet("sheet1");
                XSSFRow row = sheet.createRow(0);
                XSSFCell cell0 = row.createCell(0);
                cell0.setCellValue("");
                XSSFCell cell1 = row.createCell(1);
                cell1.setCellErrorValue(FormulaError.DIV0);
                XSSFCell cell2 = row.createCell(2);
                cell2.setCellErrorValue(FormulaError.FUNCTION_NOT_IMPLEMENTED);
                workbook.write(bos);
            } finally {
                ZipPackage.setUseTempFilePackageParts(false);
            }
        }
    }

    @Test
    void testNewWorkbookWithEncryptedTempFilePackageParts() throws Exception {
        try(UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            assertFalse(ZipPackage.useTempFilePackageParts(), "useTempFilePackageParts defaults to false?");
            assertFalse(ZipPackage.encryptTempFilePackageParts(), "encryptTempFilePackageParts defaults to false?");
            ZipPackage.setUseTempFilePackageParts(true);
            ZipPackage.setEncryptTempFilePackageParts(true);
            assertTrue(ZipPackage.useTempFilePackageParts(), "useTempFilePackageParts was modified?");
            assertTrue(ZipPackage.encryptTempFilePackageParts(), "encryptTempFilePackageParts was modified?");
            try (XSSFWorkbook workbook = new XSSFWorkbook()) {
                XSSFSheet sheet = workbook.createSheet("sheet1");
                XSSFRow row = sheet.createRow(0);
                XSSFCell cell0 = row.createCell(0);
                cell0.setCellValue("");
                XSSFCell cell1 = row.createCell(1);
                cell1.setCellErrorValue(FormulaError.DIV0);
                XSSFCell cell2 = row.createCell(2);
                cell2.setCellErrorValue(FormulaError.FUNCTION_NOT_IMPLEMENTED);
                workbook.write(bos);
            } finally {
                ZipPackage.setUseTempFilePackageParts(false);
                ZipPackage.setEncryptTempFilePackageParts(false);
            }
        }
    }

    @Test
    void testNewWorkbookWithTempFilePackagePartsClose() throws Exception {
        try (UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            ZipPackage.setUseTempFilePackageParts(true);
            XSSFWorkbook workbook = new XSSFWorkbook();
            XSSFSheet sheet = workbook.createSheet("sheet1");
            XSSFRow row = sheet.createRow(0);
            XSSFCell cell0 = row.createCell(0);
            cell0.setCellValue("");
            XSSFCell cell1 = row.createCell(1);
            cell1.setCellErrorValue(FormulaError.DIV0);
            XSSFCell cell2 = row.createCell(2);
            cell2.setCellErrorValue(FormulaError.FUNCTION_NOT_IMPLEMENTED);
            workbook.write(bos);
            List<PackagePart> packageParts = workbook.getPackage().getParts();
            workbook.close();
            // workaround for https://github.com/apache/poi/issues/879 (needs to happen after workbook close)
            for (PackagePart part : packageParts) {
                part.close();
            }
        } finally {
            ZipPackage.setUseTempFilePackageParts(false);
        }
    }

    @Test
    void testMultipleExternalWorkbooksSurviveRoundTrip() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             XSSFWorkbook first = new XSSFWorkbook();
             XSSFWorkbook second = new XSSFWorkbook()) {
            workbook.createSheet();
            first.createSheet("Data");
            second.createSheet("Data");
            workbook.linkExternalWorkbook("Zulu.xlsx", first);
            workbook.linkExternalWorkbook("Alpha.xlsx", second);

            try (XSSFWorkbook reopened = writeOutAndReadBack(workbook)) {
                assertEquals(2, reopened.getExternalLinksTables().size());
                assertEquals("Zulu.xlsx", reopened.getExternalLinksTable(0).getLinkedFileName());
                assertEquals("Alpha.xlsx", reopened.getExternalLinksTable(1).getLinkedFileName());
                assertEquals(2, reopened.getCTWorkbook().getExternalReferences()
                        .sizeOfExternalReferenceArray());
                assertTrue(reopened.getCTWorkbook().validate());

                XSSFRow row = reopened.getSheetAt(0).createRow(0);
                row.createCell(0).setCellFormula("'[Zulu.xlsx]Data'!A1");
                XSSFCell cell = row.createCell(1);
                cell.setCellFormula("'[Alpha.xlsx]Data'!A1");
                XSSFEvaluationWorkbook eval = reopened.createEvaluationWorkbook();
                Ref3DPxg ref = assertInstanceOf(Ref3DPxg.class,
                        eval.getFormulaTokens(new XSSFEvaluationCell(cell))[0]);
                assertEquals(2, ref.getExternalWorkbookNumber());
            }
        }
    }

    @Test
    void testAppendToExistingExternalReferences() throws IOException {
        try (XSSFWorkbook workbook = openSampleWorkbook("ref2-56737.xlsx");
             XSSFWorkbook third = new XSSFWorkbook()) {
            String firstId = workbook.getRelationId(workbook.getExternalLinksTable(0));
            String secondId = workbook.getRelationId(workbook.getExternalLinksTable(1));
            workbook.linkExternalWorkbook("Third.xlsx", third);

            try (XSSFWorkbook reopened = writeOutAndReadBack(workbook)) {
                assertEquals(3, reopened.getExternalLinksTables().size());
                assertEquals(firstId, reopened.getRelationId(reopened.getExternalLinksTable(0)));
                assertEquals(secondId, reopened.getRelationId(reopened.getExternalLinksTable(1)));
                assertEquals("Third.xlsx", reopened.getExternalLinksTable(2).getLinkedFileName());
            }
        }
    }

    @Test
    void testLinkExternalWorkbook() throws Exception {
        String nameA = "link-external-workbook-a.xlsx";

        try (
                UnsynchronizedByteArrayOutputStream bosA = UnsynchronizedByteArrayOutputStream.builder().get();
                UnsynchronizedByteArrayOutputStream bosB = UnsynchronizedByteArrayOutputStream.builder().get();
                XSSFWorkbook workbookA = new XSSFWorkbook();
                XSSFWorkbook workbookB = new XSSFWorkbook()
        ) {
            XSSFRow row1 = workbookA.createSheet().createRow(0);
            row1.createCell(0).setCellValue(10);
            row1.createCell(1).setCellValue(20);

            XSSFRow row2 = workbookB.createSheet().createRow(0);
            XSSFCell cell = row2.createCell(0);

            workbookB.linkExternalWorkbook(nameA, workbookA);
            String formula = String.format(LocaleUtil.getUserLocale(), "SUM('[%s]Sheet0'!A1:B1)", nameA);
            cell.setCellFormula(formula);
            XSSFFormulaEvaluator evaluator = workbookB.getCreationHelper().createFormulaEvaluator();
            evaluator.evaluateFormulaCell(cell);
            assertEquals(30.0, cell.getNumericCellValue());

            workbookA.write(bosA);
            workbookB.write(bosB);

            try(
                    XSSFWorkbook workbook1 = new XSSFWorkbook(bosA.toInputStream());
                    XSSFWorkbook workbook2 = new XSSFWorkbook(bosB.toInputStream())
            ) {
                workbook2.linkExternalWorkbook(nameA, workbook1);
                XSSFFormulaEvaluator evaluator2 = workbook2.getCreationHelper().createFormulaEvaluator();
                XSSFCell cell2 = workbook2.getSheetAt(0).getRow(0).getCell(0);
                evaluator2.evaluateFormulaCell(cell2);
                assertEquals(30.0, cell2.getNumericCellValue());
            }
        }
    }

    @Test
    void testLinkExternalWorkbookAgainReturnsSameIndex() throws Exception {
        try (
                XSSFWorkbook workbook = new XSSFWorkbook();
                XSSFWorkbook linked = new XSSFWorkbook()
        ) {
            for (int i = 1; i <= 11; i++) {
                assertEquals(i, workbook.linkExternalWorkbook("link-" + i + ".xlsx", linked));
            }
            for (int i = 1; i <= 11; i++) {
                assertEquals(i, workbook.linkExternalWorkbook("link-" + i + ".xlsx", linked));
            }
        }
    }

    @Test
    void testLinkExternalWorkbookReturnsPositionOfLink() throws Exception {
        // the only link of the workbook is the part externalLink2.xml
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(sampleWithExternalLink2()));
             XSSFWorkbook linked = new XSSFWorkbook()) {
            linked.createSheet("Data");
            assertEquals(1, workbook.getExternalLinksTables().size());
            assertEquals("/xl/externalLinks/externalLink2.xml",
                    workbook.getExternalLinksTable(0).getPackagePart().getPartName().getName());

            // formulas use the position of the link, not the number of its part
            assertEquals(2, workbook.linkExternalWorkbook("new.xlsx", linked));
            assertEquals(2, workbook.linkExternalWorkbook("new.xlsx", linked));
            assertEquals(2, externalWorkbookNumber(workbook, "new.xlsx"));
            assertEquals(3, workbook.linkExternalWorkbook("new2.xlsx", linked));
            assertEquals(3, externalWorkbookNumber(workbook, "new2.xlsx"));
            assertEquals(3, workbook.linkExternalWorkbook("new2.xlsx", linked));
            assertEquals(3, workbook.getExternalLinksTables().size());

            try (XSSFWorkbook reopened = writeOutAndReadBack(workbook)) {
                assertEquals(3, reopened.getExternalLinksTables().size());
                assertEquals("new.xlsx", reopened.getExternalLinksTable(1).getLinkedFileName());
                assertEquals("new2.xlsx", reopened.getExternalLinksTable(2).getLinkedFileName());
                assertEquals(3, externalWorkbookNumber(reopened, "new2.xlsx"));
            }
        }
    }

    @Test
    void testLinkExternalWorkbookThatIsLinkedInFile() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             XSSFWorkbook linked = new XSSFWorkbook()) {
            workbook.createSheet();
            linked.createSheet("Data").createRow(0).createCell(0).setCellValue(42);
            assertEquals(1, workbook.linkExternalWorkbook("b1.xlsx", linked));
            assertEquals(2, workbook.linkExternalWorkbook("b2.xlsx", linked));

            try (XSSFWorkbook reopened = writeOutAndReadBack(workbook)) {
                // the links of the file are used again, no further ones are added
                assertEquals(2, reopened.linkExternalWorkbook("b2.xlsx", linked));
                assertEquals(2, reopened.linkExternalWorkbook("b2.xlsx", linked));
                assertEquals(1, reopened.linkExternalWorkbook("b1.xlsx", linked));
                assertEquals(2, reopened.getExternalLinksTables().size());
                assertEquals(2, reopened.getPackage().getPartsByContentType(
                        XSSFRelation.EXTERNAL_LINKS.getContentType()).size());
                assertEquals(3, reopened.linkExternalWorkbook("b3.xlsx", linked));

                // and the workbook that was passed is the one that formulas are evaluated with
                XSSFCell cell = reopened.getSheetAt(0).createRow(0).createCell(0);
                cell.setCellFormula("'[b2.xlsx]Data'!A1");
                reopened.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(cell);
                assertEquals(42.0, cell.getNumericCellValue());

                try (XSSFWorkbook reopenedAgain = writeOutAndReadBack(reopened)) {
                    assertEquals(3, reopenedAgain.getExternalLinksTables().size());
                    assertTrue(reopenedAgain.getCTWorkbook().validate());
                }
            }
        }

        // a file of Excel
        try (XSSFWorkbook workbook = openSampleWorkbook("ref2-56737.xlsx");
             XSSFWorkbook linked = new XSSFWorkbook()) {
            assertEquals(2, workbook.getExternalLinksTables().size());
            String second = workbook.getExternalLinksTable(1).getLinkedFileName();
            assertEquals(2, workbook.linkExternalWorkbook(second, linked));
            assertEquals(1, workbook.linkExternalWorkbook(workbook.getExternalLinksTable(0).getLinkedFileName(), linked));
            assertEquals(2, workbook.getExternalLinksTables().size());
            assertEquals(3, workbook.linkExternalWorkbook("third.xlsx", linked));
        }
    }

    @Test
    void testSeveralExternalReferencesElements() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             XSSFWorkbook linked = new XSSFWorkbook()) {
            workbook.createSheet();
            linked.createSheet("Data");
            for (int i = 1; i <= 4; i++) {
                workbook.linkExternalWorkbook("b" + i + ".xlsx", linked);
            }
            // POI 5.1.0 to 6.0.1 wrote an externalReferences element for each link
            CTWorkbook ctWorkbook = workbook.getCTWorkbook();
            String id2 = ctWorkbook.getExternalReferences().getExternalReferenceArray(1).getId();
            String id3 = ctWorkbook.getExternalReferences().getExternalReferenceArray(2).getId();
            String id4 = ctWorkbook.getExternalReferences().getExternalReferenceArray(3).getId();
            for (int i = 3; i >= 1; i--) {
                ctWorkbook.getExternalReferences().removeExternalReference(i);
            }
            ctWorkbook.addNewExternalReferences().addNewExternalReference().setId(id2);
            CTExternalReferences third = ctWorkbook.addNewExternalReferences();
            third.addNewExternalReference().setId(id3);
            third.addNewExternalReference().setId(id4);
            assertFalse(ctWorkbook.validate());

            try (XSSFWorkbook reopened = writeOutAndReadBack(workbook)) {
                assertEquals(4, reopened.getExternalLinksTables().size());
                for (int i = 1; i <= 4; i++) {
                    assertEquals("b" + i + ".xlsx", reopened.getExternalLinksTable(i - 1).getLinkedFileName());
                    assertEquals(i, externalWorkbookNumber(reopened, "b" + i + ".xlsx"));
                }
                assertEquals(4, reopened.getCTWorkbook().getExternalReferences().sizeOfExternalReferenceArray());
                assertTrue(reopened.getCTWorkbook().validate());

                assertEquals(5, reopened.linkExternalWorkbook("b5.xlsx", linked));
                assertEquals(3, reopened.linkExternalWorkbook("b3.xlsx", linked));
                try (XSSFWorkbook reopenedAgain = writeOutAndReadBack(reopened)) {
                    assertEquals(5, reopenedAgain.getExternalLinksTables().size());
                    assertEquals("b5.xlsx", reopenedAgain.getExternalLinksTable(4).getLinkedFileName());
                    assertTrue(reopenedAgain.getCTWorkbook().validate());
                }
            }
        }
    }

    @Test
    void testLinkExternalWorkbookWithLinkWithoutExternalBook() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             XSSFWorkbook linked = new XSSFWorkbook()) {
            workbook.createSheet();
            linked.createSheet("Data");
            workbook.linkExternalWorkbook("b1.xlsx", linked);
            // a link to a DDE or OLE source has no external workbook
            workbook.getExternalLinksTable(0).getCTExternalLink().unsetExternalBook();

            try (XSSFWorkbook reopened = writeOutAndReadBack(workbook)) {
                assertEquals(1, reopened.getExternalLinksTables().size());
                assertNull(reopened.getExternalLinksTable(0).getLinkedFileName());
                XSSFCell cell = reopened.getSheetAt(0).createRow(0).createCell(0);
                assertThrows(IllegalStateException.class, () -> cell.setCellFormula("'[b2.xlsx]Data'!A1"));
                assertEquals(2, reopened.linkExternalWorkbook("b2.xlsx", linked));
                cell.setCellFormula("'[b2.xlsx]Data'!A1");
                assertEquals(2, externalWorkbookNumber(reopened, "b2.xlsx"));
            }
        }
    }

    private static int externalWorkbookNumber(XSSFWorkbook workbook, String name) {
        XSSFSheet sheet = workbook.getSheetAt(0);
        XSSFRow row = sheet.getRow(100) == null ? sheet.createRow(100) : sheet.getRow(100);
        XSSFCell cell = row.createCell(0);
        cell.setCellFormula("'[" + name + "]Data'!A1");
        Ref3DPxg ref = assertInstanceOf(Ref3DPxg.class,
                workbook.createEvaluationWorkbook().getFormulaTokens(new XSSFEvaluationCell(cell))[0]);
        return ref.getExternalWorkbookNumber();
    }

    /**
     * @return ref-56737.xlsx with its external link in the part externalLink2.xml instead of externalLink1.xml
     */
    private static byte[] sampleWithExternalLink2() throws IOException {
        try (UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            try (ZipArchiveInputStream zis = new ZipArchiveInputStream(openSampleFileStream("ref-56737.xlsx"));
                 ZipArchiveOutputStream zos = new ZipArchiveOutputStream(bos)) {
                ZipArchiveEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    byte[] data = IOUtils.toByteArray(zis);
                    String name = entry.getName();
                    if (name.equals("[Content_Types].xml") || name.equals("xl/_rels/workbook.xml.rels")) {
                        data = new String(data, StandardCharsets.UTF_8)
                                .replace("externalLink1.xml", "externalLink2.xml").getBytes(StandardCharsets.UTF_8);
                    }
                    zos.putArchiveEntry(new ZipArchiveEntry(name.replace("externalLink1.xml", "externalLink2.xml")));
                    zos.write(data);
                    zos.closeArchiveEntry();
                }
            }
            return bos.toByteArray();
        }
    }

    @Test
    void testIgnoreTrashParts() throws Exception {
        try (XSSFWorkbook workbook = openSampleWorkbook("Excel_file_with_trash_item.xlsx")) {
            for (PackagePart packagePart : workbook.getPackage().getParts()) {
                assertFalse(packagePart.getPartName().toString().contains("trash"),
                        "should ignore part " + packagePart.getPartName());
            }
        }
    }

    @Test
    void testCacheExternalWorkbook() throws Exception {
        String nameA = "cache-external-workbook-a.xlsx";

        try (
                UnsynchronizedByteArrayOutputStream bosA = UnsynchronizedByteArrayOutputStream.builder().get();
                UnsynchronizedByteArrayOutputStream bosB = UnsynchronizedByteArrayOutputStream.builder().get();
                XSSFWorkbook workbookA = new XSSFWorkbook();
                XSSFWorkbook workbookB = new XSSFWorkbook()
        ) {
            XSSFRow row1 = workbookA.createSheet().createRow(0);
            double v1 = 10, v2 = 10, sum = v1 + v2;
            row1.createCell(0).setCellValue(v1);
            row1.createCell(1).setCellValue(v2);

            XSSFRow row = workbookB.createSheet().createRow(0);
            XSSFCell cell = row.createCell(0);

            workbookB.linkExternalWorkbook(nameA, workbookA);
            String formula = String.format(LocaleUtil.getUserLocale(), "SUM('[%s]Sheet0'!A1:B1)", nameA);
            cell.setCellFormula(formula);
            XSSFFormulaEvaluator evaluator = workbookB.getCreationHelper().createFormulaEvaluator();
            evaluator.evaluateFormulaCell(cell);

            assertEquals(sum, cell.getNumericCellValue());

            workbookA.write(bosA);
            workbookB.write(bosB);

            try(
                    XSSFWorkbook workbook2 = new XSSFWorkbook(bosB.toInputStream())
            ) {
                CTExternalLink link = workbook2.getExternalLinksTable(0).getCTExternalLink();
                CTExternalSheetData sheetData = link.getExternalBook().getSheetDataSet().getSheetDataArray(0);
                assertEquals(v1, Double.valueOf(sheetData.getRowArray(0).getCellArray(0).getV()));
                assertEquals(v2, Double.valueOf(sheetData.getRowArray(0).getCellArray(1).getV()));
            }
        }
    }

    @Test
    void checkExistingFileForR1C1Refs() throws IOException {
        try (
                UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
                XSSFWorkbook wb = openSampleWorkbook("WithTable.xlsx")
        ) {
            assertEquals(CellReferenceType.A1, wb.getCellReferenceType());
            wb.setCellReferenceType(CellReferenceType.R1C1);
            assertEquals(CellReferenceType.R1C1, wb.getCellReferenceType());
            wb.write(bos);
            try (XSSFWorkbook wb2 = new XSSFWorkbook(bos.toInputStream())) {
                assertEquals(CellReferenceType.R1C1, wb2.getCellReferenceType());
            }
        }
    }

    @Test
    void checkNewFileForR1C1Refs() throws IOException {
        try (
                UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
                XSSFWorkbook wb = new XSSFWorkbook()
        ) {
            assertEquals(CellReferenceType.UNKNOWN, wb.getCellReferenceType());
            wb.setCellReferenceType(CellReferenceType.R1C1);
            assertEquals(CellReferenceType.R1C1, wb.getCellReferenceType());
            wb.write(bos);
            try (XSSFWorkbook wb2 = new XSSFWorkbook(bos.toInputStream())) {
                assertEquals(CellReferenceType.R1C1, wb2.getCellReferenceType());
            }
        }
    }

    @Test
    void testGithub321() throws Exception {
        try (XSSFWorkbook wb = openSampleWorkbook("github-321.xlsx")) {
            XSSFSheet xssfSheet = wb.getSheetAt(0);
            DataFormatter dataFormatter = new DataFormatter();
            FormulaEvaluator formulaEvaluator = wb.getCreationHelper().createFormulaEvaluator();
            XSSFCell a3 = xssfSheet.getRow(2).getCell(0);
            assertEquals(2.05, a3.getNumericCellValue());
            assertEquals("2.05", dataFormatter.formatCellValue(a3));
            assertEquals("2.05", dataFormatter.formatCellValue(a3, formulaEvaluator));
            XSSFCell a4 = xssfSheet.getRow(3).getCell(0);
            assertEquals(2.05, a4.getNumericCellValue());
            assertEquals("2.1", dataFormatter.formatCellValue(a4));
            assertEquals("2.1", dataFormatter.formatCellValue(a4, formulaEvaluator));
        }
    }

    @Test
    void testDuplicateFileReadAsOPCFile() {
        assertThrows(InvalidFormatException.class, () -> {
            try (OPCPackage pkg = OPCPackage.open(getSampleFile("duplicate-filename.xlsx"), PackageAccess.READ)) {
                // expect exception here
            }
        });
    }

    @Test
    void testDuplicateFileReadAsFile() {
        assertThrows(InvalidFormatException.class, () -> {
            try (XSSFWorkbook wb = new XSSFWorkbook(getSampleFile("duplicate-filename.xlsx"))) {
                // expect exception here
            }
        });
    }

    @Test
    void testDuplicateFileReadAsStream() {
        assertThrows(InvalidZipException.class, () -> {
            try (XSSFWorkbook wb = new XSSFWorkbook(openSampleFileStream("duplicate-filename.xlsx"))) {
                // expect exception here
            }
        });
    }

    @Test
    void testDuplicateFileCaseInsensitiveReadAsStream() {
        assertThrows(InvalidZipException.class, () -> {
            try (XSSFWorkbook wb = new XSSFWorkbook(openSampleFileStream("duplicate-filename-case-insensitive.xlsx"))) {
                // expect exception here
            }
        });
    }

    @Test
    void testWorkbookCloseClosesInputStream() throws Exception {
        try (TrackingInputStream stream = new TrackingInputStream(
                HSSFTestDataSamples.openSampleFileStream("github-321.xlsx"))) {
            try (XSSFWorkbook wb = new XSSFWorkbook(stream)) {
                XSSFSheet xssfSheet = wb.getSheetAt(0);
                assertNotNull(xssfSheet);
            }
            assertTrue(stream.isClosed(), "stream should be closed by XSSFWorkbook");
        }
    }

    @Test
    void testWorkbookCloseCanBeStoppedFromClosingInputStream() throws Exception {
        try (TrackingInputStream stream = new TrackingInputStream(
                HSSFTestDataSamples.openSampleFileStream("github-321.xlsx"))) {
            // uses new constructor, available since POI 5.2.5
            try (XSSFWorkbook wb = new XSSFWorkbook(stream, false)) {
                XSSFSheet xssfSheet = wb.getSheetAt(0);
                assertNotNull(xssfSheet);
            }
            assertFalse(stream.isClosed(), "stream should not be closed by XSSFWorkbook");
        }
    }

    @Test
    void readFromZipStream() throws IOException {
        File tempFile = TempFile.createTempFile("poitest", ".zip");
        try {
            try (ZipArchiveOutputStream zos = new ZipArchiveOutputStream(tempFile)) {
                File f1 = getSampleFile("github-321.xlsx");
                File f2 = getSampleFile("48495.xlsx");
                ZipArchiveEntry e1 = zos.createArchiveEntry(f1, "github-321.xlsx");
                zos.putArchiveEntry(e1);
                try (InputStream s = Files.newInputStream(f1.toPath())) {
                    IOUtils.copy(s, zos);
                }
                zos.closeArchiveEntry();
                ZipArchiveEntry e2 = zos.createArchiveEntry(f2, "48495.xlsx");
                zos.putArchiveEntry(e2);
                try (InputStream s = Files.newInputStream(f2.toPath())) {
                    IOUtils.copy(s, zos);
                }
                zos.closeArchiveEntry();
                zos.finish();
            }
            int count = 0;
            try (ZipArchiveInputStream zis = new ZipArchiveInputStream(Files.newInputStream(tempFile.toPath()))) {
                ZipArchiveEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    // Since POI 5.2.5, you can stop XSSFWorkbook closing the InputStream by using this new constructor
                    XSSFWorkbook wb = new XSSFWorkbook(zis, false);
                    assertNotNull(wb);
                    count++;
                }
            }
            assertEquals(2, count);
        } finally {
            assertTrue(tempFile.delete());
        }
    }

    private static void expectFormattedContent(Cell cell, String value) {
        assertEquals(value, new DataFormatter().formatCellValue(cell),
                "Cell " + ref(cell) + " has wrong formatted content.");
    }

    private static String ref(Cell cell) {
        return new CellReference(cell).formatAsString();
    }

    private static void repeatSheetEntries(XSSFWorkbook wb, int times) {
        CTSheet[] entries = wb.getCTWorkbook().getSheets().getSheetArray();
        int id = 1000;
        for (int i = 0; i < times; i++) {
            for (CTSheet entry : entries) {
                CTSheet repeated = wb.getCTWorkbook().getSheets().addNewSheet();
                repeated.setName(entry.getName() + " again " + i);
                repeated.setSheetId(id++);
                repeated.setId(entry.getId());
            }
        }
    }

    @Test
    void testSheetsListedMoreThanOnce() throws IOException {
        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {
            for (String name : new String[]{"first", "second", "third"}) {
                wb1.createSheet(name).createRow(0).createCell(0).setCellValue("in " + name);
            }
            wb1.createName().setNameName("inSecond");
            wb1.getName("inSecond").setRefersToFormula("second!$A$1");
            repeatSheetEntries(wb1, 3);
            assertEquals(12, wb1.getCTWorkbook().getSheets().sizeOfSheetArray());

            try (XSSFWorkbook wb2 = writeOutAndReadBack(wb1)) {
                // each sheet once and with its first entry, the entries as the sheets
                assertEquals(3, wb2.getNumberOfSheets());
                assertEquals(3, wb2.getCTWorkbook().getSheets().sizeOfSheetArray());
                String[] names = {"first", "second", "third"};
                for (int i = 0; i < 3; i++) {
                    assertEquals(names[i], wb2.getSheetName(i));
                    assertEquals(names[i], wb2.getCTWorkbook().getSheets().getSheetArray(i).getName());
                    assertEquals(i, wb2.getSheetIndex(names[i]));
                    assertEquals("in " + names[i], wb2.getSheetAt(i).getRow(0).getCell(0).getStringCellValue());
                }
                assertNull(wb2.getSheet("first again 0"));
                assertEquals("second!$A$1", wb2.getName("inSecond").getRefersToFormula());

                // and the sheets can be moved and removed as in any workbook
                wb2.setSheetOrder("third", 0);
                wb2.removeSheetAt(1);
                try (XSSFWorkbook wb3 = writeOutAndReadBack(wb2)) {
                    assertEquals(2, wb3.getNumberOfSheets());
                    assertEquals("third", wb3.getSheetName(0));
                    assertEquals("second", wb3.getSheetName(1));
                    assertEquals("in second", wb3.getSheetAt(1).getRow(0).getCell(0).getStringCellValue());
                }
            }
        }
    }

    @Test
    void testSheetListedVeryManyTimes() throws IOException {
        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {
            XSSFSheet sheet = wb1.createSheet("data");
            for (int r = 0; r < 2000; r++) {
                XSSFRow row = sheet.createRow(r);
                for (int c = 0; c < 10; c++) {
                    row.createCell(c).setCellValue(r * 10 + c);
                }
            }
            repeatSheetEntries(wb1, 2000);

            assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
                try (XSSFWorkbook wb2 = writeOutAndReadBack(wb1)) {
                    assertEquals(1, wb2.getNumberOfSheets());
                    assertEquals("data", wb2.getSheetName(0));
                    assertEquals(19999, wb2.getSheetAt(0).getRow(1999).getCell(9).getNumericCellValue());
                }
            });
        }
    }
}
