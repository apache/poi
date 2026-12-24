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

package org.apache.poi.xssf.extractor;

import static org.apache.poi.POITestCase.assertContains;
import static org.apache.poi.POITestCase.assertStartsWith;
import static org.apache.poi.POITestCase.assertEndsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.apache.poi.xssf.binary.XSSFBRecordType;
import org.apache.poi.xssf.binary.XSSFBSharedStringsTable;
import org.apache.poi.xssf.eventusermodel.XSSFBReader;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Tests for {@link XSSFBEventBasedExcelExtractor}
 */
class TestXSSFBEventBasedExcelExtractor {
    protected XSSFEventBasedExcelExtractor getExtractor(String sampleName) throws Exception {
        return new XSSFBEventBasedExcelExtractor(XSSFTestDataSamples.
                openSamplePackage(sampleName));
    }

    /**
     * Get text out of the simple file
     */
    @Test
    void testGetSimpleText() throws Exception {
        // a very simple file
        try (XSSFEventBasedExcelExtractor extractor = getExtractor("sample.xlsb")) {
            extractor.setIncludeCellComments(true);
            extractor.getText();

            String text = extractor.getText();
            assertTrue(text.length() > 0);

            // Check sheet names
            assertStartsWith(text, "Sheet1");
            assertEndsWith(text, "Sheet3\n");

            // Now without, will have text
            extractor.setIncludeSheetNames(false);
            text = extractor.getText();
            String CHUNK1 =
                    "Lorem\t111\n" +
                            "ipsum\t222\n" +
                            "dolor\t333\n" +
                            "sit\t444\n" +
                            "amet\t555\n" +
                            "consectetuer\t666\n" +
                            "adipiscing\t777\n" +
                            "elit\t888\n" +
                            "Nunc\t999\n";
            String CHUNK2 =
                    "The quick brown fox jumps over the lazy dog\n" +
                            "hello, xssf\thello, xssf\n" +
                            "hello, xssf\thello, xssf\n" +
                            "hello, xssf\thello, xssf\n" +
                            "hello, xssf\thello, xssf\n";
            assertEquals(
                    CHUNK1 +
                            "at\t4995\n" +
                            CHUNK2
                    , text);
        }
    }

    /**
     * Test text extraction from text box using getShapes()
     */
    @Test
    void testShapes() throws Exception {
        try (XSSFEventBasedExcelExtractor ooxmlExtractor = getExtractor("WithTextBox.xlsb")) {
            String text = ooxmlExtractor.getText();
            assertContains(text, "Line 1");
            assertContains(text, "Line 2");
            assertContains(text, "Line 3");
        }
    }

    @Test
    void testBeta() throws Exception {
        try (XSSFEventBasedExcelExtractor extractor = getExtractor("Simple.xlsb")) {
            extractor.setIncludeCellComments(true);
            String text = extractor.getText();
            assertContains(text,
                    "This is an example spreadsheet created with Microsoft Excel 2007 Beta 2.");
        }
    }

    @Test
    void test62815() throws Exception {
        //test file based on http://oss.sheetjs.com/test_files/RkNumber.xlsb
        try (XSSFEventBasedExcelExtractor extractor = getExtractor("62815.xlsb")) {
            extractor.setIncludeCellComments(true);
            String[] rows = extractor.getText().split("[\r\n]+");
            assertEquals(283, rows.length);
            try (BufferedReader reader = Files.newBufferedReader(XSSFTestDataSamples.getSampleFile("62815.xlsb.txt").toPath(),
                    StandardCharsets.UTF_8)) {
                String line = reader.readLine();
                for (String row : rows) {
                    assertEquals(line, row);
                    line = reader.readLine();
                    while (line != null && line.startsWith("#")) {
                        line = reader.readLine();
                    }
                }
            }
        }
    }

    @Test
    void testHandleHyperlinksInCells() throws Exception {
        try (XSSFBEventBasedExcelExtractor extractor = (XSSFBEventBasedExcelExtractor) getExtractor("hyperlink.xlsb")) {
            assertEquals("Sheet1\nhttp://tika.apache.org\n", extractor.getText());

            extractor.setHandleHyperlinksInCells(true);
            assertEquals("Sheet1\nhttp://tika.apache.org <http://tika.apache.org/>\n", extractor.getText());
        }
    }

    @Test
    void testDate1904() throws Exception {
        try (OPCPackage pkg = XSSFTestDataSamples.openSamplePackage("date.xlsb")) {
            assertFalse(new XSSFBReader(pkg).isDate1904());
            try (XSSFBEventBasedExcelExtractor extractor = new XSSFBEventBasedExcelExtractor(pkg)) {
                assertContains(extractor.getText(), "1/12/13");
            }
        }

        // the same workbook with the 1904 date system switched on
        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        try (ZipInputStream zis = new ZipInputStream(
                     Files.newInputStream(XSSFTestDataSamples.getSampleFile("date.xlsb").toPath()));
             ZipOutputStream zos = new ZipOutputStream(bos)) {
            for (ZipEntry entry = zis.getNextEntry(); entry != null; entry = zis.getNextEntry()) {
                byte[] bytes = IOUtils.toByteArray(zis);
                if (entry.getName().equals("xl/workbook.bin")) {
                    setDate1904(bytes);
                }
                zos.putNextEntry(new ZipEntry(entry.getName()));
                zos.write(bytes);
                zos.closeEntry();
            }
        }
        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream())) {
            assertTrue(new XSSFBReader(pkg).isDate1904());
            try (XSSFBEventBasedExcelExtractor extractor = new XSSFBEventBasedExcelExtractor(pkg)) {
                // 1462 days later
                assertContains(extractor.getText(), "1/13/17");
            }
        }
        // processSheet reads the date system itself, it does not rely on getText
        try (OPCPackage pkg = OPCPackage.open(bos.toInputStream());
             XSSFBEventBasedExcelExtractor extractor = new XSSFBEventBasedExcelExtractor(pkg)) {
            XSSFBReader reader = new XSSFBReader(pkg);
            List<String> cells = new ArrayList<>();
            try (InputStream stream = reader.getSheetsData().next()) {
                extractor.processSheet(TestXSSFEventBasedExcelExtractor.cellCollector(cells),
                        reader.getXSSFBStylesTable(), null, new XSSFBSharedStringsTable(pkg), stream);
            }
            assertTrue(cells.contains("1/13/17"), cells.toString());
        }
    }

    // sets f1904, the first bit of BrtWbProp
    private static void setDate1904(byte[] workbook) {
        int i = 0;
        while (i < workbook.length) {
            int id = workbook[i++] & 0xFF;
            if ((id & 0x80) != 0) {
                id = (id & 0x7F) | (workbook[i++] & 0xFF) << 7;
            }
            int length = 0;
            for (int shift = 0; ; shift += 7) {
                int b = workbook[i++] & 0xFF;
                length |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    break;
                }
            }
            if (id == XSSFBRecordType.BrtWbProp.getId()) {
                workbook[i] |= 1;
                return;
            }
            i += length;
        }
        fail("no BrtWbProp record");
    }
}
