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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIDataSamples;
import org.apache.poi.poifs.crypt.EncryptionMode;
import org.apache.poi.poifs.filesystem.DirectoryEntry;
import org.apache.poi.poifs.filesystem.DirectoryNode;
import org.apache.poi.poifs.filesystem.DocumentInputStream;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.LittleEndian;
import org.apache.poi.util.TempFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The streams of an encrypted workbook which hold BIFF records, other than the Workbook stream
 * itself - those of the pivot cache storage and the revision stream - are encrypted with the key
 * of the workbook. They are kept when the nodes of a file are preserved, and so have to follow
 * the workbook when its key changes, which it does on every save.
 */
class TestHSSFEncryptedStreams {
    private static final String PIVOT_CACHE = "_SX_DB_CUR";
    private static final String REVISION_LOG = "Revision Log";
    private static final String[] STREAMS = {PIVOT_CACHE + "/0001", PIVOT_CACHE + "/0002", REVISION_LOG};
    private static final char[] PASSWORD = "secret".toCharArray();
    // BOF, RRDHead, UsrExcl, FileLock and RRDInfo
    private static final List<Integer> NEVER_ENCRYPTED = Arrays.asList(0x0809, 0x0138, 0x0194, 0x0195, 0x0196);

    /**
     * A workbook that isn't encrypted is saved with a password, saved again with the same password
     * and at last saved without one.
     */
    @Test
    void encryptReEncryptAndDecrypt() throws IOException {
        Map<String, byte[]> plain = recordStreams();
        byte[] plainFile = addStreams(newWorkbook(), plain);

        byte[] encrypted1 = save(plainFile, null, PASSWORD);
        Map<String, byte[]> streams1 = readStreams(encrypted1);
        assertEncrypted(plain, streams1);

        byte[] encrypted2 = save(encrypted1, PASSWORD, PASSWORD);
        Map<String, byte[]> streams2 = readStreams(encrypted2);
        assertEncrypted(plain, streams2);
        for (String name : STREAMS) {
            assertFalse(Arrays.equals(streams1.get(name), streams2.get(name)),
                    name + " is still encrypted with the key of the loaded file");
        }

        // both can be read with the key of their workbook
        assertStreams(plain, readStreams(save(encrypted1, PASSWORD, null)));
        assertStreams(plain, readStreams(save(encrypted2, PASSWORD, null)));
    }

