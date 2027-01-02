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

package org.apache.poi.util;

import static org.apache.poi.util.DefaultTempFileCreationStrategy.POIFILES;
import static org.apache.poi.util.TempFile.JAVA_IO_TMPDIR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;

import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OwnerCheckingTempFileCreationStrategyTest {

    private String tmpBefore;
    private Path tmpDir;

    @BeforeEach
    void before() throws IOException {
        tmpBefore = System.getProperty(JAVA_IO_TMPDIR);
        tmpDir = Files.createTempDirectory("poi-owner-check");
        System.setProperty(JAVA_IO_TMPDIR, tmpDir.toString());
    }

    @AfterEach
    void after() throws IOException {
        System.setProperty(JAVA_IO_TMPDIR, tmpBefore);
        Path poifiles = tmpDir.resolve(POIFILES);
        if (Files.isSymbolicLink(poifiles)) {
            // make sure the clean up does not follow the link into the directory of the other user
            Files.delete(poifiles);
        }
        FileUtils.deleteDirectory(tmpDir.toFile());
    }

    @Test
    void testDirectoryIsCreated() throws IOException {
        File file = new OwnerCheckingTempFileCreationStrategy().createTempFile("POITest", ".tmp");
        assertTrue(file.exists(), "file not created: " + file);
        assertEquals(tmpDir.resolve(POIFILES), file.getParentFile().toPath());
    }

    @Test
    void testDirectoryOwnedByTheSameUser() throws IOException {
        Path poifiles = Files.createDirectory(tmpDir.resolve(POIFILES));
        File file = new OwnerCheckingTempFileCreationStrategy().createTempFile("POITest", ".tmp");
        assertEquals(poifiles.toRealPath(), file.getParentFile().toPath());
    }

    @Test
    void testDirectoryOwnedByOtherUser() throws IOException {
        // the root-owned, world-writable /tmp stands in for a poifiles directory of another user,
        // reached through a symbolic link because the test can't change the owner of a directory
        Path shared = Path.of("/tmp");
        Assumptions.assumeTrue(Files.isDirectory(shared)
                        && Files.getFileAttributeView(shared, PosixFileAttributeView.class) != null,
                "no POSIX /tmp to use as the directory of another user");
        Path probe = Files.createTempFile(tmpDir, "poi-owner", ".tmp");
        try {
            Assumptions.assumeFalse(Files.getOwner(shared).equals(Files.getOwner(probe)),
                    "/tmp is owned by the user running the test");
        } finally {
            Files.delete(probe);
        }
        Files.createSymbolicLink(tmpDir.resolve(POIFILES), shared);

        OwnerCheckingTempFileCreationStrategy strategy = new OwnerCheckingTempFileCreationStrategy();
        IOException e = assertThrows(IOException.class, () -> strategy.createTempFile("POITest", ".tmp"));
        assertTrue(e.getMessage().contains(shared.toRealPath().toString()), e.getMessage());

        // the default strategy uses the directory as before
        File file = new DefaultTempFileCreationStrategy().createTempFile("POITest", ".tmp");
        assertTrue(file.delete(), "file not deleted: " + file);
    }

}
