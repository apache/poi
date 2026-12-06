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

package org.apache.poi.hssf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIDataSamples;
import org.apache.poi.poifs.crypt.EncryptionMode;
import org.apache.poi.poifs.filesystem.DocumentInputStream;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.util.IOUtils;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Workbooks which are written with the xor obfuscation
 */
class TestHSSFXorEncryption {
    private static final char[] PASSWORD = "abc".toCharArray();

    /**
     * A workbook stream of any size can be read back. The obfuscation is applied in chunks of
     * 4096 bytes, and the records that lie across the end of a chunk are the ones to get right.
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 50, 173, 400, 2000})
    void writeAndRead(int rows) throws IOException {
        byte[] saved;
        try (InputStream is = POIDataSamples.getSpreadSheetInstance().openResourceAsStream("xor-encryption-abc.xls");
             HSSFWorkbook wb = new HSSFWorkbook(is, true, PASSWORD)) {
            assertEquals(EncryptionMode.xor, wb.getEncryptionInfo().getEncryptionMode());
            HSSFSheet sheet = wb.createSheet("added");
            for (int r = 0; r < rows; r++) {
                HSSFRow row = sheet.createRow(r);
                row.createCell(0).setCellValue(r * 1.5);
                // strings of different lengths, so that the records don't line up with the chunks
                row.createCell(1).setCellValue(text(r));
                row.createCell(2).setCellFormula("A" + (r + 1) + "*2");
            }
            wb.setOutputPassword(PASSWORD);
            saved = write(wb);
        }

        try (POIFSFileSystem fs = new POIFSFileSystem(new ByteArrayInputStream(saved));
             DocumentInputStream dis = fs.getRoot().createDocumentInputStream("Workbook")) {
            assertTrue(rows < 400 || IOUtils.toByteArray(dis).length > 3 * 4096, "more than a few chunks");
        }

        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(saved), true, PASSWORD)) {
            assertEquals(EncryptionMode.xor, wb.getEncryptionInfo().getEncryptionMode());
            HSSFSheet sheet = wb.getSheet("added");
            assertEquals(rows, sheet.getPhysicalNumberOfRows());
            for (int r = 0; r < rows; r++) {
                HSSFRow row = sheet.getRow(r);
                assertEquals(r * 1.5, row.getCell(0).getNumericCellValue(), 0, "row " + r);
                assertEquals(text(r), row.getCell(1).getStringCellValue(), "row " + r);
                assertEquals("A" + (r + 1) + "*2", row.getCell(2).getCellFormula(), "row " + r);
            }
        }
    }

    private static String text(int row) {
        StringBuilder sb = new StringBuilder("row " + row + " ");
        for (int i = 0; i < row % 37; i++) {
            sb.append((char) ('a' + (row + i) % 26));
        }
        return sb.toString();
    }

    private static byte[] write(HSSFWorkbook wb) throws IOException {
        try (UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            wb.write(bos);
            return bos.toByteArray();
        }
    }
}
