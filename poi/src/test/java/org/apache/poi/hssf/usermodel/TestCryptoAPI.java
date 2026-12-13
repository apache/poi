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

import static org.apache.poi.POITestCase.assertContains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.hssf.HSSFITestDataProvider;
import org.apache.poi.hssf.extractor.ExcelExtractor;
import org.apache.poi.hssf.record.crypto.Biff8EncryptionKey;
import org.apache.poi.poifs.filesystem.DocumentInputStream;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.util.IOUtils;
import org.junit.jupiter.api.Test;

class TestCryptoAPI {
    final HSSFITestDataProvider ssTests = HSSFITestDataProvider.instance;

    @Test
    void bug59857() throws IOException {
        // XOR-Obfuscation
        // TODO: XOR-Obfuscation is currently flawed - although the de-/obfuscation initially works,
        // it suddenly differs from the result of encrypted files via Office ...
        // and only very small files can be opened without file validation errors
        validateContent("xor-encryption-abc.xls", "abc", "Sheet1\n1\n2\n3\n");

        // BinaryRC4
        validateContent("password.xls", "password", "A ZIP bomb is a variant of mail-bombing. After most commercial mail servers began checking mail with anti-virus software and filtering certain malicious file types, trojan horse viruses tried to send themselves compressed into archives, such as ZIP, RAR or 7-Zip. Mail server software was then configured to unpack archives and check their contents as well. That gave black hats the idea to compose a \"bomb\" consisting of an enormous text file, containing, for example, only the letter z repeated millions of times. Such a file compresses into a relatively small archive, but its unpacking (especially by early versions of mail servers) would use a high amount of processing power, RAM and swap space, which could result in denial of service. Modern mail server computers usually have sufficient intelligence to recognize such attacks as well as sufficient processing power and memory space to process malicious attachments without interruption of service, though some are still susceptible to this technique if the ZIP bomb is mass-mailed.");

        // CryptoAPI
        validateContent("35897-type4.xls", "freedom", "Sheet1\nhello there!\n");
    }

    private void validateContent(String wbFile, String password, String textExpected) throws IOException {
        Biff8EncryptionKey.setCurrentUserPassword(password);
        try (HSSFWorkbook wb = ssTests.openSampleWorkbook(wbFile);
             ExcelExtractor ee1 = new ExcelExtractor(wb)
        ) {
            Biff8EncryptionKey.setCurrentUserPassword("bla");
            try (HSSFWorkbook wbBla = ssTests.writeOutAndReadBack(wb);
                 ExcelExtractor ee2 = new ExcelExtractor(wbBla)) {
                assertContains(ee1.getText(), textExpected);
                assertContains(ee2.getText(), textExpected);
            }
        } finally {
            Biff8EncryptionKey.setCurrentUserPassword(null);
        }
    }

    @Test
    void resaveUsesFreshKeyStream() throws IOException {
        final char[] password = "secret".toCharArray();
        byte[] original;
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            wb.createSheet().createRow(0).createCell(0).setCellValue(1234.0);
            wb.setOutputPassword(password);
            original = write(wb);
        }

        // the loaded workbook saved unchanged and saved with one cell changed, same password
        byte[] unchanged, changed;
        byte[] salt1, salt2;
        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(original), password)) {
            wb.setOutputPassword(password);
            unchanged = write(wb);
            salt1 = wb.getEncryptionInfo().getVerifier().getSalt().clone();
        }
        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(original), password)) {
            wb.getSheetAt(0).getRow(0).getCell(0).setCellValue(1235.0);
            wb.setOutputPassword(password);
            changed = write(wb);
            salt2 = wb.getEncryptionInfo().getVerifier().getSalt().clone();
        }
        assertFalse(Arrays.equals(salt1, salt2), "each save must use a new salt");

        // with the key stream of the loaded file re-used, the two Workbook streams would only
        // differ in the encrypted bytes of the changed number, i.e. xor-ing the files leaks the edit
        byte[] stream1 = readWorkbookStream(unchanged);
        byte[] stream2 = readWorkbookStream(changed);
        assertEquals(stream1.length, stream2.length);
        int differing = 0;
        for (int i = 0; i < stream1.length; i++) {
            if (stream1[i] != stream2[i]) {
                differing++;
            }
        }
        assertTrue(differing > stream1.length / 2,
                "the ciphertexts differ in only " + differing + " of " + stream1.length + " bytes");

        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(changed), password)) {
            assertEquals(1235.0, wb.getSheetAt(0).getRow(0).getCell(0).getNumericCellValue(), 0);
        }
    }

    private static byte[] write(HSSFWorkbook wb) throws IOException {
        try (UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            wb.write(bos);
            return bos.toByteArray();
        }
    }

    private static byte[] readWorkbookStream(byte[] file) throws IOException {
        try (POIFSFileSystem fs = new POIFSFileSystem(new ByteArrayInputStream(file));
             DocumentInputStream dis = fs.getRoot().createDocumentInputStream("Workbook")) {
            return IOUtils.toByteArray(dis);
        }
    }
}