    /**
     * The same, for a workbook that is saved twice from the same instance
     * and for one that is written to the file it was opened from
     */
    @Test
    void saveTwiceAndInPlace() throws IOException {
        Map<String, byte[]> plain = recordStreams();
        byte[] encrypted = save(addStreams(newWorkbook(), plain), null, PASSWORD);

        byte[] first, second;
        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(encrypted), true, PASSWORD)) {
            wb.setOutputPassword(PASSWORD);
            first = write(wb);
            second = write(wb);
        }
        assertStreams(plain, readStreams(save(first, PASSWORD, null)));
        assertStreams(plain, readStreams(save(second, PASSWORD, null)));

        File file = TempFile.createTempFile("encrypted-streams", ".xls");
        try {
            Files.write(file.toPath(), encrypted);
            try (POIFSFileSystem fs = new POIFSFileSystem(file, false);
                 HSSFWorkbook wb = new HSSFWorkbook(fs.getRoot(), true, PASSWORD)) {
                wb.setOutputPassword(PASSWORD);
                wb.write();
                wb.getSheetAt(0).getRow(0).getCell(0).setCellValue(2);
                wb.write();
            }
            byte[] inPlace = Files.readAllBytes(file.toPath());
            assertEncrypted(plain, readStreams(inPlace));
            byte[] decrypted = save(inPlace, PASSWORD, null);
            assertStreams(plain, readStreams(decrypted));
            try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(decrypted))) {
                assertEquals(2, wb.getSheetAt(0).getRow(0).getCell(0).getNumericCellValue(), 0);
                assertEquals("the title", wb.getSummaryInformation().getTitle());
            }

            // and the password taken away again, in place
            try (POIFSFileSystem fs = new POIFSFileSystem(file, false);
                 HSSFWorkbook wb = new HSSFWorkbook(fs.getRoot(), true, PASSWORD)) {
                wb.write();
            }
            assertStreams(plain, readStreams(Files.readAllBytes(file.toPath())));
        } finally {
            assertNotNull(file);
            Files.deleteIfExists(file.toPath());
        }
    }

    /**
     * Files of the other encryption modes. Their streams of records aren't from Excel, so what they
     * decrypt to is taken from a save without a password, and has to come out the same after the
     * workbook has been saved with its password in between.
     */
    @ParameterizedTest
    @CsvSource({"password.xls, password, binaryRC4", "xor-encryption-abc.xls, abc, xor"})
    void otherEncryptionModes(String sample, String pass, EncryptionMode mode) throws IOException {
        char[] password = pass.toCharArray();
        Map<String, byte[]> stored = recordStreams();
        byte[] file;
        try (InputStream is = POIDataSamples.getSpreadSheetInstance().openResourceAsStream(sample)) {
            file = addStreams(IOUtils.toByteArray(is), stored);
        }
        Map<String, byte[]> plain = readStreams(save(file, password, null));
        assertEncrypted(plain, stored);

        byte[] resaved = save(file, password, password);
        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(resaved), true, password)) {
            assertEquals(mode, wb.getEncryptionInfo().getEncryptionMode());
        }
        Map<String, byte[]> resavedStreams = readStreams(resaved);
        assertEncrypted(plain, resavedStreams);
        for (String name : STREAMS) {
            // the xor obfuscation only depends on the password
            assertEquals(mode == EncryptionMode.xor, Arrays.equals(stored.get(name), resavedStreams.get(name)), name);
        }
        assertStreams(plain, readStreams(save(resaved, password, null)));
    }

    /**
     * The revision stream of a shared workbook from Excel: records which are never encrypted,
     * and zeros after them. It is the same in the encrypted file.
     */
    @Test
    void revisionStreamFromExcel() throws IOException {
        byte[] file;
        try (InputStream is = POIDataSamples.getSpreadSheetInstance().openResourceAsStream("48026.xls")) {
            file = IOUtils.toByteArray(is);
        }
        byte[] revisionLog = readStream(file, REVISION_LOG);
        assertEquals(4096, revisionLog.length);

        byte[] encrypted = save(file, null, PASSWORD);
        assertArrayEquals(revisionLog, readStream(encrypted, REVISION_LOG));
        byte[] resaved = save(encrypted, PASSWORD, PASSWORD);
        assertArrayEquals(revisionLog, readStream(resaved, REVISION_LOG));
        assertArrayEquals(revisionLog, readStream(save(resaved, PASSWORD, null), REVISION_LOG));
    }

    private static byte[] readStream(byte[] file, String name) throws IOException {
        try (POIFSFileSystem fs = new POIFSFileSystem(new ByteArrayInputStream(file));
             DocumentInputStream dis = fs.getRoot().createDocumentInputStream(name)) {
            return IOUtils.toByteArray(dis);
        }
    }

    /**
     * The streams are copied as they are, when the workbook isn't encrypted
     */
    @Test
    void notEncrypted() throws IOException {
        Map<String, byte[]> plain = recordStreams();
        byte[] saved = save(addStreams(newWorkbook(), plain), null, null);
        assertStreams(plain, readStreams(saved));
        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(saved))) {
            assertNull(wb.getEncryptionInfo());
        }
    }

    private static void assertStreams(Map<String, byte[]> expected, Map<String, byte[]> actual) {
        for (String name : STREAMS) {
            assertArrayEquals(expected.get(name), actual.get(name), name);
        }
    }

    /**
     * The data of the records is encrypted, other than that of the BOF record,
     * but their ids and sizes are left as they are
     */
    private static void assertEncrypted(Map<String, byte[]> plain, Map<String, byte[]> encrypted) {
        for (String name : STREAMS) {
            byte[] exp = plain.get(name);
            byte[] act = encrypted.get(name);
            assertEquals(exp.length, act.length, name);
            int differing = 0, total = 0;
            int pos = 0;
            while (pos < exp.length) {
                int sid = LittleEndian.getUShort(exp, pos);
                int len = LittleEndian.getUShort(exp, pos + 2);
                if (sid == 0 && len == 0) {
                    // the zeros after the last record
                    break;
                }
                assertEquals(sid, LittleEndian.getUShort(act, pos), name);
                assertEquals(len, LittleEndian.getUShort(act, pos + 2), name);
                pos += 4;
                boolean neverEncrypted = NEVER_ENCRYPTED.contains(sid);
                for (int i = 0; i < len; i++, pos++) {
                    if (neverEncrypted) {
                        assertEquals(exp[pos], act[pos],
                                name + ": the record " + Integer.toHexString(sid) + " is never encrypted");
                    } else {
                        total++;
                        if (exp[pos] != act[pos]) {
                            differing++;
                        }
                    }
                }
            }
            assertArrayEquals(Arrays.copyOfRange(exp, pos, exp.length), Arrays.copyOfRange(act, pos, act.length),
                    name + ": what follows the records is kept");
            assertEquals(1.0, differing / (double) total, 0.1, name + " is not encrypted");
        }
    }

    private static byte[] newWorkbook() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            wb.createSheet().createRow(0).createCell(0).setCellValue(1);
            wb.createInformationProperties();
            wb.getSummaryInformation().setTitle("the title");
            return write(wb);
        }
    }

    /**
     * Loads the file, and saves it with the nodes preserved
     */
    private static byte[] save(byte[] file, char[] password, char[] outputPassword) throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook(new ByteArrayInputStream(file), true, password)) {
            wb.setOutputPassword(outputPassword);
            return write(wb);
        }
    }

    private static byte[] write(HSSFWorkbook wb) throws IOException {
        try (UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            wb.write(bos);
            return bos.toByteArray();
        }
    }

    private static byte[] addStreams(byte[] file, Map<String, byte[]> streams) throws IOException {
        try (POIFSFileSystem fs = new POIFSFileSystem(new ByteArrayInputStream(file));
             UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get()) {
            DirectoryEntry pivotCache = fs.getRoot().createDirectory(PIVOT_CACHE);
            for (Map.Entry<String, byte[]> me : streams.entrySet()) {
                String name = me.getKey();
                DirectoryEntry dir = name.startsWith(PIVOT_CACHE) ? pivotCache : fs.getRoot();
                dir.createDocument(name.substring(name.indexOf('/') + 1), new ByteArrayInputStream(me.getValue()));
            }
            fs.writeFilesystem(bos);
            return bos.toByteArray();
        }
    }

    private static Map<String, byte[]> readStreams(byte[] file) throws IOException {
        Map<String, byte[]> streams = new LinkedHashMap<>();
        try (POIFSFileSystem fs = new POIFSFileSystem(new ByteArrayInputStream(file))) {
            for (String name : STREAMS) {
                DirectoryNode dir = fs.getRoot();
                if (name.startsWith(PIVOT_CACHE)) {
                    dir = (DirectoryNode) dir.getEntryCaseInsensitive(PIVOT_CACHE);
                }
                try (DocumentInputStream dis = dir.createDocumentInputStream(name.substring(name.indexOf('/') + 1))) {
                    streams.put(name, IOUtils.toByteArray(dis));
                }
            }
        }
        return streams;
    }

    /**
     * @return streams of BIFF records: a BOF record, records which are shorter and longer than the
     *  1024 bytes after which RC4 gets a new key, the records of the revision stream which are never
     *  encrypted, and an EOF record
     */
    private static Map<String, byte[]> recordStreams() {
        Random random = new Random(1631);
        Map<String, byte[]> streams = new LinkedHashMap<>();
        for (String name : STREAMS) {
            int[] sizes = {16, 20, 3000, 0, 50, 1, 1023, 162, 1024, 1025, 30, 700 + random.nextInt(100), 162, 0};
            int[] sids = {0x0809, 0x00C6, 0x00C7, 0x00C8, 0x0196, 0x00C6, 0x003C, 0x0195, 0x00C7, 0x00C6, 0x0138,
                    0x00C8, 0x0194, 0x000A};
            int total = 0;
            for (int size : sizes) {
                total += 4 + size;
            }
            byte[] data = new byte[total];
            random.nextBytes(data);
            int pos = 0;
            for (int i = 0; i < sizes.length; i++) {
                LittleEndian.putUShort(data, pos, sids[i]);
                LittleEndian.putUShort(data, pos + 2, sizes[i]);
                pos += 4 + sizes[i];
            }
            if (name.equals(REVISION_LOG)) {
                // the revision stream is filled up with zeros, and not to a multiple of a record header
                data = Arrays.copyOf(data, total + 1001);
            }
            streams.put(name, data);
        }
        return streams;
    }
}
