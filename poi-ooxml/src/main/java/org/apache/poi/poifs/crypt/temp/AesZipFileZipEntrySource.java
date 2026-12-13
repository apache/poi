/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.poifs.crypt.temp;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Enumeration;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.io.output.CloseShieldOutputStream;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.openxml4j.util.ZipArchiveThresholdInputStream;
import org.apache.poi.openxml4j.util.ZipEntrySource;
import org.apache.poi.openxml4j.util.ZipStreamUtil;
import org.apache.poi.poifs.crypt.ChainingMode;
import org.apache.poi.poifs.crypt.CipherAlgorithm;
import org.apache.poi.poifs.crypt.CryptoFunctions;
import org.apache.poi.util.Beta;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.RandomSingleton;
import org.apache.poi.util.TempFile;

/**
 * An example {@code ZipEntrySource} that has encrypted temp files to ensure that
 * sensitive data is not stored in raw format on disk.
 */
@Beta
public final class AesZipFileZipEntrySource implements ZipEntrySource {
    private static final Logger LOG = PoiLogManager.getLogger(AesZipFileZipEntrySource.class);

    private static final String PADDING = "PKCS5Padding";

    /** length of the initialization vector each entry carries in front of its data */
    private static final int IV_LENGTH = CipherAlgorithm.aes128.blockSize;

    private final File tmpFile;
    private final ZipFile zipFile;
    private final SecretKeySpec skeySpec;
    private boolean closed;

    private AesZipFileZipEntrySource(File tmpFile, SecretKeySpec skeySpec) throws IOException {
        this.tmpFile = tmpFile;
        this.zipFile = ZipFile.builder().setFile(tmpFile).get();
        this.skeySpec = skeySpec;
        this.closed = false;
    }

    /**
     * Note: every entry holds its initialization vector in front of its data and its size is
     * rounded up to the next cipher block size, so don't rely on file sizes of these custom
     * encrypted zip file entries!
     */
    @Override
    public Enumeration<? extends ZipArchiveEntry> getEntries() {
        return zipFile.getEntries();
    }

    @Override
    public ZipArchiveEntry getEntry(String path) {
        return zipFile.getEntry(path);
    }

    @Override
    public InputStream getInputStream(ZipArchiveEntry entry) throws IOException {
        InputStream is = zipFile.getInputStream(entry);
        try {
            byte[] ivBytes = new byte[IV_LENGTH];
            if (IOUtils.readFully(is, ivBytes) != IV_LENGTH) {
                throw new IOException("Zip entry " + entry.getName()
                        + " is too short to hold an initialization vector");
            }
            // getCipher can throw EncryptedDocumentException, so keep it inside the try
            // to not leak the open stream
            return new CipherInputStream(is, getCipher(skeySpec, ivBytes, Cipher.DECRYPT_MODE));
        } catch (IOException | RuntimeException e) {
            is.close();
            throw e;
        }
    }

    @Override
    public void close() throws IOException {
        if(!closed) {
            zipFile.close();
            if (!tmpFile.delete()) {
                LOG.atWarn().log("{} can't be removed (or was already removed).", tmpFile.getAbsolutePath());
            }
        }
        closed = true;
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    public static AesZipFileZipEntrySource createZipEntrySource(InputStream is) throws IOException {
        try {
            // generate session key
            byte[] keyBytes = new byte[16];
            RandomSingleton.getInstance().nextBytes(keyBytes);
            final File tmpFile = TempFile.createTempFile("protectedXlsx", ".zip");
            try {
                copyToFile(is, tmpFile, keyBytes);
                return fileToSource(tmpFile, keyBytes);
            } catch (IOException|RuntimeException e) {
                if (!tmpFile.delete()) {
                    LOG.atInfo().log("Temp file was not deleted, may already have been deleted by another method.");
                }
                throw e;
            }
        } finally {
            IOUtils.closeQuietly(is);
        }
    }

    private static void copyToFile(InputStream is, File tmpFile, byte[] keyBytes) throws IOException {
        SecretKeySpec skeySpec = new SecretKeySpec(keyBytes, CipherAlgorithm.aes128.jceId);

        try (ZipArchiveInputStream zipStream = new ZipArchiveInputStream(is);
             ZipArchiveThresholdInputStream zis = new ZipArchiveThresholdInputStream(zipStream);
             OutputStream fos = Files.newOutputStream(tmpFile.toPath());
             ZipArchiveOutputStream zos = new ZipArchiveOutputStream(fos)) {

            // Stream entries directly via a minimal internal helper so we preserve
            // streaming semantics (no materialization) while still using
            // ZipArchiveThresholdInputStream's package-local checks.
            ZipStreamUtil.streamEntries(zis, (ze, entryIn) -> {
                // the cipher output stream pads the data, therefore we can't reuse the ZipEntry with set sizes
                // as those will be validated upon close()
                ZipArchiveEntry zeNew = new ZipArchiveEntry(ze.getName());
                zeNew.setComment(ze.getComment());
                zeNew.setExtra(ze.getExtra());
                zeNew.setTime(ze.getTime());
                // zeNew.setMethod(ze.getMethod());
                zos.putArchiveEntry(zeNew);

                // a fresh IV per entry, stored in front of the entry's data: with one IV for
                // the whole file, two entries with the same content encrypt to the same bytes
                byte[] ivBytes = new byte[IV_LENGTH];
                RandomSingleton.getInstance().nextBytes(ivBytes);
                zos.write(ivBytes);

                // create an independent cipher per-entry to avoid sharing mutable Cipher instances
                Cipher ciEncEntry = getCipher(skeySpec, ivBytes, Cipher.ENCRYPT_MODE);

                // don't close underlying ZipOutputStream
                try (CipherOutputStream cos = new CipherOutputStream(CloseShieldOutputStream.wrap(zos), ciEncEntry)) {
                    IOUtils.copy(entryIn, cos);
                }
                zos.closeArchiveEntry();
            });
        }
    }

    private static AesZipFileZipEntrySource fileToSource(File tmpFile, byte[] keyBytes) throws IOException {
        SecretKeySpec skeySpec = new SecretKeySpec(keyBytes, CipherAlgorithm.aes128.jceId);
        return new AesZipFileZipEntrySource(tmpFile, skeySpec);
    }

    private static Cipher getCipher(SecretKeySpec skeySpec, byte[] ivBytes, int cipherMode) {
        return CryptoFunctions.getCipher(skeySpec, CipherAlgorithm.aes128, ChainingMode.cbc, ivBytes, cipherMode, PADDING);
    }

}
