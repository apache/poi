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

package org.apache.poi.poifs.crypt;

import static org.apache.poi.hssf.HSSFTestDataSamples.getSampleFile;
import static org.apache.poi.hssf.HSSFTestDataSamples.writeOutAndReadBack;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Random;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;

import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.hssf.record.FilePassRecord;
import org.apache.poi.hssf.record.crypto.Biff8DecryptingStream;
import org.apache.poi.hssf.record.crypto.Biff8EncryptionKey;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.util.HexDump;
import org.apache.poi.util.HexRead;
import org.apache.poi.util.LittleEndian;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TestXorEncryption {
    @Test
    void testXorEncryption() {
        // Xor-Password: abc
        // 2.5.343 XORObfuscation
        // key = 20810
        // verifier = 52250
        int verifier = CryptoFunctions.createXorVerifier1("abc");
        int key = CryptoFunctions.createXorKey1("abc");
        assertEquals(20810, key);
        assertEquals(52250, verifier);

        byte[] xorArrAct = CryptoFunctions.createXorArray1("abc");
        byte[] xorArrExp = HexRead.readFromString("AC-CC-A4-AB-D6-BA-C3-BA-D6-A3-2B-45-D3-79-29-BB");
        assertThat(xorArrExp, equalTo(xorArrAct));
    }

    @Test
    void testXorEncryptionEmptyPassword() {
        // Xor-Password: ""
        // 2.5.343 XORObfuscation
        // key = 0
        // verifier = 0
        int verifier = CryptoFunctions.createXorVerifier1("");
        int key = CryptoFunctions.createXorKey1("");
        assertEquals(0, key);
        assertEquals(0, verifier);

        byte[] xorArrAct = CryptoFunctions.createXorArray1("");
        byte[] xorArrExp = HexRead.readFromString("EE-FF-FF-EA-FF-FF-E6-02-00-FA-3C-00-FE-3C-00-00");
        assertThat("Having: " + HexDump.dump(xorArrAct, 0, 0),
                xorArrExp, equalTo(xorArrAct));
    }

    @Test
    void testUserFile() throws IOException {
        File f = getSampleFile("xor-encryption-abc.xls");
        try (POIFSFileSystem fs = new POIFSFileSystem(f, true);
             HSSFWorkbook hwb = new HSSFWorkbook(fs.getRoot(), true, "abc".toCharArray())) {
            HSSFSheet sh = hwb.getSheetAt(0);
            assertEquals(1.0, sh.getRow(0).getCell(0).getNumericCellValue(), 0.0);
            assertEquals(2.0, sh.getRow(1).getCell(0).getNumericCellValue(), 0.0);
            assertEquals(3.0, sh.getRow(2).getCell(0).getNumericCellValue(), 0.0);
        }
    }

    @Test
    void testUserFileBiff8EncryptionKey() throws IOException {
        File f = getSampleFile("xor-encryption-abc.xls");
        Biff8EncryptionKey.setCurrentUserPassword("abc");
        try (POIFSFileSystem fs = new POIFSFileSystem(f, true);
             HSSFWorkbook hwb = new HSSFWorkbook(fs.getRoot(), true)) {
            HSSFSheet sh = hwb.getSheetAt(0);
            assertEquals(1.0, sh.getRow(0).getCell(0).getNumericCellValue(), 0.0);
            assertEquals(2.0, sh.getRow(1).getCell(0).getNumericCellValue(), 0.0);
            assertEquals(3.0, sh.getRow(2).getCell(0).getNumericCellValue(), 0.0);
        } finally {
            Biff8EncryptionKey.setCurrentUserPassword(null);
        }
    }

    @Test
    void encrypt() throws IOException {
        try {
            try (HSSFWorkbook hwb = HSSFTestDataSamples.openSampleWorkbook("SampleSS.xls")) {
                Biff8EncryptionKey.setCurrentUserPassword("abc");
                hwb.getInternalWorkbook().getWorkbookRecordList()
                    .add(1, new FilePassRecord(EncryptionMode.xor));
                try (HSSFWorkbook hwb2 = writeOutAndReadBack(hwb)) {
                    assertEquals(3, hwb2.getNumberOfSheets());
                }
            }
        } finally {
            Biff8EncryptionKey.setCurrentUserPassword(null);
        }
    }

    /**
     * A stream of records is obfuscated and read back. Among them are records which lie across
     * the 4096 bytes of a chunk of the obfuscating stream, in one piece and in several, and
     * records which are followed by one that is never encrypted.
     */
    @ParameterizedTest
    @ValueSource(ints = {1, 7, 1024, 100_000})
    void recordsAcrossChunks(int writeSize) throws Exception {
        final int bof = 0x0809;
        int[] sids =  {bof, 0x00C6, 0x00C7, bof, 0x00C6, 0x00C8, 0x00C6, bof, 0x00C7, 0x00C6, 0x00C8, 0x00C7, bof,  0x00C6, 0x000A};
        int[] sizes = {16,  4000,   200,    16,  3900,   0,      8224,   16,  61,     4096,   4,      8000,   8224, 5,      0};
        int total = 0;
        for (int size : sizes) {
            total += 4 + size;
        }
        byte[] records = new byte[total];
        new Random(4096).nextBytes(records);
        for (int i = 0, pos = 0; i < sids.length; pos += 4 + sizes[i++]) {
            LittleEndian.putUShort(records, pos, sids[i]);
            LittleEndian.putUShort(records, pos + 2, sizes[i]);
        }

        EncryptionInfo info = new EncryptionInfo(EncryptionMode.xor);
        info.getEncryptor().confirmPassword("abc");

        UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
        try (ChunkedCipherOutputStream os = info.getEncryptor().getDataStream(bos, 0)) {
            for (int i = 0, pos = 0; i < sids.length; pos += 4 + sizes[i++]) {
                boolean isPlain = (sids[i] == bof);
                os.setNextRecordSize(sizes[i], isPlain);
                os.writePlain(records, pos, 4);
                for (int off = 0; off < sizes[i]; off += writeSize) {
                    int len = Math.min(writeSize, sizes[i] - off);
                    if (isPlain) {
                        os.writePlain(records, pos + 4 + off, len);
                    } else {
                        os.write(records, pos + 4 + off, len);
                    }
                }
            }
        }
        byte[] obfuscated = bos.toByteArray();
        assertEquals(records.length, obfuscated.length);

        // the ids, the sizes and the BOF records are left as they are, all else isn't
        for (int i = 0, pos = 0; i < sids.length; pos += 4 + sizes[i++]) {
            assertArrayEquals(Arrays.copyOfRange(records, pos, pos + 4), Arrays.copyOfRange(obfuscated, pos, pos + 4),
                    "header of record " + i);
            byte[] exp = Arrays.copyOfRange(records, pos + 4, pos + 4 + sizes[i]);
            byte[] act = Arrays.copyOfRange(obfuscated, pos + 4, pos + 4 + sizes[i]);
            if (sids[i] == bof) {
                assertArrayEquals(exp, act, "plain record " + i);
            } else if (sizes[i] > 16) {
                assertFalse(Arrays.equals(exp, act), "record " + i + " is not obfuscated");
            }
        }

        assertTrue(info.getDecryptor().verifyPassword("abc"));
        Biff8DecryptingStream bds = new Biff8DecryptingStream(new ByteArrayInputStream(obfuscated), 0, info);
        for (int i = 0, pos = 0; i < sids.length; pos += 4 + sizes[i++]) {
            assertEquals(sids[i], bds.readRecordSID(), "sid of record " + i);
            assertEquals(sizes[i], bds.readDataSize(), "size of record " + i);
            byte[] act = new byte[sizes[i]];
            bds.readFully(act);
            assertArrayEquals(Arrays.copyOfRange(records, pos + 4, pos + 4 + sizes[i]), act, "data of record " + i);
        }
    }
}
